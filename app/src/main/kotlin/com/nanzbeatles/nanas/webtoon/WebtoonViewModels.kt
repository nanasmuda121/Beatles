/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.webtoon

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StoryHomeUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val feed: WebtoonHomeFeed = WebtoonHomeFeed(),
)

@HiltViewModel
class StoryHomeViewModel @Inject constructor(
    private val repository: WebtoonRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StoryHomeUiState())
    val uiState: StateFlow<StoryHomeUiState> = _uiState.asStateFlow()

    val recentHistory: StateFlow<List<WebtoonReadProgress>> = WebtoonUserStore.history

    init {
        WebtoonUserStore.ensureLoaded(context)
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.fetchHomeFeed()
                .onSuccess { feed ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = if (feed.trendingPicks.isEmpty() && feed.todayOriginals.isEmpty()) {
                                "Tidak dapat memuat daftar komik dari Webtoon ID"
                            } else {
                                null
                            },
                            feed = feed,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Gagal menghubungkan ke m.webtoons.com/id/",
                        )
                    }
                }
        }
    }
}

enum class StoryExploreSection {
    DAILY,
    RANKING,
    GENRE,
    CANVAS,
}

data class StoryExploreUiState(
    val section: StoryExploreSection = StoryExploreSection.DAILY,
    val selectedWeekday: WebtoonWeekday = WebtoonRepository.currentWeekdayId(),
    val selectedRankingTab: WebtoonRankingTab = WebtoonRankingTab.TRENDING,
    val selectedOriginalsGenre: WebtoonGenre = WebtoonGenre.ACTION,
    val selectedCanvasGenre: WebtoonGenre = WebtoonGenre.ALL,
    val sortOrder: WebtoonSortOrder = WebtoonSortOrder.POPULARITY,
    val items: List<WebtoonSummary> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    val nextPageOrOffset: Int = 1,
    val errorMessage: String? = null,
)

@HiltViewModel
class StoryExploreViewModel @Inject constructor(
    private val repository: WebtoonRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StoryExploreUiState())
    val uiState: StateFlow<StoryExploreUiState> = _uiState.asStateFlow()
    private var fetchJob: Job? = null

    init {
        reload()
    }

    fun selectSection(section: StoryExploreSection) {
        if (_uiState.value.section == section) return
        val adjustedSort = if (section == StoryExploreSection.CANVAS && !_uiState.value.sortOrder.canvasSupported) {
            WebtoonSortOrder.POPULARITY
        } else {
            _uiState.value.sortOrder
        }
        _uiState.update { it.copy(section = section, sortOrder = adjustedSort) }
        reload()
    }

    fun selectWeekday(day: WebtoonWeekday) {
        _uiState.update { it.copy(section = StoryExploreSection.DAILY, selectedWeekday = day) }
        reload()
    }

    fun selectRankingTab(tab: WebtoonRankingTab) {
        _uiState.update { it.copy(section = StoryExploreSection.RANKING, selectedRankingTab = tab) }
        reload()
    }

    fun selectOriginalsGenre(genre: WebtoonGenre) {
        _uiState.update { it.copy(section = StoryExploreSection.GENRE, selectedOriginalsGenre = genre) }
        reload()
    }

    fun selectCanvasGenre(genre: WebtoonGenre) {
        _uiState.update { it.copy(section = StoryExploreSection.CANVAS, selectedCanvasGenre = genre) }
        reload()
    }

    fun selectSortOrder(sort: WebtoonSortOrder) {
        _uiState.update { it.copy(sortOrder = sort) }
        reload()
    }

    fun reload() {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            val s = _uiState.value
            _uiState.update { it.copy(isLoading = true, errorMessage = null, items = emptyList(), canLoadMore = false) }
            val result = when (s.section) {
                StoryExploreSection.DAILY -> repository.fetchOriginalsByWeekday(s.selectedWeekday, s.sortOrder)
                StoryExploreSection.RANKING -> repository.fetchRankings(s.selectedRankingTab)
                StoryExploreSection.GENRE -> repository.fetchGenreTitles(s.selectedOriginalsGenre, s.sortOrder, page = 1)
                StoryExploreSection.CANVAS -> repository.fetchCanvasTitles(s.selectedCanvasGenre, s.sortOrder, startIndex = 0, pageSize = 24)
            }
            result.onSuccess { list ->
                val hasMore = when (s.section) {
                    StoryExploreSection.GENRE -> list.size >= 12
                    StoryExploreSection.CANVAS -> list.size >= 24
                    else -> false
                }
                val nextCursor = when (s.section) {
                    StoryExploreSection.GENRE -> 2
                    StoryExploreSection.CANVAS -> list.size
                    else -> 1
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        items = list,
                        canLoadMore = hasMore,
                        nextPageOrOffset = nextCursor,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Gagal memuat daftar")
                }
            }
        }
    }

    fun loadMore() {
        val s = _uiState.value
        if (s.isLoading || s.isLoadingMore || !s.canLoadMore) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            val result = when (s.section) {
                StoryExploreSection.GENRE -> repository.fetchGenreTitles(
                    s.selectedOriginalsGenre,
                    s.sortOrder,
                    page = s.nextPageOrOffset,
                )
                StoryExploreSection.CANVAS -> repository.fetchCanvasTitles(
                    s.selectedCanvasGenre,
                    s.sortOrder,
                    startIndex = s.nextPageOrOffset,
                    pageSize = 24,
                )
                else -> Result.success(emptyList())
            }
            result.onSuccess { nextBatch ->
                val merged = (s.items + nextBatch).distinctBy { it.titleNo }
                val hasMore = when (s.section) {
                    StoryExploreSection.GENRE -> nextBatch.size >= 12
                    StoryExploreSection.CANVAS -> nextBatch.size >= 24
                    else -> false
                }
                val nextCursor = when (s.section) {
                    StoryExploreSection.GENRE -> s.nextPageOrOffset + 1
                    StoryExploreSection.CANVAS -> s.nextPageOrOffset + nextBatch.size
                    else -> 1
                }
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        items = merged,
                        canLoadMore = hasMore && nextBatch.isNotEmpty(),
                        nextPageOrOffset = nextCursor,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }
}

