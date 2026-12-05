/**
 * NanzBeatles Project (C) 2026
 *
 * Pembaca frame & audio dari video lokal (background Video Poster Mode 2):
 * - Probing metadata (dimensi koreksi rotasi, durasi, audio) via MediaMetadataRetriever
 * - Pembacaan frame berurutan cepat (MediaCodec YUV420 -> ARGB Bitmap) dengan fallback otomatis ke MediaMetadataRetriever
 * - Ekstraksi / transcoding audio dari video background menjadi .m4a AAC untuk muxing MP4
 */

package com.nanzbeatles.nanas.poster

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.nanzbeatles.nanas.lyricvideo.Mp4ContainerWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PosterVideoBackgroundHelper {

    private const val TAG = "PosterVideoBgHelper"

    suspend fun probeVideo(
        context: Context,
        uri: Uri,
        maxPreviewSide: Int = 1080,
    ): PosterVideoBackground? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                .equals("yes", ignoreCase = true)

            val preview = extractRetrieverFrame(retriever, 0L, maxPreviewSide)
            val displayW = when {
                rawW > 0 && rawH > 0 && (rot == 90 || rot == 270) -> rawH
                rawW > 0 && rawH > 0 -> rawW
                preview != null -> preview.width
                else -> 1080
            }
            val displayH = when {
                rawW > 0 && rawH > 0 && (rot == 90 || rot == 270) -> rawW
                rawW > 0 && rawH > 0 -> rawH
                preview != null -> preview.height
                else -> 1920
            }

            if (preview == null && (displayW <= 0 || displayH <= 0)) {
                return@withContext null
            }

            PosterVideoBackground(
                uri = uri,
                width = displayW,
                height = displayH,
                durationMs = durMs.coerceAtLeast(1000L),
                hasAudio = hasAudio,
                previewBitmap = preview,
            )
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "Gagal membaca metadata video background")
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Memuat rangkaian frame ringan untuk pratinjau langsung di editor (~8 fps, maks 64 frame, sisi maks 420px).
     * Mengembalikan Pair(daftarBitmap, intervalDetikPerFrame).
     */
    suspend fun loadPreviewFrames(
        context: Context,
        video: PosterVideoBackground,
        maxSide: Int = 420,
        targetFps: Int = 8,
        maxFrames: Int = 64,
    ): Pair<List<Bitmap>, Float> = withContext(Dispatchers.IO) {
        val durSec = (video.durationMs / 1000f).coerceIn(1f, 15f)
        val count = (durSec * targetFps).roundToInt().coerceIn(8, maxFrames)
        val stepSec = durSec / count.toFloat()

        val reader = SequentialVideoFrameReader(context, video.uri, video.durationMs, maxSide = maxSide)
        val frames = ArrayList<Bitmap>(count)
        try {
            for (i in 0 until count) {
                if (!coroutineContext.isActive) break
                val tUs = (i * stepSec * 1_000_000f).toLong()
                val bmp = reader.readFrameAtUs(tUs)
                if (bmp != null) {
                    frames.add(bmp)
                }
            }
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "Gagal memuat sebagian frame pratinjau video")
        } finally {
            reader.release()
        }

        if (frames.isEmpty() && video.previewBitmap != null && !video.previewBitmap.isRecycled) {
            val fallback = scaleBitmapFitMax(video.previewBitmap, maxSide)
            frames.add(fallback)
        }
        frames to stepSec
    }

    /**
     * Mengekstrak audio dari video background menjadi file AAC (.m4a) sesuai durasi target.
     * Jika audio video lebih pendek dari [durationMs], audio diulang halus hingga memenuhi durasi.
     */
    suspend fun extractAudioFromVideoUri(
        context: Context,
        uri: Uri,
        outputFile: File,
        durationMs: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        val targetUs = durationMs.coerceAtLeast(1000L) * 1000L
        val directOk = tryDirectRemuxAudio(context, uri, outputFile, targetUs)
        if (directOk) return@withContext true
        tryTranscodeAudioToAac(context, uri, outputFile, targetUs)
    }

    private fun tryDirectRemuxAudio(
        context: Context,
        uri: Uri,
        outputFile: File,
        targetDurationUs: Long,
    ): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrack = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrack < 0 || audioFormat == null) return false
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: ""
            if (!mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true) &&
                !mime.contains("mp4a", ignoreCase = true)
            ) {
                return false
            }

            extractor.selectTrack(audioTrack)
            val sampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            } else 44100
            val channelCount = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
            } else 2
            val csd0 = Mp4ContainerWriter.extractFormatCsd0(audioFormat)
            val frameStepUs = (1_000_000L * 1024L) / sampleRate

            val buffer = ByteBuffer.allocateDirect(256 * 1024)
            val basePackets = ArrayList<Mp4ContainerWriter.AudioPacket>(512)
            var firstPts = -1L
            var lastPts = -1L

            while (true) {
                val sampleTime = extractor.sampleTime
                if (sampleTime < 0L) break
                if ((extractor.sampleFlags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                    extractor.advance()
                    continue
                }
                if (firstPts < 0L) firstPts = sampleTime
                var relPts = (sampleTime - firstPts).coerceAtLeast(0L)
                if (relPts > targetDurationUs) break
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size <= 0) break
                val bytes = ByteArray(size)
                buffer.position(0)
                buffer.get(bytes, 0, size)
                if (relPts <= lastPts) relPts = lastPts + frameStepUs
                lastPts = relPts
                basePackets.add(Mp4ContainerWriter.AudioPacket(bytes, relPts))
                extractor.advance()
            }

            if (basePackets.size < 4) return false

            // Jika audio video lebih pendek dari durasi target, ulangi paket hingga memenuhi targetDurationUs
            val allPackets = ArrayList<Mp4ContainerWriter.AudioPacket>(basePackets.size)
            allPackets.addAll(basePackets)
            val singlePassDurUs = (lastPts + frameStepUs).coerceAtLeast(frameStepUs * 4)
            var loopOffsetUs = singlePassDurUs
            while (loopOffsetUs < targetDurationUs && allPackets.size < 12_000) {
                for (pkt in basePackets) {
                    val pts = loopOffsetUs + pkt.ptsUs
                    if (pts > targetDurationUs) break
                    allPackets.add(Mp4ContainerWriter.AudioPacket(pkt.data, pts))
                }
                loopOffsetUs += singlePassDurUs
            }

            Mp4ContainerWriter.writeAudioOnlyM4a(
                outputFile = outputFile,
                sampleRate = sampleRate,
                channelCount = channelCount,
                csd0 = csd0,
                packets = allPackets,
            )
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "Direct audio remux from background video failed")
            false
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun tryTranscodeAudioToAac(
        context: Context,
        uri: Uri,
        outputFile: File,
        targetDurationUs: Long,
    ): Boolean {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrack = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrack < 0 || inputFormat == null) return false
            val inputMime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return false
            extractor.selectTrack(audioTrack)

            val sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            } else 44100
            val channelCount = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
            } else 2

            val dec = MediaCodec.createDecoderByType(inputMime)
            decoder = dec
            dec.configure(inputFormat, null, null, 0)
            dec.start()

            val encFormat = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                sampleRate,
                channelCount,
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
            }
            val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder = enc
            enc.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            enc.start()

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            val packets = ArrayList<Mp4ContainerWriter.AudioPacket>(512)
            var csd0: ByteArray? = null
            var decInputDone = false
            var decOutputDone = false
            var encInputDone = false
            var encOutputDone = false
            var totalPcmSamplesPerCh = 0L
            val bytesPerSampleFrame = channelCount * 2
            var loops = 0

            while (!encOutputDone && loops < 120_000) {
                loops++
                if (!decInputDone) {
                    val inIdx = dec.dequeueInputBuffer(4000L)
                    if (inIdx >= 0) {
                        val buf = dec.getInputBuffer(inIdx)
                        if (buf != null) {
                            val sz = extractor.readSampleData(buf, 0)
                            val pts = extractor.sampleTime
                            if (sz < 0 || pts > targetDurationUs + 250_000L) {
                                dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                decInputDone = true
                            } else {
                                dec.queueInputBuffer(inIdx, 0, sz, pts.coerceAtLeast(0L), 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                if (!decOutputDone) {
                    val outIdx = dec.dequeueOutputBuffer(decInfo, 4000L)
                    if (outIdx >= 0) {
                        val outBuf = dec.getOutputBuffer(outIdx)
                        val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        if (outBuf != null && decInfo.size > 0 && !encInputDone) {
                            outBuf.position(decInfo.offset)
                            outBuf.limit(decInfo.offset + decInfo.size)
                            val pcm = ByteArray(decInfo.size)
                            outBuf.get(pcm)
                            var offset = 0
                            while (offset < pcm.size && !encInputDone) {
                                val encInIdx = enc.dequeueInputBuffer(8000L)
                                if (encInIdx >= 0) {
                                    val encBuf = enc.getInputBuffer(encInIdx)
                                    if (encBuf != null) {
                                        encBuf.clear()
                                        val chunk = min(encBuf.remaining(), pcm.size - offset)
                                        encBuf.put(pcm, offset, chunk)
                                        val ptsUs = (totalPcmSamplesPerCh * 1_000_000L) / sampleRate
                                        totalPcmSamplesPerCh += (chunk / bytesPerSampleFrame).toLong()
                                        enc.queueInputBuffer(encInIdx, 0, chunk, ptsUs, 0)
                                        offset += chunk
                                        if (ptsUs >= targetDurationUs) {
                                            encInputDone = true
                                        }
                                    }
                                }
                            }
                        }
                        dec.releaseOutputBuffer(outIdx, false)
                        if (isEos || encInputDone) {
                            decOutputDone = true
                            val encInIdx = enc.dequeueInputBuffer(10_000L)
                            if (encInIdx >= 0) {
                                enc.queueInputBuffer(
                                    encInIdx,
                                    0,
                                    0,
                                    (totalPcmSamplesPerCh * 1_000_000L) / sampleRate,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                            }
                            encInputDone = true
                        }
                    }
                }

                val encOutIdx = enc.dequeueOutputBuffer(encInfo, 4000L)
                if (encOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    csd0 = Mp4ContainerWriter.extractFormatCsd0(enc.outputFormat)
                } else if (encOutIdx >= 0) {
                    val outBuf = enc.getOutputBuffer(encOutIdx)
                    if ((encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                        if (outBuf != null && encInfo.size > 0) {
                            outBuf.position(encInfo.offset)
                            outBuf.limit(encInfo.offset + encInfo.size)
                            val cfg = ByteArray(encInfo.size)
                            outBuf.get(cfg)
                            csd0 = cfg
                        }
                    } else if (outBuf != null && encInfo.size > 0) {
                        outBuf.position(encInfo.offset)
                        outBuf.limit(encInfo.offset + encInfo.size)
                        val bytes = ByteArray(encInfo.size)
                        outBuf.get(bytes)
                        if (encInfo.presentationTimeUs <= targetDurationUs) {
                            packets.add(Mp4ContainerWriter.AudioPacket(bytes, encInfo.presentationTimeUs))
                        }
                    }
                    val isEos = (encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    enc.releaseOutputBuffer(encOutIdx, false)
                    if (isEos) encOutputDone = true
                }
            }

            if (packets.size < 4) return false
            Mp4ContainerWriter.writeAudioOnlyM4a(
                outputFile = outputFile,
                sampleRate = sampleRate,
                channelCount = channelCount,
                csd0 = csd0,
                packets = packets,
            )
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "Audio transcode from background video failed")
            false
        } finally {
            try { decoder?.stop() } catch (_: Exception) {}
            try { decoder?.release() } catch (_: Exception) {}
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }
    }

    internal fun extractRetrieverFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        maxSide: Int,
        exact: Boolean = false,
    ): Bitmap? {
        val option = if (exact) {
            MediaMetadataRetriever.OPTION_CLOSEST
        } else {
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        }
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            try {
                retriever.getScaledFrameAtTime(timeUs, option, maxSide, maxSide)
            } catch (_: Throwable) {
                retriever.getFrameAtTime(timeUs, option)
            }
        } else {
            retriever.getFrameAtTime(timeUs, option)
        } ?: return null

        val sw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && raw.config == Bitmap.Config.HARDWARE) {
            val copy = raw.copy(Bitmap.Config.ARGB_8888, false)
            try { raw.recycle() } catch (_: Exception) {}
            copy
        } else {
            raw
        }
        return scaleBitmapFitMax(sw, maxSide, recycleSourceIfScaled = true)
    }

    internal fun scaleBitmapFitMax(
        src: Bitmap,
        maxSide: Int,
        recycleSourceIfScaled: Boolean = false,
    ): Bitmap {
        val w = src.width
        val h = src.height
        val longest = max(w, h)
        if (longest <= maxSide || longest <= 0) {
            return if (src.config == Bitmap.Config.ARGB_8888) src else src.copy(Bitmap.Config.ARGB_8888, false)
        }
        val scale = maxSide.toFloat() / longest.toFloat()
        val dw = max(1, (w * scale).roundToInt())
        val dh = max(1, (h * scale).roundToInt())
        val out = Bitmap.createScaledBitmap(src, dw, dh, true)
        if (recycleSourceIfScaled && out !== src) {
            try { src.recycle() } catch (_: Exception) {}
        }
        return out
    }
}

/**
 * Pembaca frame video berurutan (MediaCodec YUV420Flexible -> ARGB Bitmap dengan koreksi rotasi)
 * untuk ekspor video 30fps yang cepat & mulus dengan fallback otomatis ke MediaMetadataRetriever.
 */
class SequentialVideoFrameReader(
    private val context: Context,
    private val uri: Uri,
    durationMsHint: Long,
    private val maxSide: Int = 960,
) {
    private val TAG = "SeqVideoFrameReader"
    private var extractor: MediaExtractor? = null
    private var decoder: MediaCodec? = null
    private var retriever: MediaMetadataRetriever? = null
    private var useRetrieverFallback = false

    private var videoDurationUs: Long = durationMsHint.coerceAtLeast(1000L) * 1000L
    private var rotationDegrees: Int = 0
    private var inputEos = false
    private var outputEos = false
    private var lastPtsUs = -1L
    private var lastFrameBitmap: Bitmap? = null
    private var reusableRawBmp: Bitmap? = null
    private var reusableRotBmp: Bitmap? = null
    private var argbScratch: IntArray? = null

    init {
        initCodecPipeline()
    }

    private fun initCodecPipeline() {
        try {
            val ret = MediaMetadataRetriever()
            try {
                ret.setDataSource(context, uri)
                rotationDegrees = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val probedDur = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                if (probedDur != null && probedDur > 0L) {
                    videoDurationUs = probedDur * 1000L
                }
            } finally {
                try { ret.release() } catch (_: Exception) {}
            }

            val ext = MediaExtractor()
            ext.setDataSource(context, uri, null)
            var trackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until ext.trackCount) {
                val fmt = ext.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/")) {
                    trackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (trackIndex < 0 || trackFormat == null) {
                ext.release()
                switchToRetrieverFallback()
                return
            }

            if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                val d = trackFormat.getLong(MediaFormat.KEY_DURATION)
                if (d > 0L) videoDurationUs = d
            }
            if (rotationDegrees == 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                trackFormat.containsKey(MediaFormat.KEY_ROTATION)
            ) {
                rotationDegrees = trackFormat.getInteger(MediaFormat.KEY_ROTATION)
            }

            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
            if (mime.isNullOrBlank()) {
                ext.release()
                switchToRetrieverFallback()
                return
            }
            trackFormat.setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible,
            )
            ext.selectTrack(trackIndex)
            val dec = MediaCodec.createDecoderByType(mime)
            dec.configure(trackFormat, null, null, 0)
            dec.start()

            extractor = ext
            decoder = dec
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "MediaCodec video decoder unavailable, using MediaMetadataRetriever fallback")
            releaseCodecOnly()
            switchToRetrieverFallback()
        }
    }

    private fun switchToRetrieverFallback() {
        useRetrieverFallback = true
        if (retriever == null) {
            val ret = MediaMetadataRetriever()
            try {
                ret.setDataSource(context, uri)
                retriever = ret
            } catch (e: Throwable) {
                Timber.tag(TAG).w(e, "MediaMetadataRetriever fallback init failed")
                try { ret.release() } catch (_: Exception) {}
            }
        }
    }

    private fun resetToStart() {
        val ext = extractor ?: return
        val dec = decoder ?: return
        try {
            dec.flush()
            ext.seekTo(0L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            inputEos = false
            outputEos = false
            lastPtsUs = -1L
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "Decoder flush/seek failed, switching to retriever fallback")
            releaseCodecOnly()
            switchToRetrieverFallback()
        }
    }

    /**
     * Mengembalikan salinan Bitmap baru (aman disimpan di daftar pratinjau Compose)
     * untuk timestamp [targetTimeUs] dengan looping otomatis jika melewati durasi video.
     */
    fun readFrameAtUs(targetTimeUs: Long): Bitmap? {
        val direct = readFrameDirectAtUs(targetTimeUs) ?: return null
        return if (!direct.isRecycled) direct.copy(Bitmap.Config.ARGB_8888, false) else null
    }

    /**
     * Versi zero-copy untuk thread encoder tunggal (PosterNativeRenderer):
     * mengembalikan Bitmap internal langsung tanpa alokasi/salinan setiap frame.
     */
    fun readFrameDirectAtUs(targetTimeUs: Long): Bitmap? {
        val safeDur = videoDurationUs.coerceAtLeast(100_000L)
        val wrappedUs = ((targetTimeUs % safeDur) + safeDur) % safeDur

        if (useRetrieverFallback) {
            val ret = retriever ?: return null
            val bmp = PosterVideoBackgroundHelper.extractRetrieverFrame(ret, wrappedUs, maxSide, exact = true)
            if (bmp != null) {
                lastFrameBitmap?.let { old -> if (old !== bmp && !old.isRecycled) try { old.recycle() } catch (_: Exception) {} }
                lastFrameBitmap = bmp
            }
            return bmp
        }

        val ext = extractor
        val dec = decoder
        if (ext == null || dec == null) {
            switchToRetrieverFallback()
            val ret = retriever ?: return null
            val bmp = PosterVideoBackgroundHelper.extractRetrieverFrame(ret, wrappedUs, maxSide, exact = true)
            if (bmp != null) {
                lastFrameBitmap?.let { old -> if (old !== bmp && !old.isRecycled) try { old.recycle() } catch (_: Exception) {} }
                lastFrameBitmap = bmp
            }
            return bmp
        }

        // Jika wrappedUs melompat mundur (loop ke awal), reset decoder ke 0
        if (lastPtsUs >= 0L && wrappedUs + 60_000L < lastPtsUs) {
            resetToStart()
        }

        // Jika frame terakhir sudah cukup dekat (<= 16ms di depan wrappedUs), langsung pakai ulang
        val cached = lastFrameBitmap
        if (cached != null && !cached.isRecycled && lastPtsUs >= 0L && wrappedUs <= lastPtsUs + 16_000L) {
            return cached
        }

        val info = MediaCodec.BufferInfo()
        var decodedAny = false
        var spinGuard = 0

        try {
            while (!outputEos && spinGuard < 600) {
                spinGuard++
                if (!inputEos) {
                    val inIdx = dec.dequeueInputBuffer(4000L)
                    if (inIdx >= 0) {
                        val inBuf = dec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sz = ext.readSampleData(inBuf, 0)
                            if (sz < 0) {
                                dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputEos = true
                            } else {
                                val pts = ext.sampleTime.coerceAtLeast(0L)
                                dec.queueInputBuffer(inIdx, 0, sz, pts, 0)
                                ext.advance()
                            }
                        }
                    }
                }

                val outIdx = dec.dequeueOutputBuffer(info, 6000L)
                if (outIdx >= 0) {
                    val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    val ptsUs = info.presentationTimeUs
                    val shouldKeep = info.size > 0 && (ptsUs + 16_000L >= wrappedUs || isEos)
                    if (shouldKeep) {
                        val image = try { dec.getOutputImage(outIdx) } catch (_: Throwable) { null }
                        if (image != null) {
                            try {
                                val bmp = yuvImageToScaledRotatedBitmap(image, maxSide, rotationDegrees)
                                if (bmp != null) {
                                    lastFrameBitmap = bmp
                                    lastPtsUs = ptsUs
                                    decodedAny = true
                                }
                            } finally {
                                try { image.close() } catch (_: Exception) {}
                            }
                        } else {
                            dec.releaseOutputBuffer(outIdx, false)
                            releaseCodecOnly()
                            switchToRetrieverFallback()
                            val ret = retriever ?: return null
                            val bmp = PosterVideoBackgroundHelper.extractRetrieverFrame(ret, wrappedUs, maxSide, exact = true)
                            if (bmp != null) lastFrameBitmap = bmp
                            return bmp
                        }
                    }
                    dec.releaseOutputBuffer(outIdx, false)
                    if (isEos) {
                        outputEos = true
                        break
                    }
                    if (decodedAny && ptsUs + 16_000L >= wrappedUs) {
                        break
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputEos) {
                    if (spinGuard > 240) break
                }
            }
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "MediaCodec decode error mid-stream, falling back to retriever")
            releaseCodecOnly()
            switchToRetrieverFallback()
            val ret = retriever ?: return null
            val bmp = PosterVideoBackgroundHelper.extractRetrieverFrame(ret, wrappedUs, maxSide, exact = true)
            if (bmp != null) lastFrameBitmap = bmp
            return bmp
        }

        val finalBmp = lastFrameBitmap
        if (finalBmp != null && !finalBmp.isRecycled) {
            return finalBmp
        }

        switchToRetrieverFallback()
        val ret = retriever ?: return null
        val bmp = PosterVideoBackgroundHelper.extractRetrieverFrame(ret, wrappedUs, maxSide, exact = true)
        if (bmp != null) lastFrameBitmap = bmp
        return bmp
    }

    private fun yuvImageToScaledRotatedBitmap(
        image: Image,
        maxSide: Int,
        rotationDeg: Int,
    ): Bitmap? {
        val crop = image.cropRect
        val srcW = crop.width().takeIf { it > 0 } ?: image.width
        val srcH = crop.height().takeIf { it > 0 } ?: image.height
        if (srcW <= 0 || srcH <= 0) return null

        val longest = max(srcW, srcH)
        val scale = if (longest > maxSide) maxSide.toFloat() / longest.toFloat() else 1f
        val dstW = max(1, (srcW * scale).roundToInt())
        val dstH = max(1, (srcH * scale).roundToInt())

        val pixelsCount = dstW * dstH
        val existingScratch = argbScratch
        val argb = if (existingScratch != null && existingScratch.size == pixelsCount) {
            existingScratch
        } else {
            IntArray(pixelsCount).also { argbScratch = it }
        }

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixelStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixelStride = vPlane.pixelStride

        val yCap = yBuf.capacity()
        val uCap = uBuf.capacity()
        val vCap = vBuf.capacity()

        val cropLeft = crop.left
        val cropTop = crop.top
        val invScaleX = srcW.toFloat() / dstW.toFloat()
        val invScaleY = srcH.toFloat() / dstH.toFloat()

        val useBoxFilter = (invScaleX >= 1.45f || invScaleY >= 1.45f)
        val maxY = image.height - 1
        val maxX = image.width - 1

        for (dy in 0 until dstH) {
            val sy = (cropTop + (dy * invScaleY).toInt()).coerceIn(0, maxY)
            val sy2 = if (useBoxFilter) min(maxY, sy + 1) else sy
            val syHalf = sy shr 1
            val yRowOff = sy * yRowStride
            val yRowOff2 = sy2 * yRowStride
            val uRowOff = syHalf * uRowStride
            val vRowOff = syHalf * vRowStride
            val dstRowOff = dy * dstW
            for (dx in 0 until dstW) {
                val sx = (cropLeft + (dx * invScaleX).toInt()).coerceIn(0, maxX)
                val sxHalf = sx shr 1
                val yIdx = (yRowOff + sx * yPixelStride).coerceIn(0, yCap - 1)
                val ySample = if (useBoxFilter) {
                    val sx2 = min(maxX, sx + 1)
                    val y00 = yBuf.get(yIdx).toInt() and 0xFF
                    val y10 = yBuf.get((yRowOff + sx2 * yPixelStride).coerceIn(0, yCap - 1)).toInt() and 0xFF
                    val y01 = yBuf.get((yRowOff2 + sx * yPixelStride).coerceIn(0, yCap - 1)).toInt() and 0xFF
                    val y11 = yBuf.get((yRowOff2 + sx2 * yPixelStride).coerceIn(0, yCap - 1)).toInt() and 0xFF
                    (y00 + y10 + y01 + y11) shr 2
                } else {
                    yBuf.get(yIdx).toInt() and 0xFF
                }
                val uIdx = (uRowOff + sxHalf * uPixelStride).coerceIn(0, uCap - 1)
                val vIdx = (vRowOff + sxHalf * vPixelStride).coerceIn(0, vCap - 1)

                val yVal = ySample - 16
                val uVal = (uBuf.get(uIdx).toInt() and 0xFF) - 128
                val vVal = (vBuf.get(vIdx).toInt() and 0xFF) - 128

                val y1192 = 1192 * max(0, yVal)
                var r = (y1192 + 1634 * vVal) shr 10
                var g = (y1192 - 833 * vVal - 400 * uVal) shr 10
                var b = (y1192 + 2066 * uVal) shr 10
                if (r < 0) r = 0 else if (r > 255) r = 255
                if (g < 0) g = 0 else if (g > 255) g = 255
                if (b < 0) b = 0 else if (b > 255) b = 255

                argb[dstRowOff + dx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        val rawBmp = reusableRawBmp?.takeIf { !it.isRecycled && it.width == dstW && it.height == dstH }
            ?: Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888).also {
                reusableRawBmp?.let { old -> if (!old.isRecycled) try { old.recycle() } catch (_: Exception) {} }
                reusableRawBmp = it
            }
        rawBmp.setPixels(argb, 0, dstW, 0, 0, dstW, dstH)

        val normRot = ((rotationDeg % 360) + 360) % 360
        if (normRot == 0) return rawBmp

        val outW = if (normRot == 90 || normRot == 270) dstH else dstW
        val outH = if (normRot == 90 || normRot == 270) dstW else dstH
        val rotated = reusableRotBmp?.takeIf { !it.isRecycled && it.width == outW && it.height == outH }
            ?: Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).also {
                reusableRotBmp?.let { old -> if (!old.isRecycled) try { old.recycle() } catch (_: Exception) {} }
                reusableRotBmp = it
            }
        val canvas = Canvas(rotated)
        val matrix = Matrix().apply {
            postTranslate(-dstW / 2f, -dstH / 2f)
            postRotate(normRot.toFloat())
            postTranslate(outW / 2f, outH / 2f)
        }
        canvas.drawBitmap(rawBmp, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        return rotated
    }

    private fun releaseCodecOnly() {
        try { decoder?.stop() } catch (_: Exception) {}
        try { decoder?.release() } catch (_: Exception) {}
        decoder = null
        try { extractor?.release() } catch (_: Exception) {}
        extractor = null
    }

    fun release() {
        releaseCodecOnly()
        try { retriever?.release() } catch (_: Exception) {}
        retriever = null
        val lf = lastFrameBitmap
        if (lf != null && lf !== reusableRawBmp && lf !== reusableRotBmp && !lf.isRecycled) {
            try { lf.recycle() } catch (_: Exception) {}
        }
        lastFrameBitmap = null
        reusableRawBmp?.let { if (!it.isRecycled) try { it.recycle() } catch (_: Exception) {} }
        reusableRawBmp = null
        reusableRotBmp?.let { if (!it.isRecycled) try { it.recycle() } catch (_: Exception) {} }
        reusableRotBmp = null
        argbScratch = null
    }
}
