/**
 * NanzBeatles Project (C) 2026
 *
 * Layar Poster Musik Favorit: pilih mode -> pilih lagu dari daftar putar -> foto -> hapus background/koreksi
 * -> background -> editor bebas -> simpan/bagikan.
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.nanzbeatles.nanas.poster

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.*
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.nanzbeatles.nanas.LocalPlayerAwareWindowInsets
import com.nanzbeatles.nanas.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun stepTitle(step: PosterStep) = when (step) {
    PosterStep.MODE -> "Buat Poster"
    PosterStep.SONGS -> "Pilih lagu daftar putar"
    PosterStep.PHOTOS -> "Media (Foto / Video)"
    PosterStep.CUTOUT -> "Hapus background"
    PosterStep.BACKGROUND -> "Background"
    PosterStep.EDITOR -> "Edit poster"
}

@Composable
fun PosterScreen(
    navController: NavController,
    viewModel: PosterViewModel = hiltViewModel(),
) {
    val vm = viewModel
    LaunchedEffect(Unit) {
        vm.loadPlaylistSongsIfNeeded()
    }
    BackHandler {
        if (!vm.back()) navController.navigateUp()
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stepTitle(vm.step)) },
            navigationIcon = {
                IconButton(onClick = { if (!vm.back()) navController.navigateUp() }) {
                    Icon(painterResource(R.drawable.arrow_back), contentDescription = "Kembali")
                }
            },
            actions = {
                if (vm.step == PosterStep.EDITOR) {
                    IconButton(onClick = { vm.undo() }, enabled = vm.canUndo) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { vm.redo() }, enabled = vm.canRedo) {
                        Icon(Icons.Rounded.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = { vm.resetLayout() }) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset tata letak")
                    }
                }
            },
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                )
        ) {
            when (vm.step) {
                PosterStep.MODE -> ModeStep(vm)
                PosterStep.SONGS -> SongsStep(vm)
                PosterStep.PHOTOS -> PhotosStep(vm)
                PosterStep.CUTOUT -> CutoutStep(vm)
                PosterStep.BACKGROUND -> BackgroundStep(vm)
                PosterStep.EDITOR -> EditorStep(vm)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 1. Pilih mode
// ---------------------------------------------------------------------------------------------

@Composable
private fun ModeStep(vm: PosterViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Buat poster dari daftar putar \"${vm.playlistName}\" dalam format Foto, Foto Live, atau Video (.MP4 + lagu).",
            style = MaterialTheme.typography.bodyMedium,
        )
        Card(
            onClick = { vm.selectMode(PosterMode.COLLAGE, output = PosterOutputFormat.PHOTO) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Mode 1: Kartu + Kolase (Foto)", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "3 kartu pemutar musik bergaya zig-zag, foto kamu (background dihapus presisi) menimpa kartu, " +
                        "di atas kolase 3 foto buram. Semua elemen bebas diatur.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Card(
            onClick = { vm.selectMode(PosterMode.PHOTO3D, output = PosterOutputFormat.PHOTO) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mode 2: Poster Foto (PNG)", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "Poster gambar statis resolusi penuh dengan kartu Glassmorphism transparan atau Akrilik 3D. " +
                        "Mendukung pemisahan karakter & background serta bebas ganti rasio.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Pilih Tema Kartu:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Mode2CardTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = vm.mode2CardTheme == theme,
                            onClick = {
                                vm.selectMode(
                                    PosterMode.PHOTO3D,
                                    output = PosterOutputFormat.PHOTO,
                                    cardTheme = theme,
                                )
                            },
                            label = { Text(theme.label) },
                        )
                    }
                }
            }
        }
        Card(
            onClick = { vm.selectMode(PosterMode.PHOTO3D, output = PosterOutputFormat.FOTO_LIVE) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mode 2: Foto Live (Motion Photo .JPG)", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "Motion Photo (.JPG • 3,2 detik • 30fps) dengan efek gelombang melayang halus, flip 3D, " +
                        "tampilan kaca transparan & kilau bintang khusus di kartu.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Pilih Mode Animasi:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FotoLiveAnimMode.entries.forEach { anim ->
                        FilterChip(
                            selected = vm.fotoLiveAnimMode == anim,
                            onClick = {
                                vm.selectMode(
                                    PosterMode.PHOTO3D,
                                    output = PosterOutputFormat.FOTO_LIVE,
                                    cardTheme = vm.mode2CardTheme,
                                    animMode = anim,
                                )
                            },
                            label = { Text(anim.label) },
                        )
                    }
                }
                Text(
                    "Pilih Tema Kartu:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Mode2CardTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = vm.mode2CardTheme == theme,
                            onClick = {
                                vm.selectMode(
                                    PosterMode.PHOTO3D,
                                    output = PosterOutputFormat.FOTO_LIVE,
                                    cardTheme = theme,
                                    animMode = vm.fotoLiveAnimMode,
                                )
                            },
                            label = { Text(theme.label) },
                        )
                    }
                }
            }
        }
        Card(
            onClick = {
                vm.selectMode(
                    PosterMode.PHOTO3D,
                    output = PosterOutputFormat.VIDEO,
                    cardTheme = Mode2CardTheme.GLASSMORPHISM,
                    animMode = FotoLiveAnimMode.WAVE,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Mode 2: Poster Video (MP4 + Lagu)", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Text(
                    "Render video .MP4 (30fps) dengan kartu kaca transparan bergelombang halus + kilau bintang di kartu. " +
                        "Background bisa pakai Video atau Foto, dan kamu bebas memilih lagu pengiring serta durasi video.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Pilih Mode Animasi Video:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FotoLiveAnimMode.entries.forEach { anim ->
                        FilterChip(
                            selected = vm.fotoLiveAnimMode == anim,
                            onClick = {
                                vm.selectMode(
                                    PosterMode.PHOTO3D,
                                    output = PosterOutputFormat.VIDEO,
                                    cardTheme = vm.mode2CardTheme,
                                    animMode = anim,
                                )
                            },
                            label = { Text(anim.label) },
                        )
                    }
                }
                Text(
                    "Pilih Tema Kartu Video:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Mode2CardTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = vm.mode2CardTheme == theme,
                            onClick = {
                                vm.selectMode(
                                    PosterMode.PHOTO3D,
                                    output = PosterOutputFormat.VIDEO,
                                    cardTheme = theme,
                                    animMode = vm.fotoLiveAnimMode,
                                )
                            },
                            label = { Text(theme.label) },
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 2. Pilih lagu dari daftar putar (tanpa kolom pencarian, langsung daftar lagu playlist)
// ---------------------------------------------------------------------------------------------

@Composable
private fun SongsStep(vm: PosterViewModel) {
    val songs by vm.playlistSongs.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Daftar putar: ${vm.playlistName}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            when {
                !vm.hasMaxSongs -> "Pilih lagu dari daftar putar ini (${vm.selectedSongs.size} dipilih • Tanpa batas maksimal)"
                vm.minSongs == vm.maxSongs -> "Pilih ${vm.maxSongs} lagu dari daftar putar ini (${vm.selectedSongs.size}/${vm.maxSongs})"
                else -> "Pilih ${vm.minSongs} sampai ${vm.maxSongs} lagu dari daftar putar ini (${vm.selectedSongs.size}/${vm.maxSongs})"
            },
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        if (vm.playlistLoading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (songs.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "Daftar putar ini belum memiliki lagu. Tambahkan lagu ke daftar putar terlebih dahulu.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(songs, key = { it.id }) { song ->
                    val checked = vm.selectedSongs.any { it.id == song.id }
                    val orderIdx = vm.selectedSongs.indexOfFirst { it.id == song.id }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { vm.toggleSong(song) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = song.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(
                                song.artist,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (orderIdx >= 0) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${orderIdx + 1}",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Checkbox(checked = checked, onCheckedChange = { vm.toggleSong(song) })
                    }
                }
            }
        }
        Button(
            onClick = { vm.confirmSongs() },
            enabled = vm.selectedSongs.size in vm.minSongs..vm.maxSongs && !vm.cardsLoading,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        ) {
            if (vm.cardsLoading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text("Lanjut")
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 3. Foto orang
// ---------------------------------------------------------------------------------------------

private fun createVideoDocumentIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
    addCategory(Intent.CATEGORY_OPENABLE)
    type = "video/*"
    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("video/*"))
}

private fun createVideoFallbackIntent(): Intent = Intent(Intent.ACTION_GET_CONTENT).apply {
    addCategory(Intent.CATEGORY_OPENABLE)
    type = "video/*"
}

private fun createPhotoOrVideoDocumentIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
    addCategory(Intent.CATEGORY_OPENABLE)
    type = "*/*"
    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
}

private fun isVideoUri(context: android.content.Context, uri: android.net.Uri): Boolean {
    val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
    if (mime.startsWith("video/", ignoreCase = true)) return true
    val lower = uri.toString().lowercase()
    return lower.endsWith(".mp4") ||
        lower.endsWith(".mov") ||
        lower.endsWith(".mkv") ||
        lower.endsWith(".webm") ||
        lower.endsWith(".3gp") ||
        lower.endsWith(".m4v") ||
        lower.endsWith(".avi")
}

