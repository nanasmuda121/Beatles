/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.ui.screens.story

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.ui.res.painterResource
import com.nanzbeatles.nanas.R
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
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
import com.nanzbeatles.nanas.webtoon.StoryDetailViewModel
import com.nanzbeatles.nanas.webtoon.WebtoonEpisode
import com.nanzbeatles.nanas.webtoon.WebtoonParser
import com.nanzbeatles.nanas.webtoon.WebtoonType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoryDetailScreen(
    titleNo: Long,
    typeRaw: String,
    urlHint: String,
    navController: NavController,
    viewModel: StoryDetailViewModel = hiltViewModel(),
) {
    val type = WebtoonType.fromRaw(typeRaw)
    LaunchedEffect(titleNo, type, urlHint) {
        viewModel.load(titleNo, type, urlHint)
    }

    val uiState by viewModel.uiState.collectAsState()
    val openModeMenu = LocalOpenModeMenu.current
    val bottomAware = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    val fgColor = MaterialTheme.colorScheme.onBackground
    val primaryBg = MaterialTheme.colorScheme.primary
    val primaryFg = onColorFor(primaryBg, minContrast = 4.5f)
    val context = LocalContext.current
    var expandSynopsis by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
    ) {
        if (uiState.isLoading && uiState.detail == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (uiState.errorMessage != null && uiState.detail == null) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(uiState.errorMessage ?: "", color = fgColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { navController.navigateUp() }) {
                            Text(AppLocaleManager.localized("Back", "Kembali"))
                        }
                        Button(onClick = { viewModel.reload() }) {
                            Text(AppLocaleManager.localized("Retry", "Coba Lagi"))
                        }
                    }
                }
            }
        } else {
            val detail = uiState.detail ?: return@Box
            val progress = uiState.progress
            val primaryActionEpUrl = progress?.lastViewerUrl?.takeIf { it.isNotBlank() }
                ?: detail.firstEpisodeViewerUrl
                ?: uiState.episodes.minByOrNull { it.episodeNo }?.viewerUrl
            val primaryActionEpNo = progress?.lastEpisodeNo ?: detail.firstEpisodeNo

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomAware + 24.dp),
            ) {
                // Hero header + Cover
                item(key = "detail_hero") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(detail.posterUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp)
                                .blur(20.dp),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.45f),
                                            MaterialTheme.colorScheme.background,
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.Black.copy(alpha = 0.55f),
                                    ) {
                                        IconButton(onClick = { navController.navigateUp() }, modifier = Modifier.size(38.dp)) {
                                            Icon(painter = painterResource(R.drawable.arrow_back), contentDescription = "Back", tint = Color.White)
                                        }
                                    }
                                    HamburgerModeButton(onClick = openModeMenu, sizeDp = 38, tint = Color.White)
                                }

                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.55f),
                                ) {
                                    IconButton(onClick = { viewModel.toggleBookmark() }, modifier = Modifier.size(38.dp)) {
                                        Icon(
                                            imageVector = if (uiState.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = "Favorit",
                                            tint = if (uiState.isBookmarked) MaterialTheme.colorScheme.primary else Color.White,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(detail.posterUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = detail.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 112.dp, height = 152.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                )

                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (detail.genre.isNotBlank()) {
                                            BadgePill(text = detail.genre, containerColor = primaryBg)
                                        }
                                        detail.pointBadge?.let { pt ->
                                            BadgePill(text = pt, containerColor = Color(0xFF1F2937))
                                        }
                                    }
                                    Text(
                                        text = detail.title,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = fgColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val authorsText = detail.authors.joinToString(" • ") { it.name }
                                    if (authorsText.isNotBlank()) {
                                        Text(
                                            text = authorsText,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = fgColor.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (detail.scheduleStatus.isNotBlank()) {
                                        Text(
                                            text = detail.scheduleStatus,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Stats, Synopsis, Tags & Read CTA
                item(key = "detail_meta_and_cta") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatPill(
                                label = AppLocaleManager.localized("Views", "Dibaca"),
                                value = WebtoonParser.formatCompactCount(detail.readCount),
                                modifier = Modifier.weight(1f),
                            )
                            StatPill(
                                label = AppLocaleManager.localized("Subscribers", "Favorit"),
                                value = WebtoonParser.formatCompactCount(detail.favoriteCount),
                                modifier = Modifier.weight(1f),
                            )
                            StatPill(
                                label = "Episode",
                                value = detail.totalEpisodeCount.takeIf { it > 0 }?.toString()
                                    ?: uiState.episodes.size.toString(),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (detail.synopsis.isNotBlank()) {
                            Text(
                                text = detail.synopsis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = fgColor.copy(alpha = 0.85f),
                                maxLines = if (expandSynopsis) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { expandSynopsis = !expandSynopsis }
                                    .padding(vertical = 2.dp),
                            )
                        }

                        if (detail.tags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                detail.tags.forEach { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onColorFor(MaterialTheme.colorScheme.surfaceContainerHigh, minContrast = 4.5f),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                enabled = !primaryActionEpUrl.isNullOrBlank(),
                                onClick = {
                                    val targetUrl = primaryActionEpUrl ?: return@Button
                                    navController.navigate(
                                        buildStoryViewerRoute(
                                            titleNo = detail.titleNo,
                                            episodeNo = primaryActionEpNo,
                                            type = detail.type,
                                            viewerUrl = targetUrl,
                                            posterUrl = detail.posterUrl,
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = primaryBg, contentColor = primaryFg),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (progress != null) {
                                        AppLocaleManager.localized("Resume Ep. ${progress.lastEpisodeNo}", "Lanjutkan Ep. ${progress.lastEpisodeNo}")
                                    } else {
                                        AppLocaleManager.localized("Read Ep. ${detail.firstEpisodeNo}", "Baca Ep. ${detail.firstEpisodeNo}")
                                    },
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.toggleBookmark() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(
                                    imageVector = if (uiState.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (uiState.isBookmarked) "Disimpan" else "Simpan")
                            }
                        }
                    }
                }

                // Episode list header & Sort switcher
                item(key = "detail_ep_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = AppLocaleManager.localized("Episodes", "Daftar Episode"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = fgColor,
                        )
                        TextButton(onClick = { viewModel.toggleSortOrder() }) {
                            Icon(Icons.Rounded.SwapVert, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (uiState.newestFirst) {
                                    AppLocaleManager.localized("Newest", "Terbaru")
                                } else {
                                    AppLocaleManager.localized("From Ep. 1", "Dari Awal")
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }

                // Episode items
                val readSet = progress?.readEpisodeNos.orEmpty()
                items(uiState.episodes, key = { "ep_${it.episodeNo}" }) { ep ->
                    EpisodeRowItem(
                        episode = ep,
                        isAlreadyRead = ep.episodeNo in readSet,
                        isLastRead = progress?.lastEpisodeNo == ep.episodeNo,
                        onClick = {
                            navController.navigate(
                                buildStoryViewerRoute(
                                    titleNo = detail.titleNo,
                                    episodeNo = ep.episodeNo,
                                    type = detail.type,
                                    viewerUrl = ep.viewerUrl,
                                    posterUrl = detail.posterUrl,
                                )
                            )
                        },
                    )
                }

                if (uiState.isLoadingEpisodes) {
                    item(key = "ep_loading") {
                        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                } else if (uiState.hasMoreEpisodes) {
                    item(key = "ep_load_more") {
                        Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            OutlinedButton(onClick = { viewModel.loadEpisodes(reset = false) }) {
                                Text(AppLocaleManager.localized("Load More Episodes", "Muat Episode Berikutnya"))
                            }
                        }
                    }
                }

                // Creator Other Works / Related Comics
                val extraTitles = (detail.creatorOtherTitles + detail.relatedTitles).distinctBy { it.titleNo }
                if (extraTitles.isNotEmpty()) {
                    item(key = "detail_related") {
                        Column(
                            modifier = Modifier.padding(top = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = AppLocaleManager.localized("Related & Creator Works", "Komik Terkait & Karya Kreator"),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = fgColor,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(extraTitles, key = { "rel_${it.titleNo}" }) { rel ->
                                    StoryPosterCard(
                                        item = rel,
                                        onClick = {
                                            navController.navigate(buildStoryDetailRoute(rel.titleNo, rel.type, rel.titleUrl))
                                        },
                                        modifier = Modifier.width(120.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.surfaceContainerLow
    val fg = onColorFor(bg, minContrast = 4.5f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = fg)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.65f))
        }
    }
}

@Composable
private fun EpisodeRowItem(
    episode: WebtoonEpisode,
    isAlreadyRead: Boolean,
    isLastRead: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val fgColor = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isLastRead) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(episode.thumbnailUrl)
                .crossfade(true)
                .build(),
            contentDescription = episode.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 68.dp, height = 56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isLastRead) FontWeight.ExtraBold else FontWeight.SemiBold
                    ),
                    color = if (isAlreadyRead) fgColor.copy(alpha = 0.65f) else fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (episode.isNew) {
                    BadgePill(text = "UP", containerColor = Color(0xFFFF3D57))
                }
                if (episode.hasBgm) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = "BGM", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                }
            }
            val dateStr = WebtoonParser.formatEpisodeDate(episode.publishedMillis)
            if (dateStr.isNotBlank()) {
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.55f),
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "#${episode.episodeNo}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isLastRead) MaterialTheme.colorScheme.primary else fgColor.copy(alpha = 0.5f),
            )
            if (isAlreadyRead) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
}
