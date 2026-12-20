/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.ui.screens.community

import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.nanzbeatles.innertube.models.WatchEndpoint
import com.nanzbeatles.nanas.LocalPlayerAwareWindowInsets
import com.nanzbeatles.nanas.LocalPlayerConnection
import com.nanzbeatles.nanas.R
import com.nanzbeatles.nanas.cloud.BeatlesCloudViewModel
import com.nanzbeatles.nanas.cloud.CloudApiResult
import com.nanzbeatles.nanas.cloud.CloudChatMessage
import com.nanzbeatles.nanas.cloud.CloudLeaderboardEntry
import com.nanzbeatles.nanas.cloud.CloudMediaCompressor
import com.nanzbeatles.nanas.cloud.CloudPublicPlaylistDetail
import com.nanzbeatles.nanas.cloud.CloudPublicProfile
import com.nanzbeatles.nanas.cloud.CloudReportItem
import com.nanzbeatles.nanas.cloud.CloudTrackItem
import com.nanzbeatles.nanas.cloud.CloudUser
import com.nanzbeatles.nanas.constants.AppBarHeight
import com.nanzbeatles.nanas.constants.ProfileLocalAvatarUriV2Key
import com.nanzbeatles.nanas.constants.ProfileLocalBannerIsVideoKey
import com.nanzbeatles.nanas.constants.ProfileLocalBannerUriKey
import com.nanzbeatles.nanas.constants.ProfileLocalBioV2Key
import com.nanzbeatles.nanas.constants.ProfileLocalHandleV2Key
import com.nanzbeatles.nanas.constants.ProfileLocalNameV2Key
import com.nanzbeatles.nanas.playback.queues.YouTubeQueue
import com.nanzbeatles.nanas.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatEpochTime(ms: Long?): String {
    if (ms == null || ms <= 0L) return "-"
    return runCatching {
        SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(ms))
    }.getOrDefault("-")
}

