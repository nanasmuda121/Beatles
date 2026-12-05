/**
 * NanzBeatles Project (C) 2026
 *
 * Engine Video Background Remover (pemisah subjek/karakter bergerak dari video) untuk Mode 2 Poster:
 * 1. Cloud AI BiRefNet A10G (tanpa API key, opsional HuggingFace Token gratis `hf_...` untuk kuota lebih besar):
 *    - Primary: `innova-ai/video-background-removal` (Gradio queue/join, BiRefNet-Lite A10G -> green-screen #00FF00)
 *    - Backup : `dream2589632147/Dream-video-background-removal` (BiRefNet A10G -> green-screen #00FF00)
 *    Mengambil alpha matte dari output green-screen cloud dan menerapkannya ke frame asli 1080p
 *    (0% green spill, ketajaman asli 100% terjaga).
 * 2. On-Device Real-Time AI (ML Kit SelfieSegmentation `STREAM_MODE`):
 *    - ~15ms/frame secara lokal/offline, temporal EMA alpha smoothing antar-frame agar tepi tidak berkedip,
 *    - Nol kuota, nol antrean server, mendukung video berdurasi panjang (hingga lagu penuh).
 */

package com.nanzbeatles.nanas.poster

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Klien Cloud AI Video Background Remover (BiRefNet NVIDIA A10G via HuggingFace Gradio Spaces).
 * Mengembalikan file MP4 green-screen (`#00FF00`) lokal yang alpha-nya kemudian digabungkan
 * langsung ke frame asli beresolusi penuh (1080p/720p) tanpa green spill.
 */
object CloudVideoBgRemoverClient {

    private const val TAG = "CloudVideoBgRemover"

    private data class SpaceTarget(
        val label: String,
        val baseUrl: String,
        val defaultFnIndex: Int,
        val buildData: (JSONObject) -> JSONArray,
    )

    private val spaces = listOf(
        SpaceTarget(
            label = "Innova BiRefNet A10G",
            baseUrl = "https://innova-ai-video-background-removal.hf.space",
            defaultFnIndex = 3,
            buildData = { vidObj ->
                JSONArray().apply {
                    put(vidObj)
                    put("Color")
                    put(JSONObject.NULL)
                    put(JSONObject.NULL)
                    put("#00FF00")
                    put(15) // 15fps hemat kuota ZeroGPU & cepat
                    put("slow_down")
                    put(true) // fast_mode = BiRefNet-Lite
                    put(8)
                }
            },
        ),
        SpaceTarget(
            label = "Dream BiRefNet A10G",
            baseUrl = "https://dream2589632147-dream-video-background-removal.hf.space",
            defaultFnIndex = 2,
            buildData = { vidObj ->
                JSONArray().apply {
                    put(vidObj)
                    put("Color")
                    put(JSONObject.NULL)
                    put(JSONObject.NULL)
                    put("#00FF00")
                    put(15)
                    put("loop")
                    put(true) // fast_mode
                    put(1.0)
                    put(1.0)
                    put(1.5)
                    put("High (CRF 18)")
                }
            },
        ),
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .callTimeout(110, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    data class CloudVideoMatteResult(
        val matteVideoFile: File,
        val engineLabel: String,
    )

    /**
     * Memproses video lokal (disarankan klip proxy <= 12 detik, maks 480px) melalui Cloud AI BiRefNet A10G.
     */
    suspend fun processVideoToGreenScreen(
        context: Context,
        sourceUri: Uri,
        sourceDurationMs: Long,
        hfToken: String = "",
        onProgress: (String) -> Unit = {},
    ): Result<CloudVideoMatteResult> = withContext(Dispatchers.IO) {
        val proxyFile = File(context.cacheDir, "poster_video_bg/cloud_proxy_${System.currentTimeMillis()}.mp4")
        proxyFile.parentFile?.mkdirs()

        try {
            // 1. Buat proxy video ringan (maks 480p @ 15fps, maks 12 detik) agar upload & proses A10G sangat cepat
            onProgress("Menyiapkan klip proxy untuk Cloud AI BiRefNet...")
            val proxyOk = createCompactProxyVideo(context, sourceUri, sourceDurationMs, proxyFile)
            val uploadFile = if (proxyOk && proxyFile.exists() && proxyFile.length() > 1024L) {
                proxyFile
            } else {
                // Fallback salin langsung jika ukurannya kecil (<= 14 MB)
                copySmallVideoDirectly(context, sourceUri, proxyFile)
                    ?: return@withContext Result.failure(IllegalStateException("Video terlalu besar untuk diunggah ke Cloud AI"))
            }

            var lastError = "Cloud AI BiRefNet tidak tersedia saat ini"
            val cleanedToken = hfToken.trim()

            for (space in spaces) {
                try {
                    onProgress("Mengunggah video ke ${space.label}...")
                    val resultFile = callGradioVideoSpace(
                        context = context,
                        space = space,
                        videoFile = uploadFile,
                        hfToken = cleanedToken,
                        onProgress = onProgress,
                    )
                    if (resultFile != null && resultFile.exists() && resultFile.length() > 2048L) {
                        return@withContext Result.success(
                            CloudVideoMatteResult(
                                matteVideoFile = resultFile,
                                engineLabel = space.label,
                            )
                        )
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Timber.tag(TAG).w(t, "Cloud video bg space ${space.label} gagal")
                    lastError = t.message?.takeIf { it.isNotBlank() } ?: lastError
                }
            }
            Result.failure(IllegalStateException(lastError))
        } finally {
            try {
                proxyFile.delete()
            } catch (_: Exception) {
            }
        }
    }

    private fun copySmallVideoDirectly(context: Context, uri: Uri, target: File): File? {
        return try {
            val maxBytes = 14L * 1024L * 1024L
            var copied = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        copied += n
                        if (copied > maxBytes) {
                            target.delete()
                            return null
                        }
                        out.write(buf, 0, n)
                    }
                }
            } ?: return null
            if (copied > 1024L) target else null
        } catch (_: Exception) {
            target.delete()
            null
        }
    }

