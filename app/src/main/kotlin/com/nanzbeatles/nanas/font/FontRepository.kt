package com.nanzbeatles.nanas.font

import android.content.Context
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.nanzbeatles.nanas.BuildConfig
import com.nanzbeatles.nanas.utils.AppLocaleManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class CatalogLoadResult(
    val items: List<FontsourceListItem>,
    val fromCache: Boolean,
    val updatedAtMs: Long,
    val isStaleFallback: Boolean = false,
    val googleFontsActive: Boolean = false,
    val errorKind: FontDownloadErrorKind? = null,
    val errorMessage: String? = null,
)

data class PreviewLoadResult(
    val file: File? = null,
    val typeface: Typeface? = null,
    val errorKind: FontDownloadErrorKind? = null,
    val errorMessage: String? = null,
)

data class EstimatedDownloadSize(
    val totalBytes: Long,
    val isExact: Boolean,
)

object FontRepository {
    private const val TAG = "FontRepository"
    private const val FONTSOURCE_LIST_URL = "https://api.fontsource.org/v1/fonts"
    private const val FONTSOURCE_DETAIL_URL = "https://api.fontsource.org/v1/fonts/%s"
    private const val GOOGLE_FONTS_LIST_URL =
        "https://www.googleapis.com/webfonts/v1/webfonts?sort=popularity&key=%s"

    private const val CATALOG_TTL_MS = 7L * 24L * 60L * 60L * 1000L // 7 days
    private const val DETAIL_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_PREVIEW_CACHE_BYTES = 15L * 1024L * 1024L
    private const val MAX_PREVIEW_FILES = 30
    const val CELLULAR_WARNING_THRESHOLD_BYTES = 5L * 1024L * 1024L // 5 MB

    val userAgentString: String =
        "BeatlesMusic/${BuildConfig.VERSION_NAME} (Android; +https://beatles-app.my.id)"

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", userAgentString)
                    .header("Accept", "application/json, */*")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    private fun cacheDir(context: Context): File =
        File(context.filesDir, "font_cache").apply { mkdirs() }

    private fun catalogCacheFile(context: Context): File =
        File(cacheDir(context), "fontsource_catalog_v1.json")

    private fun googlePopularityFile(context: Context): File =
        File(cacheDir(context), "google_popularity_v1.txt")

    private fun detailCacheFile(context: Context, fontId: String): File {
        val dir = File(cacheDir(context), "details").apply { mkdirs() }
        return File(dir, "${FontsourceParser.sanitizeFontId(fontId)}.json")
    }

    private fun previewCacheDir(context: Context): File =
        File(context.cacheDir, "font_previews").apply { mkdirs() }

    fun isGoogleFontsBackupActive(): Boolean =
        BuildConfig.GOOGLE_FONTS_API_KEY.isNotBlank()