@Composable
fun CloudUserBadgesRow(
    level: Int,
    levelBadgeUrl: String,
    isVerified: Boolean,
    verifiedBadgeUrl: String?,
    role: String,
    roleBadgeUrl: String?,
    isEarlyUser: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (levelBadgeUrl.isNotBlank()) {
            AsyncImage(
                model = levelBadgeUrl,
                contentDescription = "Lv.$level",
                modifier = Modifier.size(20.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                text = "Lv.$level",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        if (isVerified) {
            if (!verifiedBadgeUrl.isNullOrBlank()) {
                AsyncImage(
                    model = verifiedBadgeUrl,
                    contentDescription = "Verified",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(19.dp),
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.badge_verified),
                    contentDescription = "Verified",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        if (role == "developer" || role == "team") {
            if (!roleBadgeUrl.isNullOrBlank()) {
                AsyncImage(
                    model = roleBadgeUrl,
                    contentDescription = role,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(21.dp),
                )
            } else {
                Image(
                    painter = painterResource(
                        if (role == "developer") R.drawable.badge_role_developer
                        else R.drawable.badge_role_team
                    ),
                    contentDescription = role,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
        if (isEarlyUser) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFF59E0B).copy(alpha = 0.22f),
                border = BorderStroke(0.6.dp, Color(0xFFF59E0B)),
            ) {
                Text(
                    text = "EARLY #1-10",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFF59E0B),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun CloudVideoBannerPlayer(
    url: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose {
            runCatching { player.release() }
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                this.player = player
            }
        },
        update = { view ->
            if (view.player !== player) view.player = player
        },
    )
}

@Composable
private fun CloudAvatar(
    avatarUrl: String,
    displayName: String,
    sizeDp: Int = 44,
) {
    if (avatarUrl.isNotBlank()) {
        AsyncImage(
            model = avatarUrl,
            contentDescription = displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = displayName.firstOrNull()?.uppercase() ?: "B",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

// =========================================================================
// 1. CLOUD ACCOUNT, LOGIN/REGISTER, RESET REQUEST & E2EE YT BACKUP
// =========================================================================
@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CloudAccountScreen(
    navController: NavController,
    cloudViewModel: BeatlesCloudViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = cloudViewModel.repo
    val session by repo.sessionState.collectAsState()
    val user = session.user
    val bottomPad = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + AppBarHeight

    var authTab by rememberSaveable { mutableIntStateOf(0) } // 0 Login, 1 Register, 2 Reset Request
    var username by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var resetNote by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    // Logged-in edit states
    var editName by rememberSaveable(user?.id) { mutableStateOf(user?.displayName ?: "") }
    var editBio by rememberSaveable(user?.id) { mutableStateOf(user?.bio ?: "") }
    var showOnline by rememberSaveable(user?.id) { mutableStateOf(user?.showOnline ?: true) }
    var showHistory by rememberSaveable(user?.id) { mutableStateOf(user?.showHistory ?: true) }
    var showFavorites by rememberSaveable(user?.id) { mutableStateOf(user?.showFavorites ?: true) }

    var showSecurityForm by rememberSaveable { mutableStateOf(false) }
    var oldPass by rememberSaveable { mutableStateOf("") }
    var newPass by rememberSaveable { mutableStateOf("") }

    // Unified Local/Offline profile state (shown only when not signed into Beatles Cloud)
    var localName by rememberPreference(ProfileLocalNameV2Key, "User")
    var localHandle by rememberPreference(ProfileLocalHandleV2Key, "@user")
    var localBio by rememberPreference(ProfileLocalBioV2Key, "Belum ada bio")
    var localAvatarUri by rememberPreference(ProfileLocalAvatarUriV2Key, "")
    var localBannerUri by rememberPreference(ProfileLocalBannerUriKey, "")
    var localBannerIsVideo by rememberPreference(ProfileLocalBannerIsVideoKey, false)
    var showOfflineProfileForm by rememberSaveable { mutableStateOf(false) }
    var offName by rememberSaveable(localName) { mutableStateOf(localName) }
    var offHandle by rememberSaveable(localHandle) { mutableStateOf(localHandle) }
    var offBio by rememberSaveable(localBio) { mutableStateOf(localBio) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                feedback = "Mengompres avatar WebP (<=500 KB)..."
                val comp = CloudMediaCompressor.compressAvatarToWebp(context, uri)
                if (comp == null) {
                    feedback = "Gagal mengompres gambar avatar"
                } else if (session.isLoggedIn && user != null) {
                    when (val res = repo.uploadCompressedMedia("avatar", comp)) {
                        is CloudApiResult.Success -> feedback = "Foto profil diperbarui di Cloud!"
                        is CloudApiResult.Error -> feedback = res.message
                    }
                } else {
                    localAvatarUri = "${android.net.Uri.fromFile(comp.file)}?t=${System.currentTimeMillis()}"
                    feedback = "Foto profil lokal diperbarui!"
                }
                busy = false
            }
        }
    }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                val isVid = context.contentResolver.getType(uri)?.startsWith("video/") == true
                feedback = if (isVid) {
                    "Mengompres video banner (maks 8 detik, 5 MB)..."
                } else {
                    "Mengompres foto banner (maks 1.4 MB)..."
                }
                val comp = if (isVid) {
                    CloudMediaCompressor.compressBannerVideoToMp4(context, uri)
                } else {
                    CloudMediaCompressor.compressBannerImageToWebp(context, uri)
                }
                if (comp == null) {
                    feedback = "Gagal mengompres banner (pastikan media valid)"
                } else if (session.isLoggedIn && user != null) {
                    val kind = if (isVid) "banner_video" else "banner_image"
                    when (val res = repo.uploadCompressedMedia(kind, comp)) {
                        is CloudApiResult.Success -> feedback = "Banner profil diperbarui di Cloud!"
                        is CloudApiResult.Error -> feedback = res.message
                    }
                } else {
                    localBannerUri = "${android.net.Uri.fromFile(comp.file)}?t=${System.currentTimeMillis()}"
                    localBannerIsVideo = comp.isVideo
                    feedback = "Banner lokal diperbarui!"
                }
                busy = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kelola Profil & Akun") },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = "Kembali")
                    }
                },
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, bottomPad + 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!session.isLoggedIn || user == null) {
                item {
                    TabRow(selectedTabIndex = authTab) {
                        Tab(selected = authTab == 0, onClick = { authTab = 0; feedback = null }, text = { Text("Masuk") })
                        Tab(selected = authTab == 1, onClick = { authTab = 1; feedback = null }, text = { Text("Daftar") })
                        Tab(selected = authTab == 2, onClick = { authTab = 2; feedback = null }, text = { Text("Lupa Pass") })
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Username (huruf/angka/_/-)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (authTab == 1) {
                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    label = { Text("Nama Tampilan Unik") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (authTab != 2) {
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text("Password (min. 6 karakter)") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                OutlinedTextField(
                                    value = resetNote,
                                    onValueChange = { resetNote = it },
                                    label = { Text("Catatan verifikasi untuk Admin (opsional)") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            feedback?.let {
                                Text(it, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                            }

                            Button(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        feedback = null
                                        when (authTab) {
                                            0 -> when (val r = repo.login(username, password)) {
                                                is CloudApiResult.Success -> feedback = "Selamat datang ${r.data.displayName} (${r.data.uidLabel})!"
                                                is CloudApiResult.Error -> feedback = r.message
                                            }
                                            1 -> when (val r = repo.register(username, displayName, password)) {
                                                is CloudApiResult.Success -> feedback = "Akun dibuat dengan ID ${r.data.uidLabel}!"
                                                is CloudApiResult.Error -> feedback = r.message
                                            }
                                            else -> when (val r = repo.requestPasswordReset(username, resetNote)) {
                                                is CloudApiResult.Success -> feedback = r.data
                                                is CloudApiResult.Error -> feedback = r.message
                                            }
                                        }
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        when (authTab) {
                                            0 -> "Masuk ke Beatles Cloud"
                                            1 -> "Daftar & Dapatkan UID"
                                            else -> "Kirim Permintaan Reset ke Admin"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showOfflineProfileForm = !showOfflineProfileForm },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Edit Tampilan Profil Offline", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        "Opsional jika belum masuk Akun Beatles Cloud",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = if (showOfflineProfileForm) "Tutup" else "Buka",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            AnimatedVisibility(visible = showOfflineProfileForm) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(
                                            enabled = !busy,
                                            onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Foto Profil") }
                                        FilledTonalButton(
                                            enabled = !busy,
                                            onClick = { bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Banner") }
                                    }
                                    OutlinedTextField(
                                        value = offName,
                                        onValueChange = { offName = it },
                                        label = { Text("Nama Tampilan") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = offHandle,
                                        onValueChange = { offHandle = it },
                                        label = { Text("Username (@user)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = offBio,
                                        onValueChange = { offBio = it },
                                        label = { Text("Bio Musik") },
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (localBannerUri.isNotBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    localBannerUri = ""
                                                    localBannerIsVideo = false
                                                    feedback = "Banner lokal dihapus"
                                                },
                                                modifier = Modifier.weight(1f),
                                            ) { Text("Hapus Banner") }
                                        }
                                        Button(
                                            onClick = {
                                                localName = offName.trim().ifBlank { "User" }
                                                localHandle = offHandle.trim().let {
                                                    if (it.isBlank()) "@user" else if (it.startsWith("@")) it else "@$it"
                                                }
                                                localBio = offBio.trim().ifBlank { "Belum ada bio" }
                                                feedback = "Profil offline disimpan!"
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Simpan Lokal") }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Minimal Logged-in Profile Overview Card
                item {
                    Card(shape = RoundedCornerShape(20.dp)) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (user.bannerUrl.isNotBlank()) {
                                if (user.bannerType == "video") {
                                    CloudVideoBannerPlayer(
                                        url = user.bannerUrl,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                } else {
                                    AsyncImage(
                                        model = user.bannerUrl,
                                        contentDescription = "Banner",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(Color.Black.copy(alpha = 0.56f))
                                )
                            }
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clickable(enabled = !busy) {
                                                avatarPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                    ) {
                                        CloudAvatar(user.avatarUrl, user.displayName, sizeDp = 60)
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.edit),
                                                contentDescription = "Ubah Avatar",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = user.displayName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (user.bannerUrl.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "@${user.username} • ${user.uidLabel}",
                                            fontSize = 12.sp,
                                            color = if (user.bannerUrl.isNotBlank()) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        CloudUserBadgesRow(
                                            level = user.level,
                                            levelBadgeUrl = user.levelBadgeUrl,
                                            isVerified = user.isVerified,
                                            verifiedBadgeUrl = user.verifiedBadgeUrl,
                                            role = user.role,
                                            roleBadgeUrl = user.roleBadgeUrl,
                                            isEarlyUser = user.isEarlyUser,
                                        )
                                    }
                                    IconButton(onClick = { scope.launch { repo.refreshMe() } }) {
                                        Icon(
                                            painterResource(R.drawable.refresh),
                                            contentDescription = "Segarkan",
                                            tint = if (user.bannerUrl.isNotBlank()) Color.White else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${user.totalExp} XP • Streak ${user.currentStreak} hari",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (user.bannerUrl.isNotBlank()) Color.White else MaterialTheme.colorScheme.primary,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (user.bannerUrl.isNotBlank()) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.clickable(enabled = !busy) {
                                            bannerPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                            )
                                        },
                                    ) {
                                        Text(
                                            text = "Ubah Banner",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (user.bannerUrl.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                feedback?.let { msg ->
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                            Text(msg, modifier = Modifier.padding(12.dp), fontSize = 12.5.sp)
                        }
                    }
                }

                // Minimal Profile & Privacy Editor
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Profil & Privasi", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                            OutlinedTextField(
                                value = editName,
                                onValueChange = { editName = it },
                                label = { Text("Nama Tampilan") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = editBio,
                                onValueChange = { editBio = it },
                                label = { Text("Bio") },
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("Tampilkan Status Online", fontSize = 13.sp)
                                Switch(checked = showOnline, onCheckedChange = { showOnline = it })
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("Publikasikan Riwayat Putar", fontSize = 13.sp)
                                Switch(checked = showHistory, onCheckedChange = { showHistory = it })
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("Publikasikan Lagu Favorit", fontSize = 13.sp)
                                Switch(checked = showFavorites, onCheckedChange = { showFavorites = it })
                            }
                            Button(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        when (val r = repo.updateProfile(editName, editBio, showOnline, showHistory, showFavorites)) {
                                            is CloudApiResult.Success -> feedback = "Profil diperbarui!"
                                            is CloudApiResult.Error -> feedback = r.message
                                        }
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Simpan Perubahan") }
                        }
                    }
                }

                // Cloud Library Sync
                item {
                    FilledTonalButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                feedback = "Menyinkronkan riwayat, favorit, & playlist ke Cloud..."
                                feedback = when (val r = repo.syncLibraryToCloud()) {
                                    is CloudApiResult.Success -> r.data
                                    is CloudApiResult.Error -> r.message
                                }
                                busy = false
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sinkronkan Riwayat, Favorit & Playlist")
                    }
                }

                // Collapsible Security + Logout
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showSecurityForm = !showSecurityForm },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Ganti Password", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                }
                                Text(
                                    text = if (showSecurityForm) "Tutup" else "Buka",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            AnimatedVisibility(visible = showSecurityForm) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = oldPass,
                                        onValueChange = { oldPass = it },
                                        label = { Text("Password Lama") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = newPass,
                                        onValueChange = { newPass = it },
                                        label = { Text("Password Baru") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    FilledTonalButton(
                                        enabled = !busy,
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                feedback = when (val r = repo.changePassword(oldPass, newPass)) {
                                                    is CloudApiResult.Success -> {
                                                        oldPass = ""
                                                        newPass = ""
                                                        showSecurityForm = false
                                                        "Password diperbarui!"
                                                    }
                                                    is CloudApiResult.Error -> r.message
                                                }
                                                busy = false
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Simpan Password Baru") }
                                }
                            }
                            HorizontalDivider()
                            OutlinedButton(
                                onClick = { scope.launch { repo.logout() } },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) { Text("Keluar Akun Beatles Cloud") }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. LEADERBOARD (TOP EXP & TOP STREAK)
// =========================================================================
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudLeaderboardScreen(
    navController: NavController,
    cloudViewModel: BeatlesCloudViewModel = hiltViewModel(),
) {
    val repo = cloudViewModel.repo
    val bottomPad = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + AppBarHeight
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 EXP, 1 Streak
    var items by remember { mutableStateOf<List<CloudLeaderboardEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tab) {
        loading = true
        error = null
        when (val r = repo.fetchLeaderboard(if (tab == 1) "streak" else "exp")) {
            is CloudApiResult.Success -> items = r.data
            is CloudApiResult.Error -> error = r.message
        }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Peringkat Global") },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = "Kembali")
                    }
                },
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Top EXP & Level") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Top Daily Streak") })
            }
            when {
                loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text(error.orEmpty()) }
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, bottomPad + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items, key = { it.user.id }) { entry ->
                        val u = entry.user
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { navController.navigate("cloud_user/${u.id}") },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "#${entry.rank}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = when (entry.rank) {
                                        1 -> Color(0xFFF59E0B)
                                        2 -> Color(0xFF94A3B8)
                                        3 -> Color(0xFFD97706)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.width(34.dp),
                                )
                                CloudAvatar(u.avatarUrl, u.displayName)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "${u.displayName} ${u.uidLabel}",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    CloudUserBadgesRow(
                                        level = u.level,
                                        levelBadgeUrl = u.levelBadgeUrl,
                                        isVerified = u.isVerified,
                                        verifiedBadgeUrl = u.verifiedBadgeUrl,
                                        role = u.role,
                                        roleBadgeUrl = u.roleBadgeUrl,
                                        isEarlyUser = u.isEarlyUser,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (tab == 1) "${u.currentStreak} hari" else "${u.totalExp} XP",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = if (tab == 1) "Best ${u.bestStreak}" else "Lv.${u.level}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

// =========================================================================
// 3. USER SEARCH
// =========================================================================
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudUserSearchScreen(
    navController: NavController,
    cloudViewModel: BeatlesCloudViewModel = hiltViewModel(),
) {
    val repo = cloudViewModel.repo
    val bottomPad = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + AppBarHeight
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<CloudUser>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(query) {
        delay(280L)
        loading = true
        when (val r = repo.searchUsers(query)) {
            is CloudApiResult.Success -> results = r.data
            is CloudApiResult.Error -> results = emptyList()
        }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cari Pengguna") },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = "Kembali")
                    }
                },
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Cari #UID, @username, atau nama...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (loading) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, bottomPad + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(results, key = { it.id }) { u ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().clickable { navController.navigate("cloud_user/${u.id}") },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CloudAvatar(u.avatarUrl, u.displayName)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${u.displayName} (${u.uidLabel})", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (u.isOnline == true) "@${u.username} • Online" else "@${u.username}",
                                        fontSize = 12.sp,
                                        color = if (u.isOnline == true) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    CloudUserBadgesRow(
                                        level = u.level,
                                        levelBadgeUrl = u.levelBadgeUrl,
                                        isVerified = u.isVerified,
                                        verifiedBadgeUrl = u.verifiedBadgeUrl,
                                        role = u.role,
                                        roleBadgeUrl = u.roleBadgeUrl,
                                        isEarlyUser = u.isEarlyUser,
                                    )
                                }
                                Text("${u.totalExp} XP", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 4. PUBLIC VIEW USER PROFILE (VIDEO/PHOTO BANNER, HISTORY, FAVS, PLAYLIST CLONE)
// =========================================================================
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudPublicProfileScreen(
    userId: Long,
    navController: NavController,
    cloudViewModel: BeatlesCloudViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = cloudViewModel.repo
    val playerConnection = LocalPlayerConnection.current
    val bottomPad = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + AppBarHeight

    var profile by remember { mutableStateOf<CloudPublicProfile?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedPlaylist by remember { mutableStateOf<CloudPublicPlaylistDetail?>(null) }

    LaunchedEffect(userId) {
        loading = true
        when (val r = repo.fetchPublicProfile(userId)) {
            is CloudApiResult.Success -> profile = r.data
            is CloudApiResult.Error -> error = r.message
        }
        loading = false
    }

    selectedPlaylist?.let { detail ->
        Dialog(onDismissRequest = { selectedPlaylist = null }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(detail.title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("${detail.trackCount} lagu oleh ${detail.ownerDisplayName}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(detail.tracks) { tr ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = tr.trackId)))
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AsyncImage(
                                    model = tr.thumbnailUrl,
                                    contentDescription = tr.title,
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(tr.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(tr.artist, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    when (val r = repo.copyPublicPlaylistToLocal(detail)) {
                                        is CloudApiResult.Success -> {
                                            Toast.makeText(context, "Playlist disimpan (${r.data} lagu)!", Toast.LENGTH_SHORT).show()
                                            selectedPlaylist = null
                                        }
                                        is CloudApiResult.Error -> Toast.makeText(context, r.message, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("Simpan Playlist Ini") }
                        TextButton(onClick = { selectedPlaylist = null }) { Text("Tutup") }
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(profile?.user?.displayName ?: "Profil Pengguna") },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = "Kembali")
                    }
                },
            )
        }
    ) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            error != null || profile == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { Text(error ?: "Profil tidak ditemukan") }
            else -> {
                val p = profile!!
                val u = p.user
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, bottomPad + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Card(shape = RoundedCornerShape(20.dp)) {
                            Box(Modifier.fillMaxWidth()) {
                                if (u.bannerUrl.isNotBlank()) {
                                    if (u.bannerType == "video") {
                                        CloudVideoBannerPlayer(u.bannerUrl, Modifier.matchParentSize())
                                    } else {
                                        AsyncImage(
                                            model = u.bannerUrl,
                                            contentDescription = "Banner",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.matchParentSize(),
                                        )
                                    }
                                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.55f)))
                                }
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        CloudAvatar(u.avatarUrl, u.displayName, sizeDp = 62)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = "${u.displayName} (${u.uidLabel})",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 18.sp,
                                                color = if (u.bannerUrl.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurface,
                                            )
                                            val onlineStatus = when (u.isOnline) {
                                                true -> "Online Sekarang"
                                                false -> "Terakhir online: ${formatEpochTime(u.lastSeenAt)}"
                                                null -> "Status online disembunyikan"
                                            }
                                            Text(
                                                text = "@${u.username} • $onlineStatus",
                                                fontSize = 12.sp,
                                                color = if (u.isOnline == true) Color(0xFF4ADE80) else if (u.bannerUrl.isNotBlank()) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (u.bio.isNotBlank()) {
                                        Text(
                                            text = u.bio,
                                            fontSize = 13.sp,
                                            color = if (u.bannerUrl.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    CloudUserBadgesRow(
                                        level = u.level,
                                        levelBadgeUrl = u.levelBadgeUrl,
                                        isVerified = u.isVerified,
                                        verifiedBadgeUrl = u.verifiedBadgeUrl,
                                        role = u.role,
                                        roleBadgeUrl = u.roleBadgeUrl,
                                        isEarlyUser = u.isEarlyUser,
                                    )
                                    Text(
                                        text = "${u.totalExp} XP (Rank #${u.rankExp ?: "-"}) • Streak ${u.currentStreak} hari (Rank #${u.rankStreak ?: "-"})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (u.bannerUrl.isNotBlank()) Color.White else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    if (p.publicPlaylists.isNotEmpty()) {
                        item { Text("Playlist Publik (${p.publicPlaylists.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                        items(p.publicPlaylists, key = { it.id }) { pl ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    scope.launch {
                                        when (val d = repo.fetchPublicPlaylistDetail(u.id, pl.id)) {
                                            is CloudApiResult.Success -> selectedPlaylist = d.data
                                            is CloudApiResult.Error -> Toast.makeText(context, d.message, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    AsyncImage(
                                        model = pl.coverUrl,
                                        contentDescription = pl.title,
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentScale = ContentScale.Crop,
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(pl.title, fontWeight = FontWeight.Bold)
                                        Text("${pl.trackCount} lagu • Ketuk untuk lihat & simpan", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Lihat Playlist")
                                }
                            }
                        }
                    }

                    if (p.favorites.isNotEmpty()) {
                        item { Text("Musik Kesukaan (${p.favorites.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                        items(p.favorites.take(15)) { tr ->
                            TrackRowItem(tr) {
                                playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = tr.trackId)))
                            }
                        }
                    }

                    if (p.recentHistory.isNotEmpty()) {
                        item { Text("Riwayat Terakhir", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                        items(p.recentHistory.take(15)) { tr ->
                            TrackRowItem(tr) {
                                playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = tr.trackId)))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowItem(tr: CloudTrackItem, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                model = tr.thumbnailUrl,
                contentDescription = tr.title,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
            )
            Column(Modifier.weight(1f)) {
                Text(tr.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tr.artist, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Icon(painterResource(R.drawable.play), contentDescription = "Putar", modifier = Modifier.size(20.dp))
        }
    }
}

// =========================================================================
// 5. GLOBAL PUBLIC CHAT (ZERO PUSH NOTIF / PULL-ON-SCREEN ONLY, 50 MSG CAP)
// =========================================================================
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudGlobalChatScreen(
    navController: NavController,
    cloudViewModel: BeatlesCloudViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = cloudViewModel.repo
    val playerConnection = LocalPlayerConnection.current
    val mediaMetadata by playerConnection?.mediaMetadata?.collectAsState() ?: remember { mutableStateOf(null) }
    val session by repo.sessionState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val bottomPad = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + AppBarHeight
    val listState = rememberLazyListState()

    var messages by remember { mutableStateOf<List<CloudChatMessage>>(emptyList()) }
    var chatEnabled by remember { mutableStateOf(true) }
    var maxChars by remember { mutableIntStateOf(160) }
    var inputText by rememberSaveable { mutableStateOf("") }
    var attachNowPlaying by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var statusNote by remember { mutableStateOf<String?>(null) }
    var isScreenActive by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isScreenActive = event.targetState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Polls ONLY while Chat screen is actively visible; zero push notifications or background jobs!
    LaunchedEffect(isScreenActive, session.isLoggedIn) {
        while (isActive && isScreenActive) {
            val latestId = messages.lastOrNull()?.id ?: 0L
            when (val r = repo.fetchChatMessages(afterId = latestId)) {
                is CloudApiResult.Success -> {
                    statusNote = null
                    chatEnabled = r.data.chatEnabled
                    maxChars = r.data.maxChars
                    if (latestId == 0L) {
                        messages = r.data.messages.takeLast(50)
                    } else if (r.data.messages.isNotEmpty()) {
                        val merged = (messages + r.data.messages).distinctBy { it.id }.takeLast(50)
                        messages = merged
                    }
                }
                is CloudApiResult.Error -> statusNote = r.message
            }
            delay(5000L)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    val me = session.user
    val banBanner = remember(me?.isChatBanned, me?.chatBanUntil, me?.chatBanReason) {
        if (me?.isChatBanned != true) null
        else {
            val detail = if (me.chatBanUntil == -1L || me.chatBanUntil == null) {
                "permanen"
            } else {
                val mins = maxOf(1L, (me.chatBanUntil - System.currentTimeMillis()) / 60000L)
                "$mins menit tersisa"
            }
            val reason = me.chatBanReason.takeIf { it.isNotBlank() }?.let { " • Alasan: $it" } ?: ""
            "Kamu sedang di-ban dari chat global ($detail)$reason"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Chat Publik Beatles") },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = "Kembali")
                    }
                },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(bottom = bottomPad)
                .imePadding(),
        ) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Maks $maxChars kar • Tanpa link/URL • 50 pesan terakhir",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
            banBanner?.let { banner ->
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(banner, fontSize = 12.sp, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }
            statusNote?.let { note ->
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(note, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(messages, key = { it.id }) { m ->
                    val isMine = me != null && m.userId == me.id
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        if (!isMine) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 8.dp, bottom = 2.dp)
                                    .clickable { navController.navigate("cloud_user/${m.userId}") },
                            ) {
                                CloudAvatar(m.avatarUrl, m.displayName, sizeDp = 32)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isMine) 16.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 16.dp,
                            ),
                            color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.widthIn(max = 296.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clickable { navController.navigate("cloud_user/${m.userId}") },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = if (isMine) "Kamu (${m.uidLabel})" else "${m.displayName} ${m.uidLabel}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (m.isVerified) {
                                        if (!m.verifiedBadgeUrl.isNullOrBlank()) {
                                            AsyncImage(model = m.verifiedBadgeUrl, contentDescription = null, modifier = Modifier.size(14.dp))
                                        } else {
                                            Image(painterResource(R.drawable.badge_verified), contentDescription = null, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    if (m.role == "developer" || m.role == "team") {
                                        if (!m.roleBadgeUrl.isNullOrBlank()) {
                                            AsyncImage(model = m.roleBadgeUrl, contentDescription = null, modifier = Modifier.size(15.dp))
                                        } else {
                                            Image(
                                                painter = painterResource(if (m.role == "developer") R.drawable.badge_role_developer else R.drawable.badge_role_team),
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(1f, fill = false))
                                    Text(
                                        text = formatEpochTime(m.createdAt),
                                        fontSize = 10.sp,
                                        color = (if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.72f),
                                    )
                                }

                                if (m.message.isNotBlank()) {
                                    Text(
                                        text = m.message,
                                        fontSize = 14.sp,
                                        color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                m.sharedTrack?.let { tr ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = tr.trackId)))
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            AsyncImage(
                                                model = tr.thumbnailUrl,
                                                contentDescription = tr.title,
                                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)),
                                                contentScale = ContentScale.Crop,
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(tr.title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(tr.artist, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Icon(painterResource(R.drawable.play), contentDescription = "Putar", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sleek bottom composer
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    mediaMetadata?.let { meta ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (attachNowPlaying) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .clickable { attachNowPlaying = !attachNowPlaying }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (attachNowPlaying) "Dibagikan: ${meta.title}" else "+ Bagikan lagu diputar: ${meta.title}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (attachNowPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (!session.isLoggedIn) {
                        Button(
                            onClick = { navController.navigate("cloud_account") },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Masuk Beatles Cloud untuk Ikut Chat")
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { if (it.length <= maxChars) inputText = it },
                                enabled = chatEnabled && banBanner == null && !sending,
                                placeholder = {
                                    Text(
                                        if (!chatEnabled) "Chat dinonaktifkan admin"
                                        else "Tulis pesan (${inputText.length}/$maxChars)..."
                                    )
                                },
                                shape = RoundedCornerShape(24.dp),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            val canSend = chatEnabled && banBanner == null && !sending && (inputText.isNotBlank() || attachNowPlaying)
                            IconButton(
                                enabled = canSend,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (canSend) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ),
                                onClick = {
                                    scope.launch {
                                        sending = true
                                        statusNote = null
                                        val trackShare = if (attachNowPlaying) {
                                            mediaMetadata?.let { m ->
                                                CloudTrackItem(
                                                    trackId = m.id,
                                                    title = m.title,
                                                    artist = m.artists.joinToString(", ") { it.name }.ifBlank { "Artist" },
                                                    album = m.album?.title,
                                                    thumbnailUrl = m.thumbnailUrl,
                                                    durationSec = m.duration,
                                                )
                                            }
                                        } else null
                                        when (val r = repo.sendChatMessage(inputText, trackShare)) {
                                            is CloudApiResult.Success -> {
                                                messages = (messages + r.data).distinctBy { it.id }.takeLast(50)
                                                inputText = ""
                                                attachNowPlaying = false
                                            }
                                            is CloudApiResult.Error -> statusNote = r.message
                                        }
                                        sending = false
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = "Kirim",
                                    tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 6. BUG REPORTS & SUGGESTIONS
// =========================================================================
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudReportsScreen(
    navController: NavController,
    cloudViewModel: BeatlesCloudViewModel = hiltViewModel(),
) {
    val scope = rememberCoroutineScope()
    val repo = cloudViewModel.repo
    val session by repo.sessionState.collectAsState()
    val bottomPad = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + AppBarHeight

    var category by rememberSaveable { mutableStateOf("bug") }
    var title by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var reports by remember { mutableStateOf<List<CloudReportItem>>(emptyList()) }

    LaunchedEffect(session.isLoggedIn) {
        if (session.isLoggedIn) {
            when (val r = repo.fetchMyReports()) {
                is CloudApiResult.Success -> reports = r.data
                else -> {}
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lapor Bug & Saran") },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = "Kembali")
                    }
                },
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, bottomPad + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!session.isLoggedIn) {
                item {
                    Card {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Masuk akun Beatles Cloud agar laporan tersimpan & mendapat balasan dari Admin.")
                            Button(onClick = { navController.navigate("cloud_account") }) { Text("Masuk Sekarang") }
                        }
                    }
                }
            } else {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { category = "bug" },
                                    modifier = Modifier.weight(1f),
                                ) { Text(if (category == "bug") "✓ Lapor Bug" else "Lapor Bug") }
                                FilledTonalButton(
                                    onClick = { category = "suggestion" },
                                    modifier = Modifier.weight(1f),
                                ) { Text(if (category == "suggestion") "✓ Saran Fitur" else "Saran Fitur") }
                            }
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Judul singkat (min 3 huruf)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = message,
                                onValueChange = { message = it },
                                label = { Text("Detail bug atau saran fitur") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                            )
                            note?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp) }
                            Button(
                                enabled = !busy && session.user?.reportBanned != true,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        note = null
                                        when (val r = repo.submitReport(category, title, message)) {
                                            is CloudApiResult.Success -> {
                                                note = "Laporan berhasil dikirim ke dashboard admin!"
                                                title = ""
                                                message = ""
                                                (repo.fetchMyReports() as? CloudApiResult.Success)?.let { reports = it.data }
                                            }
                                            is CloudApiResult.Error -> note = r.message
                                        }
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(if (session.user?.reportBanned == true) "Fitur Lapor Diblokir Admin" else "Kirim ke Admin") }
                        }
                    }
                }
                if (reports.isNotEmpty()) {
                    item { Text("Riwayat Laporan Kamu", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                    items(reports, key = { it.id }) { rep ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("[${rep.category.uppercase()}] ${rep.title} • ${rep.status}", fontWeight = FontWeight.Bold)
                                Text(rep.message, fontSize = 13.sp)
                                if (rep.adminReply.isNotBlank()) {
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = "Balasan Admin: ${rep.adminReply}",
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(8.dp),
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
}