@Composable
private fun PhotosStep(vm: PosterViewModel) {
    val context = LocalContext.current
    val multiPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(PosterMetrics.MAX_PHOTOS)
    ) { uris -> vm.addPhotos(uris) }
    val singleMediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val uri = res.data?.data
        if (uri != null) {
            if (isVideoUri(context, uri)) {
                vm.setVideoBackground(uri, autoSwitchToVideo = true)
            } else {
                vm.addPhotos(listOf(uri))
            }
        }
    }
    val singlePhotoFallbackPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) vm.addPhotos(listOf(uri)) }
    val videoBgPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val uri = res.data?.data
        if (uri != null) vm.setVideoBackground(uri, autoSwitchToVideo = true)
    }

    val single = vm.maxPhotos == 1
    fun launchVideoPicker() {
        try {
            videoBgPicker.launch(createVideoDocumentIntent())
        } catch (_: Exception) {
            try {
                videoBgPicker.launch(createVideoFallbackIntent())
            } catch (_: Exception) {
            }
        }
    }
    fun launchPicker() {
        if (single) {
            try {
                singleMediaPicker.launch(createPhotoOrVideoDocumentIntent())
            } catch (_: Exception) {
                singlePhotoFallbackPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        } else {
            multiPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    val loading = vm.photos.any { it.status == SlotStatus.LOADING }
    val ready = vm.readyPhotos.size
    val hasVideoBg = vm.videoBackground != null

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (single) {
                "Pilih 1 Foto (bisa dipisah karakter & background) atau pilih Video sebagai background poster. " +
                    "Jika memakai Video background saja, kamu bisa langsung lanjut ke Editor."
            } else {
                "Tambahkan minimal 1 foto (maksimal ${PosterMetrics.MAX_PHOTOS} foto untuk 3 kartu lagu). " +
                    "Karakter akan dipisahkan otomatis dari objek sekitar."
            },
            style = MaterialTheme.typography.bodyMedium,
        )

        if (vm.mode == PosterMode.PHOTO3D) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                ),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "Background Video (Opsional)",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    val vb = vm.videoBackground
                    if (vb != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center,
                            ) {
                                vb.previewBitmap?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (vm.videoBgLoading) {
                                    CircularProgressIndicator(
                                        Modifier.size(22.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                    )
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Video siap (${vb.width}×${vb.height} • ${(vb.durationMs / 1000L).coerceAtLeast(1L)} dtk)",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    if (vm.videoBgLoading) "Menyiapkan pratinjau frame video..."
                                    else "Otomatis menggunakan mode render Video (.MP4)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = ::launchVideoPicker,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) { Text("Ganti Video") }
                                    TextButton(
                                        onClick = { vm.clearVideoBackground() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) { Text("Hapus") }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        VideoCutoutEngineSection(vm = vm)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "Ingin latar bergerak? Pilih video dari galeri sebagai background poster.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = ::launchVideoPicker,
                                enabled = !vm.videoBgLoading,
                            ) {
                                if (vm.videoBgLoading) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Pilih Video")
                                }
                            }
                        }
                    }
                }
            }
            Text(
                if (hasVideoBg) "Foto Karakter Depan (Opsional — boleh dikosongkan):" else "Foto Background / Karakter:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            vm.photos.forEach { slot ->
                Box(
                    Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = slot.uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    when (slot.status) {
                        SlotStatus.LOADING -> Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color(0x99000000)),
                            contentAlignment = Alignment.Center,
                        ) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp, color = Color.White) }
                        SlotStatus.ERROR -> Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color(0xCC000000))
                                .clickable { vm.retry(slot) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Coba lagi", tint = Color.White)
                        }
                        SlotStatus.DONE -> Unit
                    }
                    IconButton(
                        onClick = { vm.removePhoto(slot) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(32.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Hapus", tint = Color.White)
                    }
                }
            }
            if (vm.photos.size < vm.maxPhotos) {
                Box(
                    Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline), RoundedCornerShape(12.dp))
                        .clickable { launchPicker() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah foto")
                }
            }
        }
        vm.photoValidationMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        vm.photos.firstOrNull { it.error != null }?.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        vm.photos.firstOrNull { !it.notice.isNullOrBlank() }?.notice?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        if (loading) {
            val activeMsg = vm.photos.firstOrNull { it.status == SlotStatus.LOADING }?.statusMessage
                ?: "Memproses pemisahan karakter presisi tinggi... mohon tunggu sebentar."
            Text(activeMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        } else {
            val engines = vm.photos.mapNotNull { it.engineLabel }.distinct()
            if (engines.isNotEmpty()) {
                Text(
                    text = "Engine AI: ${engines.joinToString(", ")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        var showRemoveBgDialog by remember { mutableStateOf(false) }
        var keyDraft by remember(vm.removeBgApiKey) { mutableStateOf(vm.removeBgApiKey) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (vm.removeBgApiKey.isNotBlank()) {
                    "remove.bg API aktif (${vm.removeBgApiKey.take(4)}••••)"
                } else {
                    "Mode tanpa API key (BRIA RMBG-1.4 / iLoveIMG / BiRefNet)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = {
                keyDraft = vm.removeBgApiKey
                showRemoveBgDialog = true
            }) {
                Text(if (vm.removeBgApiKey.isNotBlank()) "Ubah API Key" else "API Key remove.bg")
            }
        }
        if (showRemoveBgDialog) {
            AlertDialog(
                onDismissRequest = { showRemoveBgDialog = false },
                title = { Text("API Key remove.bg (Opsional)") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Endpoint api.remove.bg mewajibkan API key. Biarkan kosong jika ingin tetap memakai AI gratis tanpa API key (BRIA RMBG-1.4, iLoveIMG & BiRefNet).",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(
                            value = keyDraft,
                            onValueChange = { keyDraft = it },
                            label = { Text("X-Api-Key remove.bg") },
                            placeholder = { Text("Kosongkan untuk tanpa API key") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val changed = keyDraft.trim() != vm.removeBgApiKey
                        vm.updateRemoveBgApiKey(keyDraft)
                        showRemoveBgDialog = false
                        if (changed && keyDraft.isNotBlank() && vm.photos.isNotEmpty()) {
                            vm.photos.forEach { if (it.status != SlotStatus.LOADING) vm.retry(it) }
                        }
                    }) { Text("Simpan") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        vm.updateRemoveBgApiKey("")
                        keyDraft = ""
                        showRemoveBgDialog = false
                    }) { Text("Hapus Key") }
                },
            )
        }

        Button(
            onClick = {
                if (ready >= 1) {
                    vm.currentPhoto = 0
                    vm.goTo(PosterStep.CUTOUT)
                } else if (vm.mode == PosterMode.PHOTO3D && hasVideoBg) {
                    vm.enterEditor()
                }
            },
            enabled = (ready >= 1 || (vm.mode == PosterMode.PHOTO3D && hasVideoBg)) && !loading && !vm.videoBgLoading,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (ready == 0 && hasVideoBg) "Lanjut ke Editor Video" else "Lanjut") }
    }
}

// ---------------------------------------------------------------------------------------------
// 4. Hapus background + koreksi manual
// ---------------------------------------------------------------------------------------------

@Composable
private fun CutoutStep(vm: PosterViewModel) {
    val ready = vm.photos.filter { it.original != null }
    if (ready.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Belum ada foto yang siap. Kembali dan tambahkan foto.")
        }
        return
    }
    val index = vm.currentPhoto.coerceIn(0, ready.lastIndex)
    val slot = ready[index]
    val editor = slot.editor
    val isReprocessing = slot.status == SlotStatus.LOADING

    var erase by remember(slot.id) { mutableStateOf(true) }
    var brushDp by remember(slot.id) { mutableFloatStateOf(28f) }
    var hardness by remember(slot.id) { mutableFloatStateOf(0.7f) }
    var revision by remember(slot.id, editor) { mutableIntStateOf(0) }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        if (ready.size > 1) {
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ready.forEachIndexed { i, _ ->
                    FilterChip(
                        selected = i == index,
                        onClick = { vm.currentPhoto = i },
                        label = { Text("Foto ${i + 1}") },
                    )
                }
            }
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
        ) {
            val original = slot.original
            if (original != null) {
                CutoutBrushCanvas(
                    editor = editor,
                    original = original,
                    showOriginal = slot.keepOriginal || editor == null,
                    erase = erase,
                    brushDp = brushDp,
                    hardness = hardness,
                    revision = revision,
                    onChanged = { revision++ },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (isReprocessing) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xAA000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        CircularProgressIndicator(color = Color.White)
                        Text(
                            text = slot.statusMessage ?: "Memproses AI...",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = slot.engineLabel?.let { "Diproses oleh: $it" } ?: "Belum diproses",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { vm.retry(slot) },
                    enabled = !isReprocessing,
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Coba Ulang AI")
                }
            }
            slot.notice?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = slot.keepOriginal,
                    onCheckedChange = { if (editor != null) slot.keepOriginal = it },
                    enabled = editor != null && !isReprocessing,
                )
                Spacer(Modifier.width(8.dp))
                Text("Pakai foto asli (tanpa hapus background)", style = MaterialTheme.typography.bodyMedium)
            }
            slot.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (editor != null && !slot.keepOriginal) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = erase, onClick = { erase = true }, label = { Text("Hapus") })
                    FilterChip(selected = !erase, onClick = { erase = false }, label = { Text("Pulihkan") })
                    IconButton(
                        onClick = { editor.undo(); revision++ },
                        enabled = revision >= 0 && editor.canUndo && !isReprocessing,
                    ) { Icon(Icons.Rounded.Undo, contentDescription = "Undo") }
                    IconButton(
                        onClick = { editor.redo(); revision++ },
                        enabled = revision >= 0 && editor.canRedo && !isReprocessing,
                    ) { Icon(Icons.Rounded.Redo, contentDescription = "Redo") }
                    IconButton(
                        onClick = {
                            editor.resetToAuto()
                            revision++
                        },
                        enabled = !isReprocessing,
                    ) { Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset ke hasil otomatis") }
                }
                SliderRow("Ukuran kuas", brushDp, 8f..80f, onChange = { brushDp = it })
                SliderRow("Kekerasan kuas", hardness, 0f..1f, onChange = { hardness = it })
            }
        }

        Button(
            onClick = { vm.finishCutouts() },
            enabled = !isReprocessing,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        ) { Text("Lanjut") }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onFinished: (() -> Unit)? = null,
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            onValueChangeFinished = onFinished,
        )
    }
}

