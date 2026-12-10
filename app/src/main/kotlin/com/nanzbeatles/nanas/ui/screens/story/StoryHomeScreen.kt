/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.ui.screens.story

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nanzbeatles.nanas.LocalPlayerAwareWindowInsets
import com.nanzbeatles.nanas.ui.theme.onColorFor
import com.nanzbeatles.nanas.utils.AppLocaleManager
import com.nanzbeatles.nanas.webtoon.StoryHomeViewModel
import com.nanzbeatles.nanas.webtoon.WebtoonReadProgress
import com.nanzbeatles.nanas.webtoon.WebtoonSummary

@Composable
fun StoryHomeScreen(
    navController: NavController,
    viewModel: StoryHomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val recentHistory by viewModel.recentHistory.collectAsState()
    val openModeMenu = LocalOpenModeMenu.current
    val bottomAware = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    val fgColor = MaterialTheme.colorScheme.onBackground

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
    ) {
        // Header with Hamburger Mode Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HamburgerModeButton(onClick = openModeMenu)
                Column {
                    Text(
                        text = AppLocaleManager.localized("Baca Cerita", "Baca Cerita"),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = fgColor,
                    )
                    Text(
                        text = "WEBTOON Indonesia • m.webtoons.com/id",
                        style = MaterialTheme.typography.labelSmall,
                        color = fgColor.copy(alpha = 0.62f),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { navController.navigate("story_search") }) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = AppLocaleManager.localized("Search Stories", "Cari Cerita"),
                        tint = fgColor,
                    )
                }
                IconButton(onClick = { viewModel.refresh() }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = AppLocaleManager.localized("Refresh", "Muat ulang"),
                        tint = fgColor,
                    )
                }
            }
        }

        if (uiState.isLoading && uiState.feed.trendingPicks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(
                        text = AppLocaleManager.localized("Loading Webtoon ID...", "Memuat komik dari Webtoon ID..."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = fgColor.copy(alpha = 0.72f),
                    )
                }
            }
        } else if (uiState.errorMessage != null && uiState.feed.trendingPicks.isEmpty() && uiState.feed.todayOriginals.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(48.dp), tint = fgColor.copy(alpha = 0.6f))
                    Text(
                        text = uiState.errorMessage ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = fgColor.copy(alpha = 0.8f),
                    )
                    Button(onClick = { viewModel.refresh() }) {
                        Text(AppLocaleManager.localized("Retry", "Coba Lagi"))
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = bottomAware + 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Hero Featured Pager (top trending picks)
                val heroItems = uiState.feed.trendingPicks.take(8)
                if (heroItems.isNotEmpty()) {
                    item(key = "story_hero_pager") {
                        StoryHeroCarousel(
                            items = heroItems,
                            onItemClick = { item ->
                                navController.navigate(buildStoryDetailRoute(item.titleNo, item.type, item.titleUrl))
                            },
                        )
                    }
                }

                // Quick Exploration Pills
                item(key = "story_quick_categories") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { navController.navigate("story_schedule?tab=DAILY") },
                                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp)) },
                                label = { Text(AppLocaleManager.localized("Daily", "Jadwal Harian")) },
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { navController.navigate("story_schedule?tab=RANKING") },
                                leadingIcon = { Icon(Icons.Rounded.Leaderboard, null, Modifier.size(16.dp)) },
                                label = { Text("Ranking") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { navController.navigate("story_schedule?tab=GENRE") },
                                label = { Text("Genre") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { navController.navigate("story_schedule?tab=CANVAS") },
                                leadingIcon = { Icon(Icons.Rounded.Palette, null, Modifier.size(16.dp)) },
                                label = { Text("Canvas Indie") },
                            )
                        }
                    }
                }

                // Resume Reading section
                if (recentHistory.isNotEmpty()) {
                    item(key = "story_resume_reading") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = AppLocaleManager.localized("Continue Reading", "Lanjutkan Membaca"),
                                actionLabel = AppLocaleManager.localized("See All", "Lihat Semua"),
                                onActionClick = { navController.navigate("story_library") },
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(recentHistory.take(10), key = { "hist_${it.titleNo}" }) { prog ->
                                    ResumeReadingCard(
                                        progress = prog,
                                        onContinueClick = {
                                            navController.navigate(
                                                buildStoryViewerRoute(
                                                    titleNo = prog.titleNo,
                                                    episodeNo = prog.lastEpisodeNo,
                                                    type = prog.type,
                                                    viewerUrl = prog.lastViewerUrl,
                                                    posterUrl = prog.posterUrl,
                                                )
                                            )
                                        },
                                        onDetailClick = {
                                            navController.navigate(buildStoryDetailRoute(prog.titleNo, prog.type, prog.canonicalUrl))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Horizontal Webtoon carousels from m.webtoons.com/id/
                if (uiState.feed.todayOriginals.isNotEmpty()) {
                    item(key = "story_today_originals") {
                        StoryHorizontalCarouselSection(
                            title = AppLocaleManager.localized("Today's Originals", "Update Originals Hari Ini"),
                            actionLabel = AppLocaleManager.localized("Schedule", "Jadwal"),
                            items = uiState.feed.todayOriginals.take(18),
                            onActionClick = { navController.navigate("story_schedule?tab=DAILY") },
                            onItemClick = { item ->
                                navController.navigate(buildStoryDetailRoute(item.titleNo, item.type, item.titleUrl))
                            },
                        )
                    }
                }

                if (uiState.feed.trendingPicks.isNotEmpty()) {
                    item(key = "story_trending_list") {
                        StoryHorizontalCarouselSection(
                            title = AppLocaleManager.localized("Trending Now", "Trending & Populer"),
                            actionLabel = "Top Chart",
                            items = uiState.feed.trendingPicks.take(20),
                            showRank = true,
                            onActionClick = { navController.navigate("story_schedule?tab=RANKING") },
                            onItemClick = { item ->
                                navController.navigate(buildStoryDetailRoute(item.titleNo, item.type, item.titleUrl))
                            },
                        )
                    }
                }

                if (uiState.feed.newReleases.isNotEmpty()) {
                    item(key = "story_new_releases") {
                        StoryHorizontalCarouselSection(
                            title = AppLocaleManager.localized("New Series For You", "Serial Terbaru Untukmu"),
                            items = uiState.feed.newReleases.take(16),
                            onItemClick = { item ->
                                navController.navigate(buildStoryDetailRoute(item.titleNo, item.type, item.titleUrl))
                            },
                        )
                    }
                }

                if (uiState.feed.canvasSpotlights.isNotEmpty()) {
                    item(key = "story_canvas_indie") {
                        StoryHorizontalCarouselSection(
                            title = AppLocaleManager.localized("Indonesian Canvas Creators", "Sorotan Kreator Canvas Indie"),
                            actionLabel = "Canvas",
                            items = uiState.feed.canvasSpotlights.take(18),
                            onActionClick = { navController.navigate("story_schedule?tab=CANVAS") },
                            onItemClick = { item ->
                                navController.navigate(buildStoryDetailRoute(item.titleNo, item.type, item.titleUrl))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryHeroCarousel(
    items: List<WebtoonSummary>,
    onItemClick: (WebtoonSummary) -> Unit,
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { items.size })
    val primaryBg = MaterialTheme.colorScheme.primary
    val primaryFg = onColorFor(primaryBg, minContrast = 4.5f)

    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        pageSpacing = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
    ) { page ->
        val item = items[page]
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable { onItemClick(item) },
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.thumbnailUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.86f))
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                ) {
                    Text(
                        text = "#${item.rankInfo?.currentRank ?: (page + 1)} TRENDING",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                if (item.genre.isNotBlank()) {
                    BadgePill(text = item.genre.uppercase(), containerColor = Color.White.copy(alpha = 0.90f))
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!item.synopsis.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.synopsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = CircleShape,
                    color = primaryBg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = primaryFg, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = AppLocaleManager.localized("Read", "Baca"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryFg,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumeReadingCard(
    progress: WebtoonReadProgress,
    onContinueClick: () -> Unit,
    onDetailClick: () -> Unit,
) {
    val context = LocalContext.current
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val surfaceFg = onColorFor(surfaceBg, minContrast = 4.5f)
    val primaryBg = MaterialTheme.colorScheme.primary
    val primaryFg = onColorFor(primaryBg, minContrast = 4.5f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = surfaceBg,
        modifier = Modifier
            .width(240.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onContinueClick),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(progress.posterUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = progress.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(56.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable(onClick = onDetailClick),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = progress.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = surfaceFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = progress.lastEpisodeTitle.ifBlank { "Ep. ${progress.lastEpisodeNo}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceFg.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = primaryBg,
                ) {
                    Text(
                        text = AppLocaleManager.localized("Resume Ep.${progress.lastEpisodeNo}", "Lanjut Ep.${progress.lastEpisodeNo}"),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun StoryHorizontalCarouselSection(
    title: String,
    items: List<WebtoonSummary>,
    onItemClick: (WebtoonSummary) -> Unit,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    showRank: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = title, actionLabel = actionLabel, onActionClick = onActionClick)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { "${title}_${it.type}_${it.titleNo}" }) { item ->
                StoryPosterCard(
                    item = item,
                    rankBadge = if (showRank) item.rankInfo?.currentRank else null,
                    onClick = { onItemClick(item) },
                    modifier = Modifier.width(126.dp),
                )
            }
        }
    }
}
