/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.movie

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

data class MovieHomeUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val feed: MovieHomeFeed = MovieHomeFeed(),
    val selectedFilter: MovieContentFilter = MovieContentFilter.ALL,
)

@HiltViewModel
class MovieHomeViewModel @Inject constructor(
    private val repository: MovieRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MovieHomeUiState())
    val uiState: StateFlow<MovieHomeUiState> = _uiState.asStateFlow()

    val history: StateFlow<List<MovieWatchHistoryItem>> = MovieUserStore.history
    val watchlist: StateFlow<List<MovieWatchlistItem>> = MovieUserStore.watchlist

    private var fetchJob: Job? = null

    init {
        MovieUserStore.ensureLoaded(context)
        refresh(forceRefresh = false)
    }

    fun selectFilter(filter: MovieContentFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun toggleWatchlist(item: MovieItem): Boolean = MovieUserStore.toggleWatchlist(context, item)

    fun removeHistory(detailPath: String) = MovieUserStore.removeHistoryItem(context, detailPath)

    fun refresh(forceRefresh: Boolean = true) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getHomeFeed(forceRefresh = forceRefresh)
                .onSuccess { feed ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = if (feed.heroItems.isEmpty() && feed.categories.isEmpty()) {
                                "Katalog film belum tersedia saat ini."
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
                            errorMessage = err.message ?: "Gagal memuat katalog Movie.",
                        )
                    }
                }
        }
    }
}

data class MovieExploreUiState(
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val selectedFilter: MovieContentFilter = MovieContentFilter.ALL,
    val trendingItems: List<MovieItem> = emptyList(),
    val shortDramaItems: List<MovieItem> = emptyList(),
    val currentPage: Int = 1,
    val canLoadMore: Boolean = true,
)

@HiltViewModel
class MovieExploreViewModel @Inject constructor(
    private val repository: MovieRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MovieExploreUiState())
    val uiState: StateFlow<MovieExploreUiState> = _uiState.asStateFlow()

    val watchlist: StateFlow<List<MovieWatchlistItem>> = MovieUserStore.watchlist

    private var loadJob: Job? = null

    init {
        MovieUserStore.ensureLoaded(context)
        refresh()
    }

    fun selectFilter(filter: MovieContentFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun toggleWatchlist(item: MovieItem): Boolean = MovieUserStore.toggleWatchlist(context, item)

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, currentPage = 1) }
            val trendingResult = repository.getTrending(page = 1, perPage = 24)
            val shortsResult = repository.getShortDramas()
            val trending = trendingResult.getOrDefault(emptyList())
            val shorts = shortsResult.getOrDefault(emptyList())

            val err = if (trending.isEmpty() && shorts.isEmpty()) {
                trendingResult.exceptionOrNull()?.message ?: "Gagal memuat daftar trending."
            } else {
                null
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = err,
                    trendingItems = trending,
                    shortDramaItems = shorts,
                    currentPage = 1,
                    canLoadMore = trending.size >= 18,
                )
            }
        }
    }

    fun loadMore() {
        val cur = _uiState.value
        if (cur.isLoading || cur.isLoadingMore || !cur.canLoadMore) return
        if (cur.selectedFilter == MovieContentFilter.SHORT_DRAMA) return

        val nextPage = cur.currentPage + 1
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            repository.getTrending(page = nextPage, perPage = 24)
                .onSuccess { more ->
                    val existingKeys = _uiState.value.trendingItems.map { it.detailPath }.toHashSet()
                    val filteredNew = more.filter { it.detailPath !in existingKeys }
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            trendingItems = it.trendingItems + filteredNew,
                            currentPage = nextPage,
                            canLoadMore = filteredNew.isNotEmpty() && more.size >= 16,
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingMore = false, canLoadMore = false) }
                }
        }
    }
}

