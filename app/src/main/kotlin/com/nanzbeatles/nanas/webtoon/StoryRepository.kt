/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.webtoon

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

class StoryServerBlockedException(
    val server: StoryServer,
    override val message: String,
) : IOException(message)

/**
 * Multi-server repository routing Mode Baca across:
 * - Server 1 (primary series catalog)
 * - Server 2 (manga/manhwa/manhua catalog)
 * - Server 3 • Classic Comic (Cloudflare-gated external host: reported honestly without bypass)
 * - Server 4 (manga/manhwa catalog)
 */
@Singleton
class StoryRepository @Inject constructor(
    private val server1Repository: WebtoonRepository,
    @ApplicationContext private val context: Context,
) {
    private val episodeCache = ConcurrentHashMap<String, List<WebtoonEpisode>>()

    private val komikuClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", WebtoonRepository.MOBILE_UA)
                .header("Accept-Language", "id-ID,id;q=0.9,en;q=0.8")
                .header("Referer", "${KomikuParser.BASE_SITE_URL}/")
                .build()
            chain.proceed(req)
        }
        .build()

    private val komiknesiaClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", WebtoonRepository.MOBILE_UA)
                .header("Accept-Language", "id-ID,id;q=0.9,en;q=0.8")
                .header("Referer", "${KomiknesiaParser.BASE_SITE_URL}/")
                .build()
            chain.proceed(req)
        }
        .build()

    private suspend fun getText(client: OkHttpClient, url: String, serverLabel: String): String =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("Gagal terhubung ke $serverLabel (HTTP ${resp.code})")
                }
                resp.body.string()
            }
        }

    private fun server3BlockedError(): StoryServerBlockedException = StoryServerBlockedException(
        server = StoryServer.SERVER_3,
        message = "Server 3 • Classic Comic dilindungi tantangan verifikasi anti-bot Cloudflare (HTTP 403) " +
            "sehingga tidak dapat diambil otomatis. Silakan pilih Server 1, Server 2, atau Server 4.",
    )

    suspend fun fetchHomeFeed(server: StoryServer): Result<WebtoonHomeFeed> = when (server) {
        StoryServer.SERVER_1 -> server1Repository.fetchHomeFeed().map { feed ->
            feed.copy(server = StoryServer.SERVER_1)
        }
        StoryServer.SERVER_2 -> runCatching {
            coroutineScope {
                val popJob = async {
                    runCatching {
                        KomikuParser.parseListingHtml(
                            getText(komikuClient, "${KomikuParser.BASE_API_URL}/manga/?orderby=meta_value_num&paged=1", server.label)
                        )
                    }.getOrDefault(emptyList())
                }
                val latestJob = async {
                    runCatching {
                        KomikuParser.parseListingHtml(
                            getText(komikuClient, "${KomikuParser.BASE_API_URL}/manga/?orderby=date&paged=1", server.label)
                        )
                    }.getOrDefault(emptyList())
                }
                val manhwaJob = async {
                    runCatching {
                        KomikuParser.parseListingHtml(
                            getText(komikuClient, "${KomikuParser.BASE_API_URL}/manga/?orderby=meta_value_num&tipe=manhwa&paged=1", server.label)
                        )
                    }.getOrDefault(emptyList())
                }
                val manhuaJob = async {
                    runCatching {
                        KomikuParser.parseListingHtml(
                            getText(komikuClient, "${KomikuParser.BASE_API_URL}/manga/?orderby=meta_value_num&tipe=manhua&paged=1", server.label)
                        )
                    }.getOrDefault(emptyList())
                }
                val pop = popJob.await()
                val latest = latestJob.await()
                val manhwa = manhwaJob.await()
                val manhua = manhuaJob.await()
                WebtoonHomeFeed(
                    server = StoryServer.SERVER_2,
                    trendingPicks = pop.take(10),
                    todayOriginals = latest,
                    newReleases = manhwa,
                    canvasSpotlights = manhua,
                    hotUpdates = latest.take(12),
                )
            }
        }
        StoryServer.SERVER_3 -> Result.failure(server3BlockedError())
        StoryServer.SERVER_4 -> runCatching {
            coroutineScope {
                val latestJob = async {
                    runCatching {
                        KomiknesiaParser.parseListingHtml(
                            getText(komiknesiaClient, "${KomiknesiaParser.BASE_SITE_URL}/manga/?order=update", server.label)
                        )
                    }.getOrDefault(emptyList())
                }
                val popJob = async {
                    runCatching {
                        KomiknesiaParser.parseListingHtml(
                            getText(komiknesiaClient, "${KomiknesiaParser.BASE_SITE_URL}/manga/?order=popular", server.label)
                        )
                    }.getOrDefault(emptyList())
                }
                val manhwaJob = async {
                    runCatching {
                        KomiknesiaParser.parseListingHtml(
                            getText(komiknesiaClient, "${KomiknesiaParser.BASE_SITE_URL}/manga/?type=Manhwa&order=popular", server.label)
                        )
                    }.getOrDefault(emptyList())
                }
                val completedJob = async {
                    runCatching {
                        KomiknesiaParser.parseListingHtml(
                            getText(komiknesiaClient, "${KomiknesiaParser.BASE_SITE_URL}/manga/?status=completed&order=popular", server.label)
                        )
                    }.getOrDefault(emptyList())
                }
                val pop = popJob.await()
                val latest = latestJob.await()
                val manhwa = manhwaJob.await()
                val completed = completedJob.await()
                WebtoonHomeFeed(
                    server = StoryServer.SERVER_4,
                    trendingPicks = pop.take(10),
                    todayOriginals = latest,
                    newReleases = manhwa,
                    canvasSpotlights = completed,
                    hotUpdates = latest.take(12),
                )
            }
        }
    }

    suspend fun fetchServer2Catalog(
        category: String, // "POPULAR", "LATEST", "MANGA", "MANHWA", "MANHUA", "COLOR", "GENRE"
        genreSlug: String = "action",
        page: Int = 1,
    ): Result<List<WebtoonSummary>> = runCatching {
        val url = when (category) {
            "LATEST" -> "${KomikuParser.BASE_API_URL}/manga/?orderby=date&paged=$page"
            "MANGA" -> "${KomikuParser.BASE_API_URL}/manga/?orderby=meta_value_num&tipe=manga&paged=$page"
            "MANHWA" -> "${KomikuParser.BASE_API_URL}/manga/?orderby=meta_value_num&tipe=manhwa&paged=$page"
            "MANHUA" -> "${KomikuParser.BASE_API_URL}/manga/?orderby=meta_value_num&tipe=manhua&paged=$page"
            "COLOR" -> "${KomikuParser.BASE_API_URL}/manga/?other=berwarna&paged=$page"
            "GENRE" -> {
                val cleanSlug = genreSlug.ifBlank { "" }
                if (cleanSlug.isEmpty()) {
                    "${KomikuParser.BASE_API_URL}/manga/?orderby=meta_value_num&paged=$page"
                } else {
                    "${KomikuParser.BASE_API_URL}/manga/?orderby=meta_value_num&genre=${URLEncoder.encode(cleanSlug, "UTF-8")}&paged=$page"
                }
            }
            else -> "${KomikuParser.BASE_API_URL}/manga/?orderby=meta_value_num&paged=$page"
        }
        KomikuParser.parseListingHtml(getText(komikuClient, url, StoryServer.SERVER_2.label))
    }

    suspend fun fetchServer4Catalog(
        category: String, // "LATEST", "POPULAR", "MANGA", "MANHWA", "COMPLETED", "GENRE"
        genreSlug: String = "action",
        page: Int = 1,
    ): Result<List<WebtoonSummary>> = runCatching {
        val url = when (category) {
            "POPULAR" -> "${KomiknesiaParser.BASE_SITE_URL}/manga/page/$page/?order=popular"
            "MANGA" -> "${KomiknesiaParser.BASE_SITE_URL}/manga/page/$page/?type=Manga&order=popular"
            "MANHWA" -> "${KomiknesiaParser.BASE_SITE_URL}/manga/page/$page/?type=Manhwa&order=popular"
            "COMPLETED" -> "${KomiknesiaParser.BASE_SITE_URL}/manga/page/$page/?status=completed&order=popular"
            "GENRE" -> {
                val cleanSlug = genreSlug.ifBlank { "" }
                if (cleanSlug.isEmpty()) {
                    "${KomiknesiaParser.BASE_SITE_URL}/manga/page/$page/?order=popular"
                } else {
                    "${KomiknesiaParser.BASE_SITE_URL}/genres/${URLEncoder.encode(cleanSlug, "UTF-8")}/page/$page/"
                }
            }
            else -> "${KomiknesiaParser.BASE_SITE_URL}/manga/page/$page/?order=update"
        }
        KomiknesiaParser.parseListingHtml(getText(komiknesiaClient, url, StoryServer.SERVER_4.label))
    }

    // Server 1 passthroughs for Schedule / Ranking / Genre / Indie
    suspend fun fetchServer1ByWeekday(weekday: WebtoonWeekday, sortOrder: WebtoonSortOrder) =
        server1Repository.fetchOriginalsByWeekday(weekday, sortOrder)

    suspend fun fetchServer1Rankings(tab: WebtoonRankingTab) =
        server1Repository.fetchRankings(tab)

    suspend fun fetchServer1GenreTitles(genre: WebtoonGenre, sortOrder: WebtoonSortOrder, page: Int) =
        server1Repository.fetchGenreTitles(genre, sortOrder, page)

    suspend fun fetchServer1IndieTitles(genre: WebtoonGenre, sortOrder: WebtoonSortOrder, startIndex: Int, pageSize: Int) =
        server1Repository.fetchCanvasTitles(genre, sortOrder, startIndex, pageSize)

    suspend fun fetchTrendingSearches(server: StoryServer): Result<List<WebtoonSummary>> = when (server) {
        StoryServer.SERVER_1 -> server1Repository.fetchTrendingSearches()
        StoryServer.SERVER_2 -> fetchServer2Catalog("POPULAR", page = 1)
        StoryServer.SERVER_3 -> Result.failure(server3BlockedError())
        StoryServer.SERVER_4 -> fetchServer4Catalog("POPULAR", page = 1)
    }

    suspend fun fetchInstantSearch(server: StoryServer, keyword: String): Result<List<WebtoonSummary>> = when (server) {
        StoryServer.SERVER_1 -> server1Repository.fetchInstantSearch(keyword)
        StoryServer.SERVER_2 -> {
            val q = keyword.trim()
            if (q.length < 2) Result.success(emptyList())
            else runCatching {
                val enc = URLEncoder.encode(q, "UTF-8")
                KomikuParser.parseListingHtml(
                    getText(komikuClient, "${KomikuParser.BASE_API_URL}/manga/?s=$enc&paged=1", server.label)
                ).take(8)
            }
        }
        StoryServer.SERVER_3 -> Result.failure(server3BlockedError())
        StoryServer.SERVER_4 -> {
            val q = keyword.trim()
            if (q.length < 2) Result.success(emptyList())
            else runCatching {
                val enc = URLEncoder.encode(q, "UTF-8")
                KomiknesiaParser.parseListingHtml(
                    getText(komiknesiaClient, "${KomiknesiaParser.BASE_SITE_URL}/?s=$enc", server.label)
                ).take(8)
            }
        }
    }

    suspend fun searchComics(
        server: StoryServer,
        keyword: String,
        searchType: WebtoonSearchType = WebtoonSearchType.ALL,
        start: Int = 0,
    ): Result<WebtoonSearchResult> = when (server) {
        StoryServer.SERVER_1 -> server1Repository.searchComics(keyword, searchType, start).map {
            it.copy(server = StoryServer.SERVER_1)
        }
        StoryServer.SERVER_2 -> runCatching {
            val trimmed = keyword.trim()
            if (trimmed.isEmpty()) return@runCatching WebtoonSearchResult(keyword = trimmed, server = StoryServer.SERVER_2)
            val enc = URLEncoder.encode(trimmed, "UTF-8")
            val hits = KomikuParser.parseListingHtml(
                getText(komikuClient, "${KomikuParser.BASE_API_URL}/manga/?s=$enc&paged=1", server.label)
            )
            val primary = hits.filter { it.type != WebtoonType.CANVAS }
            val secondary = hits.filter { it.type == WebtoonType.CANVAS }
            WebtoonSearchResult(
                keyword = trimmed,
                originals = primary.ifEmpty { hits },
                originalsTotal = hits.size,
                canvas = secondary,
                canvasTotal = secondary.size,
                server = StoryServer.SERVER_2,
            )
        }
        StoryServer.SERVER_3 -> Result.failure(server3BlockedError())
        StoryServer.SERVER_4 -> runCatching {
            val trimmed = keyword.trim()
            if (trimmed.isEmpty()) return@runCatching WebtoonSearchResult(keyword = trimmed, server = StoryServer.SERVER_4)
            val enc = URLEncoder.encode(trimmed, "UTF-8")
            val hits = KomiknesiaParser.parseListingHtml(
                getText(komiknesiaClient, "${KomiknesiaParser.BASE_SITE_URL}/?s=$enc", server.label)
            )
            WebtoonSearchResult(
                keyword = trimmed,
                originals = hits,
                originalsTotal = hits.size,
                canvas = emptyList(),
                canvasTotal = 0,
                server = StoryServer.SERVER_4,
            )
        }
    }

    suspend fun fetchTitleDetail(
        server: StoryServer,
        titleNo: Long,
        type: WebtoonType,
        titleUrlHint: String? = null,
    ): Result<WebtoonDetail> = when (server) {
        StoryServer.SERVER_1 -> server1Repository.fetchTitleDetail(titleNo, type, titleUrlHint).map {
            it.copy(server = StoryServer.SERVER_1)
        }
        StoryServer.SERVER_2 -> runCatching {
            val url = titleUrlHint?.takeIf { it.isNotBlank() }?.let { KomikuParser.normalizeUrl(it) }
                ?: throw IOException("URL komik tidak tersedia untuk ${server.label}")
            val detail = KomikuParser.parseDetailHtml(getText(komikuClient, url, server.label), url)
                ?: throw IOException("Gagal membaca detail komik dari ${server.label}")
            episodeCache[storyIdentityKey(server, detail.titleNo, detail.canonicalUrl)] = detail.episodes
            detail
        }
        StoryServer.SERVER_3 -> Result.failure(server3BlockedError())
        StoryServer.SERVER_4 -> runCatching {
            val url = titleUrlHint?.takeIf { it.isNotBlank() }?.let { KomiknesiaParser.normalizeUrl(it) }
                ?: throw IOException("URL komik tidak tersedia untuk ${server.label}")
            val detail = KomiknesiaParser.parseDetailHtml(getText(komiknesiaClient, url, server.label), url)
                ?: throw IOException("Gagal membaca detail komik dari ${server.label}")
            episodeCache[storyIdentityKey(server, detail.titleNo, detail.canonicalUrl)] = detail.episodes
            detail
        }
    }

    suspend fun fetchEpisodes(
        server: StoryServer,
        titleNo: Long,
        canonicalUrl: String,
        type: WebtoonType,
        pageSize: Int = 40,
        cursor: Int? = null,
        lastEpisodeNoHint: Int = 1,
        newestFirst: Boolean = true,
        cachedEpisodesHint: List<WebtoonEpisode> = emptyList(),
    ): Result<WebtoonEpisodesPage> = when (server) {
        StoryServer.SERVER_1 -> server1Repository.fetchEpisodes(
            titleNo = titleNo,
            type = type,
            pageSize = pageSize,
            cursor = cursor,
            lastEpisodeNoHint = lastEpisodeNoHint,
            newestFirst = newestFirst,
        )
        StoryServer.SERVER_2, StoryServer.SERVER_4 -> runCatching {
            val cacheKey = storyIdentityKey(server, titleNo, canonicalUrl)
            var list = cachedEpisodesHint.ifEmpty { episodeCache[cacheKey].orEmpty() }
            if (list.isEmpty() && canonicalUrl.isNotBlank()) {
                val fetchedDetail = fetchTitleDetail(server, titleNo, type, canonicalUrl).getOrThrow()
                list = fetchedDetail.episodes
            }
            val ordered = if (newestFirst) list else list.asReversed()
            val offset = (cursor ?: 0).coerceAtLeast(0)
            val slice = ordered.drop(offset).take(pageSize)
            val next = offset + slice.size
            WebtoonEpisodesPage(
                episodes = slice,
                nextCursor = next,
                hasMore = next < ordered.size,
            )
        }
        StoryServer.SERVER_3 -> Result.failure(server3BlockedError())
    }

    suspend fun fetchEpisodeViewer(
        server: StoryServer,
        viewerUrl: String,
        titleNoHint: Long = 0L,
        episodeNoHint: Int = 1,
        typeHint: WebtoonType = WebtoonType.ORIGINALS,
    ): Result<WebtoonEpisodeViewerData> {
        // Offline-first playback whenever the episode has been downloaded
        StoryOfflineManager.findOfflineViewerData(
            context = context,
            server = server,
            titleNo = titleNoHint,
            episodeNo = episodeNoHint,
            viewerUrl = viewerUrl,
        )?.let { offlineData ->
            return Result.success(offlineData)
        }

        return when (server) {
            StoryServer.SERVER_1 -> server1Repository.fetchEpisodeViewer(
                viewerUrl = viewerUrl,
                titleNoHint = titleNoHint,
                episodeNoHint = episodeNoHint,
                typeHint = typeHint,
            ).map { it.copy(server = StoryServer.SERVER_1) }
            StoryServer.SERVER_2 -> runCatching {
                val url = KomikuParser.normalizeUrl(viewerUrl)
                KomikuParser.parseViewerHtml(
                    html = getText(komikuClient, url, server.label),
                    viewerUrl = url,
                    fallbackTitleNo = titleNoHint,
                    fallbackEpisodeNo = episodeNoHint,
                ) ?: throw IOException("Gagal memuat panel dari ${server.label}")
            }
            StoryServer.SERVER_3 -> Result.failure(server3BlockedError())
            StoryServer.SERVER_4 -> runCatching {
                val url = KomiknesiaParser.normalizeUrl(viewerUrl)
                KomiknesiaParser.parseViewerHtml(
                    html = getText(komiknesiaClient, url, server.label),
                    viewerUrl = url,
                    fallbackTitleNo = titleNoHint,
                    fallbackEpisodeNo = episodeNoHint,
                ) ?: throw IOException("Gagal memuat panel dari ${server.label}")
            }
        }
    }
}
