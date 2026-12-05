/**
 * NanzBeatles Project (C) 2026
 *
 * Encoder video H.264 60fps untuk fitur "Foto Live" Poster Mode 2:
 * - Durasi: 1,5 detik (90 frame @ 60fps)
 * - Rasio vertikal: 4:5 (1024 x 1280 piksel, kelipatan 16 macroblock H.264)
 * - Merender frame demi frame secara hemat memori (1 bitmap di memori)
 * - Frame terakhir identik 100% dengan poster statis.
 */

package com.nanzbeatles.nanas.poster

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import com.nanzbeatles.nanas.lyricvideo.Mp4ContainerWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

object PosterLiveVideoExporter {

    private const val TAG = "PosterLiveExporter"
    private const val MIME_TYPE_VIDEO = MediaFormat.MIMETYPE_VIDEO_AVC
    /** Sisi maksimum stream video H.264 Motion Photo (disesuaikan dengan rasio gambar asli & kelipatan 16 macroblock). */
    private const val VIDEO_MAX_SIDE_HD = 960
    private const val VIDEO_MAX_SIDE_SD = 768
    private const val POSTER_VIDEO_MAX_SIDE_HD = 1080
    private const val POSTER_VIDEO_BITRATE = 6_000_000

    const val VIDEO_FPS = PosterLivePhotoSpec.FPS // 30 fps
    const val TOTAL_FRAMES = PosterLivePhotoSpec.TOTAL_FRAMES // 96 frame (3,2 detik @ 30fps)
    private const val VIDEO_BITRATE = 8_500_000 // 8.5 Mbps untuk Foto Live 720p 30fps tajam & cepat dirender
    private const val I_FRAME_INTERVAL = 1
    private const val TIMEOUT_US = 12_000L

    /** Sesi render off-screen per-frame langsung ke Canvas encoder video (.MP4). */
    interface NativeVideoRenderSession {
        suspend fun renderFrame(canvas: Canvas, frameIndex: Int, totalFrames: Int, timeSec: Float)
        fun release()
    }

    /** Sesi render off-screen per-frame langsung ke Canvas encoder microvideo Foto Live (.JPG). */
    interface NativeLivePhotoRenderSession {
        suspend fun renderFrame(canvas: Canvas, frameIndex: Int, totalFrames: Int, timeSec: Float?)
        fun release()
    }

    /**
     * Menghitung dimensi video HD/Full HD berdasarkan target sisi pendek (`720p` atau `1080p`)
     * dengan tetap menghormati rasio aspek asli [origWidth] x [origHeight].
     */
    fun computeVideoDimensionsByQuality(
        origWidth: Int,
        origHeight: Int,
        quality: PosterVideoQuality,
    ): Pair<Int, Int> {
        val safeW = origWidth.coerceAtLeast(320).toFloat()
        val safeH = origHeight.coerceAtLeast(320).toFloat()
        val shortSide = minOf(safeW, safeH)
        var scale = quality.shortSideTarget.toFloat() / shortSide
        var rawW = safeW * scale
        var rawH = safeH * scale
        val longSide = maxOf(rawW, rawH)
        if (longSide > quality.maxLongSide) {
            scale *= quality.maxLongSide.toFloat() / longSide
            rawW = safeW * scale
            rawH = safeH * scale
        }
        val align = if (quality == PosterVideoQuality.FHD_1080) 8 else 16
        val alignedW = (((rawW.roundToInt() + align / 2) / align) * align).coerceIn(256, quality.maxLongSide)
        val alignedH = (((rawH.roundToInt() + align / 2) / align) * align).coerceIn(256, quality.maxLongSide)
        return alignedW to alignedH
    }

    /**
     * Menghitung dimensi `(videoWidth, videoHeight)` yang selaras dengan rasio gambar asli `(origWidth, origHeight)`
     * dan dibulatkan ke kelipatan 16 terdekat untuk kompatibilitas penuh hardware encoder H.264.
     */
    private fun computeAlignedVideoDimensions(
        origWidth: Int,
        origHeight: Int,
        maxSide: Int,
    ): Pair<Int, Int> {
        val safeW = origWidth.coerceAtLeast(320)
        val safeH = origHeight.coerceAtLeast(320)
        val longest = maxOf(safeW, safeH)
        val scale = if (longest > maxSide) maxSide.toFloat() / longest.toFloat() else 1f
        val rawW = (safeW * scale).toInt()
        val rawH = (safeH * scale).toInt()
        val alignedW = (((rawW + 8) / 16) * 16).coerceIn(256, maxSide)
        val alignedH = (((rawH + 8) / 16) * 16).coerceIn(256, maxSide)
        return alignedW to alignedH
    }