/** Kanvas kuas: latar kotak-kotak, satu jari melukis, dua jari zoom/geser. */
@Composable
private fun CutoutBrushCanvas(
    editor: CutoutEditor?,
    original: Bitmap,
    showOriginal: Boolean,
    erase: Boolean,
    brushDp: Float,
    hardness: Float,
    revision: Int,
    onChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val brushPx = with(density) { brushDp.dp.toPx() }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var cursor by remember { mutableStateOf<Offset?>(null) }
    val imgW = editor?.width ?: original.width
    val imgH = editor?.height ?: original.height
    val canPaint = editor != null && !showOriginal

    Canvas(
        modifier = modifier
            .pointerInput(editor, canPaint, erase, brushPx, hardness) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val viewW = size.width.toFloat()
                    val viewH = size.height.toFloat()
                    val fit = min(viewW / imgW, viewH / imgH)
                    val center = Offset(viewW / 2f, viewH / 2f)

                    fun toImage(p: Offset): Offset {
                        val s = fit * zoom
                        val tl = Offset(center.x - imgW * s / 2f + pan.x, center.y - imgH * s / 2f + pan.y)
                        return Offset((p.x - tl.x) / s, (p.y - tl.y) / s)
                    }

                    fun paintAt(p: Offset) {
                        val ed = editor ?: return
                        val ip = toImage(p)
                        val r = (brushPx / 2f) / (fit * zoom)
                        ed.brush(ip.x, ip.y, r, hardness, erase)
                    }

                    var multi = false
                    var started = false
                    var last = down.position
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            multi = true
                            cursor = null
                            val zc = event.calculateZoom()
                            val pc = event.calculatePan()
                            val cc = event.calculateCentroid()
                            val newZoom = (zoom * zc).coerceIn(1f, 8f)
                            val ratio = newZoom / zoom
                            val v = cc - center
                            pan = if (newZoom <= 1.01f) Offset.Zero
                            else Offset(
                                v.x * (1 - ratio) + pan.x * ratio + pc.x,
                                v.y * (1 - ratio) + pan.y * ratio + pc.y,
                            )
                            zoom = newZoom
                            event.changes.forEach { it.consume() }
                        } else if (!multi && pressed.size == 1 && canPaint) {
                            val c = pressed[0]
                            if (!started) {
                                editor?.beginStroke()
                                started = true
                                paintAt(last)
                            }
                            val rScreen = brushPx / 2f
                            val dist = hypot(c.position.x - last.x, c.position.y - last.y)
                            val step = max(1f, rScreen * 0.35f)
                            val n = max(1, ceil(dist / step).toInt())
                            for (k in 1..n) {
                                val t = k / n.toFloat()
                                paintAt(Offset(last.x + (c.position.x - last.x) * t, last.y + (c.position.y - last.y) * t))
                            }
                            last = c.position
                            cursor = c.position
                            onChanged()
                            c.consume()
                        }
                    } while (event.changes.any { it.pressed })
                    cursor = null
                    if (started) onChanged()
                }
            }
    ) {
        @Suppress("UNUSED_VARIABLE") val rev = revision
        val fit = min(size.width / imgW, size.height / imgH)
        val s = fit * zoom
        val dw = imgW * s
        val dh = imgH * s
        val tl = Offset(size.width / 2f - dw / 2f + pan.x, size.height / 2f - dh / 2f + pan.y)

        // latar kotak-kotak
        drawRect(Color(0xFFBDBDBD))
        val tile = 12.dp.toPx()
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) tile else 0f
            while (x < size.width) {
                drawRect(Color(0xFFE6E6E6), Offset(x, y), Size(tile, tile))
                x += tile * 2f
            }
            y += tile
            row++
        }

        val bmp = if (showOriginal || editor == null) original else editor.bitmap
        drawImage(
            image = bmp.asImageBitmap(),
            dstOffset = IntOffset(tl.x.toInt(), tl.y.toInt()),
            dstSize = IntSize(dw.toInt().coerceAtLeast(1), dh.toInt().coerceAtLeast(1)),
        )

        cursor?.let {
            drawCircle(Color.White, radius = brushPx / 2f, center = it, style = Stroke(width = 2.dp.toPx()))
            drawCircle(Color.Black, radius = brushPx / 2f + 2.dp.toPx(), center = it, style = Stroke(width = 1.dp.toPx()))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 5. Background
// ---------------------------------------------------------------------------------------------

@Composable
private fun BackgroundStep(vm: PosterViewModel) {
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(PosterMetrics.MAX_BACKGROUNDS)
    ) { uris -> vm.addBackgrounds(uris) }
    var blur by remember { mutableFloatStateOf(vm.bgBlur) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = vm.bgMode == BackgroundMode.PHOTO,
                onClick = { vm.bgMode = BackgroundMode.PHOTO },
                label = { Text("Foto") },
            )
            FilterChip(
                selected = vm.bgMode == BackgroundMode.SOLID,
                onClick = { vm.bgMode = BackgroundMode.SOLID },
                label = { Text("Warna polos") },
            )
            FilterChip(
                selected = vm.bgMode == BackgroundMode.GRADIENT,
                onClick = { vm.bgMode = BackgroundMode.GRADIENT },
                label = { Text("Gradasi") },
            )
        }

        when (vm.bgMode) {
            BackgroundMode.PHOTO -> {
                Text(
                    "Pilih 1 sampai ${PosterMetrics.MAX_BACKGROUNDS} foto. Jika memilih 3 foto, tampil sebagai " +
                        "3 pita kolase buram bertingkat persis seperti referensi Mode 1.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    vm.bgBlurred.forEachIndexed { i, bmp ->
                        Box(
                            Modifier
                                .size(100.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            androidx.compose.foundation.Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            IconButton(
                                onClick = { vm.removeBackgroundPhoto(i) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(32.dp),
                            ) { Icon(Icons.Rounded.Close, contentDescription = "Hapus", tint = Color.White) }
                        }
                    }
                    if (vm.bgCount < PosterMetrics.MAX_BACKGROUNDS) {
                        Box(
                            Modifier
                                .size(100.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline), RoundedCornerShape(12.dp))
                                .clickable {
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Add, contentDescription = "Tambah background") }
                    }
                }
                Text("Tingkat blur", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = blur,
                    onValueChange = { blur = it },
                    onValueChangeFinished = { vm.applyBlur(blur) },
                )
                if (vm.bgLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Memproses background...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            BackgroundMode.SOLID -> Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SOLID_BG_PRESETS.forEach { c ->
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .border(
                                if (vm.solidColor == c) 3.dp else 1.dp,
                                if (vm.solidColor == c) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                CircleShape,
                            )
                            .clickable { vm.solidColor = c }
                    )
                }
            }
            BackgroundMode.GRADIENT -> Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GRADIENT_BG_PRESETS.forEachIndexed { i, (a, b) ->
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(Color(a), Color(b))))
                            .border(
                                if (vm.gradientIndex == i) 3.dp else 1.dp,
                                if (vm.gradientIndex == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                CircleShape,
                            )
                            .clickable { vm.gradientIndex = i }
                    )
                }
            }
        }

        Button(
            onClick = { vm.enterEditor() },
            enabled = vm.canContinueFromBackground() && !vm.bgLoading,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Lanjut ke editor") }
    }
}

// ---------------------------------------------------------------------------------------------
// 6. Editor + export
// ---------------------------------------------------------------------------------------------