data class MovieSearchUiState(
    val query: String = "",
    val selectedFilter: MovieContentFilter = MovieContentFilter.ALL,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val results: List<MovieItem> = emptyList(),
    val suggestions: List<MovieItem> = emptyList(),
    val isShowingSuggestions: Boolean = true,
)

@HiltViewModel
class MovieSearchViewModel @Inject constructor(
    private val repository: MovieRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MovieSearchUiState())
    val uiState: StateFlow<MovieSearchUiState> = _uiState.asStateFlow()

    val searchHistory: StateFlow<List<String>> = MovieUserStore.searchHistory
    val watchlist: StateFlow<List<MovieWatchlistItem>> = MovieUserStore.watchlist

    private var searchJob: Job? = null

    init {
        MovieUserStore.ensureLoaded(context)
        loadSuggestions()
    }

    private fun loadSuggestions() {
        viewModelScope.launch {
            val trending = repository.getTrending(page = 1, perPage = 18).getOrDefault(emptyList())
            val shorts = repository.getShortDramas().getOrDefault(emptyList())
            val combined = (trending + shorts).distinctBy { it.detailPath }
            _uiState.update {
                if (it.query.isBlank() && it.selectedFilter != MovieContentFilter.SHORT_DRAMA) {
                    it.copy(suggestions = combined)
                } else {
                    it.copy(suggestions = combined)
                }
            }
        }
    }

    fun updateQuery(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        val filter = _uiState.value.selectedFilter
        if (newQuery.isBlank() && filter != MovieContentFilter.SHORT_DRAMA) {
            searchJob?.cancel()
            _uiState.update {
                it.copy(isLoading = false, errorMessage = null, results = emptyList(), isShowingSuggestions = true)
            }
            return
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(380L)
            executeSearch(newQuery, filter, saveQuery = false)
        }
    }

    fun selectFilter(filter: MovieContentFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
        val q = _uiState.value.query
        if (q.isNotBlank() || filter == MovieContentFilter.SHORT_DRAMA) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch {
                executeSearch(q, filter, saveQuery = false)
            }
        } else {
            _uiState.update { it.copy(isShowingSuggestions = true, results = emptyList(), errorMessage = null) }
        }
    }

    fun submitSearch(queryOverride: String? = null) {
        val q = (queryOverride ?: _uiState.value.query).trim()
        val filter = _uiState.value.selectedFilter
        _uiState.update { it.copy(query = q) }
        if (q.isNotBlank()) {
            MovieUserStore.addSearchQuery(context, q)
        }
        if (q.isBlank() && filter != MovieContentFilter.SHORT_DRAMA) {
            _uiState.update { it.copy(isShowingSuggestions = true, results = emptyList(), errorMessage = null) }
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(q, filter, saveQuery = q.isNotBlank())
        }
    }

    private suspend fun executeSearch(query: String, filter: MovieContentFilter, saveQuery: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, isShowingSuggestions = false) }
        if (saveQuery && query.isNotBlank()) {
            MovieUserStore.addSearchQuery(context, query)
        }
        repository.search(
            keyword = query,
            page = 1,
            perPage = 24,
            subjectType = filter.subjectType,
        ).onSuccess { list ->
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = null,
                    results = list,
                    isShowingSuggestions = false,
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = err.message ?: "Pencarian gagal.",
                    results = emptyList(),
                    isShowingSuggestions = false,
                )
            }
        }
    }

    fun removeSearchHistory(q: String) = MovieUserStore.removeSearchQuery(context, q)
    fun clearSearchHistory() = MovieUserStore.clearSearchHistory(context)
    fun toggleWatchlist(item: MovieItem): Boolean = MovieUserStore.toggleWatchlist(context, item)
}