    /**
     * Membuat proxy MP4 ringan (maks sisi 480px, 15fps, maks 10 detik) memakai encoder lokal
     * supaya proses di ZeroGPU A10G selesai cepat dan tidak menyentuh batas 200 frame.
     */
    private suspend fun createCompactProxyVideo(
        context: Context,
        uri: Uri,
        sourceDurationMs: Long,
        outputFile: File,
    ): Boolean {
        val probe = PosterVideoBackgroundHelper.probeVideo(context, uri, maxPreviewSide = 480) ?: return false
        val proxyDurSec = (sourceDurationMs / 1000f).coerceIn(1.5f, 10f)
        val reader = SequentialVideoFrameReader(context, uri, probe.durationMs, maxSide = 480)
        return try {
            val res = PosterLiveVideoExporter.exportPosterVideoMp4(
                outputFile = outputFile,
                origWidth = probe.width,
                origHeight = probe.height,
                durationSec = proxyDurSec,
                audioFile = null,
                fps = 15,
                maxSideOverride = 480,
                bitrateOverride = 1_500_000,
                captureFrame = { _, _, timeSec ->
                    reader.readFrameAtUs((timeSec * 1_000_000f).toLong())
                },
            )
            res.isSuccess
        } catch (_: Throwable) {
            false
        } finally {
            reader.release()
        }
    }