@Composable
private fun EditorStep(vm: PosterViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Bitmap?>(null) }
    var pendingLiveVideo by remember { mutableStateOf<File?>(null) }
    var pendingPosterVideo by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf(false) }

    val isFotoLive = vm.isFotoLiveMode
    val isVideoMode = vm.isVideoMode
    val isAnimatedMode = isFotoLive || isVideoMode

    var livePhotoTimeSec by remember { mutableStateOf<Float?>(null) }
    var exportVideoBgFrame by remember { mutableStateOf<Bitmap?>(null) }
    var targetFrameSeq by remember { mutableIntStateOf(0) }
    val recordedFrameSeq = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    var isPreviewingLivePhoto by remember { mutableStateOf(false) }
    var isExportingLivePhoto by remember { mutableStateOf(false) }
    var liveExportProgress by remember { mutableFloatStateOf(0f) }
    var exportStageText by remember { mutableStateOf<String?>(null) }
    var showVideoAudioDialog by remember { mutableStateOf(false) }
    var showAnimSpeedDialog by remember { mutableStateOf(false) }
    var previewJob by remember { mutableStateOf<Job?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val bmp = pending
        val motionJpg = pendingLiveVideo
        val posterMp4 = pendingPosterVideo
        pending = null
        pendingLiveVideo = null
        pendingPosterVideo = null
        if (granted && bmp != null) {
            vm.save(bmp) { result -> message = resultMessage(result); busy = false }
        } else if (granted && motionJpg != null) {
            vm.saveLivePhotoFile(motionJpg) { result ->
                message = resultMessage(result)
                busy = false
                isExportingLivePhoto = false
                exportStageText = null
            }
        } else if (granted && posterMp4 != null) {
            vm.savePosterVideoFile(posterMp4) { result ->
                message = resultMessage(result)
                busy = false
                isExportingLivePhoto = false
                exportStageText = null
            }
        } else {
            busy = false
            isExportingLivePhoto = false
            exportStageText = null
            message = "Izin penyimpanan ditolak. Gunakan tombol Bagikan, atau izinkan penyimpanan di pengaturan."
        }
    }

    suspend fun capture(): Bitmap? = try {
        layer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
    } catch (_: Exception) {
        null
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        livePhotoTimeSec = null
        isPreviewingLivePhoto = false
    }

    fun playLivePhotoPreview() {
        if (!isAnimatedMode || isExportingLivePhoto) return
        previewJob?.cancel()
        vm.select(null)
        vm.prepareLivePhotoMode2()
        previewJob = scope.launch {
            isPreviewingLivePhoto = true
            try {
                livePhotoTimeSec = 0f
                val startNs = withFrameNanos { it }
                if (isVideoMode) {
                    val loopDurSec = vm.videoDurationSec.coerceIn(3, 300).toFloat()
                    while (true) {
                        val nowNs = withFrameNanos { it }
                        val elapsedSec = ((nowNs - startNs).coerceAtLeast(0L).toDouble() / 1_000_000_000.0).toFloat()
                        livePhotoTimeSec = elapsedSec % loopDurSec
                    }
                } else {
                    val durationNs = PosterLivePhotoSpec.DURATION_MS * 1_000_000L
                    while (true) {
                        val nowNs = withFrameNanos { it }
                        val elapsedNs = (nowNs - startNs).coerceAtLeast(0L)
                        if (elapsedNs >= durationNs) break
                        val sec = (elapsedNs.toDouble() / 1_000_000_000.0).toFloat()
                        livePhotoTimeSec = if (sec >= PosterLivePhotoSpec.SETTLED_STATIC_SEC) null else sec
                    }
                }
            } finally {
                livePhotoTimeSec = null
                isPreviewingLivePhoto = false
            }
        }
    }

    fun togglePreview() {
        if (isPreviewingLivePhoto) stopPreview() else playLivePhotoPreview()
    }

    // Putar pratinjau otomatis saat masuk / beralih ke Mode Foto Live atau Video
    LaunchedEffect(vm.outputFormat, vm.mode) {
        if (vm.isFotoLiveMode || vm.isVideoMode) {
            playLivePhotoPreview()
        } else {
            stopPreview()
        }
    }

    // Jika user memilih elemen untuk digeser/edit saat pratinjau Video sedang berjalan, jeda pratinjau agar mudah diatur
    LaunchedEffect(vm.selectedId) {
        if (vm.selectedId != null && vm.isVideoMode && isPreviewingLivePhoto) {
            stopPreview()
        }
    }

    fun doExportMotionPhoto(shareAfter: Boolean) {
        if (busy || isExportingLivePhoto) return
        stopPreview()
        busy = true
        isExportingLivePhoto = true
        liveExportProgress = 0f
        exportStageText = "Merender Foto Live resolusi penuh..."
        vm.select(null)
        vm.prepareLivePhotoMode2()

        scope.launch {
            var cutoutSession: VideoForegroundCutoutSession? = null
            try {
                val vb = vm.videoBackground
                if (vb != null && vm.videoCutoutMode != VideoCutoutEngineMode.OFF) {
                    cutoutSession = vm.prepareVideoCutoutSession { stage ->
                        exportStageText = stage
                    }
                }
                val (origW, origH) = vm.targetExportResolution()
                val tempJpegFile = vm.createTempLivePhotoFile()
                val activeCutout = cutoutSession

                val result = PosterLiveVideoExporter.exportMotionPhotoNative(
                    outputJpegFile = tempJpegFile,
                    origWidth = origW,
                    origHeight = origH,
                    renderStillBitmap = { targetW, targetH ->
                        val renderer = withContext(Dispatchers.Main) {
                            vm.createNativeRenderer(
                                width = targetW,
                                height = targetH,
                                loopContinuous = false,
                                animDurationSec = PosterLivePhotoSpec.DURATION_SEC,
                            )
                        }
                        var firstBg: Bitmap? = null
                        val firstReader = if (vb != null) {
                            withContext(Dispatchers.IO) {
                                SequentialVideoFrameReader(context, vb.uri, vb.durationMs, maxSide = max(targetW, targetH))
                            }
                        } else null
                        try {
                            firstBg = firstReader?.readFrameDirectAtUs(0L)
                            val firstFg = if (firstBg != null && activeCutout != null) {
                                activeCutout.extractForeground(firstBg, 0f)
                            } else null
                            renderer.renderStaticBitmap(
                                videoBgFrame = firstBg,
                                videoFgCutoutFrame = firstFg,
                            )
                        } finally {
                            renderer.release()
                            try { firstReader?.release() } catch (_: Exception) {}
                        }
                    },
                    createMicroVideoSession = { videoW, videoH ->
                        val renderer = withContext(Dispatchers.Main) {
                            vm.createNativeRenderer(
                                width = videoW,
                                height = videoH,
                                loopContinuous = false,
                                animDurationSec = PosterLivePhotoSpec.DURATION_SEC,
                            )
                        }
                        val reader = if (vb != null) {
                            SequentialVideoFrameReader(context, vb.uri, vb.durationMs, maxSide = max(videoW, videoH))
                        } else null
                        object : PosterLiveVideoExporter.NativeLivePhotoRenderSession {
                            override suspend fun renderFrame(
                                canvas: android.graphics.Canvas,
                                frameIndex: Int,
                                totalFrames: Int,
                                timeSec: Float?,
                            ) {
                                val bgUs = ((timeSec ?: 0f) * 1_000_000f).toLong()
                                val bgFrame = reader?.readFrameDirectAtUs(bgUs)
                                val fgFrame = if (bgFrame != null && activeCutout != null) {
                                    activeCutout.extractForeground(bgFrame, timeSec ?: 0f)
                                } else null
                                renderer.renderFrame(
                                    canvas = canvas,
                                    timeSec = timeSec,
                                    videoBgFrame = bgFrame,
                                    videoFgCutoutFrame = fgFrame,
                                )
                            }

                            override fun release() {
                                renderer.release()
                                try { reader?.release() } catch (_: Exception) {}
                            }
                        }
                    },
                    onProgress = { p ->
                        liveExportProgress = p
                        exportStageText = "Merender Foto Live HD (${(p * 100).toInt()}%)..."
                    },
                )

                val outFile = result.getOrNull()
                if (outFile == null) {
                    busy = false
                    isExportingLivePhoto = false
                    exportStageText = null
                    message = result.exceptionOrNull()?.message ?: "Gagal membuat Foto Live / Motion Photo"
                    return@launch
                }

                if (shareAfter) {
                    busy = false
                    isExportingLivePhoto = false
                    exportStageText = null
                    val uri = vm.shareLivePhotoFile(outFile)
                    if (uri == null) {
                        message = "Gagal menyiapkan Foto Live untuk dibagikan"
                    } else {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "image/jpeg"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, "Bagikan Foto Live (Motion Photo .JPG)"))
                    }
                } else {
                    val noticeSuffix = vm.videoCutoutNotice?.let { "\n\nCatatan: $it" }.orEmpty()
                    vm.saveLivePhotoFile(outFile) { saveRes ->
                        if (saveRes is PosterSaveResult.NeedsPermission) {
                            pendingLiveVideo = outFile
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            }
                        } else {
                            busy = false
                            isExportingLivePhoto = false
                            exportStageText = null
                            message = resultMessage(saveRes) + noticeSuffix
                        }
                    }
                }
            } finally {
                try { cutoutSession?.release() } catch (_: Exception) {}
            }
        }
    }

    fun doExportPosterVideo(shareAfter: Boolean) {
        if (busy || isExportingLivePhoto) return
        stopPreview()
        busy = true
        isExportingLivePhoto = true
        liveExportProgress = 0f
        exportStageText = "Menyiapkan render video ${vm.videoQuality.label}..."
        vm.select(null)
        vm.prepareLivePhotoMode2()

        scope.launch {
            var cutoutSession: VideoForegroundCutoutSession? = null
            var tempBgAudioFile: File? = null
            try {
                // 1. Siapkan audio (lagu pilihan / audio video background / tanpa audio)
                val audioResult = vm.resolveVideoAudioFile { stage, prog ->
                    exportStageText = stage
                    liveExportProgress = prog
                }
                if (audioResult.isFailure && vm.videoAudioSource == VideoAudioSource.SONG) {
                    val err = audioResult.exceptionOrNull()?.message ?: "Gagal memuat audio lagu"
                    busy = false
                    isExportingLivePhoto = false
                    exportStageText = null
                    message = "Gagal menyiapkan lagu pengiring: $err. Coba lagi atau ubah sumber audio."
                    return@launch
                }
                val audioFile = audioResult.getOrNull()
                if (vm.videoAudioSource == VideoAudioSource.BACKGROUND_VIDEO) {
                    tempBgAudioFile = audioFile
                }

                // 2. Siapkan Video Background Remover (Cloud AI BiRefNet A10G atau AI Lokal ML Kit STREAM_MODE)
                val vb = vm.videoBackground
                if (vb != null && vm.videoCutoutMode != VideoCutoutEngineMode.OFF) {
                    cutoutSession = vm.prepareVideoCutoutSession { stage ->
                        exportStageText = stage
                    }
                }

                val (origW, origH) = vm.targetExportResolution()
                val tempMp4File = vm.createTempPosterVideoFile()
                val durSec = vm.videoDurationSec.coerceIn(3, 300).toFloat()
                val quality = vm.videoQuality
                val activeCutout = cutoutSession

                // 3. Render 100% off-screen pada resolusi penuh (1080p Full HD / 720p HD) tanpa VSync stall
                val result = PosterLiveVideoExporter.exportPosterVideoNative(
                    outputFile = tempMp4File,
                    origWidth = origW,
                    origHeight = origH,
                    durationSec = durSec,
                    quality = quality,
                    audioFile = audioFile,
                    createFrameSession = { videoW, videoH ->
                        val renderer = withContext(Dispatchers.Main) {
                            vm.createNativeRenderer(
                                width = videoW,
                                height = videoH,
                                loopContinuous = true,
                                animDurationSec = durSec,
                            )
                        }
                        val reader = if (vb != null) {
                            SequentialVideoFrameReader(context, vb.uri, vb.durationMs, maxSide = max(videoW, videoH))
                        } else null
                        object : PosterLiveVideoExporter.NativeVideoRenderSession {
                            override suspend fun renderFrame(
                                canvas: android.graphics.Canvas,
                                frameIndex: Int,
                                totalFrames: Int,
                                timeSec: Float,
                            ) {
                                val bgFrame = reader?.readFrameDirectAtUs((timeSec * 1_000_000f).toLong())
                                val fgFrame = if (bgFrame != null && activeCutout != null) {
                                    activeCutout.extractForeground(bgFrame, timeSec)
                                } else null
                                renderer.renderFrame(
                                    canvas = canvas,
                                    timeSec = timeSec,
                                    videoBgFrame = bgFrame,
                                    videoFgCutoutFrame = fgFrame,
                                )
                            }

                            override fun release() {
                                renderer.release()
                                try { reader?.release() } catch (_: Exception) {}
                            }
                        }
                    },
                    onProgress = { stage, p ->
                        exportStageText = stage
                        liveExportProgress = (0.18f + p * 0.82f).coerceIn(0f, 1f)
                    },
                )

                val outFile = result.getOrNull()
                if (outFile == null) {
                    busy = false
                    isExportingLivePhoto = false
                    exportStageText = null
                    message = result.exceptionOrNull()?.message ?: "Gagal merender video poster"
                    return@launch
                }

                if (shareAfter) {
                    busy = false
                    isExportingLivePhoto = false
                    exportStageText = null
                    val uri = vm.sharePosterVideoFile(outFile)
                    if (uri == null) {
                        message = "Gagal menyiapkan video untuk dibagikan"
                    } else {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, "Bagikan Poster Video (.MP4)"))
                    }
                } else {
                    val noticeSuffix = vm.videoCutoutNotice?.let { "\n\nCatatan: $it" }.orEmpty()
                    vm.savePosterVideoFile(outFile) { saveRes ->
                        if (saveRes is PosterSaveResult.NeedsPermission) {
                            pendingPosterVideo = outFile
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            }
                        } else {
                            busy = false
                            isExportingLivePhoto = false
                            exportStageText = null
                            message = resultMessage(saveRes) + noticeSuffix
                        }
                    }
                }
            } finally {
                try { cutoutSession?.release() } catch (_: Exception) {}
                try { tempBgAudioFile?.delete() } catch (_: Exception) {}
            }
        }
    }

    suspend fun renderStaticExportBitmap(): Bitmap? {
        if (vm.mode != PosterMode.PHOTO3D) {
            withFrameNanos { }
            return capture()
        }
        vm.select(null)
        vm.prepareLivePhotoMode2()
        val (origW, origH) = vm.targetExportResolution()
        val vb = vm.videoBackground
        val renderer = vm.createNativeRenderer(
            width = origW,
            height = origH,
            loopContinuous = false,
            animDurationSec = PosterLivePhotoSpec.DURATION_SEC,
        )
        var cutoutSession: VideoForegroundCutoutSession? = null
        var reader: SequentialVideoFrameReader? = null
        return try {
            if (vb != null) {
                if (vm.videoCutoutMode != VideoCutoutEngineMode.OFF) {
                    cutoutSession = vm.prepareVideoCutoutSession { }
                }
                reader = withContext(Dispatchers.IO) {
                    SequentialVideoFrameReader(context, vb.uri, vb.durationMs, maxSide = max(origW, origH))
                }
            }
            val activeReader = reader
            val activeCutout = cutoutSession
            withContext(Dispatchers.Default) {
                val firstBg = activeReader?.readFrameDirectAtUs(0L)
                val firstFg = if (firstBg != null && activeCutout != null) {
                    activeCutout.extractForeground(firstBg, 0f)
                } else null
                renderer.renderStaticBitmap(
                    videoBgFrame = firstBg,
                    videoFgCutoutFrame = firstFg,
                )
            }
        } catch (_: Throwable) {
            null
        } finally {
            renderer.release()
            try { reader?.release() } catch (_: Exception) {}
            try { cutoutSession?.release() } catch (_: Exception) {}
        }
    }

    fun doSaveStatic() {
        if (busy) return
        stopPreview()
        busy = true
        scope.launch {
            val bmp = renderStaticExportBitmap()
            if (bmp == null) {
                busy = false
                message = "Gagal membuat gambar poster"
                return@launch
            }
            vm.save(bmp) { result ->
                if (result is PosterSaveResult.NeedsPermission) {
                    pending = bmp
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    }
                } else {
                    message = resultMessage(result)
                    busy = false
                }
            }
        }
    }

    fun doShareStatic() {
        if (busy) return
        stopPreview()
        busy = true
        scope.launch {
            val bmp = renderStaticExportBitmap()
            if (bmp == null) {
                busy = false
                message = "Gagal membuat gambar poster"
                return@launch
            }
            vm.share(bmp) { uri ->
                busy = false
                if (uri == null) {
                    message = "Gagal menyiapkan gambar untuk dibagikan"
                } else {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, "Bagikan poster"))
                }
            }
        }
    }

    val displayedVideoBgFrame = when {
        isExportingLivePhoto && exportVideoBgFrame != null -> exportVideoBgFrame
        vm.videoBackground != null -> vm.previewVideoFrameAt(livePhotoTimeSec)
        else -> null
    }

    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            val availW = maxWidth
            val availH = maxHeight
            val posterW = min(availW.value, availH.value * vm.effectiveAspectRatio).dp
            Box(contentAlignment = Alignment.Center) {
                PosterEditorSurface(
                    vm = vm,
                    captureLayer = layer,
                    modifier = Modifier.width(posterW),
                    livePhotoTimeSec = livePhotoTimeSec,
                    animDurationSec = if (isVideoMode) vm.videoDurationSec.toFloat() else PosterLivePhotoSpec.DURATION_SEC,
                    loopContinuous = isVideoMode,
                    videoBgFrame = displayedVideoBgFrame,
                    frameSeq = targetFrameSeq,
                    onFrameRecorded = { seq -> recordedFrameSeq.set(seq) },
                )

                // Badge interaktif untuk Foto Live / Video
                if (isAnimatedMode) {
                    Surface(
                        onClick = ::togglePreview,
                        shape = RoundedCornerShape(50),
                        color = if (isPreviewingLivePhoto) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                        } else {
                            Color.Black.copy(alpha = 0.62f)
                        },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (isVideoMode) {
                                Icon(
                                    if (isPreviewingLivePhoto) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            } else {
                                Canvas(Modifier.size(14.dp)) {
                                    val c = Offset(size.width / 2f, size.height / 2f)
                                    drawCircle(
                                        color = Color(0xFFFFD54F),
                                        radius = size.minDimension * 0.22f,
                                        center = c,
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = size.minDimension * 0.44f,
                                        center = c,
                                        style = Stroke(width = 1.4.dp.toPx()),
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    isVideoMode -> "VIDEO • ${vm.videoDurationSec}s"
                                    isPreviewingLivePhoto -> "LIVE • 30FPS"
                                    else -> "FOTO LIVE"
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // Bar format output (Foto | Foto Live | Video), kontrol pratinjau animasi, & pilihan lagu video
        if (vm.mode == PosterMode.PHOTO3D) {
            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PosterOutputFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = vm.outputFormat == fmt,
                            onClick = { vm.changeOutputFormat(fmt) },
                            enabled = !busy,
                            label = { Text(fmt.label) },
                        )
                    }
                    if (isAnimatedMode) {
                        FilterChip(
                            selected = isPreviewingLivePhoto,
                            onClick = ::togglePreview,
                            enabled = !busy,
                            leadingIcon = {
                                Icon(
                                    if (isPreviewingLivePhoto) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(if (isPreviewingLivePhoto) "Jeda" else "Pratinjau") },
                        )
                        FotoLiveAnimMode.entries.forEach { anim ->
                            FilterChip(
                                selected = vm.fotoLiveAnimMode == anim,
                                onClick = {
                                    vm.fotoLiveAnimMode = anim
                                    playLivePhotoPreview()
                                },
                                enabled = !busy,
                                label = { Text(anim.label) },
                            )
                        }
                        val speedLabel = when (vm.fotoLiveAnimMode) {
                            FotoLiveAnimMode.WAVE -> "Wave ${formatSpeedX(vm.waveSpeed)}"
                            FotoLiveAnimMode.FLIPPED -> "Flip ${formatSpeedX(vm.flipSpeed)}"
                            FotoLiveAnimMode.WAVE_AND_FLIP ->
                                "W ${formatSpeedX(vm.waveSpeed)} • F ${formatSpeedX(vm.flipSpeed)}"
                        }
                        FilterChip(
                            selected = vm.waveSpeed != 1.0f || vm.flipSpeed != 1.0f,
                            onClick = { showAnimSpeedDialog = true },
                            enabled = !busy,
                            leadingIcon = {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(speedLabel) },
                        )
                    }
                    if (isVideoMode) {
                        val qualShort = if (vm.videoQuality == PosterVideoQuality.FHD_1080) "1080p" else "720p"
                        val audioBadge = when (vm.videoAudioSource) {
                            VideoAudioSource.SONG -> {
                                val title = vm.videoAudioSong?.title ?: vm.cards.firstOrNull()?.song?.title ?: "Pilih Lagu"
                                val short = if (title.length > 14) "${title.take(14)}…" else title
                                "$short • ${vm.videoDurationSec}s • $qualShort"
                            }
                            VideoAudioSource.BACKGROUND_VIDEO -> "Audio BG • ${vm.videoDurationSec}s • $qualShort"
                            VideoAudioSource.MUTE -> "Tanpa Audio • ${vm.videoDurationSec}s • $qualShort"
                        }
                        FilterChip(
                            selected = true,
                            onClick = { showVideoAudioDialog = true },
                            enabled = !busy,
                            leadingIcon = {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(audioBadge) },
                        )
                    }
                }
            }
        }

        if (isExportingLivePhoto && !exportStageText.isNullOrBlank()) {
            Text(
                text = exportStageText.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        EditorPanel(
            vm = vm,
            onOpenVideoAudioDialog = { showVideoAudioDialog = true },
            onReplayPreview = ::playLivePhotoPreview,
        )
        Surface(
            tonalElevation = 4.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        when {
                            isVideoMode -> doExportPosterVideo(shareAfter = true)
                            isFotoLive -> doExportMotionPhoto(shareAfter = true)
                            else -> doShareStatic()
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            isVideoMode -> "Bagikan Video"
                            isFotoLive -> "Bagikan FotoLive"
                            else -> "Bagikan"
                        }
                    )
                }
                Button(
                    onClick = {
                        when {
                            isVideoMode -> doExportPosterVideo(shareAfter = false)
                            isFotoLive -> doExportMotionPhoto(shareAfter = false)
                            else -> doSaveStatic()
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        if (isExportingLivePhoto) {
                            Spacer(Modifier.width(8.dp))
                            Text("${(liveExportProgress * 100).toInt()}%")
                        }
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isVideoMode -> "Simpan Video"
                                isFotoLive -> "Simpan FotoLive"
                                else -> "Simpan"
                            }
                        )
                    }
                }
            }
        }
    }

    if (showVideoAudioDialog) {
        VideoAudioDurationDialog(
            vm = vm,
            onDismiss = { showVideoAudioDialog = false },
        )
    }

    if (showAnimSpeedDialog) {
        AnimSpeedDialog(
            vm = vm,
            onDismiss = { showAnimSpeedDialog = false },
            onApplyAndPreview = {
                showAnimSpeedDialog = false
                playLivePhotoPreview()
            },
        )
    }

    if (message != null) {
        AlertDialog(
            onDismissRequest = { message = null },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
            title = { Text("Poster") },
            text = { Text(message.orEmpty()) },
        )
    }
}