data class StorySearchUiState(
    val query: String = "",
    val searchType: WebtoonSearchType = WebtoonSearchType.ALL,
    val trending: List<WebtoonSummary> = emptyList(),
    val instantSuggestions: List<WebtoonSummary> = emptyList(),
    val searchResult: WebtoonSearchResult? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class StorySearchViewModel @Inject constructor(
    private val repository: WebtoonRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StorySearchUiState())
    val uiState: StateFlow<StorySearchUiState> = _uiState.asStateFlow()
    private var instantJob: Job? = null
    private var searchJob: Job? = null

    init {
        loadTrending()
    }

    fun loadTrending() {
        viewModelScope.launch {
            repository.fetchTrendingSearches().onSuccess { list ->
                _uiState.update { it.copy(trending = list) }
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        instantJob?.cancel()
        if (newQuery.isBlank()) {
            _uiState.update { it.copy(instantSuggestions = emptyList(), searchResult = null, errorMessage = null) }
            return
        }
        instantJob = viewModelScope.launch {
            delay(250L)
            repository.fetchInstantSearch(newQuery).onSuccess { hits ->
                _uiState.update { it.copy(instantSuggestions = hits) }
            }
        }
    }

    fun setSearchType(type: WebtoonSearchType) {
        _uiState.update { it.copy(searchType = type) }
        if (_uiState.value.query.isNotBlank()) {
            submitSearch()
        }
    }

    fun submitSearch(explicitQuery: String? = null) {
        val q = (explicitQuery ?: _uiState.value.query).trim()
        if (q.isEmpty()) return
        _uiState.update { it.copy(query = q, isLoading = true, errorMessage = null) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            repository.searchComics(q, _uiState.value.searchType, start = 0)
                .onSuccess { res ->
                    _uiState.update { it.copy(isLoading = false, searchResult = res, instantSuggestions = emptyList()) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Pencarian gagal") }
                }
        }
    }
}

data class StoryDetailUiState(
    val isLoading: Boolean = true,
    val detail: WebtoonDetail? = null,
    val episodes: List<WebtoonEpisode> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val hasMoreEpisodes: Boolean = false,
    val nextEpisodeCursor: Int = 0,
    val newestFirst: Boolean = true,
    val isBookmarked: Boolean = false,
    val progress: WebtoonReadProgress? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class StoryDetailViewModel @Inject constructor(
    private val repository: WebtoonRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StoryDetailUiState())
    val uiState: StateFlow<StoryDetailUiState> = _uiState.asStateFlow()

    private var boundTitleNo: Long = -1L
    private var boundType: WebtoonType = WebtoonType.ORIGINALS
    private var boundUrlHint: String? = null

    init {
        WebtoonUserStore.ensureLoaded(context)
        viewModelScope.launch {
            WebtoonUserStore.history.collect {
                if (boundTitleNo > 0L) {
                    _uiState.update { it.copy(progress = WebtoonUserStore.getProgress(boundTitleNo)) }
                }
            }
        }
    }

    fun load(titleNo: Long, type: WebtoonType, urlHint: String?) {
        if (boundTitleNo == titleNo && _uiState.value.detail != null) {
            _uiState.update {
                it.copy(
                    isBookmarked = WebtoonUserStore.isBookmarked(titleNo),
                    progress = WebtoonUserStore.getProgress(titleNo),
                )
            }
            return
        }
        boundTitleNo = titleNo
        boundType = type
        boundUrlHint = urlHint
        reload()
    }

    fun reload() {
        val tNo = boundTitleNo
        if (tNo <= 0L) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    isBookmarked = WebtoonUserStore.isBookmarked(tNo),
                    progress = WebtoonUserStore.getProgress(tNo),
                )
            }
            repository.fetchTitleDetail(tNo, boundType, boundUrlHint)
                .onSuccess { detail ->
                    _uiState.update { it.copy(isLoading = false, detail = detail) }
                    loadEpisodes(reset = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Gagal memuat detail komik")
                    }
                }
        }
    }

    fun toggleSortOrder() {
        val next = !_uiState.value.newestFirst
        _uiState.update { it.copy(newestFirst = next, episodes = emptyList(), nextEpisodeCursor = 0) }
        loadEpisodes(reset = true)
    }

    fun toggleBookmark() {
        val d = _uiState.value.detail ?: return
        val active = WebtoonUserStore.toggleBookmark(context, d)
        _uiState.update { it.copy(isBookmarked = active) }
    }

    fun loadEpisodes(reset: Boolean = false) {
        val d = _uiState.value.detail ?: return
        val s = _uiState.value
        if (s.isLoadingEpisodes) return
        if (!reset && !s.hasMoreEpisodes) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingEpisodes = true) }
            val cursor = if (reset) null else s.nextEpisodeCursor
            val lastHint = d.lastEpisodeNo.coerceAtLeast(d.totalEpisodeCount).coerceAtLeast(1)
            repository.fetchEpisodes(
                titleNo = d.titleNo,
                type = d.type,
                pageSize = 40,
                cursor = cursor,
                lastEpisodeNoHint = lastHint,
                newestFirst = s.newestFirst,
            ).onSuccess { page ->
                val merged = if (reset) page.episodes else (s.episodes + page.episodes).distinctBy { it.episodeNo }
                _uiState.update {
                    it.copy(
                        isLoadingEpisodes = false,
                        episodes = merged,
                        nextEpisodeCursor = page.nextCursor,
                        hasMoreEpisodes = page.hasMore,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingEpisodes = false) }
            }
        }
    }
}