    private fun ensureSoftwareBitmap(bmp: Bitmap): Bitmap {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            bmp.config == Bitmap.Config.HARDWARE
        ) {
            bmp.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bmp
        }
    }

    /**
     * Mengekspor **Foto Live / Motion Photo (.jpg)** berdurasi 3,2 detik (30fps, resolusi gambar asli) ke [outputJpegFile].
     *
     * File hasil adalah gambar `.jpg` (`MVIMG_...jpg`) standar Android Motion Photo / Xiaomi Dynamic Photo / Google Photos:
     * - Gambar utama JPEG disimpan dalam **resolusi gambar asli** (`origWidth x origHeight`) dengan frame awal poster utuh sebagai thumbnail tetap.
     * - Di dalam segmen APP1 XMP disematkan metadata `GCamera:MotionPhoto`, `GCamera:MicroVideo`,
     *   `MiCamera:MicroVideo`, dan `Container:Directory` beserta payload klip animasi 30fps lengkap di akhir file JPEG.
     */
    suspend fun exportMotionPhotoJpeg(
        outputJpegFile: File,
        origWidth: Int,
        origHeight: Int,
        captureFrame: suspend (frameIndex: Int, totalFrames: Int, timeSec: Float?) -> Bitmap?,
        onProgress: (progress: Float) -> Unit = {},
    ): Result<File> {
        val tempMp4File = File(
            outputJpegFile.parentFile ?: outputJpegFile.absoluteFile.parentFile,
            "temp_microvideo_${System.nanoTime()}.mp4"
        )
        var initialStillBitmap: Bitmap? = null
        return try {
            // 1. Ambil frame awal (poster utuh sebelum animasi berjalan) sebagai thumbnail / foto tetap utama
            val firstPosterBmp = captureFrame(-1, TOTAL_FRAMES, null)
                ?: return Result.failure(IllegalStateException("Gagal mengambil frame awal Foto Live"))
            initialStillBitmap = firstPosterBmp.copy(Bitmap.Config.ARGB_8888, false)
            if (firstPosterBmp !== initialStillBitmap &&
                (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O ||
                    firstPosterBmp.config != Bitmap.Config.HARDWARE)
            ) {
                try {
                    firstPosterBmp.recycle()
                } catch (_: Exception) {
                }
            }

            // 2. Render seluruh 96 frame animasi 30fps (3,2 detik) dari awal kartu masuk, flip 3D, gelombang naik-turun, hingga berhenti
            val mp4Result = exportLivePhotoMp4(
                outputFile = tempMp4File,
                origWidth = origWidth,
                origHeight = origHeight,
                staticPosterBitmap = initialStillBitmap,
                captureFrame = captureFrame,
                onProgress = { p -> onProgress((p * 0.90f).coerceIn(0f, 0.90f)) },
            )

            val encodedMp4 = mp4Result.getOrElse { err ->
                return Result.failure(err)
            }

            val stillBmp = initialStillBitmap
                ?: return Result.failure(IllegalStateException("Gagal mengambil foto tetap Foto Live"))

            onProgress(0.95f)
            val motionJpegResult = withContext(kotlinx.coroutines.Dispatchers.IO) {
                buildMotionPhotoJpeg(
                    stillFrameBitmap = stillBmp,
                    targetWidth = origWidth.coerceAtLeast(320),
                    targetHeight = origHeight.coerceAtLeast(320),
                    mp4File = encodedMp4,
                    outputJpegFile = outputJpegFile,
                )
            }
            onProgress(1f)
            motionJpegResult
        } finally {
            try {
                tempMp4File.delete()
            } catch (_: Exception) {
            }
            try {
                initialStillBitmap?.recycle()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Mengemas [stillFrameBitmap] (frame poster tetap dalam resolusi gambar asli [targetWidth] x [targetHeight])
     * dan [mp4File] (klip 3,2 detik 30fps) menjadi satu file JPEG Motion Photo / Foto Live (`.jpg`).
     */
    private fun buildMotionPhotoJpeg(
        stillFrameBitmap: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        mp4File: File,
        outputJpegFile: File,
    ): Result<File> {
        return try {
            val mp4Length = mp4File.length()
            if (!mp4File.exists() || mp4Length <= 512L) {
                error("Payload klip Foto Live tidak valid.")
            }

            // Render gambar utama JPEG sesuai resolusi gambar asli (targetWidth x targetHeight)
            val swStill = ensureSoftwareBitmap(stillFrameBitmap)
            val scaledStill = if (swStill.width == targetWidth && swStill.height == targetHeight) {
                swStill
            } else {
                Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888).also { dst ->
                    val canvas = Canvas(dst)
                    canvas.drawColor(Color.rgb(16, 18, 23))
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(swStill, null, Rect(0, 0, targetWidth, targetHeight), paint)
                }
            }
            if (swStill !== stillFrameBitmap && swStill !== scaledStill) {
                try {
                    swStill.recycle()
                } catch (_: Exception) {
                }
            }

            val rawJpegBytes = java.io.ByteArrayOutputStream(512 * 1024).use { baos ->
                val ok = scaledStill.compress(Bitmap.CompressFormat.JPEG, 96, baos)
                if (scaledStill !== stillFrameBitmap) {
                    try { scaledStill.recycle() } catch (_: Exception) {}
                }
                if (!ok) {
                    error("Gagal mengompres gambar utama Foto Live.")
                }
                baos.toByteArray()
            }

            if (rawJpegBytes.size < 4 ||
                rawJpegBytes[0] != 0xFF.toByte() ||
                rawJpegBytes[1] != 0xD8.toByte()
            ) {
                error("Header JPEG tidak valid.")
            }

            // Gunakan frame awal (timestamp 0 us) sebagai thumbnail / foto tetap Motion Photo
            val presentationTimestampUs = 0L
            val xmpXml = buildMotionPhotoXmpXml(
                mp4Length = mp4Length,
                presentationTimestampUs = presentationTimestampUs,
            )
            val app1Segment = buildJpegApp1XmpSegment(xmpXml)

            // Cari posisi penyisipan APP1 XMP: tepat setelah SOI (0xFF 0xD8), atau setelah APP0 (0xFF 0xE0) jika ada
            var insertOffset = 2
            if (rawJpegBytes.size > 4 &&
                rawJpegBytes[2] == 0xFF.toByte() &&
                rawJpegBytes[3] == 0xE0.toByte()
            ) {
                val app0Len = ((rawJpegBytes[4].toInt() and 0xFF) shl 8) or
                    (rawJpegBytes[5].toInt() and 0xFF)
                if (2 + 2 + app0Len <= rawJpegBytes.size) {
                    insertOffset = 2 + 2 + app0Len
                }
            }

            outputJpegFile.parentFile?.mkdirs()
            java.io.FileOutputStream(outputJpegFile).use { fos ->
                java.io.BufferedOutputStream(fos, 128 * 1024).use { bos ->
                    // 1. Tulis header JPEG sebelum APP1 XMP
                    bos.write(rawJpegBytes, 0, insertOffset)
                    // 2. Sisipkan segmen APP1 XMP Motion Photo / Foto Live
                    bos.write(app1Segment)
                    // 3. Tulis sisa data gambar JPEG sampai EOI (0xFF 0xD9)
                    bos.write(rawJpegBytes, insertOffset, rawJpegBytes.size - insertOffset)
                    // 4. Sematkan stream MP4 3,2 detik 30fps langsung di akhir file JPEG
                    mp4File.inputStream().use { mp4In ->
                        mp4In.copyTo(bos)
                    }
                    bos.flush()
                }
            }

            if (!outputJpegFile.exists() || outputJpegFile.length() <= mp4Length) {
                error("Gagal menulis file Foto Live (.jpg).")
            }
            Result.success(outputJpegFile)
        } catch (e: Throwable) {
            Timber.tag(TAG).e(e, "Failed to build Motion Photo JPEG")
            Result.failure(e)
        }
    }

    private fun buildJpegApp1XmpSegment(xmpXml: String): ByteArray {
        val xmpNamespace = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.US_ASCII)
        val xmlBytes = xmpXml.toByteArray(Charsets.UTF_8)
        val payloadLen = 2 + xmpNamespace.size + xmlBytes.size
        val out = ByteArray(2 + payloadLen)
        out[0] = 0xFF.toByte()
        out[1] = 0xE1.toByte() // APP1 marker
        out[2] = ((payloadLen ushr 8) and 0xFF).toByte()
        out[3] = (payloadLen and 0xFF).toByte()
        System.arraycopy(xmpNamespace, 0, out, 4, xmpNamespace.size)
        System.arraycopy(xmlBytes, 0, out, 4 + xmpNamespace.size, xmlBytes.size)
        return out
    }

    private fun buildMotionPhotoXmpXml(
        mp4Length: Long,
        presentationTimestampUs: Long,
    ): String {
        return """
            <x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
              <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                <rdf:Description rdf:about=""
                    xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
                    xmlns:Container="http://ns.google.com/photos/1.0/container/"
                    xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
                    xmlns:MiCamera="http://ns.xiaomi.com/photos/1.0/camera/"
                    GCamera:MotionPhoto="1"
                    GCamera:MotionPhotoVersion="1"
                    GCamera:MotionPhotoPresentationTimestampUs="$presentationTimestampUs"
                    GCamera:MicroVideo="1"
                    GCamera:MicroVideoVersion="1"
                    GCamera:MicroVideoOffset="$mp4Length"
                    GCamera:MicroVideoPresentationTimestampUs="$presentationTimestampUs"
                    MiCamera:MicroVideo="1"
                    MiCamera:MicroVideoVersion="1"
                    MiCamera:MicroVideoOffset="$mp4Length"
                    MiCamera:MicroVideoPresentationTimestampUs="$presentationTimestampUs">
                  <Container:Directory>
                    <rdf:Seq>
                      <rdf:li rdf:parseType="Resource">
                        <Container:Item
                            Item:Mime="image/jpeg"
                            Item:Semantic="Primary"
                            Item:Length="0"
                            Item:Padding="0"/>
                      </rdf:li>
                      <rdf:li rdf:parseType="Resource">
                        <Container:Item
                            Item:Mime="video/mp4"
                            Item:Semantic="MotionPhoto"
                            Item:Length="$mp4Length"
                            Item:Padding="0"/>
                      </rdf:li>
                    </rdf:Seq>
                  </Container:Directory>
                </rdf:Description>
              </rdf:RDF>
            </x:xmpmeta>
        """.trimIndent()
    }

    /**
     * Mengekspor klip Foto Live 3,2 detik (30fps, rasio sesuai gambar asli) ke [outputFile].
     */
    suspend fun exportLivePhotoMp4(
        outputFile: File,
        origWidth: Int,
        origHeight: Int,
        staticPosterBitmap: Bitmap? = null,
        captureFrame: suspend (frameIndex: Int, totalFrames: Int, timeSec: Float?) -> Bitmap?,
        onProgress: (progress: Float) -> Unit = {},
    ): Result<File> {
        val (hdW, hdH) = computeAlignedVideoDimensions(origWidth, origHeight, VIDEO_MAX_SIDE_HD)
        val (sdW, sdH) = computeAlignedVideoDimensions(origWidth, origHeight, VIDEO_MAX_SIDE_SD)

        val codecDispatcher = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "PosterLiveCodecThread").apply { isDaemon = true }
        }.asCoroutineDispatcher()

        return try {
            withContext(codecDispatcher) {
                val primaryResult = try {
                    encodePipeline(
                        outputFile = outputFile,
                        videoWidth = hdW,
                        videoHeight = hdH,
                        preferSoftwareCodec = false,
                        staticPosterBitmap = staticPosterBitmap,
                        captureFrame = captureFrame,
                        onProgress = onProgress,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }

                if (primaryResult.isSuccess || !coroutineContext.isActive) {
                    return@withContext primaryResult
                }

                Timber.tag(TAG).w(
                    primaryResult.exceptionOrNull(),
                    "Primary 30fps AVC encoder failed, retrying with software AVC encoder (${sdW}x${sdH})"
                )
                try {
                    encodePipeline(
                        outputFile = outputFile,
                        videoWidth = sdW,
                        videoHeight = sdH,
                        preferSoftwareCodec = true,
                        staticPosterBitmap = staticPosterBitmap,
                        captureFrame = captureFrame,
                        onProgress = onProgress,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            }
        } finally {
            codecDispatcher.close()
        }
    }

    /**
     * Mengekspor **Foto Live / Motion Photo (.jpg)** off-screen beresolusi penuh (tajam tanpa blur pratinjau):
     * - Gambar utama JPEG dirender langsung pada resolusi penuh (`origWidth x origHeight`, min sisi pendek 1080px).
     * - Microvideo 3,2 detik (96 frame @ 30fps) dirender langsung ke Canvas native 720p HD (9 Mbps)
     *   tanpa VSync/Main-thread recomposition -> 5-10x lebih cepat dan jauh lebih tajam.
     */
    suspend fun exportMotionPhotoNative(
        outputJpegFile: File,
        origWidth: Int,
        origHeight: Int,
        renderStillBitmap: suspend (targetW: Int, targetH: Int) -> Bitmap,
        createMicroVideoSession: suspend (videoWidth: Int, videoHeight: Int) -> NativeLivePhotoRenderSession,
        onProgress: (progress: Float) -> Unit = {},
    ): Result<File> {
        val tempMp4File = File(
            outputJpegFile.parentFile ?: outputJpegFile.absoluteFile.parentFile,
            "temp_microvideo_native_${System.nanoTime()}.mp4"
        )
        val (hdW, hdH) = computeVideoDimensionsByQuality(origWidth, origHeight, PosterVideoQuality.HD_720)
        val (sdW, sdH) = computeAlignedVideoDimensions(origWidth, origHeight, VIDEO_MAX_SIDE_SD)

        var stillBitmap: Bitmap? = null
        val codecDispatcher = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "PosterLiveNativeCodecThread").apply { isDaemon = true }
        }.asCoroutineDispatcher()

        return try {
            onProgress(0.04f)
            stillBitmap = withContext(kotlinx.coroutines.Dispatchers.Default) {
                renderStillBitmap(origWidth.coerceAtLeast(320), origHeight.coerceAtLeast(320))
            }

            val mp4Result = withContext(codecDispatcher) {
                val primary = try {
                    encodeLivePhotoNativePipeline(
                        outputFile = tempMp4File,
                        videoWidth = hdW,
                        videoHeight = hdH,
                        preferSoftwareCodec = false,
                        createSession = createMicroVideoSession,
                        onProgress = { p -> onProgress(0.06f + p * 0.84f) },
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }

                if (primary.isSuccess || !coroutineContext.isActive) {
                    primary
                } else {
                    Timber.tag(TAG).w(
                        primary.exceptionOrNull(),
                        "Primary native Foto Live AVC encoder failed, retrying software AVC (${sdW}x${sdH})"
                    )
                    try {
                        encodeLivePhotoNativePipeline(
                            outputFile = tempMp4File,
                            videoWidth = sdW,
                            videoHeight = sdH,
                            preferSoftwareCodec = true,
                            createSession = createMicroVideoSession,
                            onProgress = { p -> onProgress(0.06f + p * 0.84f) },
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        Result.failure(t)
                    }
                }
            }

            val encodedMp4 = mp4Result.getOrElse { err ->
                return Result.failure(err)
            }
            val stillBmp = stillBitmap
                ?: return Result.failure(IllegalStateException("Gagal merender gambar utama Foto Live"))

            onProgress(0.95f)
            val motionJpegResult = withContext(kotlinx.coroutines.Dispatchers.IO) {
                buildMotionPhotoJpeg(
                    stillFrameBitmap = stillBmp,
                    targetWidth = stillBmp.width,
                    targetHeight = stillBmp.height,
                    mp4File = encodedMp4,
                    outputJpegFile = outputJpegFile,
                )
            }
            onProgress(1f)
            motionJpegResult
        } finally {
            codecDispatcher.close()
            try { tempMp4File.delete() } catch (_: Exception) {}
            try { stillBitmap?.recycle() } catch (_: Exception) {}
        }
    }

    private suspend fun encodeLivePhotoNativePipeline(
        outputFile: File,
        videoWidth: Int,
        videoHeight: Int,
        preferSoftwareCodec: Boolean,
        createSession: suspend (videoWidth: Int, videoHeight: Int) -> NativeLivePhotoRenderSession,
        onProgress: (progress: Float) -> Unit,
    ): Result<File> {
        outputFile.parentFile?.mkdirs()
        val muxSession = Mp4ContainerWriter.Mp4MuxSession(
            outputFile = outputFile,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
        )

        var encoder: MediaCodec? = null
        var frameBitmap: Bitmap? = null
        var renderSession: NativeLivePhotoRenderSession? = null

        return try {
            val totalFrames = TOTAL_FRAMES
            val enc = createAndConfigureEncoder(
                width = videoWidth,
                height = videoHeight,
                preferSoftwareCodec = preferSoftwareCodec,
                bitrate = VIDEO_BITRATE,
                fps = VIDEO_FPS,
            )
            encoder = enc
            val session = createSession(videoWidth, videoHeight)
            renderSession = session

            val localBitmap = Bitmap.createBitmap(videoWidth, videoHeight, Bitmap.Config.ARGB_8888)
            frameBitmap = localBitmap
            val frameCanvas = Canvas(localBitmap)
            val argbPixels = IntArray(videoWidth * videoHeight)
            var cachedStaticArgb: IntArray? = null
            val yuvScratch = ByteArray((videoWidth * videoHeight * 3) / 2)

            var encoderOutputFormat: MediaFormat? = null
            var videoSamplesWritten = 0
            val bufferInfo = MediaCodec.BufferInfo()
            var currentFrame = 0
            var isInputEOS = false
            var isOutputEOS = false
            var lastActivityNs = System.nanoTime()

            while (!isOutputEOS && coroutineContext.isActive) {
                if (System.nanoTime() - lastActivityNs > 45_000_000_000L) {
                    error("Encoder Foto Live tidak merespons.")
                }

                if (!isInputEOS) {
                    val inputBufferIndex = enc.dequeueInputBuffer(TIMEOUT_US)
                    if (inputBufferIndex >= 0) {
                        lastActivityNs = System.nanoTime()
                        if (currentFrame >= totalFrames) {
                            val eosPtsUs = (currentFrame * 1_000_000L) / VIDEO_FPS
                            enc.queueInputBuffer(
                                inputBufferIndex, 0, 0, eosPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            isInputEOS = true
                        } else {
                            val presentationTimeUs = (currentFrame * 1_000_000L) / VIDEO_FPS
                            val queryTimeSec: Float? = when {
                                currentFrame == 0 -> null
                                currentFrame == totalFrames - 1 -> null
                                else -> {
                                    val animSec = ((currentFrame - 1).toFloat() / (totalFrames - 2).coerceAtLeast(1).toFloat()) *
                                        PosterLivePhotoSpec.DURATION_SEC
                                    if (animSec >= PosterLivePhotoSpec.SETTLED_STATIC_SEC) null else animSec
                                }
                            }

                            val activeArgb: IntArray = if (queryTimeSec == null && cachedStaticArgb != null) {
                                cachedStaticArgb
                            } else {
                                session.renderFrame(frameCanvas, currentFrame, totalFrames, queryTimeSec)
                                localBitmap.getPixels(argbPixels, 0, videoWidth, 0, 0, videoWidth, videoHeight)
                                if (queryTimeSec == null) {
                                    cachedStaticArgb = argbPixels.clone()
                                    cachedStaticArgb
                                } else {
                                    argbPixels
                                }
                            }

                            val inputImage = try { enc.getInputImage(inputBufferIndex) } catch (_: Exception) { null }
                            var queuedSize = yuvScratch.size
                            if (inputImage != null) {
                                try {
                                    copyArgbToImageYuvFast(activeArgb, inputImage, videoWidth, videoHeight, yuvScratch)
                                } finally {
                                    try { inputImage.close() } catch (_: Exception) {}
                                }
                            } else {
                                val inputBuffer = enc.getInputBuffer(inputBufferIndex)
                                if (inputBuffer != null) {
                                    fillNv12ByteArray(activeArgb, yuvScratch, videoWidth, videoHeight)
                                    inputBuffer.clear()
                                    val writable = minOf(yuvScratch.size, inputBuffer.remaining())
                                    inputBuffer.put(yuvScratch, 0, writable)
                                    queuedSize = writable
                                }
                            }

                            enc.queueInputBuffer(inputBufferIndex, 0, queuedSize, presentationTimeUs, 0)
                            currentFrame++
                            onProgress((currentFrame.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }

                val outTimeout = if (isInputEOS) TIMEOUT_US else 0L
                while (true) {
                    val outputBufferIndex = enc.dequeueOutputBuffer(bufferInfo, outTimeout)
                    if (outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        break
                    } else if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        lastActivityNs = System.nanoTime()
                        encoderOutputFormat = enc.outputFormat
                        muxSession.setVideoFormat(enc.outputFormat)
                    } else if (outputBufferIndex >= 0) {
                        lastActivityNs = System.nanoTime()
                        val encodedData = enc.getOutputBuffer(outputBufferIndex)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            if (encodedData != null && bufferInfo.size > 0) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                val csdBytes = ByteArray(bufferInfo.size)
                                encodedData.get(csdBytes)
                                muxSession.feedVideoCodecConfig(csdBytes)
                            }
                            bufferInfo.size = 0
                        }
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            isOutputEOS = true
                        }
                        if (encodedData != null && bufferInfo.size > 0) {
                            if (encoderOutputFormat == null) {
                                encoderOutputFormat = enc.outputFormat
                                muxSession.setVideoFormat(enc.outputFormat)
                            }
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            val packetBytes = ByteArray(bufferInfo.size)
                            encodedData.get(packetBytes)
                            val isKeyFrame = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                            muxSession.writeVideoSample(packetBytes, bufferInfo.presentationTimeUs, isKeyFrame)
                            videoSamplesWritten++
                        }
                        enc.releaseOutputBuffer(outputBufferIndex, false)
                        if (isOutputEOS) break
                    } else {
                        break
                    }
                }
            }

            if (videoSamplesWritten == 0) {
                error("Gagal menghasilkan frame video Foto Live.")
            }

            val finishedOk = muxSession.finish()
            if (!finishedOk || !outputFile.exists() || outputFile.length() < 512L) {
                error("Gagal menyimpan file MP4 Foto Live.")
            }
            onProgress(1f)
            Result.success(outputFile)
        } catch (ce: CancellationException) {
            try { muxSession.release() } catch (_: Exception) {}
            throw ce
        } catch (e: Throwable) {
            Timber.tag(TAG).e(e, "Native Foto Live encoding failed (sw=$preferSoftwareCodec)")
            try { muxSession.release() } catch (_: Exception) {}
            Result.failure(e)
        } finally {
            try { renderSession?.release() } catch (_: Exception) {}
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { frameBitmap?.recycle() } catch (_: Exception) {}
        }
    }

    /**
     * Mengekspor **Video Poster (.mp4)** beresolusi penuh (1080p Full HD @ 14 Mbps atau 720p HD @ 9 Mbps)
     * menggunakan native off-screen Canvas langsung pada thread encoder (5-10x lebih cepat, nol blur pratinjau).
     */
    suspend fun exportPosterVideoNative(
        outputFile: File,
        origWidth: Int,
        origHeight: Int,
        durationSec: Float,
        quality: PosterVideoQuality = PosterVideoQuality.FHD_1080,
        audioFile: File? = null,
        fps: Int = VIDEO_FPS,
        createFrameSession: suspend (videoWidth: Int, videoHeight: Int) -> NativeVideoRenderSession,
        onProgress: (stage: String, progress: Float) -> Unit = { _, _ -> },
    ): Result<File> {
        val safeFps = fps.coerceIn(15, 60)
        val safeDurationSec = durationSec.coerceIn(2f, 300f)
        val totalFrames = (safeDurationSec * safeFps).roundToInt().coerceAtLeast(30)
        val durationMs = (safeDurationSec * 1000f).toLong().coerceAtLeast(2000L)

        val (primaryW, primaryH) = computeVideoDimensionsByQuality(origWidth, origHeight, quality)
        val (fallbackW, fallbackH) = computeVideoDimensionsByQuality(origWidth, origHeight, PosterVideoQuality.HD_720)

        val codecDispatcher = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "PosterVideoNativeCodecThread").apply { isDaemon = true }
        }.asCoroutineDispatcher()

        return try {
            withContext(codecDispatcher) {
                val primaryResult = try {
                    encodePosterVideoNativePipeline(
                        outputFile = outputFile,
                        videoWidth = primaryW,
                        videoHeight = primaryH,
                        bitrate = quality.bitrate,
                        fps = safeFps,
                        totalFrames = totalFrames,
                        durationMs = durationMs,
                        audioFile = audioFile,
                        preferSoftwareCodec = false,
                        createFrameSession = createFrameSession,
                        onProgress = onProgress,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }

                if (primaryResult.isSuccess || !coroutineContext.isActive) {
                    return@withContext primaryResult
                }

                Timber.tag(TAG).w(
                    primaryResult.exceptionOrNull(),
                    "Primary native Poster Video AVC encoder (${primaryW}x${primaryH}) failed, retrying software AVC (${fallbackW}x${fallbackH})"
                )
                try {
                    encodePosterVideoNativePipeline(
                        outputFile = outputFile,
                        videoWidth = fallbackW,
                        videoHeight = fallbackH,
                        bitrate = PosterVideoQuality.HD_720.bitrate,
                        fps = safeFps,
                        totalFrames = totalFrames,
                        durationMs = durationMs,
                        audioFile = audioFile,
                        preferSoftwareCodec = true,
                        createFrameSession = createFrameSession,
                        onProgress = onProgress,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            }
        } finally {
            codecDispatcher.close()
        }
    }

    private suspend fun encodePosterVideoNativePipeline(
        outputFile: File,
        videoWidth: Int,
        videoHeight: Int,
        bitrate: Int,
        fps: Int,
        totalFrames: Int,
        durationMs: Long,
        audioFile: File?,
        preferSoftwareCodec: Boolean,
        createFrameSession: suspend (videoWidth: Int, videoHeight: Int) -> NativeVideoRenderSession,
        onProgress: (stage: String, progress: Float) -> Unit,
    ): Result<File> {
        outputFile.parentFile?.mkdirs()
        val muxSession = Mp4ContainerWriter.Mp4MuxSession(
            outputFile = outputFile,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
        )

        var encoder: MediaCodec? = null
        var frameBitmap: Bitmap? = null
        var renderSession: NativeVideoRenderSession? = null

        return try {
            val enc = createAndConfigureEncoder(
                width = videoWidth,
                height = videoHeight,
                preferSoftwareCodec = preferSoftwareCodec,
                bitrate = bitrate,
                fps = fps,
            )
            encoder = enc
            val session = createFrameSession(videoWidth, videoHeight)
            renderSession = session

            val localBitmap = Bitmap.createBitmap(videoWidth, videoHeight, Bitmap.Config.ARGB_8888)
            frameBitmap = localBitmap
            val frameCanvas = Canvas(localBitmap)

            val argbPixels = IntArray(videoWidth * videoHeight)
            val yuvScratch = ByteArray((videoWidth * videoHeight * 3) / 2)

            var encoderOutputFormat: MediaFormat? = null
            var videoSamplesWritten = 0
            val bufferInfo = MediaCodec.BufferInfo()
            var currentFrame = 0
            var isInputEOS = false
            var isOutputEOS = false
            var lastActivityNs = System.nanoTime()

            while (!isOutputEOS && coroutineContext.isActive) {
                if (System.nanoTime() - lastActivityNs > 60_000_000_000L) {
                    error("Encoder video poster tidak merespons.")
                }

                if (!isInputEOS) {
                    val inputBufferIndex = enc.dequeueInputBuffer(TIMEOUT_US)
                    if (inputBufferIndex >= 0) {
                        lastActivityNs = System.nanoTime()
                        if (currentFrame >= totalFrames) {
                            val eosPtsUs = (currentFrame * 1_000_000L) / fps
                            enc.queueInputBuffer(
                                inputBufferIndex, 0, 0, eosPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            isInputEOS = true
                        } else {
                            val presentationTimeUs = (currentFrame * 1_000_000L) / fps
                            val timeSec = currentFrame.toFloat() / fps.toFloat()

                            session.renderFrame(frameCanvas, currentFrame, totalFrames, timeSec)
                            localBitmap.getPixels(argbPixels, 0, videoWidth, 0, 0, videoWidth, videoHeight)

                            val inputImage = try { enc.getInputImage(inputBufferIndex) } catch (_: Exception) { null }
                            var queuedSize = yuvScratch.size
                            if (inputImage != null) {
                                try {
                                    copyArgbToImageYuvFast(argbPixels, inputImage, videoWidth, videoHeight, yuvScratch)
                                } finally {
                                    try { inputImage.close() } catch (_: Exception) {}
                                }
                            } else {
                                val inputBuffer = enc.getInputBuffer(inputBufferIndex)
                                if (inputBuffer != null) {
                                    fillNv12ByteArray(argbPixels, yuvScratch, videoWidth, videoHeight)
                                    inputBuffer.clear()
                                    val writable = minOf(yuvScratch.size, inputBuffer.remaining())
                                    inputBuffer.put(yuvScratch, 0, writable)
                                    queuedSize = writable
                                }
                            }

                            enc.queueInputBuffer(inputBufferIndex, 0, queuedSize, presentationTimeUs, 0)
                            currentFrame++
                            if (currentFrame == 1 || currentFrame == totalFrames || (currentFrame % 5) == 0) {
                                val frac = (currentFrame.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f)
                                onProgress("Merender ${videoWidth}×${videoHeight} ($currentFrame/$totalFrames frame)...", frac * 0.90f)
                            }
                        }
                    }
                }

                val outTimeout = if (isInputEOS) TIMEOUT_US else 0L
                while (true) {
                    val outputBufferIndex = enc.dequeueOutputBuffer(bufferInfo, outTimeout)
                    if (outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        break
                    } else if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        lastActivityNs = System.nanoTime()
                        encoderOutputFormat = enc.outputFormat
                        muxSession.setVideoFormat(enc.outputFormat)
                    } else if (outputBufferIndex >= 0) {
                        lastActivityNs = System.nanoTime()
                        val encodedData = enc.getOutputBuffer(outputBufferIndex)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            if (encodedData != null && bufferInfo.size > 0) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                val csdBytes = ByteArray(bufferInfo.size)
                                encodedData.get(csdBytes)
                                muxSession.feedVideoCodecConfig(csdBytes)
                            }
                            bufferInfo.size = 0
                        }
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            isOutputEOS = true
                        }
                        if (encodedData != null && bufferInfo.size > 0) {
                            if (encoderOutputFormat == null) {
                                encoderOutputFormat = enc.outputFormat
                                muxSession.setVideoFormat(enc.outputFormat)
                            }
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            val packetBytes = ByteArray(bufferInfo.size)
                            encodedData.get(packetBytes)
                            val isKeyFrame = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                            muxSession.writeVideoSample(packetBytes, bufferInfo.presentationTimeUs, isKeyFrame)
                            videoSamplesWritten++
                        }
                        enc.releaseOutputBuffer(outputBufferIndex, false)
                        if (isOutputEOS) break
                    } else {
                        break
                    }
                }
            }

            if (videoSamplesWritten == 0) {
                error("Gagal menghasilkan frame video poster.")
            }

            if (audioFile != null && audioFile.exists() && audioFile.length() > 512L) {
                onProgress("Menggabungkan audio & video...", 0.93f)
                appendAudioTrackToSession(
                    muxSession = muxSession,
                    audioFile = audioFile,
                    durationMs = durationMs,
                )
            }

            onProgress("Menyelesaikan file MP4...", 0.97f)
            val finishedOk = muxSession.finish()
            if (!finishedOk || !outputFile.exists() || outputFile.length() < 1024L) {
                error("Gagal menulis kontainer MP4 video poster.")
            }

            onProgress("Selesai!", 1f)
            Result.success(outputFile)
        } catch (ce: CancellationException) {
            try { muxSession.release() } catch (_: Exception) {}
            throw ce
        } catch (e: Throwable) {
            Timber.tag(TAG).e(e, "Native poster video encoding failed (sw=$preferSoftwareCodec)")
            try { muxSession.release() } catch (_: Exception) {}
            Result.failure(e)
        } finally {
            try { renderSession?.release() } catch (_: Exception) {}
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { frameBitmap?.recycle() } catch (_: Exception) {}
        }
    }

    /**
     * Mengekspor **Video Poster (.mp4)** berdurasi bebas ([durationSec] detik @ 30fps)
     * lengkap dengan muxing track audio AAC opsional (lagu pilihan atau audio video background).
     */
    suspend fun exportPosterVideoMp4(
        outputFile: File,
        origWidth: Int,
        origHeight: Int,
        durationSec: Float,
        audioFile: File? = null,
        fps: Int = VIDEO_FPS,
        maxSideOverride: Int? = null,
        bitrateOverride: Int? = null,
        captureFrame: suspend (frameIndex: Int, totalFrames: Int, timeSec: Float) -> Bitmap?,
        onProgress: (stage: String, progress: Float) -> Unit = { _, _ -> },
    ): Result<File> {
        val safeFps = fps.coerceIn(15, 60)
        val safeDurationSec = durationSec.coerceIn(2f, 300f)
        val totalFrames = (safeDurationSec * safeFps).roundToInt().coerceAtLeast(30)
        val durationMs = (safeDurationSec * 1000f).toLong().coerceAtLeast(2000L)

        val targetMaxSide = maxSideOverride ?: POSTER_VIDEO_MAX_SIDE_HD
        val targetBitrate = bitrateOverride ?: POSTER_VIDEO_BITRATE
        val (hdW, hdH) = computeAlignedVideoDimensions(origWidth, origHeight, targetMaxSide)
        val (sdW, sdH) = computeAlignedVideoDimensions(origWidth, origHeight, minOf(VIDEO_MAX_SIDE_SD, targetMaxSide))

        val codecDispatcher = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "PosterVideoCodecThread").apply { isDaemon = true }
        }.asCoroutineDispatcher()

        return try {
            withContext(codecDispatcher) {
                val primaryResult = try {
                    encodePosterVideoPipeline(
                        outputFile = outputFile,
                        videoWidth = hdW,
                        videoHeight = hdH,
                        bitrate = targetBitrate,
                        fps = safeFps,
                        totalFrames = totalFrames,
                        durationMs = durationMs,
                        audioFile = audioFile,
                        preferSoftwareCodec = false,
                        captureFrame = captureFrame,
                        onProgress = onProgress,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }

                if (primaryResult.isSuccess || !coroutineContext.isActive) {
                    return@withContext primaryResult
                }

                Timber.tag(TAG).w(
                    primaryResult.exceptionOrNull(),
                    "Primary Poster Video AVC encoder failed, retrying software AVC (${sdW}x${sdH})"
                )
                try {
                    encodePosterVideoPipeline(
                        outputFile = outputFile,
                        videoWidth = sdW,
                        videoHeight = sdH,
                        bitrate = targetBitrate,
                        fps = safeFps,
                        totalFrames = totalFrames,
                        durationMs = durationMs,
                        audioFile = audioFile,
                        preferSoftwareCodec = true,
                        captureFrame = captureFrame,
                        onProgress = onProgress,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            }
        } finally {
            codecDispatcher.close()
        }
    }

    private suspend fun encodePosterVideoPipeline(
        outputFile: File,
        videoWidth: Int,
        videoHeight: Int,
        bitrate: Int = POSTER_VIDEO_BITRATE,
        fps: Int,
        totalFrames: Int,
        durationMs: Long,
        audioFile: File?,
        preferSoftwareCodec: Boolean,
        captureFrame: suspend (frameIndex: Int, totalFrames: Int, timeSec: Float) -> Bitmap?,
        onProgress: (stage: String, progress: Float) -> Unit,
    ): Result<File> {
        outputFile.parentFile?.mkdirs()
        val muxSession = Mp4ContainerWriter.Mp4MuxSession(
            outputFile = outputFile,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
        )

        var encoder: MediaCodec? = null
        var frameBitmap: Bitmap? = null

        return try {
            val enc = createAndConfigureEncoder(
                width = videoWidth,
                height = videoHeight,
                preferSoftwareCodec = preferSoftwareCodec,
                bitrate = bitrate,
                fps = fps,
            )
            encoder = enc

            val localBitmap = Bitmap.createBitmap(videoWidth, videoHeight, Bitmap.Config.ARGB_8888)
            frameBitmap = localBitmap
            val frameCanvas = Canvas(localBitmap)
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val dstRect = Rect(0, 0, videoWidth, videoHeight)

            val argbPixels = IntArray(videoWidth * videoHeight)
            val yuvScratch = ByteArray((videoWidth * videoHeight * 3) / 2)

            var encoderOutputFormat: MediaFormat? = null
            var videoSamplesWritten = 0

            val bufferInfo = MediaCodec.BufferInfo()
            var currentFrame = 0
            var isInputEOS = false
            var isOutputEOS = false
            var lastActivityNs = System.nanoTime()

            while (!isOutputEOS && coroutineContext.isActive) {
                if (System.nanoTime() - lastActivityNs > 45_000_000_000L) {
                    error("Encoder video poster tidak merespons.")
                }

                if (!isInputEOS) {
                    val inputBufferIndex = enc.dequeueInputBuffer(TIMEOUT_US)
                    if (inputBufferIndex >= 0) {
                        lastActivityNs = System.nanoTime()
                        if (currentFrame >= totalFrames) {
                            val eosPtsUs = (currentFrame * 1_000_000L) / fps
                            enc.queueInputBuffer(
                                inputBufferIndex,
                                0,
                                0,
                                eosPtsUs,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            isInputEOS = true
                        } else {
                            val presentationTimeUs = (currentFrame * 1_000_000L) / fps
                            val timeSec = currentFrame.toFloat() / fps.toFloat()

                            val rawCaptured = captureFrame(currentFrame, totalFrames, timeSec)
                            frameCanvas.drawColor(Color.rgb(16, 18, 23))
                            if (rawCaptured != null && !rawCaptured.isRecycled) {
                                val swBmp = ensureSoftwareBitmap(rawCaptured)
                                frameCanvas.drawBitmap(swBmp, null, dstRect, bitmapPaint)
                                if (swBmp !== rawCaptured) {
                                    try { swBmp.recycle() } catch (_: Exception) {}
                                }
                                if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O ||
                                    rawCaptured.config != Bitmap.Config.HARDWARE
                                ) {
                                    try { rawCaptured.recycle() } catch (_: Exception) {}
                                }
                            }
                            localBitmap.getPixels(argbPixels, 0, videoWidth, 0, 0, videoWidth, videoHeight)

                            val inputImage = try { enc.getInputImage(inputBufferIndex) } catch (_: Exception) { null }
                            var queuedSize = yuvScratch.size
                            if (inputImage != null) {
                                try {
                                    copyArgbToImageYuvFast(argbPixels, inputImage, videoWidth, videoHeight, yuvScratch)
                                } finally {
                                    try { inputImage.close() } catch (_: Exception) {}
                                }
                            } else {
                                val inputBuffer = enc.getInputBuffer(inputBufferIndex)
                                if (inputBuffer != null) {
                                    fillNv12ByteArray(argbPixels, yuvScratch, videoWidth, videoHeight)
                                    inputBuffer.clear()
                                    val writable = minOf(yuvScratch.size, inputBuffer.remaining())
                                    inputBuffer.put(yuvScratch, 0, writable)
                                    queuedSize = writable
                                }
                            }

                            enc.queueInputBuffer(inputBufferIndex, 0, queuedSize, presentationTimeUs, 0)
                            currentFrame++
                            val frac = (currentFrame.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f)
                            onProgress("Merender video ($currentFrame/$totalFrames frame)...", frac * 0.90f)
                        }
                    }
                }

                val outTimeout = if (isInputEOS) TIMEOUT_US else 0L
                while (true) {
                    val outputBufferIndex = enc.dequeueOutputBuffer(bufferInfo, outTimeout)
                    if (outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        break
                    } else if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        lastActivityNs = System.nanoTime()
                        encoderOutputFormat = enc.outputFormat
                        muxSession.setVideoFormat(enc.outputFormat)
                    } else if (outputBufferIndex >= 0) {
                        lastActivityNs = System.nanoTime()
                        val encodedData = enc.getOutputBuffer(outputBufferIndex)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            if (encodedData != null && bufferInfo.size > 0) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                val csdBytes = ByteArray(bufferInfo.size)
                                encodedData.get(csdBytes)
                                muxSession.feedVideoCodecConfig(csdBytes)
                            }
                            bufferInfo.size = 0
                        }
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            isOutputEOS = true
                        }
                        if (encodedData != null && bufferInfo.size > 0) {
                            if (encoderOutputFormat == null) {
                                encoderOutputFormat = enc.outputFormat
                                muxSession.setVideoFormat(enc.outputFormat)
                            }
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            val packetBytes = ByteArray(bufferInfo.size)
                            encodedData.get(packetBytes)
                            val isKeyFrame = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                            muxSession.writeVideoSample(packetBytes, bufferInfo.presentationTimeUs, isKeyFrame)
                            videoSamplesWritten++
                        }
                        enc.releaseOutputBuffer(outputBufferIndex, false)
                        if (isOutputEOS) break
                    } else {
                        break
                    }
                }
            }

            if (videoSamplesWritten == 0) {
                error("Gagal menghasilkan frame video poster.")
            }

            if (audioFile != null && audioFile.exists() && audioFile.length() > 512L) {
                onProgress("Menggabungkan audio & video...", 0.93f)
                appendAudioTrackToSession(
                    muxSession = muxSession,
                    audioFile = audioFile,
                    durationMs = durationMs,
                )
            }

            onProgress("Menyelesaikan file MP4...", 0.97f)
            val finishedOk = muxSession.finish()
            if (!finishedOk || !outputFile.exists() || outputFile.length() < 1024L) {
                error("Gagal menulis kontainer MP4 video poster.")
            }

            onProgress("Selesai!", 1f)
            Result.success(outputFile)
        } catch (ce: CancellationException) {
            try { muxSession.release() } catch (_: Exception) {}
            throw ce
        } catch (e: Throwable) {
            Timber.tag(TAG).e(e, "Poster video encoding failed (sw=$preferSoftwareCodec)")
            try { muxSession.release() } catch (_: Exception) {}
            Result.failure(e)
        } finally {
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { frameBitmap?.recycle() } catch (_: Exception) {}
        }
    }

    private fun appendAudioTrackToSession(
        muxSession: Mp4ContainerWriter.Mp4MuxSession,
        audioFile: File,
        durationMs: Long,
    ) {
        val audioExtractor = MediaExtractor()
        try {
            audioExtractor.setDataSource(audioFile.absolutePath)
            var audioTrack = -1
            for (i in 0 until audioExtractor.trackCount) {
                val fmt = audioExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    break
                }
            }
            if (audioTrack < 0) return
            audioExtractor.selectTrack(audioTrack)
            val audioFormat = audioExtractor.getTrackFormat(audioTrack)
            muxSession.setAudioFormat(audioFormat)

            val clipDurationUs = durationMs * 1000L
            val buffer = ByteBuffer.allocateDirect(256 * 1024)
            var firstSampleUs = -1L
            var lastPtsUs = -1L

            while (true) {
                val sampleTime = audioExtractor.sampleTime
                if (sampleTime < 0L) break
                if ((audioExtractor.sampleFlags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                    audioExtractor.advance()
                    continue
                }
                if (firstSampleUs < 0L) firstSampleUs = sampleTime
                var relPts = (sampleTime - firstSampleUs).coerceAtLeast(0L)
                if (relPts > clipDurationUs) break
                buffer.clear()
                val size = audioExtractor.readSampleData(buffer, 0)
                if (size <= 0) break
                val bytes = ByteArray(size)
                buffer.position(0)
                buffer.get(bytes, 0, size)
                if (relPts <= lastPtsUs) relPts = lastPtsUs + 21_333L
                lastPtsUs = relPts
                muxSession.writeAudioSample(bytes, relPts)
                audioExtractor.advance()
            }
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "Failed to mux audio track into poster video, continuing video-only")
        } finally {
            try { audioExtractor.release() } catch (_: Exception) {}
        }
    }

    private fun findSoftwareAvcEncoderName(): String? {
        return try {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            codecList.codecInfos.firstOrNull { info ->
                info.isEncoder &&
                    info.supportedTypes.any { it.equals(MIME_TYPE_VIDEO, ignoreCase = true) } &&
                    (info.name.startsWith("c2.android.", ignoreCase = true) ||
                        info.name.startsWith("OMX.google.", ignoreCase = true))
            }?.name
        } catch (_: Exception) {
            null
        }
    }

    private fun createAndConfigureEncoder(
        width: Int,
        height: Int,
        preferSoftwareCodec: Boolean,
        bitrate: Int = VIDEO_BITRATE,
        fps: Int = VIDEO_FPS,
    ): MediaCodec {
        val format = MediaFormat.createVideoFormat(MIME_TYPE_VIDEO, width, height).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            )
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, I_FRAME_INTERVAL)
        }

        val enc = if (preferSoftwareCodec) {
            val swName = findSoftwareAvcEncoderName()
            if (swName != null) {
                MediaCodec.createByCodecName(swName)
            } else {
                MediaCodec.createEncoderByType(MIME_TYPE_VIDEO)
            }
        } else {
            MediaCodec.createEncoderByType(MIME_TYPE_VIDEO)
        }

        return try {
            enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            enc.start()
            enc
        } catch (e: Exception) {
            try {
                enc.release()
            } catch (_: Exception) {
            }
            throw e
        }
    }

    private suspend fun encodePipeline(
        outputFile: File,
        videoWidth: Int,
        videoHeight: Int,
        preferSoftwareCodec: Boolean,
        staticPosterBitmap: Bitmap?,
        captureFrame: suspend (frameIndex: Int, totalFrames: Int, timeSec: Float?) -> Bitmap?,
        onProgress: (progress: Float) -> Unit,
    ): Result<File> {
        outputFile.parentFile?.mkdirs()
        val muxSession = Mp4ContainerWriter.Mp4MuxSession(
            outputFile = outputFile,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
        )

        var encoder: MediaCodec? = null
        var frameBitmap: Bitmap? = null

        return try {
            val totalFrames = TOTAL_FRAMES
            val enc = createAndConfigureEncoder(videoWidth, videoHeight, preferSoftwareCodec)
            encoder = enc

            val localBitmap = Bitmap.createBitmap(videoWidth, videoHeight, Bitmap.Config.ARGB_8888)
            frameBitmap = localBitmap
            val frameCanvas = Canvas(localBitmap)
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val dstRect = Rect(0, 0, videoWidth, videoHeight)

            val argbPixels = IntArray(videoWidth * videoHeight)
            var cachedStaticArgb: IntArray? = null
            val yuvScratch = ByteArray((videoWidth * videoHeight * 3) / 2)

            var encoderOutputFormat: MediaFormat? = null
            var videoSamplesWritten = 0

            val bufferInfo = MediaCodec.BufferInfo()
            var currentFrame = 0
            var isInputEOS = false
            var isOutputEOS = false
            var lastActivityNs = System.nanoTime()

            while (!isOutputEOS && coroutineContext.isActive) {
                if (System.nanoTime() - lastActivityNs > 30_000_000_000L) {
                    error("Encoder Foto Live tidak merespons.")
                }

                if (!isInputEOS) {
                    val inputBufferIndex = enc.dequeueInputBuffer(TIMEOUT_US)
                    if (inputBufferIndex >= 0) {
                        lastActivityNs = System.nanoTime()
                        if (currentFrame >= totalFrames) {
                            val eosPtsUs = (currentFrame * 1_000_000L) / VIDEO_FPS
                            enc.queueInputBuffer(
                                inputBufferIndex,
                                0,
                                0,
                                eosPtsUs,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            isInputEOS = true
                        } else {
                            val presentationTimeUs = (currentFrame * 1_000_000L) / VIDEO_FPS
                            // Frame 0 (pts = 0) menggunakan frame poster utuh sebagai thumbnail / cover keyframe awal,
                            // lalu frame 1..(totalFrames - 2) merender seluruh animasi secara penuh dari t = 0.00s
                            // (kartu masuk & flip 3D + gelombang naik-turun) hingga berhenti diam persis seperti poster.
                            val queryTimeSec: Float? = when {
                                currentFrame == 0 -> null
                                currentFrame == totalFrames - 1 -> null
                                else -> {
                                    val animSec = ((currentFrame - 1).toFloat() / (totalFrames - 2).coerceAtLeast(1).toFloat()) *
                                        PosterLivePhotoSpec.DURATION_SEC
                                    if (animSec >= PosterLivePhotoSpec.SETTLED_STATIC_SEC) null else animSec
                                }
                            }

                            val activeArgb: IntArray = if (queryTimeSec == null && cachedStaticArgb != null) {
                                cachedStaticArgb
                            } else {
                                val rawCaptured = if (queryTimeSec == null && staticPosterBitmap != null && !staticPosterBitmap.isRecycled) {
                                    staticPosterBitmap
                                } else {
                                    captureFrame(currentFrame, totalFrames, queryTimeSec)
                                }
                                frameCanvas.drawColor(Color.rgb(16, 18, 23))
                                if (rawCaptured != null && !rawCaptured.isRecycled) {
                                    val swBmp = ensureSoftwareBitmap(rawCaptured)
                                    frameCanvas.drawBitmap(swBmp, null, dstRect, bitmapPaint)
                                    if (swBmp !== rawCaptured && swBmp !== staticPosterBitmap) {
                                        try {
                                            swBmp.recycle()
                                        } catch (_: Exception) {
                                        }
                                    }
                                    if (rawCaptured !== staticPosterBitmap &&
                                        (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O ||
                                            rawCaptured.config != Bitmap.Config.HARDWARE)
                                    ) {
                                        try {
                                            rawCaptured.recycle()
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                                localBitmap.getPixels(
                                    argbPixels,
                                    0,
                                    videoWidth,
                                    0,
                                    0,
                                    videoWidth,
                                    videoHeight
                                )
                                if (queryTimeSec == null) {
                                    cachedStaticArgb = argbPixels.clone()
                                    cachedStaticArgb
                                } else {
                                    argbPixels
                                }
                            }

                            val inputImage = try {
                                enc.getInputImage(inputBufferIndex)
                            } catch (_: Exception) {
                                null
                            }
                            var queuedSize = yuvScratch.size
                            if (inputImage != null) {
                                try {
                                    copyArgbToImageYuvFast(
                                        activeArgb,
                                        inputImage,
                                        videoWidth,
                                        videoHeight,
                                        yuvScratch
                                    )
                                } finally {
                                    try {
                                        inputImage.close()
                                    } catch (_: Exception) {
                                    }
                                }
                            } else {
                                val inputBuffer = enc.getInputBuffer(inputBufferIndex)
                                if (inputBuffer != null) {
                                    fillNv12ByteArray(activeArgb, yuvScratch, videoWidth, videoHeight)
                                    inputBuffer.clear()
                                    val writable = minOf(yuvScratch.size, inputBuffer.remaining())
                                    inputBuffer.put(yuvScratch, 0, writable)
                                    queuedSize = writable
                                }
                            }

                            enc.queueInputBuffer(
                                inputBufferIndex,
                                0,
                                queuedSize,
                                presentationTimeUs,
                                0
                            )

                            currentFrame++
                            onProgress((currentFrame.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }

                val outTimeout = if (isInputEOS) TIMEOUT_US else 0L
                while (true) {
                    val outputBufferIndex = enc.dequeueOutputBuffer(bufferInfo, outTimeout)
                    if (outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        break
                    } else if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        lastActivityNs = System.nanoTime()
                        encoderOutputFormat = enc.outputFormat
                        muxSession.setVideoFormat(enc.outputFormat)
                    } else if (outputBufferIndex >= 0) {
                        lastActivityNs = System.nanoTime()
                        val encodedData = enc.getOutputBuffer(outputBufferIndex)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            if (encodedData != null && bufferInfo.size > 0) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                val csdBytes = ByteArray(bufferInfo.size)
                                encodedData.get(csdBytes)
                                muxSession.feedVideoCodecConfig(csdBytes)
                            }
                            bufferInfo.size = 0
                        }
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            isOutputEOS = true
                        }

                        if (encodedData != null && bufferInfo.size > 0) {
                            if (encoderOutputFormat == null) {
                                encoderOutputFormat = enc.outputFormat
                                muxSession.setVideoFormat(enc.outputFormat)
                            }
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            val packetBytes = ByteArray(bufferInfo.size)
                            encodedData.get(packetBytes)
                            val isKeyFrame =
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                            muxSession.writeVideoSample(
                                packetBytes,
                                bufferInfo.presentationTimeUs,
                                isKeyFrame
                            )
                            videoSamplesWritten++
                        }

                        enc.releaseOutputBuffer(outputBufferIndex, false)
                        if (isOutputEOS) break
                    } else {
                        break
                    }
                }
            }

            if (videoSamplesWritten == 0) {
                error("Gagal menghasilkan frame video Foto Live.")
            }

            val finishedOk = muxSession.finish()
            if (!finishedOk || !outputFile.exists() || outputFile.length() < 512L) {
                error("Gagal menyimpan file MP4 Foto Live.")
            }

            onProgress(1f)
            Result.success(outputFile)
        } catch (ce: CancellationException) {
            try {
                muxSession.release()
            } catch (_: Exception) {
            }
            throw ce
        } catch (e: Throwable) {
            Timber.tag(TAG).e(e, "Foto Live encoding failed (sw=$preferSoftwareCodec)")
            try {
                muxSession.release()
            } catch (_: Exception) {
            }
            Result.failure(e)
        } finally {
            try {
                encoder?.stop()
            } catch (_: Exception) {
            }
            try {
                encoder?.release()
            } catch (_: Exception) {
            }
            try {
                frameBitmap?.recycle()
            } catch (_: Exception) {
            }
        }
    }

    private fun copyArgbToImageYuvFast(
        argb: IntArray,
        image: Image,
        width: Int,
        height: Int,
        scratch: ByteArray,
    ) {
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val uRowStride = uPlane.rowStride
        val vRowStride = vPlane.rowStride
        val uPixelStride = uPlane.pixelStride
        val vPixelStride = vPlane.pixelStride

        val yCap = yBuffer.capacity()
        val uCap = uBuffer.capacity()
        val vCap = vBuffer.capacity()

        for (y in 0 until height) {
            val argbRowOffset = y * width
            for (x in 0 until width) {
                val c = argb[argbRowOffset + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                var yVal = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                if (yVal < 0) yVal = 0 else if (yVal > 255) yVal = 255
                scratch[x] = yVal.toByte()
            }
            val yPos = y * yRowStride
            val yWritable = minOf(width, yCap - yPos)
            if (yWritable > 0) {
                yBuffer.position(yPos)
                yBuffer.put(scratch, 0, yWritable)
            }
        }

        val halfW = width shr 1
        val halfH = height shr 1

        if (uPixelStride == 1 && vPixelStride == 1) {
            val vScratchOffset = halfW
            for (y in 0 until halfH) {
                val argbRowOffset = (y shl 1) * width
                for (x in 0 until halfW) {
                    val c = argb[argbRowOffset + (x shl 1)]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    var uVal = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    var vVal = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    if (uVal < 0) uVal = 0 else if (uVal > 255) uVal = 255
                    if (vVal < 0) vVal = 0 else if (vVal > 255) vVal = 255
                    scratch[x] = uVal.toByte()
                    scratch[vScratchOffset + x] = vVal.toByte()
                }
                val uPos = y * uRowStride
                val uWritable = minOf(halfW, uCap - uPos)
                if (uWritable > 0) {
                    uBuffer.position(uPos)
                    uBuffer.put(scratch, 0, uWritable)
                }
                val vPos = y * vRowStride
                val vWritable = minOf(halfW, vCap - vPos)
                if (vWritable > 0) {
                    vBuffer.position(vPos)
                    vBuffer.put(scratch, vScratchOffset, vWritable)
                }
            }
        } else if (uPixelStride == 2 && vPixelStride == 2 && uRowStride == vRowStride && uCap != vCap) {
            val isNv12 = uCap > vCap
            val leadBuf = if (isNv12) uBuffer else vBuffer
            val trailBuf = if (isNv12) vBuffer else uBuffer
            val leadCap = if (isNv12) uCap else vCap
            val trailCap = if (isNv12) vCap else uCap
            val uvRowBytes = width

            for (y in 0 until halfH) {
                val argbRowOffset = (y shl 1) * width
                var dst = 0
                for (x in 0 until halfW) {
                    val c = argb[argbRowOffset + (x shl 1)]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    var uVal = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    var vVal = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    if (uVal < 0) uVal = 0 else if (uVal > 255) uVal = 255
                    if (vVal < 0) vVal = 0 else if (vVal > 255) vVal = 255
                    if (isNv12) {
                        scratch[dst++] = uVal.toByte()
                        scratch[dst++] = vVal.toByte()
                    } else {
                        scratch[dst++] = vVal.toByte()
                        scratch[dst++] = uVal.toByte()
                    }
                }
                val rowPos = y * uRowStride
                val maxWritable = minOf(uvRowBytes, leadCap - rowPos)
                if (maxWritable > 0) {
                    leadBuf.position(rowPos)
                    leadBuf.put(scratch, 0, maxWritable)
                }
            }

            val lastArg = argb[((halfH - 1) shl 1) * width + ((halfW - 1) shl 1)]
            val lr = (lastArg shr 16) and 0xFF
            val lg = (lastArg shr 8) and 0xFF
            val lb = lastArg and 0xFF
            val trailVal = if (isNv12) {
                (((112 * lr - 94 * lg - 18 * lb + 128) shr 8) + 128).coerceIn(0, 255)
            } else {
                (((-38 * lr - 74 * lg + 112 * lb + 128) shr 8) + 128).coerceIn(0, 255)
            }
            val lastTrailPos = (halfH - 1) * uRowStride + (halfW - 1) * 2
            if (lastTrailPos in 0 until trailCap) {
                trailBuf.put(lastTrailPos, trailVal.toByte())
            }
        } else {
            for (y in 0 until halfH) {
                val uRowOffset = y * uRowStride
                val vRowOffset = y * vRowStride
                val argbRowOffset = (y shl 1) * width
                for (x in 0 until halfW) {
                    val c = argb[argbRowOffset + (x shl 1)]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val uVal = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val vVal = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val uIdx = uRowOffset + (x * uPixelStride)
                    val vIdx = vRowOffset + (x * vPixelStride)
                    if (uIdx in 0 until uCap) uBuffer.put(uIdx, uVal.toByte())
                    if (vIdx in 0 until vCap) vBuffer.put(vIdx, vVal.toByte())
                }
            }
        }
    }

    private fun fillNv12ByteArray(argb: IntArray, out: ByteArray, width: Int, height: Int) {
        var yIndex = 0
        var uvIndex = width * height
        for (y in 0 until height) {
            val rowOffset = y * width
            val sampleUvRow = (y and 1) == 0
            for (x in 0 until width) {
                val c = argb[rowOffset + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                var yVal = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                if (yVal < 0) yVal = 0 else if (yVal > 255) yVal = 255
                out[yIndex++] = yVal.toByte()

                if (sampleUvRow && (x and 1) == 0) {
                    var uVal = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    var vVal = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    if (uVal < 0) uVal = 0 else if (uVal > 255) uVal = 255
                    if (vVal < 0) vVal = 0 else if (vVal > 255) vVal = 255
                    out[uvIndex++] = uVal.toByte()
                    out[uvIndex++] = vVal.toByte()
                }
            }
        }
    }
}