private fun formatSecMmSs(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

private fun formatSpeedX(speed: Float): String =
    String.format(java.util.Locale.US, "%.1fx", speed)

private val SPEED_PRESETS = listOf(0.5f, 1.0f, 1.5f, 2.0f)

@Composable
private fun AnimSpeedDialog(
    vm: PosterViewModel,
    onDismiss: () -> Unit,
    onApplyAndPreview: () -> Unit,
) {
    val showWave = vm.fotoLiveAnimMode != FotoLiveAnimMode.FLIPPED
    val showFlip = vm.fotoLiveAnimMode != FotoLiveAnimMode.WAVE

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kecepatan Wave & Flip") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Atur seberapa pelan atau cepat gerakan animasi kartu (berlaku untuk pratinjau, Foto Live, dan ekspor Video).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (showWave) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Kecepatan Wave", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            Text(
                                formatSpeedX(vm.waveSpeed),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Slider(
                            value = vm.waveSpeed.coerceIn(0.3f, 2.5f),
                            onValueChange = { vm.waveSpeed = (kotlin.math.round(it * 10f) / 10f).coerceIn(0.3f, 2.5f) },
                            valueRange = 0.3f..2.5f,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SPEED_PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = kotlin.math.abs(vm.waveSpeed - preset) < 0.05f,
                                    onClick = { vm.waveSpeed = preset },
                                    label = { Text(formatSpeedX(preset)) },
                                )
                            }
                        }
                    }
                }

                if (showFlip) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Kecepatan Flip 3D", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            Text(
                                formatSpeedX(vm.flipSpeed),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Slider(
                            value = vm.flipSpeed.coerceIn(0.4f, 2.5f),
                            onValueChange = { vm.flipSpeed = (kotlin.math.round(it * 10f) / 10f).coerceIn(0.4f, 2.5f) },
                            valueRange = 0.4f..2.5f,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SPEED_PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = kotlin.math.abs(vm.flipSpeed - preset) < 0.05f,
                                    onClick = { vm.flipSpeed = preset },
                                    label = { Text(formatSpeedX(preset)) },
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    vm.waveSpeed = 1.0f
                    vm.flipSpeed = 1.0f
                }
            ) { Text("Reset 1.0x") }
        },
        confirmButton = {
            TextButton(onClick = onApplyAndPreview) { Text("Pratinjau") }
        },
    )
}

