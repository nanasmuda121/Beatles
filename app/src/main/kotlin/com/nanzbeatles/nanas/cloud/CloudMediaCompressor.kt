/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.cloud

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.nanzbeatles.nanas.lyricvideo.LyricVideoEncoder
import com.nanzbeatles.nanas.lyricvideo.Mp4ContainerWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

data class CompressedMediaResult(
    val file: File,
    val mimeType: String,
    val isVideo: Boolean,
    val durationSec: Double = 0.0,
)

/**
 * Compresses profile avatars, photo banners, and muted banner videos locally before upload:
 * - Avatar: WebP <= 500 KB (max 512x512 square)
 * - Photo Banner: WebP <= 1.4 MB (max 1440px edge)
 * - Video Banner: FastStart H.264 MP4 strictly <= 8 seconds and <= 5 MB
 */
object CloudMediaCompressor {
    private const val TAG = "CloudMediaCompressor"
    private const val MAX_AVATAR_BYTES = 500 * 1024
    private const val MAX_BANNER_IMAGE_BYTES = 1400 * 1024
    private const val MAX_BANNER_VIDEO_BYTES = 4_900_000
    private const val MAX_VIDEO_DURATION_MS = 8_000L
    private const val TARGET_VIDEO_FPS = 15

    private fun pruneOldFiles(dir: File, prefix: String, keepFile: File? = null) {
        dir.listFiles()?.forEach { f ->
            if (f.name.startsWith(prefix) && f.absolutePath != keepFile?.absolutePath) {
                runCatching { f.delete() }
            }
        }
    }

