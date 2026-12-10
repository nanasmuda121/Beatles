/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.webtoon

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight persistent store for Webtoon bookmarks/favorites, recent reading history,
 * and per-episode completion markers.
 */
object WebtoonUserStore {
    private const val PREF_NAME = "Beatles_webtoon_store_v1"
    private const val KEY_BOOKMARKS = "bookmarks_json"
    private const val KEY_HISTORY = "history_json"
    private const val MAX_HISTORY = 80

    private val _bookmarks = MutableStateFlow<List<WebtoonBookmarkEntry>>(emptyList())
    val bookmarks: StateFlow<List<WebtoonBookmarkEntry>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow<List<WebtoonReadProgress>>(emptyList())
    val history: StateFlow<List<WebtoonReadProgress>> = _history.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            _bookmarks.value = decodeBookmarks(prefs.getString(KEY_BOOKMARKS, null))
            _history.value = decodeHistory(prefs.getString(KEY_HISTORY, null))
            initialized = true
        }
    }

    fun isBookmarked(titleNo: Long): Boolean = _bookmarks.value.any { it.titleNo == titleNo }

    fun toggleBookmark(context: Context, detail: WebtoonDetail): Boolean {
        ensureLoaded(context)
        val current = _bookmarks.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.titleNo == detail.titleNo }
        val nowBookmarked: Boolean
        if (existingIdx >= 0) {
            current.removeAt(existingIdx)
            nowBookmarked = false
        } else {
            current.add(
                0,
                WebtoonBookmarkEntry(
                    titleNo = detail.titleNo,
                    title = detail.title,
                    type = detail.type,
                    genre = detail.genre,
                    posterUrl = detail.posterUrl,
                    authorName = detail.authors.joinToString(", ") { it.name },
                    canonicalUrl = detail.canonicalUrl,
                    savedAtMillis = System.currentTimeMillis(),
                )
            )
            nowBookmarked = true
        }
        _bookmarks.value = current
        saveBookmarks(context, current)
        return nowBookmarked
    }

    fun toggleBookmarkSummary(context: Context, item: WebtoonSummary): Boolean {
        ensureLoaded(context)
        val current = _bookmarks.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.titleNo == item.titleNo }
        val nowBookmarked: Boolean
        if (existingIdx >= 0) {
            current.removeAt(existingIdx)
            nowBookmarked = false
        } else {
            current.add(
                0,
                WebtoonBookmarkEntry(
                    titleNo = item.titleNo,
                    title = item.title,
                    type = item.type,
                    genre = item.genre,
                    posterUrl = item.thumbnailUrl,
                    authorName = item.authorName.orEmpty(),
                    canonicalUrl = item.titleUrl,
                    savedAtMillis = System.currentTimeMillis(),
                )
            )
            nowBookmarked = true
        }
        _bookmarks.value = current
        saveBookmarks(context, current)
        return nowBookmarked
    }

    fun recordEpisodeRead(
        context: Context,
        titleNo: Long,
        title: String,
        type: WebtoonType,
        genre: String,
        posterUrl: String,
        canonicalUrl: String,
        episodeNo: Int,
        episodeTitle: String,
        viewerUrl: String,
    ) {
        ensureLoaded(context)
        val current = _history.value.toMutableList()
        val prevIdx = current.indexOfFirst { it.titleNo == titleNo }
        val mergedRead = if (prevIdx >= 0) {
            current[prevIdx].readEpisodeNos + episodeNo
        } else {
            setOf(episodeNo)
        }
        val prevPoster = if (prevIdx >= 0) current[prevIdx].posterUrl else ""
        val prevCanonical = if (prevIdx >= 0) current[prevIdx].canonicalUrl else ""
        val prevGenre = if (prevIdx >= 0) current[prevIdx].genre else ""
        if (prevIdx >= 0) current.removeAt(prevIdx)

        current.add(
            0,
            WebtoonReadProgress(
                titleNo = titleNo,
                title = title,
                type = type,
                genre = genre.ifBlank { prevGenre },
                posterUrl = posterUrl.ifBlank { prevPoster },
                canonicalUrl = canonicalUrl.ifBlank { prevCanonical },
                lastEpisodeNo = episodeNo,
                lastEpisodeTitle = episodeTitle,
                lastViewerUrl = viewerUrl,
                readEpisodeNos = mergedRead,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        val trimmed = current.take(MAX_HISTORY)
        _history.value = trimmed
        saveHistory(context, trimmed)
    }

    fun getProgress(titleNo: Long): WebtoonReadProgress? =
        _history.value.firstOrNull { it.titleNo == titleNo }

    fun removeHistoryItem(context: Context, titleNo: Long) {
        ensureLoaded(context)
        val next = _history.value.filterNot { it.titleNo == titleNo }
        _history.value = next
        saveHistory(context, next)
    }

    private fun saveBookmarks(context: Context, items: List<WebtoonBookmarkEntry>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("titleNo", item.titleNo)
                    put("title", item.title)
                    put("type", item.type.apiValue)
                    put("genre", item.genre)
                    put("posterUrl", item.posterUrl)
                    put("authorName", item.authorName)
                    put("canonicalUrl", item.canonicalUrl)
                    put("savedAtMillis", item.savedAtMillis)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BOOKMARKS, arr.toString())
            .apply()
    }

    private fun saveHistory(context: Context, items: List<WebtoonReadProgress>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("titleNo", item.titleNo)
                    put("title", item.title)
                    put("type", item.type.apiValue)
                    put("genre", item.genre)
                    put("posterUrl", item.posterUrl)
                    put("canonicalUrl", item.canonicalUrl)
                    put("lastEpisodeNo", item.lastEpisodeNo)
                    put("lastEpisodeTitle", item.lastEpisodeTitle)
                    put("lastViewerUrl", item.lastViewerUrl)
                    put("updatedAtMillis", item.updatedAtMillis)
                    put("readEpisodeNos", JSONArray(item.readEpisodeNos.sorted()))
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY, arr.toString())
            .apply()
    }

    private fun decodeBookmarks(raw: String?): List<WebtoonBookmarkEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val tNo = o.optLong("titleNo", 0L)
                    if (tNo <= 0L) continue
                    add(
                        WebtoonBookmarkEntry(
                            titleNo = tNo,
                            title = o.optString("title"),
                            type = WebtoonType.fromRaw(o.optString("type")),
                            genre = o.optString("genre"),
                            posterUrl = o.optString("posterUrl"),
                            authorName = o.optString("authorName"),
                            canonicalUrl = o.optString("canonicalUrl"),
                            savedAtMillis = o.optLong("savedAtMillis", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeHistory(raw: String?): List<WebtoonReadProgress> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val tNo = o.optLong("titleNo", 0L)
                    if (tNo <= 0L) continue
                    val epArr = o.optJSONArray("readEpisodeNos")
                    val set = HashSet<Int>()
                    if (epArr != null) {
                        for (j in 0 until epArr.length()) {
                            set.add(epArr.optInt(j))
                        }
                    }
                    val lastEp = o.optInt("lastEpisodeNo", 1)
                    set.add(lastEp)
                    add(
                        WebtoonReadProgress(
                            titleNo = tNo,
                            title = o.optString("title"),
                            type = WebtoonType.fromRaw(o.optString("type")),
                            genre = o.optString("genre"),
                            posterUrl = o.optString("posterUrl"),
                            canonicalUrl = o.optString("canonicalUrl"),
                            lastEpisodeNo = lastEp,
                            lastEpisodeTitle = o.optString("lastEpisodeTitle"),
                            lastViewerUrl = o.optString("lastViewerUrl"),
                            readEpisodeNos = set,
                            updatedAtMillis = o.optLong("updatedAtMillis", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