@Composable
private fun VideoCutoutEngineSection(vm: PosterViewModel) {
    var showTokenDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Video Background Remover (Subjek di depan kartu)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            VideoCutoutEngineMode.entries.forEach { modeOpt ->
                FilterChip(
                    selected = vm.videoCutoutMode == modeOpt,
                    onClick = { vm.videoCutoutMode = modeOpt },
                    label = { Text(modeOpt.label) },
                )
            }
        }
        Text(
            vm.videoCutoutMode.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (vm.videoCutoutMode == VideoCutoutEngineMode.CLOUD_BIREFNET) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    if (vm.hfVideoBgToken.isNotBlank()) "HF Token aktif (kuota A10G lebih besar)"
                    else "Mode gratis tanpa key (fallback otomatis ke AI Lokal)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { showTokenDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(if (vm.hfVideoBgToken.isNotBlank()) "Ubah Token" else "HF Token (Opsional)")
                }
            }
        }
        vm.videoCutoutNotice?.let { notice ->
            Text(
                notice,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }

    if (showTokenDialog) {
        var tokenDraft by remember(vm.hfVideoBgToken) { mutableStateOf(vm.hfVideoBgToken) }
        AlertDialog(
            onDismissRequest = { showTokenDialog = false },
            title = { Text("HuggingFace Token (Opsional)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Engine Cloud AI BiRefNet A10G berjalan gratis tanpa token, namun kuota IP publik ZeroGPU terbatas. " +
                            "Buat token Read gratis di huggingface.co/settings/tokens (dimulai hf_...) untuk kuota lebih besar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = tokenDraft,
                        onValueChange = { tokenDraft = it },
                        label = { Text("HF Token (hf_...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.updateHfVideoBgToken(tokenDraft)
                        showTokenDialog = false
                    },
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        vm.updateHfVideoBgToken("")
                        showTokenDialog = false
                    },
                ) { Text("Hapus / Batal") }
            },
        )
    }
}