    private fun resolveFnIndex(space: SpaceTarget, authHeader: String?): Int {
        return try {
            val req = Request.Builder()
                .url("${space.baseUrl}/config")
                .apply { if (!authHeader.isNullOrBlank()) header("Authorization", authHeader) }
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return space.defaultFnIndex
                val root = JSONObject(resp.body?.string().orEmpty())
                val deps = root.optJSONArray("dependencies") ?: return space.defaultFnIndex
                for (i in 0 until deps.length()) {
                    val dep = deps.optJSONObject(i) ?: continue
                    if (dep.optString("api_name") == "fn") return i
                }
                space.defaultFnIndex
            }
        } catch (_: Exception) {
            space.defaultFnIndex
        }
    }

    private fun callGradioVideoSpace(
        context: Context,
        space: SpaceTarget,
        videoFile: File,
        hfToken: String,
        onProgress: (String) -> Unit,
    ): File? {
        val authHeader = if (hfToken.isNotBlank()) "Bearer $hfToken" else null

        // 1. Upload video ke Gradio temp storage
        val uploadBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "files",
                videoFile.name,
                videoFile.asRequestBody("video/mp4".toMediaType()),
            )
            .build()
        val uploadReq = Request.Builder()
            .url("${space.baseUrl}/gradio_api/upload")
            .apply { if (authHeader != null) header("Authorization", authHeader) }
            .post(uploadBody)
            .build()

        val uploadedPath = httpClient.newCall(uploadReq).execute().use { resp ->
            if (!resp.isSuccessful) error("Upload gagal (${resp.code})")
            val arr = JSONArray(resp.body?.string().orEmpty())
            arr.optString(0).takeIf { it.isNotBlank() } ?: error("Path upload kosong")
        }

        // 2. Join queue dengan fn_index tepat
        val fnIndex = resolveFnIndex(space, authHeader)
        val sessionHash = UUID.randomUUID().toString().replace("-", "").take(12)
        val fileData = JSONObject().apply {
            put("path", uploadedPath)
            put("url", "${space.baseUrl}/gradio_api/file=$uploadedPath")
            put("orig_name", videoFile.name)
            put("mime_type", "video/mp4")
            put("meta", JSONObject().put("_type", "gradio.FileData"))
        }
        val vidObj = JSONObject().apply {
            put("video", fileData)
            put("subtitles", JSONObject.NULL)
        }
        val joinJson = JSONObject().apply {
            put("data", space.buildData(vidObj))
            put("fn_index", fnIndex)
            put("session_hash", sessionHash)
        }

        val joinReq = Request.Builder()
            .url("${space.baseUrl}/gradio_api/queue/join")
            .apply { if (authHeader != null) header("Authorization", authHeader) }
            .post(joinJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(joinReq).execute().use { resp ->
            if (!resp.isSuccessful) error("Antrean gagal (${resp.code})")
        }

        // 3. Baca stream SSE dari /gradio_api/queue/data
        onProgress("Memproses AI BiRefNet di ${space.label}...")
        val sseReq = Request.Builder()
            .url("${space.baseUrl}/gradio_api/queue/data?session_hash=$sessionHash")
            .apply { if (authHeader != null) header("Authorization", authHeader) }
            .get()
            .build()

        var outputVideoUrl: String? = null
        httpClient.newCall(sseReq).execute().use { resp ->
            if (!resp.isSuccessful) error("Stream hasil gagal (${resp.code})")
            val stream = resp.body?.byteStream() ?: error("Stream kosong")
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val raw = line.removePrefix("data:").trim()
                    if (raw.isEmpty() || raw == "null") continue
                    val msgObj = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                    when (msgObj.optString("msg")) {
                        "estimation" -> {
                            val rank = msgObj.optInt("rank", 0)
                            if (rank > 0) onProgress("Antrean ${space.label} (posisi #$rank)...")
                        }
                        "process_generating" -> {
                            val statusText = msgObj.optJSONObject("output")?.optJSONArray("data")?.optString(2).orEmpty()
                            if (statusText.isNotBlank()) {
                                onProgress("${space.label}: ${statusText.take(48)}")
                            }
                        }
                        "process_completed" -> {
                            val ok = msgObj.optBoolean("success", false)
                            val outObj = msgObj.optJSONObject("output")
                            if (!ok) {
                                val errMsg = outObj?.optString("error").orEmpty()
                                val title = msgObj.optString("title").orEmpty()
                                if (errMsg.contains("ZeroGPU", ignoreCase = true) ||
                                    title.contains("ZeroGPU", ignoreCase = true)
                                ) {
                                    error("Kuota gratis ZeroGPU A10G penuh — tambahkan HF Token gratis atau gunakan AI Lokal")
                                }
                                error(errMsg.ifBlank { title.ifBlank { "Server gagal memproses video" } })
                            }
                            val dataArr = outObj?.optJSONArray("data")
                            if (dataArr != null) {
                                // Index 1 = Final Output Video
                                outputVideoUrl = extractVideoUrlFromGradioData(space.baseUrl, dataArr)
                            }
                            break
                        }
                    }
                }
            }
        }

        val finalUrl = outputVideoUrl ?: error("URL video hasil tidak ditemukan")

        // 4. Unduh video green-screen hasil AI ke cache lokal
        onProgress("Mengunduh hasil matte dari ${space.label}...")
        val outFile = File(context.cacheDir, "poster_video_bg/cloud_matte_${System.currentTimeMillis()}.mp4")
        outFile.parentFile?.mkdirs()
        val dlReq = Request.Builder()
            .url(finalUrl)
            .apply { if (authHeader != null) header("Authorization", authHeader) }
            .get()
            .build()
        httpClient.newCall(dlReq).execute().use { resp ->
            if (!resp.isSuccessful) error("Gagal mengunduh hasil (${resp.code})")
            val body = resp.body ?: error("Body hasil kosong")
            FileOutputStream(outFile).use { fos ->
                body.byteStream().copyTo(fos, bufferSize = 64 * 1024)
            }
        }
        return if (outFile.exists() && outFile.length() > 2048L) outFile else null
    }

    private fun extractVideoUrlFromGradioData(baseUrl: String, dataArr: JSONArray): String? {
        for (i in 0 until dataArr.length()) {
            val item = dataArr.opt(i)
            val candidate = when (item) {
                is JSONObject -> {
                    val nestedVid = item.optJSONObject("video") ?: item
                    val url = nestedVid.optString("url", "")
                    val path = nestedVid.optString("path", "")
                    when {
                        url.startsWith("http") && (url.contains(".mp4") || url.contains(".webm") || i == 1) -> url
                        path.isNotBlank() && (path.endsWith(".mp4") || path.endsWith(".webm") || i == 1) ->
                            "$baseUrl/gradio_api/file=$path"
                        else -> null
                    }
                }
                is String -> if (item.startsWith("http")) item else if (item.endsWith(".mp4")) "$baseUrl/gradio_api/file=$item" else null
                else -> null
            }
            if (candidate != null) return candidate
        }
        return null
    }
}