    suspend fun compressAvatarToWebp(context: Context, uri: Uri): CompressedMediaResult? =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeScaledBitmap(context, uri, maxSide = 512) ?: return@runCatching null
                val square = cropCenterSquare(decoded, 512)
                if (square !== decoded) decoded.recycle()
                try {
                    val bytes = encodeWebpUnderLimit(square, MAX_AVATAR_BYTES)
                    val outDir = File(context.filesDir, "cloud_media").apply { mkdirs() }
                    val outFile = File(outDir, "avatar_${System.currentTimeMillis()}.webp")
                    FileOutputStream(outFile).use { it.write(bytes) }
                    pruneOldFiles(outDir, "avatar_", outFile)
                    CompressedMediaResult(
                        file = outFile,
                        mimeType = "image/webp",
                        isVideo = false,
                        durationSec = 0.0,
                    )
                } finally {
                    square.recycle()
                }
            }.onFailure {
                Timber.tag(TAG).e(it, "Avatar WebP compression failed")
            }.getOrNull()
        }

    suspend fun compressPlaylistCoverToWebp(context: Context, uri: Uri): CompressedMediaResult? =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeScaledBitmap(context, uri, maxSide = 720) ?: return@runCatching null
                val square = cropCenterSquare(decoded, 720)
                if (square !== decoded) decoded.recycle()
                try {
                    val bytes = encodeWebpUnderLimit(square, 850 * 1024)
                    val outDir = File(context.filesDir, "cloud_media").apply { mkdirs() }
                    val outFile = File(outDir, "playlist_cover_${System.currentTimeMillis()}.webp")
                    FileOutputStream(outFile).use { it.write(bytes) }
                    pruneOldFiles(outDir, "playlist_cover_", outFile)
                    CompressedMediaResult(
                        file = outFile,
                        mimeType = "image/webp",
                        isVideo = false,
                        durationSec = 0.0,
                    )
                } finally {
                    square.recycle()
                }
            }.onFailure {
                Timber.tag(TAG).e(it, "Playlist cover WebP compression failed")
            }.getOrNull()
        }

    suspend fun compressBannerImageToWebp(context: Context, uri: Uri): CompressedMediaResult? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bmp = decodeScaledBitmap(context, uri, maxSide = 1280) ?: return@runCatching null
                try {
                    val bytes = encodeWebpUnderLimit(bmp, MAX_BANNER_IMAGE_BYTES)
                    val outDir = File(context.filesDir, "cloud_media").apply { mkdirs() }
                    val outFile = File(outDir, "banner_${System.currentTimeMillis()}.webp")
                    FileOutputStream(outFile).use { it.write(bytes) }
                    pruneOldFiles(outDir, "banner_compressed", outFile)
                    dirPruneBannerImages(outDir, outFile)
                    CompressedMediaResult(
                        file = outFile,
                        mimeType = "image/webp",
                        isVideo = false,
                        durationSec = 0.0,
                    )
                } finally {
                    bmp.recycle()
                }
            }.onFailure {
                Timber.tag(TAG).e(it, "Banner WebP compression failed")
            }.getOrNull()
        }

    private fun dirPruneBannerImages(dir: File, keepFile: File) {
        dir.listFiles()?.forEach { f ->
            if (f.name.startsWith("banner_") && f.name.endsWith(".webp") && f.absolutePath != keepFile.absolutePath) {
                runCatching { f.delete() }
            }
        }
    }

    suspend fun compressBannerVideoToMp4(context: Context, uri: Uri): CompressedMediaResult? =
        withContext(Dispatchers.IO) {
            val outDir = File(context.filesDir, "cloud_media").apply { mkdirs() }
            val outFile = File(outDir, "banner_video_${System.currentTimeMillis()}.mp4")

            var durationMs = 0L
            var srcWidth = 0
            var srcHeight = 0
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(500L) ?: 4000L
                srcWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull()?.coerceAtLeast(64) ?: 720
                srcHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull()?.coerceAtLeast(64) ?: 404
                val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                if (rot == 90 || rot == 270) {
                    val tmp = srcWidth
                    srcWidth = srcHeight
                    srcHeight = tmp
                }
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed reading source video metadata")
                runCatching { retriever.release() }
                return@withContext null
            }

            val clippedDurationMs = durationMs.coerceIn(500L, MAX_VIDEO_DURATION_MS)
            val clippedDurationSec = (clippedDurationMs / 1000.0).coerceIn(0.5, 8.0)

            // Fast remux video-only path (even trimming >8s H.264 down to 8s instantaneously without re-encoding)
            val rawSize = queryUriSize(context, uri)
            val estClippedBytes = if (rawSize > 0L && durationMs > 0L) {
                (rawSize.toDouble() * (clippedDurationMs.toDouble() / durationMs.toDouble())).toLong()
            } else {
                rawSize
            }
            if (estClippedBytes in 1024L..4_750_000L) {
                if (tryFastVideoOnlyRemux(context, uri, outFile) &&
                    outFile.exists() && outFile.length() in 1024L..MAX_BANNER_VIDEO_BYTES.toLong()
                ) {
                    runCatching { retriever.release() }
                    pruneOldFiles(outDir, "banner_video_", outFile)
                    return@withContext CompressedMediaResult(
                        file = outFile,
                        mimeType = "video/mp4",
                        isVideo = true,
                        durationSec = clippedDurationSec,
                    )
                }
            }

            // Re-encode muted FastStart H.264 <= 8s and <= 5 MB
            val maxLongEdge = 640
            val scale = minOf(1f, maxLongEdge.toFloat() / maxOf(srcWidth, srcHeight).toFloat())
            val targetW = ((srcWidth * scale).toInt().coerceAtLeast(128) / 2) * 2
            val targetH = ((srcHeight * scale).toInt().coerceAtLeast(128) / 2) * 2
            val targetBitrate = ((3_400_000L * 8L) / clippedDurationSec.coerceAtLeast(1.0)).toInt()
                .coerceIn(450_000, 1_800_000)

            val result = encodeRetrieverFramesToMp4(
                retriever = retriever,
                outFile = outFile,
                width = targetW,
                height = targetH,
                durationMs = clippedDurationMs,
                bitrate = targetBitrate,
                preferSoftware = false,
            ) ?: encodeRetrieverFramesToMp4(
                retriever = retriever,
                outFile = outFile,
                width = targetW,
                height = targetH,
                durationMs = clippedDurationMs,
                bitrate = targetBitrate,
                preferSoftware = true,
            )
            runCatching { retriever.release() }

            if (result != null && result.exists() && result.length() <= MAX_BANNER_VIDEO_BYTES) {
                pruneOldFiles(outDir, "banner_video_", result)
                CompressedMediaResult(
                    file = result,
                    mimeType = "video/mp4",
                    isVideo = true,
                    durationSec = clippedDurationSec,
                )
            } else {
                Timber.tag(TAG).e("Video compression failed or exceeded 5MB cap")
                null
            }
        }

    private suspend fun encodeRetrieverFramesToMp4(
        retriever: MediaMetadataRetriever,
        outFile: File,
        width: Int,
        height: Int,
        durationMs: Long,
        bitrate: Int,
        preferSoftware: Boolean,
    ): File? {
        var encoder: MediaCodec? = null
        val muxSession = Mp4ContainerWriter.Mp4MuxSession(
            outputFile = outFile,
            videoWidth = width,
            videoHeight = height,
        )
        val totalFrames = maxOf(1, ((durationMs / 1000.0) * TARGET_VIDEO_FPS).toInt())
        val frameDurationUs = 1_000_000L / TARGET_VIDEO_FPS
        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frameBitmap)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val dstRect = Rect(0, 0, width, height)
        val argbPixels = IntArray(width * height)
        val yuvScratch = ByteArray((width * height * 3) / 2)

        return try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, TARGET_VIDEO_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoder = if (preferSoftware) {
                val swName = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.firstOrNull { info ->
                    info.isEncoder &&
                        info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) } &&
                        (info.name.startsWith("c2.android.", true) || info.name.startsWith("OMX.google.", true))
                }?.name
                if (swName != null) MediaCodec.createByCodecName(swName) else MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            } else {
                MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            }
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var currentFrame = 0
            var isInputEos = false
            var isOutputEos = false
            var formatSet = false
            var samplesWritten = 0
            var lastActivityNs = System.nanoTime()

            while (!isOutputEos && coroutineContext.isActive) {
                if (System.nanoTime() - lastActivityNs > 20_000_000_000L) {
                    error("Video compressor encoder timeout")
                }
                if (!isInputEos) {
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        lastActivityNs = System.nanoTime()
                        if (currentFrame >= totalFrames) {
                            encoder.queueInputBuffer(
                                inIdx, 0, 0, currentFrame * frameDurationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            isInputEos = true
                        } else {
                            val ptsUs = currentFrame * frameDurationUs
                            val sampleBmp = retriever.getFrameAtTime(ptsUs, MediaMetadataRetriever.OPTION_CLOSEST)
                            canvas.drawColor(Color.BLACK)
                            if (sampleBmp != null) {
                                canvas.drawBitmap(sampleBmp, null, dstRect, paint)
                                sampleBmp.recycle()
                            }
                            frameBitmap.getPixels(argbPixels, 0, width, 0, 0, width, height)
                            val inputImage = runCatching { encoder.getInputImage(inIdx) }.getOrNull()
                            var queuedSize = yuvScratch.size
                            if (inputImage != null) {
                                try {
                                    LyricVideoEncoder.copyArgbToImageYuvFast(argbPixels, inputImage, width, height, yuvScratch)
                                } finally {
                                    runCatching { inputImage.close() }
                                }
                            } else {
                                encoder.getInputBuffer(inIdx)?.let { buf ->
                                    LyricVideoEncoder.fillNv12ByteArray(argbPixels, yuvScratch, width, height)
                                    buf.clear()
                                    val w = minOf(yuvScratch.size, buf.remaining())
                                    buf.put(yuvScratch, 0, w)
                                    queuedSize = w
                                }
                            }
                            encoder.queueInputBuffer(inIdx, 0, queuedSize, ptsUs, 0)
                            currentFrame++
                        }
                    }
                }

                val outTimeout = if (isInputEos) 10_000L else 0L
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, outTimeout)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        formatSet = true
                        muxSession.setVideoFormat(encoder.outputFormat)
                    } else if (outIdx >= 0) {
                        lastActivityNs = System.nanoTime()
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val cfg = ByteArray(bufferInfo.size)
                                outBuf.get(cfg)
                                muxSession.feedVideoCodecConfig(cfg)
                            }
                            bufferInfo.size = 0
                        }
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            isOutputEos = true
                        }
                        if (outBuf != null && bufferInfo.size > 0) {
                            if (!formatSet) {
                                formatSet = true
                                muxSession.setVideoFormat(encoder.outputFormat)
                            }
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val pkt = ByteArray(bufferInfo.size)
                            outBuf.get(pkt)
                            muxSession.writeVideoSample(
                                pkt,
                                bufferInfo.presentationTimeUs,
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0,
                            )
                            samplesWritten++
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if (isOutputEos) break
                    } else {
                        break
                    }
                }
            }
            if (samplesWritten <= 0) return null
            if (muxSession.finish() && outFile.exists()) outFile else null
        } catch (t: Throwable) {
            Timber.tag(TAG).w(t, "Encoder pass failed (sw=$preferSoftware)")
            runCatching { muxSession.release() }
            runCatching { outFile.delete() }
            null
        } finally {
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            frameBitmap.recycle()
        }
    }

    private fun tryFastVideoOnlyRemux(context: Context, uri: Uri, outFile: File): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            var videoTrackIndex = -1
            var videoFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true)) {
                    videoTrackIndex = i
                    videoFormat = fmt
                    break
                }
            }
            if (videoTrackIndex < 0 || videoFormat == null) return false
            val w = videoFormat.getInteger(MediaFormat.KEY_WIDTH)
            val h = videoFormat.getInteger(MediaFormat.KEY_HEIGHT)
            extractor.selectTrack(videoTrackIndex)

            val mux = Mp4ContainerWriter.Mp4MuxSession(outFile, videoWidth = w, videoHeight = h)
            mux.setVideoFormat(videoFormat)
            videoFormat.getByteBuffer("csd-0")?.let { csd0 ->
                val b = ByteArray(csd0.remaining())
                csd0.duplicate().get(b)
                mux.feedVideoCodecConfig(b)
            }
            videoFormat.getByteBuffer("csd-1")?.let { csd1 ->
                val b = ByteArray(csd1.remaining())
                csd1.duplicate().get(b)
                mux.feedVideoCodecConfig(b)
            }

            val buf = java.nio.ByteBuffer.allocate(512 * 1024)
            var count = 0
            while (true) {
                val sampleSize = extractor.readSampleData(buf, 0)
                if (sampleSize < 0) break
                val pts = extractor.sampleTime
                if (pts > MAX_VIDEO_DURATION_MS * 1000L) break
                val flags = extractor.sampleFlags
                val data = ByteArray(sampleSize)
                buf.position(0)
                buf.get(data, 0, sampleSize)
                mux.writeVideoSample(
                    data,
                    pts,
                    (flags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0,
                )
                count++
                buf.clear()
                extractor.advance()
            }
            if (count == 0) {
                runCatching { mux.release() }
                runCatching { outFile.delete() }
                false
            } else {
                mux.finish()
            }
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun queryUriSize(context: Context, uri: Uri): Long = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    }.getOrDefault(-1L)

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return runCatching {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    val w = info.size.width.coerceAtLeast(1)
                    val h = info.size.height.coerceAtLeast(1)
                    val longest = maxOf(w, h)
                    if (longest > maxSide) {
                        val scale = maxSide.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1),
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / sample > maxSide * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    private fun cropCenterSquare(src: Bitmap, targetSize: Int): Bitmap {
        val side = minOf(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val cropped = Bitmap.createBitmap(src, x, y, side, side)
        if (side <= targetSize) return cropped
        val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        cropped.recycle()
        return scaled
    }

    private fun encodeWebpUnderLimit(bitmap: Bitmap, maxBytes: Int): ByteArray {
        val compressFmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        for (q in intArrayOf(82, 72, 60, 48, 36)) {
            val baos = ByteArrayOutputStream()
            bitmap.compress(compressFmt, q, baos)
            val bytes = baos.toByteArray()
            if (bytes.size <= maxBytes || q == 36) {
                return bytes
            }
        }
        return ByteArray(0)
    }
}