@Composable
private fun PosterLyricEndpointRow(
    badgeText: String,
    badgeColor: Color,
    badgeTextColor: Color,
    lyricText: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = badgeColor,
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeTextColor,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Text(
            text = lyricText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun VideoAudioDurationDialog(
    vm: PosterViewModel,
    onDismiss: () -> Unit,
) {
    val allPlaylistSongs by vm.playlistSongs.collectAsState()
    val candidateSongs = remember(vm.selectedSongs.toList(), allPlaylistSongs) {
        val seen = LinkedHashSet<String>()
        val list = ArrayList<PosterSong>()
        vm.selectedSongs.forEach { if (seen.add(it.id)) list.add(it) }
        allPlaylistSongs.forEach { if (seen.add(it.id)) list.add(it) }
        list
    }
    val activeSong = vm.videoAudioSong ?: candidateSongs.firstOrNull()
    val hasBgAudio = vm.videoBackground?.hasAudio == true
    val bgSec = vm.videoBackground?.let { ((it.durationMs + 500L) / 1000L).toInt().coerceIn(3, 300) }
    var showLyricLinesPicker by remember { mutableStateOf(false) }

    LaunchedEffect(activeSong?.id, vm.videoAudioSource) {
        if (vm.videoAudioSource == VideoAudioSource.SONG && activeSong != null) {
            if (vm.videoAudioSong == null) {
                vm.selectVideoAudioSong(activeSong)
            } else {
                vm.loadLyricsForVideoSong(activeSong)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lagu, Durasi & Kualitas Video") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Kualitas Video (.MP4)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Kualitas Render Video (.MP4)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PosterVideoQuality.entries.forEach { qual ->
                            FilterChip(
                                selected = vm.videoQuality == qual,
                                onClick = { vm.videoQuality = qual },
                                label = { Text(qual.label) },
                            )
                        }
                    }
                }

                // 2. Sumber Audio
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Sumber Audio",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VideoAudioSource.entries.forEach { src ->
                            if (src == VideoAudioSource.BACKGROUND_VIDEO && !hasBgAudio) return@forEach
                            FilterChip(
                                selected = vm.videoAudioSource == src,
                                onClick = {
                                    vm.videoAudioSource = src
                                    if (src == VideoAudioSource.SONG && activeSong != null) {
                                        vm.selectVideoAudioSong(activeSong)
                                    }
                                },
                                label = { Text(src.label) },
                            )
                        }
                    }
                }

                // 3. Durasi & Rentang Waktu Klip (Bebas + Pratinjau Lirik Sinkron seperti Video Lyrics)
                if (vm.videoAudioSource == VideoAudioSource.SONG && activeSong != null) {
                    val songDurFloat = activeSong.durationSec.coerceAtLeast(3).toFloat()
                    val clampedStart = vm.videoAudioStartSec.coerceIn(0f, (songDurFloat - 3f).coerceAtLeast(0f))
                    val clampedEnd = vm.videoAudioEndSec.coerceIn((clampedStart + 3f).coerceAtMost(songDurFloat), songDurFloat)
                    val startInt = clampedStart.roundToInt()
                    val endInt = clampedEnd.roundToInt()
                    val selDurationSec = (endInt - startInt).coerceAtLeast(3)

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Durasi & Rentang Klip",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = "${formatSecMmSs(startInt)} – ${formatSecMmSs(endInt)} • ${selDurationSec}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            // 4 Preset Durasi (15 Detik, 30 Detik, 60 Detik, Penuh) seperti Video Lyrics
                            val presets = listOf(
                                15 to "15 Detik",
                                30 to "30 Detik",
                                60 to "60 Detik",
                                -1 to "Penuh",
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                presets.forEach { (dur, label) ->
                                    val isSelected = if (dur == -1) {
                                        clampedStart <= 1f && clampedEnd >= minOf(songDurFloat, 300f) - 1f
                                    } else {
                                        selDurationSec == dur
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { vm.applyVideoDurationPreset(dur) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surface,
                                        border = if (isSelected) null else BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        ),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }

                            if (bgSec != null) {
                                FilterChip(
                                    selected = selDurationSec == bgSec,
                                    onClick = { vm.applyVideoDurationPreset(bgSec) },
                                    label = { Text("Sesuai Durasi Video BG (${bgSec}d)") },
                                )
                            }

                            // RangeSlider bebas awal..akhir (contoh 00:00 sampai 00:30 atau bebas di bagian mana saja)
                            RangeSlider(
                                value = clampedStart..clampedEnd,
                                onValueChange = { range ->
                                    if (range.endInclusive - range.start >= 3f) {
                                        vm.updateVideoClipRange(range.start, range.endInclusive)
                                    }
                                },
                                valueRange = 0f..songDurFloat,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            // Pratinjau Lirik AWAL & AKHIR (persis seperti Video Lyrics!)
                            val lyrics = vm.videoSongLyrics
                            val startLyricText = remember(lyrics, clampedStart, vm.videoSongLyricsLoading) {
                                when {
                                    vm.videoSongLyricsLoading -> "Memuat lirik sinkron..."
                                    lyrics.isEmpty() -> "(Lirik instrumental / belum tersedia)"
                                    else -> {
                                        val startMs = (clampedStart * 1000L).toLong()
                                        lyrics.findLast { it.time <= startMs }?.text
                                            ?: lyrics.firstOrNull()?.text
                                            ?: "(Lirik instrumental / belum tersedia)"
                                    }
                                }
                            }
                            val endLyricText = remember(lyrics, clampedEnd, vm.videoSongLyricsLoading) {
                                when {
                                    vm.videoSongLyricsLoading -> "Memuat lirik sinkron..."
                                    lyrics.isEmpty() -> "(Lirik instrumental / belum tersedia)"
                                    else -> {
                                        val endMs = (clampedEnd * 1000L).toLong()
                                        lyrics.findLast { it.time <= endMs }?.text
                                            ?: lyrics.lastOrNull()?.text
                                            ?: "(Lirik instrumental / belum tersedia)"
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (vm.videoSongLyricsLoading) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Text(
                                            "Mencari lirik sinkron lagu...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                PosterLyricEndpointRow(
                                    badgeText = "AWAL ${formatSecMmSs(startInt)}",
                                    badgeColor = MaterialTheme.colorScheme.primaryContainer,
                                    badgeTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    lyricText = startLyricText,
                                )
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                )
                                PosterLyricEndpointRow(
                                    badgeText = "AKHIR ${formatSecMmSs(endInt)}",
                                    badgeColor = MaterialTheme.colorScheme.secondaryContainer,
                                    badgeTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    lyricText = endLyricText,
                                )
                                if (lyrics.isNotEmpty()) {
                                    TextButton(
                                        onClick = { showLyricLinesPicker = !showLyricLinesPicker },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            if (showLyricLinesPicker) "Tutup daftar baris lirik"
                                            else "Pilih titik awal dari baris lirik (${lyrics.size} baris)",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    if (showLyricLinesPicker) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 150.dp)
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            lyrics.forEach { entry ->
                                                val secF = (entry.time / 1000f).coerceIn(0f, (songDurFloat - 3f).coerceAtLeast(0f))
                                                val isActive = entry.time in ((clampedStart * 1000L).toLong())..((clampedEnd * 1000L).toLong())
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(
                                                            if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                                            else Color.Transparent
                                                        )
                                                        .clickable {
                                                            val keepDur = (clampedEnd - clampedStart).coerceAtLeast(3f)
                                                            val newEnd = (secF + keepDur).coerceAtMost(songDurFloat)
                                                            vm.updateVideoClipRange(secF, newEnd)
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        formatSecMmSs(secF.roundToInt()),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                    Text(
                                                        entry.text,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Daftar Lagu Pengiring
                    Text(
                        "Pilih Lagu Pengiring:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    candidateSongs.forEach { song ->
                        val selected = activeSong.id == song.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else Color.Transparent
                                )
                                .clickable { vm.selectVideoAudioSong(song) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = song.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                Text(
                                    "${song.artist} • ${formatSecMmSs(song.durationSec)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                } else {
                    // Tanpa lagu (Audio Video BG atau Mute) -> durasi bebas 3..120 detik
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Durasi Video (.MP4)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "${vm.videoDurationSec} detik",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(10, 15, 30, 60).forEach { sec ->
                                    FilterChip(
                                        selected = vm.videoDurationSec == sec,
                                        onClick = { vm.updateVideoDurationSec(sec) },
                                        label = { Text("${sec}d") },
                                    )
                                }
                                if (bgSec != null) {
                                    FilterChip(
                                        selected = vm.videoDurationSec == bgSec,
                                        onClick = { vm.updateVideoDurationSec(bgSec) },
                                        label = { Text("Sesuai BG (${bgSec}d)") },
                                    )
                                }
                            }
                            Slider(
                                value = vm.manualVideoDurationSec.coerceIn(3, 120).toFloat(),
                                onValueChange = { vm.manualVideoDurationSec = it.roundToInt().coerceIn(3, 120) },
                                valueRange = 3f..120f,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Selesai") }
        },
    )
}

private fun resultMessage(result: PosterSaveResult): String = when (result) {
    is PosterSaveResult.Success -> "Poster tersimpan di ${result.label}"
    PosterSaveResult.NeedsPermission -> "Izin penyimpanan diperlukan untuk menyimpan poster"
    is PosterSaveResult.Failed -> "Gagal menyimpan: ${result.message}"
}

private enum class EditorTab {
    ELEMENT,
    STICKER,
    CANVAS,
}

private fun kindShort(kind: ElementKind): String = when (kind) {
    ElementKind.CARD -> "Kartu"
    ElementKind.CUTOUT -> "Karakter"
    ElementKind.BACKGROUND -> "Background"
    ElementKind.STICKER -> "Stiker"
}

@Composable
private fun EditorPanel(
    vm: PosterViewModel,
    onOpenVideoAudioDialog: () -> Unit = {},
    onReplayPreview: () -> Unit = {},
) {
    val sel = vm.selected
    var selectedTab by remember { mutableStateOf(EditorTab.ELEMENT) }
    val customBgPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.setCustomMode2Background(uri)
    }
    val customVideoBgPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val uri = res.data?.data
        if (uri != null) vm.setVideoBackground(uri, autoSwitchToVideo = true)
    }
    fun launchEditorVideoPicker() {
        try {
            customVideoBgPicker.launch(createVideoDocumentIntent())
        } catch (_: Exception) {
            try {
                customVideoBgPicker.launch(createVideoFallbackIntent())
            } catch (_: Exception) {
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 210.dp, max = 265.dp)
            .background(MaterialTheme.colorScheme.surface),
    ) {
        // Baris Pilih Layer Cepat: memudahkan memilih Karakter saja, Background saja, atau Kartu tanpa salah sentuh
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Pilih Layer:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val cutoutElements = vm.elements.filter { it.kind == ElementKind.CUTOUT }
            cutoutElements.forEachIndexed { idx, el ->
                val label = if (cutoutElements.size == 1) "Karakter" else "Karakter ${idx + 1}"
                FilterChip(
                    selected = sel?.id == el.id,
                    onClick = {
                        vm.select(el.id)
                        selectedTab = EditorTab.ELEMENT
                    },
                    label = { Text(label) },
                )
            }
            val bgElements = vm.elements.filter { it.kind == ElementKind.BACKGROUND }
            bgElements.forEachIndexed { idx, el ->
                val label = if (bgElements.size == 1) "Background" else "BG ${idx + 1}"
                FilterChip(
                    selected = sel?.id == el.id,
                    onClick = {
                        vm.select(el.id)
                        selectedTab = EditorTab.ELEMENT
                    },
                    label = { Text(label) },
                )
            }
            val cardElements = vm.elements.filter { it.kind == ElementKind.CARD }
            cardElements.forEachIndexed { idx, el ->
                val songTitle = vm.cards.getOrNull(el.refIndex)?.song?.title
                val shortTitle = songTitle?.take(12)?.let { if (songTitle.length > 12) "$it…" else it } ?: "Kartu ${idx + 1}"
                FilterChip(
                    selected = sel?.id == el.id,
                    onClick = {
                        vm.select(el.id)
                        selectedTab = EditorTab.ELEMENT
                    },
                    label = { Text(shortTitle) },
                )
            }
        }

        TabRow(
            selectedTabIndex = selectedTab.ordinal,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Tab(
                selected = selectedTab == EditorTab.ELEMENT,
                onClick = { selectedTab = EditorTab.ELEMENT },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (sel != null) "Elemen (${kindShort(sel.kind)})" else "Elemen")
                    }
                },
            )
            Tab(
                selected = selectedTab == EditorTab.STICKER,
                onClick = { selectedTab = EditorTab.STICKER },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stiker Bintang")
                    }
                },
            )
            Tab(
                selected = selectedTab == EditorTab.CANVAS,
                onClick = { selectedTab = EditorTab.CANVAS },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Resolusi & Kanvas")
                    }
                },
            )
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            when (selectedTab) {
                EditorTab.ELEMENT -> {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (sel == null) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Ketuk tombol 'Karakter', 'Background', atau kartu di atas (atau ketuk langsung di kanvas) untuk menggerakkan karakternya saja atau background-nya saja.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            val kindLabel = when (sel.kind) {
                                ElementKind.CARD -> "Kartu lagu"
                                ElementKind.CUTOUT -> "Karakter (Terpisah dari Background)"
                                ElementKind.BACKGROUND -> "Background (Terpisah dari Karakter)"
                                ElementKind.STICKER -> "Stiker Bintang"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    kindLabel,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { vm.resetSelectedElement() }) {
                                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset elemen ini")
                                }
                                IconButton(onClick = { vm.bringForward() }) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Maju satu layer")
                                }
                                IconButton(onClick = { vm.sendBackward() }) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Mundur satu layer")
                                }
                                if (sel.kind == ElementKind.CUTOUT || sel.kind == ElementKind.BACKGROUND || sel.kind == ElementKind.STICKER) {
                                    IconButton(onClick = { vm.flipSelected() }) {
                                        Icon(Icons.Rounded.Flip, contentDescription = "Balik horizontal")
                                    }
                                }
                                IconButton(onClick = { vm.deleteSelected() }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Hapus elemen",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }

                            SliderRow(
                                "Posisi X (kiri / kanan)",
                                sel.cx.coerceIn(-0.5f, 1.5f),
                                -0.5f..1.5f,
                                onChange = { vm.setSelectedX(it) },
                            )
                            SliderRow(
                                "Posisi Y (atas / bawah)",
                                sel.cy.coerceIn(-0.5f, 1.5f),
                                -0.5f..1.5f,
                                onChange = { vm.setSelectedY(it) },
                            )
                            SliderRow("Ukuran", sel.scale, 0.15f..3.5f, onChange = { vm.setSelectedScale(it) })
                            SliderRow(
                                "Sudut (putar)",
                                sel.rotation.coerceIn(-180f, 180f),
                                -180f..180f,
                                onChange = { vm.setSelectedRotation(it) },
                            )

                            if (sel.kind == ElementKind.CARD) {
                                SliderRow(
                                    "Miring kiri / kanan",
                                    sel.rotY.coerceIn(-70f, 70f),
                                    -70f..70f,
                                    onChange = { vm.setSelectedTiltY(it) },
                                )
                                SliderRow(
                                    "Miring atas / bawah",
                                    sel.rotX.coerceIn(-70f, 70f),
                                    -70f..70f,
                                    onChange = { vm.setSelectedTiltX(it) },
                                )
                                val card = vm.cards.getOrNull(sel.refIndex)
                                if (card != null) {
                                    if (vm.mode == PosterMode.PHOTO3D) {
                                        Text(
                                            "Tema Kartu Mode 2",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Row(
                                            Modifier.horizontalScroll(rememberScrollState()),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Mode2CardTheme.entries.forEach { theme ->
                                                FilterChip(
                                                    selected = vm.mode2CardTheme == theme,
                                                    onClick = { vm.mode2CardTheme = theme },
                                                    label = { Text(theme.label) },
                                                )
                                            }
                                        }
                                    }
                                    SliderRow(
                                        "Posisi progress lagu",
                                        card.progress,
                                        0f..1f,
                                        onChange = { vm.updateCardProgress(sel.refIndex, it) },
                                    )
                                    Row(
                                        Modifier.horizontalScroll(rememberScrollState()),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        FilterChip(
                                            selected = card.color == null,
                                            onClick = { vm.updateCardColor(sel.refIndex, null) },
                                            label = { Text("Otomatis") },
                                        )
                                        CARD_COLOR_PRESETS.forEach { c ->
                                            Box(
                                                Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(c))
                                                    .border(
                                                        if (card.color == c) 3.dp else 1.dp,
                                                        if (card.color == c) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.outline,
                                                        CircleShape,
                                                    )
                                                    .clickable { vm.updateCardColor(sel.refIndex, c) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                EditorTab.STICKER -> {
                    Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "Ketuk stiker bintang untuk menambahkan ke poster:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(
                            Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(STAR_STICKER_RES) { idx, resId ->
                                Card(
                                    onClick = {
                                        vm.addSticker(idx)
                                        selectedTab = EditorTab.ELEMENT
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.size(72.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .padding(6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            painter = painterResource(resId),
                                            contentDescription = "Stiker bintang ${idx + 1}",
                                            modifier = Modifier.size(54.dp),
                                            contentScale = ContentScale.Fit,
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            "Tip: Setelah ditambahkan, geser satu jari untuk pindah posisi atau dua jari untuk memutar & zoom.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
                EditorTab.CANVAS -> {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Resolusi & Rasio Poster", style = MaterialTheme.typography.labelMedium)
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PosterAspect.entries.forEach { a ->
                                FilterChip(
                                    selected = vm.aspect == a,
                                    onClick = { vm.changeAspect(a) },
                                    label = { Text(a.label) },
                                )
                            }
                        }

                        if (vm.mode == PosterMode.PHOTO3D) {
                            if (vm.isFotoLiveMode || vm.isVideoMode) {
                                Text("Mode Animasi Kartu", style = MaterialTheme.typography.labelMedium)
                                Row(
                                    Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FotoLiveAnimMode.entries.forEach { anim ->
                                        FilterChip(
                                            selected = vm.fotoLiveAnimMode == anim,
                                            onClick = {
                                                vm.fotoLiveAnimMode = anim
                                                onReplayPreview()
                                            },
                                            label = { Text(anim.label) },
                                        )
                                    }
                                }
                                if (vm.fotoLiveAnimMode != FotoLiveAnimMode.FLIPPED) {
                                    SliderRow(
                                        label = "Kecepatan Wave (${formatSpeedX(vm.waveSpeed)})",
                                        value = vm.waveSpeed.coerceIn(0.3f, 2.5f),
                                        range = 0.3f..2.5f,
                                        onChange = { vm.waveSpeed = (kotlin.math.round(it * 10f) / 10f).coerceIn(0.3f, 2.5f) },
                                        onFinished = onReplayPreview,
                                    )
                                    Row(
                                        Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        SPEED_PRESETS.forEach { preset ->
                                            FilterChip(
                                                selected = kotlin.math.abs(vm.waveSpeed - preset) < 0.05f,
                                                onClick = {
                                                    vm.waveSpeed = preset
                                                    onReplayPreview()
                                                },
                                                label = { Text(formatSpeedX(preset)) },
                                            )
                                        }
                                    }
                                }
                                if (vm.fotoLiveAnimMode != FotoLiveAnimMode.WAVE) {
                                    SliderRow(
                                        label = "Kecepatan Flip (${formatSpeedX(vm.flipSpeed)})",
                                        value = vm.flipSpeed.coerceIn(0.4f, 2.5f),
                                        range = 0.4f..2.5f,
                                        onChange = { vm.flipSpeed = (kotlin.math.round(it * 10f) / 10f).coerceIn(0.4f, 2.5f) },
                                        onFinished = onReplayPreview,
                                    )
                                    Row(
                                        Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        SPEED_PRESETS.forEach { preset ->
                                            FilterChip(
                                                selected = kotlin.math.abs(vm.flipSpeed - preset) < 0.05f,
                                                onClick = {
                                                    vm.flipSpeed = preset
                                                    onReplayPreview()
                                                },
                                                label = { Text(formatSpeedX(preset)) },
                                            )
                                        }
                                    }
                                }
                            }
                            if (vm.isVideoMode) {
                                val qualShort = if (vm.videoQuality == PosterVideoQuality.FHD_1080) "1080p" else "720p"
                                OutlinedButton(
                                    onClick = onOpenVideoAudioDialog,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Lagu, Lirik, Durasi & Kualitas (${vm.videoDurationSec}d • $qualShort)")
                                }
                            }
                            Text("Tema Kartu Mode 2", style = MaterialTheme.typography.labelMedium)
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Mode2CardTheme.entries.forEach { theme ->
                                    FilterChip(
                                        selected = vm.mode2CardTheme == theme,
                                        onClick = { vm.mode2CardTheme = theme },
                                        label = { Text(theme.label) },
                                    )
                                }
                            }
                            Text("Background (Foto atau Video)", style = MaterialTheme.typography.labelMedium)
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        customBgPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("BG Foto")
                                }
                                OutlinedButton(
                                    onClick = ::launchEditorVideoPicker,
                                    enabled = !vm.videoBgLoading,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (vm.videoBgLoading) {
                                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("BG Video")
                                    }
                                }
                            }
                            if (vm.videoBackground != null) {
                                VideoCutoutEngineSection(vm = vm)
                                TextButton(onClick = { vm.clearVideoBackground() }) {
                                    Text("Hapus Video Background")
                                }
                            } else if (vm.customMode2Bg != null) {
                                TextButton(onClick = { vm.clearCustomMode2Background() }) {
                                    Text("Pakai Background Asli")
                                }
                            }
                            vm.photoValidationMessage?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = vm.posterShine, onCheckedChange = { vm.posterShine = it })
                            Spacer(Modifier.width(8.dp))
                            Text("Efek cahaya shine pada kartu kaca", style = MaterialTheme.typography.bodyMedium)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = vm.sparkle, onCheckedChange = { vm.sparkle = it })
                            Spacer(Modifier.width(8.dp))
                            Text("Kilau bintang di sudut & tepi kartu", style = MaterialTheme.typography.bodyMedium)
                        }

                        OutlinedButton(
                            onClick = { vm.resetLayout() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Reset Semua Posisi Elemen")
                        }
                    }
                }
            }
        }
    }
}