data class StoryViewerUiState(
    val isLoading: Boolean = true,
    val viewerData: WebtoonEpisodeViewerData? = null,
    val quickEpisodes: List<WebtoonEpisode> = emptyList(),
    val isBookmarked: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class StoryViewerViewModel @Inject constructor(
    private val repository: WebtoonRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StoryViewerUiState())
    val uiState: StateFlow<StoryViewerUiState> = _uiState.asStateFlow()

    private var activeUrl: String = ""
    private var posterHint: String = ""

    init {
        WebtoonUserStore.ensureLoaded(context)
    }

    fun openEpisode(
        viewerUrl: String,
        titleNoHint: Long,
        episodeNoHint: Int,
        typeHint: WebtoonType,
        posterUrlHint: String = "",
    ) {
        val normalized = WebtoonParser.normalizeWebUrl(viewerUrl)
        if (normalized.isBlank() || (normalized == activeUrl && _uiState.value.viewerData != null)) return
        activeUrl = normalized
        if (posterUrlHint.isNotBlank()) posterHint = posterUrlHint

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.fetchEpisodeViewer(normalized, titleNoHint, episodeNoHint, typeHint)
                .onSuccess { data ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            viewerData = data,
                            isBookmarked = WebtoonUserStore.isBookmarked(data.titleNo),
                        )
                    }
                    WebtoonUserStore.recordEpisodeRead(
                        context = context,
                        titleNo = data.titleNo,
                        title = data.titleName,
                        type = data.type,
                        genre = data.genreName,
                        posterUrl = posterHint,
                        canonicalUrl = data.canonicalTitleUrl,
                        episodeNo = data.episodeNo,
                        episodeTitle = data.episodeTitle,
                        viewerUrl = normalized,
                    )
                    loadQuickEpisodesIfNeeded(data)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Gagal memuat panel episode")
                    }
                }
        }
    }

    fun retry(titleNoHint: Long, episodeNoHint: Int, typeHint: WebtoonType) {
        val urlToRetry = activeUrl
        activeUrl = ""
        openEpisode(urlToRetry, titleNoHint, episodeNoHint, typeHint, posterHint)
    }

    private fun loadQuickEpisodesIfNeeded(data: WebtoonEpisodeViewerData) {
        if (_uiState.value.quickEpisodes.any { it.episodeNo == data.episodeNo }) return
        viewModelScope.launch {
            repository.fetchEpisodes(
                titleNo = data.titleNo,
                type = data.type,
                pageSize = 60,
                cursor = (data.episodeNo - 30).coerceAtLeast(0),
                lastEpisodeNoHint = data.episodeNo + 30,
                newestFirst = false,
            ).onSuccess { page ->
                _uiState.update { it.copy(quickEpisodes = page.episodes) }
            }
        }
    }
}

@HiltViewModel
class StoryLibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val bookmarks: StateFlow<List<WebtoonBookmarkEntry>> = WebtoonUserStore.bookmarks
    val history: StateFlow<List<WebtoonReadProgress>> = WebtoonUserStore.history

    init {
        WebtoonUserStore.ensureLoaded(context)
    }

    fun removeHistory(titleNo: Long) {
        WebtoonUserStore.removeHistoryItem(context, titleNo)
    }
}
