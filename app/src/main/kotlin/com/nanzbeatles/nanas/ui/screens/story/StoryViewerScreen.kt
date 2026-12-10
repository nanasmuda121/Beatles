/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.ui.screens.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.List
import androidx.compose.ui.res.painterResource
import com.nanzbeatles.nanas.R
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
import com.nanzbeatles.nanas.ui.theme.onColorFor
import com.nanzbeatles.nanas.utils.AppLocaleManager
import com.nanzbeatles.nanas.webtoon.StoryViewerViewModel
import com.nanzbeatles.nanas.webtoon.WebtoonType
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerScreen(
    titleNo: Long,
    episodeNo: Int,
    typeRaw: String,
    viewerUrl: String,
    posterUrl: String,
    navController: NavController,
    viewModel: StoryViewerViewModel = hiltViewModel(),
) {
    val type = WebtoonType.fromRaw(typeRaw)
    LaunchedEffect(viewerUrl, titleNo, episodeNo, type) {
        viewModel.openEpisode(
            viewerUrl = viewerUrl,
            titleNoHint = titleNo,
            episodeNoHint = episodeNo,
            typeHint = type,
            posterUrlHint = posterUrl,
        )
    }

    val uiState by viewModel.uiState.collectAsState()
    val openModeMenu = LocalOpenModeMenu.current
    val expandMusicPlayer = LocalExpandMusicPlayer.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var showControls by remember { mutableStateOf(true) }
    var showEpisodePicker by remember { mutableStateOf(false) }

    // Smooth pinch-zoom & double-tap zoom while leaving normal 1x vertical scroll native & fluid
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        val nextScale = (zoomScale * zoomChange).coerceIn(1f, 2.5f)
        zoomScale = nextScale
        panOffset = if (nextScale > 1.02f) panOffset + offsetChange else Offset.Zero
    }

    LaunchedEffect(uiState.viewerData?.episodeNo) {
        zoomScale = 1f
        panOffset = Offset.Zero
        listState.scrollToItem(0)
    }

    val primaryBg = MaterialTheme.colorScheme.primary
    val primaryFg = onColorFor(primaryBg, minContrast = 4.5f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (uiState.isLoading && uiState.viewerData == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = Color.White)
                    Text(
                        text = AppLocaleManager.localized("Loading comic panels...", "Memuat panel episode..."),
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
        } else if (uiState.errorMessage != null && uiState.viewerData == null) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(uiState.errorMessage ?: "", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { navController.navigateUp() }) {
                            Text(AppLocaleManager.localized("Back", "Kembali"), color = Color.White)
                        }
                        Button(onClick = { viewModel.retry(titleNo, episodeNo, type) }) {
                            Text(AppLocaleManager.localized("Retry", "Coba Lagi"))
                        }
                    }
                }
            }
        } else {
            val viewerData = uiState.viewerData ?: return@Box
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 140.dp,
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { showControls = !showControls },
                            onDoubleTap = {
                                if (zoomScale > 1.05f) {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                } else {
                                    zoomScale = 1.85f
                                }
                            },
                        )
                    }
                    .then(
                        if (zoomScale > 1.02f) Modifier.transformable(state = transformState) else Modifier
                    )
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y
                    },
            ) {
                items(viewerData.images, key = { "${viewerData.episodeNo}_${it.sortOrder}_${it.url}" }) { panel ->
                    val bg = runCatching {
                        Color(android.graphics.Color.parseColor(panel.backgroundColor))
                    }.getOrDefault(Color.White)

                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(panel.url)
                            .crossfade(false)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(panel.aspectRatio)
                            .background(bg),
                    )
                }

                // End-of-episode navigation footer
                item(key = "viewer_episode_footer") {
                    Surface(
                        color = Color(0xFF101116),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (!viewerData.creatorNote.isNullOrBlank()) {
                                Text(
                                    text = AppLocaleManager.localized("Creator's Note", "Catatan Kreator"),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = viewerData.creatorNote,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                )
                            }

                            Text(
                                text = "${viewerData.titleName} • ${viewerData.episodeTitle}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                viewerData.prevEpisodeViewerUrl?.let { prevUrl ->
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.openEpisode(
                                                viewerUrl = prevUrl,
                                                titleNoHint = viewerData.titleNo,
                                                episodeNoHint = viewerData.prevEpisodeNo ?: (viewerData.episodeNo - 1),
                                                typeHint = viewerData.type,
                                                posterUrlHint = posterUrl,
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(AppLocaleManager.localized("Prev Ep.", "Ep. Sebelumnya"), color = Color.White)
                                    }
                                }
                                if (viewerData.nextEpisodeViewerUrl != null) {
                                    Button(
                                        onClick = {
                                            viewModel.openEpisode(
                                                viewerUrl = viewerData.nextEpisodeViewerUrl,
                                                titleNoHint = viewerData.titleNo,
                                                episodeNoHint = viewerData.nextEpisodeNo ?: (viewerData.episodeNo + 1),
                                                typeHint = viewerData.type,
                                                posterUrlHint = posterUrl,
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = primaryBg, contentColor = primaryFg),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = AppLocaleManager.localized("Next Episode", "Episode Selanjutnya"),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Top Reader Overlay HUD
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0A0B0E).copy(alpha = 0.88f))
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(painter = painterResource(R.drawable.arrow_back), contentDescription = "Back", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = viewerData.titleName,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = viewerData.episodeTitle,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    HamburgerModeButton(onClick = openModeMenu, sizeDp = 36, tint = Color.White)
                }
            }

            // Bottom Reader Overlay HUD (Episode Nav + Docked Music Mini Bar!)
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0A0B0E).copy(alpha = 0.92f))
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Always-accessible background Music Controller while reading!
                    DockedStoryMusicMiniBar(onExpandFullPlayer = expandMusicPlayer)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            enabled = viewerData.prevEpisodeViewerUrl != null,
                            onClick = {
                                val u = viewerData.prevEpisodeViewerUrl ?: return@IconButton
                                viewModel.openEpisode(
                                    viewerUrl = u,
                                    titleNoHint = viewerData.titleNo,
                                    episodeNoHint = viewerData.prevEpisodeNo ?: (viewerData.episodeNo - 1),
                                    typeHint = viewerData.type,
                                    posterUrlHint = posterUrl,
                                )
                            },
                        ) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = "Previous Episode",
                                tint = if (viewerData.prevEpisodeViewerUrl != null) Color.White else Color.White.copy(alpha = 0.3f),
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.clickable { showEpisodePicker = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.List, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Ep. ${viewerData.episodeNo} / ${viewerData.images.size} panel",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        IconButton(
                            enabled = viewerData.nextEpisodeViewerUrl != null,
                            onClick = {
                                val u = viewerData.nextEpisodeViewerUrl ?: return@IconButton
                                viewModel.openEpisode(
                                    viewerUrl = u,
                                    titleNoHint = viewerData.titleNo,
                                    episodeNoHint = viewerData.nextEpisodeNo ?: (viewerData.episodeNo + 1),
                                    typeHint = viewerData.type,
                                    posterUrlHint = posterUrl,
                                )
                            },
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Next Episode",
                                tint = if (viewerData.nextEpisodeViewerUrl != null) Color.White else Color.White.copy(alpha = 0.3f),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEpisodePicker) {
        val viewerData = uiState.viewerData
        ModalBottomSheet(onDismissRequest = { showEpisodePicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = AppLocaleManager.localized("Jump to Episode", "Pilih Episode"),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(uiState.quickEpisodes, key = { "qep_${it.episodeNo}" }) { ep ->
                        val active = viewerData?.episodeNo == ep.episodeNo
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showEpisodePicker = false
                                    coroutineScope.launch { listState.scrollToItem(0) }
                                    viewModel.openEpisode(
                                        viewerUrl = ep.viewerUrl,
                                        titleNoHint = titleNo,
                                        episodeNoHint = ep.episodeNo,
                                        typeHint = type,
                                        posterUrlHint = posterUrl,
                                    )
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ep.title,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "#${ep.episodeNo}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}
