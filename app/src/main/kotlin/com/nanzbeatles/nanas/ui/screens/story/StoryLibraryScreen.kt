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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nanzbeatles.nanas.LocalPlayerAwareWindowInsets
import com.nanzbeatles.nanas.utils.AppLocaleManager
import com.nanzbeatles.nanas.webtoon.StoryLibraryViewModel
import com.nanzbeatles.nanas.webtoon.WebtoonSummary

@Composable
fun StoryLibraryScreen(
    navController: NavController,
    viewModel: StoryLibraryViewModel = hiltViewModel(),
) {
    val bookmarks by viewModel.bookmarks.collectAsState()
    val history by viewModel.history.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val openModeMenu = LocalOpenModeMenu.current
    val bottomAware = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    val fgColor = MaterialTheme.colorScheme.onBackground
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HamburgerModeButton(onClick = openModeMenu)
            Text(
                text = AppLocaleManager.localized("Reading Shelf", "Rak Baca"),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = fgColor,
            )
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("${AppLocaleManager.localized("History", "Riwayat")} (${history.size})") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("${AppLocaleManager.localized("Bookmarks", "Favorit")} (${bookmarks.size})") },
            )
        }

        if (selectedTab == 0) {
            if (history.isEmpty()) {
                EmptyStoryShelfPlaceholder(
                    icon = Icons.Rounded.History,
                    title = AppLocaleManager.localized("No reading history yet", "Belum ada riwayat membaca"),
                    subtitle = AppLocaleManager.localized("Start reading any Webtoon comic to resume where you left off.", "Mulai baca komik untuk melanjutkan episode terakhir di sini."),
                    actionText = AppLocaleManager.localized("Browse Webtoon", "Jelajahi Komik"),
                    onAction = { navController.navigate("story_home") },
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomAware + 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(history, key = { "lib_hist_${it.titleNo}" }) { prog ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    navController.navigate(buildStoryDetailRoute(prog.titleNo, prog.type, prog.canonicalUrl))
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(prog.posterUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = prog.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 58.dp, height = 74.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = prog.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = fgColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${prog.lastEpisodeTitle} • ${prog.readEpisodeNos.size} ep ${AppLocaleManager.localized("read", "dibaca")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = fgColor.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        navController.navigate(
                                            buildStoryViewerRoute(
                                                titleNo = prog.titleNo,
                                                episodeNo = prog.lastEpisodeNo,
                                                type = prog.type,
                                                viewerUrl = prog.lastViewerUrl,
                                                posterUrl = prog.posterUrl,
                                            )
                                        )
                                    }
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Lanjutkan", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { viewModel.removeHistory(prog.titleNo) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = fgColor.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (bookmarks.isEmpty()) {
                EmptyStoryShelfPlaceholder(
                    icon = Icons.Rounded.Bookmark,
                    title = AppLocaleManager.localized("No saved comics yet", "Belum ada komik favorit"),
                    subtitle = AppLocaleManager.localized("Tap bookmark on any comic detail page to keep track of it here.", "Ketuk ikon Favorit pada halaman komik untuk menyimpannya."),
                    actionText = AppLocaleManager.localized("Explore Trending", "Lihat Trending"),
                    onAction = { navController.navigate("story_schedule?tab=RANKING") },
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomAware + 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    items(bookmarks, key = { "bm_${it.titleNo}" }) { bm ->
                        StoryPosterCard(
                            item = WebtoonSummary(
                                titleNo = bm.titleNo,
                                title = bm.title,
                                type = bm.type,
                                genre = bm.genre,
                                thumbnailUrl = bm.posterUrl,
                                authorName = bm.authorName,
                                titleUrl = bm.canonicalUrl,
                            ),
                            onClick = {
                                navController.navigate(buildStoryDetailRoute(bm.titleNo, bm.type, bm.canonicalUrl))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStoryShelfPlaceholder(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionText: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fgColor = MaterialTheme.colorScheme.onBackground
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(48.dp), tint = fgColor.copy(alpha = 0.5f))
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = fgColor)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = fgColor.copy(alpha = 0.68f))
            Spacer(modifier = Modifier.height(4.dp))
            Button(onClick = onAction) { Text(actionText) }
        }
    }
}