    fun isMeteredConnection(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return cm.isActiveNetworkMetered
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    suspend fun getCatalog(
        context: Context,
        forceRefresh: Boolean = false,
    ): CatalogLoadResult = withContext(Dispatchers.IO) {
        val cacheFile = catalogCacheFile(context)
        val now = System.currentTimeMillis()
        val hasCache = cacheFile.exists() && cacheFile.length() > 16L
        val cacheAgeMs = if (hasCache) (now - cacheFile.lastModified()).coerceAtLeast(0L) else Long.MAX_VALUE
        val googleActive = isGoogleFontsBackupActive()

        if (!forceRefresh && hasCache && cacheAgeMs < CATALOG_TTL_MS) {
            val cachedItems = FontsourceParser.parseList(
                runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrDefault("")
            )
            if (cachedItems.isNotEmpty()) {
                val ranked = applyGooglePopularityRank(context, cachedItems)
                return@withContext CatalogLoadResult(
                    items = ranked,
                    fromCache = true,
                    updatedAtMs = cacheFile.lastModified(),
                    googleFontsActive = googleActive,
                )
            }
        }

        // Fetch fresh catalog from Fontsource
        try {
            val request = Request.Builder().url(FONTSOURCE_LIST_URL).get().build()
            val body = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw HttpStatusException(response.code, response.message)
                }
                response.body.string()
            }
            val parsed = FontsourceParser.parseList(body)
            if (parsed.isEmpty()) {
                throw IOException("Daftar font kosong dari server")
            }
            cacheFile.writeText(body, Charsets.UTF_8)

            // Optionally enrich popularity order if user configured GOOGLE_FONTS_API_KEY
            if (googleActive) {
                fetchAndStoreGooglePopularity(context)
            }

            val ranked = applyGooglePopularityRank(context, parsed)
            CatalogLoadResult(
                items = ranked,
                fromCache = false,
                updatedAtMs = System.currentTimeMillis(),
                googleFontsActive = googleActive,
            )
        } catch (t: Throwable) {
            Timber.tag(TAG).w(t, "Failed fetching Fontsource catalog")
            val (kind, msg) = classifyError(t)
            if (hasCache) {
                val cachedItems = FontsourceParser.parseList(
                    runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrDefault("")
                )
                if (cachedItems.isNotEmpty()) {
                    return@withContext CatalogLoadResult(
                        items = applyGooglePopularityRank(context, cachedItems),
                        fromCache = true,
                        updatedAtMs = cacheFile.lastModified(),
                        isStaleFallback = true,
                        googleFontsActive = googleActive,
                        errorKind = kind,
                        errorMessage = msg,
                    )
                }
            }
            CatalogLoadResult(
                items = emptyList(),
                fromCache = false,
                updatedAtMs = 0L,
                googleFontsActive = googleActive,
                errorKind = kind,
                errorMessage = msg,
            )
        }
    }

    private fun fetchAndStoreGooglePopularity(context: Context) {
        val key = BuildConfig.GOOGLE_FONTS_API_KEY.trim()
        if (key.isEmpty()) return
        runCatching {
            val req = Request.Builder()
                .url(String.format(Locale.US, GOOGLE_FONTS_LIST_URL, key))
                .get()
                .build()
            val json = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching
                resp.body.string()
            }
            val items = FontsourceParser.parseGoogleFontsList(json)
            if (items.isNotEmpty()) {
                val lines = items.mapIndexed { index, item ->
                    "${item.family.lowercase(Locale.US)}\t$index"
                }.joinToString("\n")
                googlePopularityFile(context).writeText(lines, Charsets.UTF_8)
            }
        }
    }

    private fun applyGooglePopularityRank(
        context: Context,
        items: List<FontsourceListItem>,
    ): List<FontsourceListItem> {
        val popFile = googlePopularityFile(context)
        if (!popFile.exists()) return items
        val map = runCatching {
            popFile.readLines(Charsets.UTF_8).mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size == 2) {
                    val rank = parts[1].toIntOrNull()
                    if (rank != null) parts[0] to rank else null
                } else null
            }.toMap()
        }.getOrDefault(emptyMap())
        if (map.isEmpty()) return items
        return items.map { item ->
            val rank = map[item.family.lowercase(Locale.US)] ?: Int.MAX_VALUE
            item.copy(popularityRank = rank)
        }
    }

    suspend fun getFontDetail(
        context: Context,
        fontId: String,
        forceRefresh: Boolean = false,
    ): Result<FontsourceDetailResponse> = withContext(Dispatchers.IO) {
        val safeId = FontsourceParser.sanitizeFontId(fontId)
        val cacheFile = detailCacheFile(context, safeId)
        val now = System.currentTimeMillis()
        if (!forceRefresh && cacheFile.exists() && (now - cacheFile.lastModified()) < DETAIL_TTL_MS) {
            val cached = FontsourceParser.parseDetail(
                runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrDefault("")
            )
            if (cached != null) return@withContext Result.success(cached)
        }

        try {
            val req = Request.Builder()
                .url(String.format(Locale.US, FONTSOURCE_DETAIL_URL, safeId))
                .get()
                .build()
            val body = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw HttpStatusException(resp.code, resp.message)
                }
                resp.body.string()
            }
            val parsed = FontsourceParser.parseDetail(body)
                ?: throw IOException("Respons detail font tidak valid")
            cacheFile.writeText(body, Charsets.UTF_8)
            Result.success(parsed)
        } catch (t: Throwable) {
            // Fall back to expired detail cache if present
            if (cacheFile.exists()) {
                val cached = FontsourceParser.parseDetail(
                    runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrDefault("")
                )
                if (cached != null) return@withContext Result.success(cached)
            }
            val (_, friendlyMsg) = classifyError(t)
            Result.failure(FontException(classifyError(t).first, friendlyMsg, t))
        }
    }

    suspend fun loadPreviewTypeface(
        context: Context,
        detail: FontsourceDetailResponse,
    ): PreviewLoadResult = withContext(Dispatchers.IO) {
        val previewVariant = FontsourceParser.selectPreviewTtfVariant(detail)
            ?: return@withContext PreviewLoadResult(
                errorKind = FontDownloadErrorKind.CORRUPT_FILE,
                errorMessage = AppLocaleManager.localized(
                    "No TTF preview variant is available for this font",
                    "Varian pratinjau TTF tidak tersedia untuk font ini",
                ),
            )

        val dir = previewCacheDir(context)
        val safeId = FontsourceParser.sanitizeFontId(detail.id)
        val cacheFile = File(dir, "$safeId-${previewVariant.targetFileName}")

        if (cacheFile.exists() && FontFileValidator.verifyFontFile(cacheFile)) {
            cacheFile.setLastModified(System.currentTimeMillis())
            val tf = runCatching { Typeface.createFromFile(cacheFile) }.getOrNull()
            if (tf != null) {
                return@withContext PreviewLoadResult(file = cacheFile, typeface = tf)
            }
        }

        // Delete stale/corrupt preview if present
        if (cacheFile.exists()) runCatching { cacheFile.delete() }

        val tempFile = File(dir, "${cacheFile.name}.tmp")
        try {
            val req = Request.Builder().url(previewVariant.ttfUrl).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw HttpStatusException(resp.code, resp.message)
                }
                resp.body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }

            if (!FontFileValidator.verifyFontFile(tempFile)) {
                runCatching { tempFile.delete() }
                return@withContext PreviewLoadResult(
                    errorKind = FontDownloadErrorKind.CORRUPT_FILE,
                    errorMessage = AppLocaleManager.localized(
                        "Preview font file was invalid or corrupted",
                        "File pratinjau font rusak atau bukan TTF valid",
                    ),
                )
            }

            if (cacheFile.exists()) cacheFile.delete()
            if (!tempFile.renameTo(cacheFile)) {
                tempFile.copyTo(cacheFile, overwrite = true)
                tempFile.delete()
            }
            cacheFile.setLastModified(System.currentTimeMillis())
            trimPreviewCacheLru(dir)

            val tf = Typeface.createFromFile(cacheFile)
            PreviewLoadResult(file = cacheFile, typeface = tf)
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            val (kind, msg) = classifyError(t)
            PreviewLoadResult(errorKind = kind, errorMessage = msg)
        }
    }

    private fun trimPreviewCacheLru(dir: File) {
        val files = dir.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") }
            ?.sortedBy { it.lastModified() }
            ?.toMutableList()
            ?: return

        var totalBytes = files.sumOf { it.length() }
        while ((files.size > MAX_PREVIEW_FILES || totalBytes > MAX_PREVIEW_CACHE_BYTES) && files.isNotEmpty()) {
            val oldest = files.removeAt(0)
            totalBytes -= oldest.length()
            runCatching { oldest.delete() }
        }
    }

    suspend fun estimateVariantsSize(
        variants: List<SelectedTtfVariant>,
    ): EstimatedDownloadSize = withContext(Dispatchers.IO) {
        if (variants.isEmpty()) return@withContext EstimatedDownloadSize(0L, isExact = true)
        val headClient = httpClient.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()

        var allKnown = true
        val sizes = coroutineScope {
            variants.take(12).map { variant ->
                async {
                    runCatching {
                        val req = Request.Builder().url(variant.ttfUrl).head().build()
                        headClient.newCall(req).execute().use { resp ->
                            resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
                        }
                    }.getOrNull()
                }
            }.awaitAll()
        }

        var sum = 0L
        for (idx in variants.indices) {
            val known = sizes.getOrNull(idx)
            if (known != null) {
                sum += known
            } else {
                allKnown = false
                sum += 120_000L // realistic average TTF subset weight size (~120 KB)
            }
        }
        EstimatedDownloadSize(totalBytes = sum, isExact = allKnown)
    }

    fun filterAndSortCatalog(
        items: List<FontsourceListItem>,
        query: String,
        category: String?,
        subset: String?,
        variableOnly: Boolean,
        downloadedOnly: Boolean,
        downloadedIds: Set<String>,
        sortOrder: FontSortOrder,
    ): List<FontsourceListItem> {
        val normalizedQuery = query.trim().lowercase(Locale.US)
        val filtered = items.asSequence()
            .filter { item ->
                if (category != null && !item.category.equals(category, ignoreCase = true)) {
                    return@filter false
                }
                if (subset != null && item.subsets.none { it.equals(subset, ignoreCase = true) }) {
                    return@filter false
                }
                if (variableOnly && !item.variable) {
                    return@filter false
                }
                if (downloadedOnly && item.id !in downloadedIds) {
                    return@filter false
                }
                if (normalizedQuery.isNotEmpty()) {
                    fuzzyMatches(item.family, item.id, normalizedQuery)
                } else {
                    true
                }
            }
            .toList()

        return when (sortOrder) {
            FontSortOrder.ALPHABETICAL -> filtered.sortedBy { it.family.lowercase(Locale.US) }
            FontSortOrder.NEWEST -> filtered.sortedWith(
                compareByDescending<FontsourceListItem> { it.lastModified }
                    .thenBy { it.family.lowercase(Locale.US) },
            )
            FontSortOrder.POPULAR -> filtered.sortedWith(
                compareBy<FontsourceListItem> { it.popularityRank }
                    .thenBy { it.family.lowercase(Locale.US) },
            )
        }
    }

    private fun fuzzyMatches(family: String, id: String, query: String): Boolean {
        val famLower = family.lowercase(Locale.US)
        val idLower = id.lowercase(Locale.US)
        if (famLower.contains(query) || idLower.contains(query)) return true

        // Token match for multi-word queries
        val tokens = query.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size > 1 && tokens.all { famLower.contains(it) || idLower.contains(it) }) {
            return true
        }

        // Subsequence fuzzy match (e.g. "ppns" matches "Poppins")
        if (query.length in 3..12 && !query.contains(' ')) {
            var qIdx = 0
            for (ch in famLower) {
                if (ch == query[qIdx]) {
                    qIdx++
                    if (qIdx == query.length) return true
                }
            }
        }
        return false
    }

    fun classifyError(t: Throwable?, explicitHttpCode: Int? = null): Pair<FontDownloadErrorKind, String> {
        if (t is FontException) return t.kind to t.message
        val code = explicitHttpCode ?: (t as? HttpStatusException)?.code
        if (code != null) {
            return when {
                code == 429 -> FontDownloadErrorKind.RATE_LIMITED to AppLocaleManager.localized(
                    "Rate limit reached (HTTP 429). Please wait a moment and retry.",
                    "Terlalu banyak permintaan (HTTP 429). Tunggu sebentar lalu coba lagi.",
                )
                code in 400..499 -> FontDownloadErrorKind.CLIENT_ERROR to AppLocaleManager.localized(
                    "Font file could not be accessed (HTTP $code).",
                    "File font tidak ditemukan atau ditolak server (HTTP $code).",
                )
                code >= 500 -> FontDownloadErrorKind.SERVER_ERROR to AppLocaleManager.localized(
                    "Font server is temporarily unavailable (HTTP $code).",
                    "Server font sedang bermasalah (HTTP $code). Coba lagi nanti.",
                )
                else -> FontDownloadErrorKind.IO_ERROR to "HTTP $code"
            }
        }

        return when (t) {
            is UnknownHostException -> FontDownloadErrorKind.OFFLINE to AppLocaleManager.localized(
                "No internet connection. Please check your network and retry.",
                "Tidak ada koneksi internet. Periksa jaringan lalu coba lagi.",
            )
            is SocketTimeoutException -> FontDownloadErrorKind.TIMEOUT to AppLocaleManager.localized(
                "Connection timed out while contacting the font server.",
                "Waktu koneksi habis saat menghubungi server font.",
            )
            is IOException -> FontDownloadErrorKind.IO_ERROR to AppLocaleManager.localized(
                "Network or storage error: ${t.localizedMessage ?: "unknown"}",
                "Gangguan jaringan/penyimpanan: ${t.localizedMessage ?: "tidak diketahui"}",
            )
            else -> FontDownloadErrorKind.IO_ERROR to (
                t?.localizedMessage ?: AppLocaleManager.localized(
                    "Failed to load font.",
                    "Gagal memuat font.",
                )
                )
        }
    }
}

class HttpStatusException(val code: Int, message: String?) : IOException("HTTP $code: $message")

class FontException(
    val kind: FontDownloadErrorKind,
    override val message: String,
    cause: Throwable? = null,
) : IOException(message, cause)