@HiltViewModel
class MovieLibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val watchlist: StateFlow<List<MovieWatchlistItem>> = MovieUserStore.watchlist
    val history: StateFlow<List<MovieWatchHistoryItem>> = MovieUserStore.history

    init {
        MovieUserStore.ensureLoaded(context)
        viewModelScope.launch {
            MovieUserStore.watchlist.collect {
                val clean = _uiState.value.activeDetailPath
                if (clean.isNotEmpty()) refreshLocalFlags(clean)
            }
        }
        viewModelScope.launch {
            MovieUserStore.history.collect {
                val clean = _uiState.value.activeDetailPath
                if (clean.isNotEmpty()) refreshLocalFlags(clean)
            }
        }
    }

    fun removeFromWatchlist(detailPath: String) = MovieUserStore.removeFromWatchlist(context, detailPath)
    fun removeHistoryItem(detailPath: String) = MovieUserStore.removeHistoryItem(context, detailPath)
    fun clearHistory() = MovieUserStore.clearHistory(context)
}

data class MovieDetailUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val detail: MovieDetail? = null,
    val selectedSeason: Int = 1,
    val inWatchlist: Boolean = false,
    val resumeItem: MovieWatchHistoryItem? = null,
    val activeDetailPath: String = "",
)

@HiltViewModel
class MovieDetailViewModel @Inject constructor(
    private val repository: MovieRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MovieDetailUiState())
    val uiState: StateFlow<MovieDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        MovieUserStore.ensureLoaded(context)
        viewModelScope.launch {
            MovieUserStore.watchlist.collect {
                val clean = _uiState.value.activeDetailPath
                if (clean.isNotEmpty()) refreshLocalFlags(clean)
            }
        }
        viewModelScope.launch {
            MovieUserStore.history.collect {
                val clean = _uiState.value.activeDetailPath
                if (clean.isNotEmpty()) refreshLocalFlags(clean)
            }
        }
    }

    fun load(detailPath: String, forceRefresh: Boolean = false) {
        val clean = detailPath.trim().removePrefix("/").substringAfterLast("/")
        if (!forceRefresh && _uiState.value.activeDetailPath == clean && _uiState.value.detail != null) {
            refreshLocalFlags(clean)
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    activeDetailPath = clean,
                    inWatchlist = MovieUserStore.isInWatchlist(clean),
                    resumeItem = MovieUserStore.getResumeItem(clean),
                )
            }
            repository.getDetail(clean, forceRefresh = forceRefresh)
                .onSuccess { d ->
                    val resume = MovieUserStore.getResumeItem(clean)
                    val initialSeason = resume?.season?.takeIf { se ->
                        d.seasons.any { it.seasonNumber == se }
                    } ?: d.seasons.firstOrNull()?.seasonNumber ?: 1

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = null,
                            detail = d,
                            selectedSeason = initialSeason,
                            inWatchlist = MovieUserStore.isInWatchlist(d.detailPath),
                            resumeItem = resume,
                            activeDetailPath = d.detailPath,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Gagal memuat detail film.",
                        )
                    }
                }
        }
    }

    fun refreshLocalFlags(detailPath: String) {
        _uiState.update {
            it.copy(
                inWatchlist = MovieUserStore.isInWatchlist(detailPath),
                resumeItem = MovieUserStore.getResumeItem(detailPath),
            )
        }
    }

    fun selectSeason(seasonNumber: Int) {
        _uiState.update { it.copy(selectedSeason = seasonNumber) }
    }

    fun toggleWatchlist() {
        val d = _uiState.value.detail ?: return
        val saved = MovieUserStore.toggleWatchlist(context, d.toSummary())
        _uiState.update { it.copy(inWatchlist = saved) }
    }
}

data class MoviePlayerUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val detail: MovieDetail? = null,
    val streamResult: MovieStreamResult? = null,
    val currentSeason: Int = 0,
    val currentEpisode: Int = 0,
    val selectedStream: MovieStream? = null,
    val selectedSubtitle: MovieSubtitle? = null,
    val subtitlesDisabled: Boolean = false,
    val inWatchlist: Boolean = false,
    val resumePositionMs: Long = 0L,
    val isPlayingTrailer: Boolean = false,
)