/**
 * Mesin pembuat frame karakter transparan (foreground cutout) per-frame dari video:
 * - Mode Cloud Matte: mengekstrak alpha presisi dari video green-screen BiRefNet A10G dan
 *   menerapkannya ke frame video asli 1080p (nol green spill, ketajaman penuh!).
 * - Mode On-Device ML Kit (`STREAM_MODE`): segmentasi lokal ~15ms/frame dengan temporal EMA smoothing
 *   sehingga stabil antar frame, bebas internet, dan tanpa batas durasi.
 */
class VideoForegroundCutoutSession(
    private val context: Context,
    private val cloudMatteFile: File? = null,
    private val cloudMatteDurationMs: Long = 10_000L,
) {
    private var cloudMatteReader: SequentialVideoFrameReader? = null
    private val segmenter by lazy {
        Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
                .build()
        )
    }

    private var prevAlpha: FloatArray? = null
    private var prevW = 0
    private var prevH = 0
    private var srcPixels: IntArray? = null
    private var outPixels: IntArray? = null
    private var greenPixels: IntArray? = null
    private var reusableOutBmp: Bitmap? = null
    private var reusableMaskInput: Bitmap? = null

    init {
        if (cloudMatteFile != null && cloudMatteFile.exists() && cloudMatteFile.length() > 2048L) {
            cloudMatteReader = SequentialVideoFrameReader(
                context = context,
                uri = Uri.fromFile(cloudMatteFile),
                durationMsHint = cloudMatteDurationMs.coerceAtLeast(1000L),
                maxSide = 480,
            )
        }
    }

    /**
     * Menghasilkan Bitmap foreground karakter (background transparan) untuk [sourceFrame] pada [timeSec].
     * Mengembalikan Bitmap reusable (aman dibaca langsung pada thread yang sama).
     */
    suspend fun extractForeground(sourceFrame: Bitmap, timeSec: Float): Bitmap? {
        if (sourceFrame.isRecycled || sourceFrame.width <= 0 || sourceFrame.height <= 0) return null
        val reader = cloudMatteReader
        if (reader != null) {
            val greenBmp = reader.readFrameDirectAtUs((timeSec * 1_000_000f).toLong())
            if (greenBmp != null && !greenBmp.isRecycled) {
                return applyGreenScreenMatteToSource(sourceFrame, greenBmp)
            }
        }
        return applyOnDeviceMlKitMatte(sourceFrame)
    }

    /**
     * Chroma-key halus dari output green-screen (#00FF00) BiRefNet, sambil mempertahankan
     * warna RGB asli dari [sourceFrame] 1080p agar nol green-fringe & ketajaman 100%.
     */
    private fun applyGreenScreenMatteToSource(sourceFrame: Bitmap, greenFrame: Bitmap): Bitmap {
        val w = sourceFrame.width
        val h = sourceFrame.height
        val n = w * h

        val sPix = ensureIntArray(srcPixels, n).also { srcPixels = it }
        val oPix = ensureIntArray(outPixels, n).also { outPixels = it }
        sourceFrame.getPixels(sPix, 0, w, 0, 0, w, h)

        val gw = greenFrame.width
        val gh = greenFrame.height
        val gPix = ensureIntArray(greenPixels, gw * gh).also { greenPixels = it }
        greenFrame.getPixels(gPix, 0, gw, 0, 0, gw, gh)

        val prev = if (prevAlpha != null && prevW == w && prevH == h) prevAlpha!! else FloatArray(n).also {
            prevAlpha = it; prevW = w; prevH = h
        }
        val hasPrev = (prevW == w && prevH == h && timeHasPrev)
        timeHasPrev = true

        val scaleX = gw.toFloat() / w.toFloat()
        val scaleY = gh.toFloat() / h.toFloat()

        for (y in 0 until h) {
            val gy = (y * scaleY).toInt().coerceIn(0, gh - 1)
            val gRow = gy * gw
            val row = y * w
            for (x in 0 until w) {
                val gx = (x * scaleX).toInt().coerceIn(0, gw - 1)
                val gc = gPix[gRow + gx]
                val gr = (gc shr 16) and 0xFF
                val gg = (gc shr 8) and 0xFF
                val gb = gc and 0xFF

                // Deteksi piksel hijau murni (#00FF00) dengan transisi feather halus di tepi
                val greenExcess = gg - max(gr, gb)
                val rawAlpha = when {
                    greenExcess >= 95 -> 0f
                    greenExcess <= 22 -> 1f
                    else -> {
                        val t = 1f - ((greenExcess - 22f) / 73f)
                        t * t * (3f - 2f * t)
                    }
                }
                val idx = row + x
                val smoothAlpha = if (hasPrev) rawAlpha * 0.78f + prev[idx] * 0.22f else rawAlpha
                prev[idx] = smoothAlpha
                val aInt = (smoothAlpha * 255f).roundToInt().coerceIn(0, 255)
                oPix[idx] = (aInt shl 24) or (sPix[idx] and 0x00FFFFFF)
            }
        }

        val outBmp = ensureReusableBitmap(reusableOutBmp, w, h).also { reusableOutBmp = it }
        outBmp.setPixels(oPix, 0, w, 0, 0, w, h)
        return outBmp
    }

    private var timeHasPrev = false

    private suspend fun applyOnDeviceMlKitMatte(sourceFrame: Bitmap): Bitmap? {
        val w = sourceFrame.width
        val h = sourceFrame.height
        val n = w * h

        // Jalankan ML Kit pada resolusi kerja ringan (~384px) agar hanya ~12-18ms/frame
        val maxWork = 384
        val longest = max(w, h)
        val scale = if (longest > maxWork) maxWork.toFloat() / longest.toFloat() else 1f
        val mw = max(64, (w * scale).roundToInt())
        val mh = max(64, (h * scale).roundToInt())

        val inputBmp = ensureReusableBitmap(reusableMaskInput, mw, mh).also { reusableMaskInput = it }
        Canvas(inputBmp).drawBitmap(
            sourceFrame,
            null,
            Rect(0, 0, mw, mh),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )

        val mask = try {
            suspendCancellableCoroutine<SegmentationMask> { cont ->
                segmenter.process(InputImage.fromBitmap(inputBmp, 0))
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.tag("VideoCutoutSession").w(t, "ML Kit video frame segmentation failed")
            return null
        }

        val maskW = mask.width
        val maskH = mask.height
        val buf = mask.buffer
        buf.rewind()
        val maskFloats = FloatArray(maskW * maskH)
        for (i in maskFloats.indices) {
            maskFloats[i] = buf.float
        }

        val sPix = ensureIntArray(srcPixels, n).also { srcPixels = it }
        val oPix = ensureIntArray(outPixels, n).also { outPixels = it }
        sourceFrame.getPixels(sPix, 0, w, 0, 0, w, h)

        val prev = if (prevAlpha != null && prevW == w && prevH == h) prevAlpha!! else FloatArray(n).also {
            prevAlpha = it; prevW = w; prevH = h; timeHasPrev = false
        }
        val blendPrev = timeHasPrev
        timeHasPrev = true

        // Upscale bilinear mask ke resolusi penuh + smoothstep edge + temporal EMA smoothing
        val sxRatio = (maskW - 1).coerceAtLeast(1).toFloat() / (w - 1).coerceAtLeast(1).toFloat()
        val syRatio = (maskH - 1).coerceAtLeast(1).toFloat() / (h - 1).coerceAtLeast(1).toFloat()

        for (y in 0 until h) {
            val fy = y * syRatio
            val y0 = fy.toInt().coerceIn(0, maskH - 1)
            val y1 = min(maskH - 1, y0 + 1)
            val ty = fy - y0
            val r0 = y0 * maskW
            val r1 = y1 * maskW
            val dstRow = y * w

            for (x in 0 until w) {
                val fx = x * sxRatio
                val x0 = fx.toInt().coerceIn(0, maskW - 1)
                val x1 = min(maskW - 1, x0 + 1)
                val tx = fx - x0

                val c00 = maskFloats[r0 + x0]
                val c10 = maskFloats[r0 + x1]
                val c01 = maskFloats[r1 + x0]
                val c11 = maskFloats[r1 + x1]
                val conf = (c00 * (1f - tx) + c10 * tx) * (1f - ty) + (c01 * (1f - tx) + c11 * tx) * ty

                // Smoothstep tajam di sekitar batas karakter (0.30..0.76) agar rambut & bahu halus
                val rawAlpha = when {
                    conf <= 0.30f -> 0f
                    conf >= 0.76f -> 1f
                    else -> {
                        val t = (conf - 0.30f) / 0.46f
                        t * t * (3f - 2f * t)
                    }
                }
                val idx = dstRow + x
                val smoothAlpha = if (blendPrev) rawAlpha * 0.72f + prev[idx] * 0.28f else rawAlpha
                prev[idx] = smoothAlpha

                val aInt = (smoothAlpha * 255f).roundToInt().coerceIn(0, 255)
                oPix[idx] = (aInt shl 24) or (sPix[idx] and 0x00FFFFFF)
            }
        }

        val outBmp = ensureReusableBitmap(reusableOutBmp, w, h).also { reusableOutBmp = it }
        outBmp.setPixels(oPix, 0, w, 0, 0, w, h)
        return outBmp
    }

    private fun ensureIntArray(existing: IntArray?, size: Int): IntArray =
        if (existing != null && existing.size == size) existing else IntArray(size)

    private fun ensureReusableBitmap(existing: Bitmap?, w: Int, h: Int): Bitmap {
        if (existing != null && !existing.isRecycled && existing.width == w && existing.height == h) {
            return existing
        }
        existing?.let { if (!it.isRecycled) try { it.recycle() } catch (_: Exception) {} }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    }

    fun release() {
        try { cloudMatteReader?.release() } catch (_: Exception) {}
        cloudMatteReader = null
        try { segmenter.close() } catch (_: Exception) {}
        reusableOutBmp?.let { if (!it.isRecycled) try { it.recycle() } catch (_: Exception) {} }
        reusableOutBmp = null
        reusableMaskInput?.let { if (!it.isRecycled) try { it.recycle() } catch (_: Exception) {} }
        reusableMaskInput = null
        prevAlpha = null
        srcPixels = null
        outPixels = null
        greenPixels = null
    }
}