@HiltViewModel
class MoviePlayerViewModel @Inject constructor(
    private val repository: MovieRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MoviePlayerUiState())
    val uiState: StateFlow<MoviePlayerUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        MovieUserStore.ensureLoaded(context)
        viewModelScope.launch {
            MovieUserStore.watchlist.collect {
                val clean = _uiState.value.activeDetailPath
                if (clean.isNotEmpty()) refreshLocalFlags(clean)
            }
        }
        viewModelScope.launch {
            MovieUserStore.history.collect {
                val clean = _uiState.value.activeDetailPath
                if (clean.isNotEmpty()) refreshLocalFlags(clean)
            }
        }
    }

    fun start(
        detailPath: String,
        subjectId: String,
        season: Int,
        episode: Int,
        playTrailerOnly: Boolean,
    ) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    isPlayingTrailer = playTrailerOnly,
                )
            }

            val detail = repository.getDetail(detailPath).getOrNull()
            val savedWatchlist = MovieUserStore.isInWatchlist(detailPath)

            if (playTrailerOnly) {
                val trailerUrl = detail?.trailerMp4.orEmpty()
                if (trailerUrl.isNotBlank()) {
                    val trailerStream = MovieStream(
                        format = "MP4",
                        id = "trailer",
                        quality = "Trailer",
                        resolution = 720,
                        url = trailerUrl,
                        isTrailerFallback = true,
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            detail = detail,
                            streamResult = MovieStreamResult(
                                subjectId = detail?.subjectId ?: subjectId,
                                detailPath = detailPath,
                                title = detail?.title.orEmpty(),
                                isMovie = true,
                                streams = listOf(trailerStream),
                                hasResource = true,
                            ),
                            selectedStream = trailerStream,
                            selectedSubtitle = null,
                            inWatchlist = savedWatchlist,
                            isPlayingTrailer = true,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            detail = detail,
                            errorMessage = "Trailer belum tersedia untuk judul ini.",
                        )
                    }
                }
                return@launch
            }

            val effectiveSeason: Int
            val effectiveEpisode: Int
            val resumeHistory = MovieUserStore.getResumeItem(detailPath)

            if (detail?.subjectType == 1) {
                effectiveSeason = 0
                effectiveEpisode = 0
            } else {
                val firstSeason = detail?.seasons?.firstOrNull()
                effectiveSeason = if (season > 0) season else (resumeHistory?.season?.takeIf { it > 0 } ?: firstSeason?.seasonNumber ?: 1)
                val matchedSeason = detail?.seasons?.firstOrNull { it.seasonNumber == effectiveSeason } ?: firstSeason
                effectiveEpisode = if (episode > 0) episode else (resumeHistory?.episode?.takeIf { it > 0 } ?: matchedSeason?.episodes?.firstOrNull() ?: 1)
            }

            val resumePos = if (
                resumeHistory != null &&
                (detail?.subjectType == 1 || (resumeHistory.season == effectiveSeason && resumeHistory.episode == effectiveEpisode))
            ) {
                resumeHistory.positionMs
            } else {
                0L
            }

            repository.getStream(
                detailPath = detailPath,
                subjectId = subjectId.ifBlank { detail?.subjectId.orEmpty() },
                season = effectiveSeason,
                episode = effectiveEpisode,
            ).onSuccess { result ->
                val prefQual = MovieUserStore.preferredQuality.value
                val chosenStream = pickPreferredStream(result.streams, prefQual)
                val prefSub = MovieUserStore.preferredSubtitle.value
                val chosenSub = if (prefSub == "off") {
                    null
                } else {
                    pickPreferredSubtitle(result.subtitles, prefSub)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = if (chosenStream == null) "Sumber video tidak tersedia." else null,
                        detail = detail,
                        streamResult = result,
                        currentSeason = result.season,
                        currentEpisode = result.episode,
                        selectedStream = chosenStream,
                        selectedSubtitle = chosenSub,
                        subtitlesDisabled = prefSub == "off",
                        inWatchlist = savedWatchlist,
                        resumePositionMs = resumePos,
                        isPlayingTrailer = chosenStream?.isTrailerFallback == true,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        detail = detail,
                        errorMessage = err.message ?: "Gagal memuat stream video.",
                    )
                }
            }
        }
    }

    fun switchEpisode(season: Int, episode: Int) {
        val cleanPath = _uiState.value.detail?.detailPath ?: _uiState.value.streamResult?.detailPath ?: return
        val subId = _uiState.value.detail?.subjectId ?: _uiState.value.streamResult?.subjectId.orEmpty()
        start(cleanPath, subId, season, episode, playTrailerOnly = false)
    }

    fun selectStream(stream: MovieStream) {
        MovieUserStore.setPreferredQuality(context, stream.quality)
        _uiState.update { it.copy(selectedStream = stream) }
    }

    fun selectSubtitle(sub: MovieSubtitle?) {
        MovieUserStore.setPreferredSubtitle(context, sub?.languageCode ?: "off")
        _uiState.update {
            it.copy(
                selectedSubtitle = sub,
                subtitlesDisabled = sub == null,
            )
        }
    }

    fun toggleWatchlist() {
        val d = _uiState.value.detail ?: return
        val saved = MovieUserStore.toggleWatchlist(context, d.toSummary())
        _uiState.update { it.copy(inWatchlist = saved) }
    }

    fun saveProgress(positionMs: Long, durationMs: Long) {
        if (_uiState.value.isPlayingTrailer) return
        val state = _uiState.value
        val detail = state.detail
        val stream = state.streamResult
        val detailPath = detail?.detailPath ?: stream?.detailPath ?: return
        val title = detail?.title ?: stream?.title ?: return
        if (detailPath.isBlank() || title.isBlank() || durationMs <= 0L) return

        MovieUserStore.recordWatchProgress(
            context = context,
            item = MovieWatchHistoryItem(
                detailPath = detailPath,
                subjectId = detail?.subjectId ?: stream?.subjectId.orEmpty(),
                title = title,
                coverUrl = detail?.coverUrl.orEmpty(),
                stillsUrl = detail?.stillsUrl.orEmpty(),
                subjectType = detail?.subjectType ?: if (stream?.isMovie == false) 2 else 1,
                typeLabel = detail?.typeLabel ?: if (stream?.isMovie == false) "Series" else "Movie",
                season = state.currentSeason,
                episode = state.currentEpisode,
                positionMs = positionMs,
                durationMs = durationMs,
                imdbRating = detail?.imdbRating.orEmpty(),
                year = detail?.year.orEmpty(),
            )
        )
    }

    private fun pickPreferredStream(streams: List<MovieStream>, prefQuality: String): MovieStream? {
        if (streams.isEmpty()) return null
        val unlocked = streams.filterNot { it.vipLocked }
        val pool = unlocked.ifEmpty { streams }
        return pool.firstOrNull { it.quality.equals(prefQuality, ignoreCase = true) }
            ?: pool.firstOrNull { it.resolution == 720 }
            ?: pool.firstOrNull { it.resolution == 1080 }
            ?: pool.firstOrNull { it.resolution == 480 }
            ?: pool.firstOrNull()
    }

    private fun pickPreferredSubtitle(subs: List<MovieSubtitle>, prefCode: String): MovieSubtitle? {
        if (subs.isEmpty()) return null
        return subs.firstOrNull { it.languageCode.equals(prefCode, ignoreCase = true) }
            ?: subs.firstOrNull {
                it.languageCode.equals("id", ignoreCase = true) ||
                    it.languageCode.equals("in", ignoreCase = true) ||
                    it.languageName.contains("Indonesia", ignoreCase = true)
            }
            ?: subs.firstOrNull {
                it.languageCode.equals("en", ignoreCase = true) ||
                    it.languageName.contains("English", ignoreCase = true)
            }
            ?: subs.firstOrNull()
    }
}
