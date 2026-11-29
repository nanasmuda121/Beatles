/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.ui.screens.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.nanzbeatles.nanas.LocalPlayerAwareWindowInsets
import com.nanzbeatles.nanas.R
import com.nanzbeatles.nanas.db.entities.Song
import com.nanzbeatles.nanas.streak.MusicJourneyManager
import com.nanzbeatles.nanas.ui.component.HomeStreakCard
import com.nanzbeatles.nanas.ui.component.IconButton
import com.nanzbeatles.nanas.ui.component.Material3SettingsGroup
import com.nanzbeatles.nanas.ui.component.Material3SettingsItem
import com.nanzbeatles.nanas.ui.menu.AddToPlaylistDialogOnline
import com.nanzbeatles.nanas.ui.menu.CsvColumnMappingDialog
import com.nanzbeatles.nanas.ui.menu.CsvImportProgressDialog
import com.nanzbeatles.nanas.ui.menu.LoadingScreen
import com.nanzbeatles.nanas.ui.utils.backToMain
import com.nanzbeatles.nanas.utils.ActiveLoginSummary
import com.nanzbeatles.nanas.utils.SessionBackupManager
import com.nanzbeatles.nanas.viewmodels.BackupRestoreViewModel
import com.nanzbeatles.nanas.viewmodels.ConvertedSongLog
import com.nanzbeatles.nanas.viewmodels.CsvImportState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private enum class PendingBackupMode {
    FULL_BACKUP,
    SESSIONS_ONLY,
}

private enum class PendingRestoreMode {
    FULL_RESTORE,
    SESSIONS_ONLY,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndRestore(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: BackupRestoreViewModel = hiltViewModel(),
) {
    var importedTitle by remember { mutableStateOf("") }
    val importedSongs = remember { mutableStateListOf<Song>() }
    var showChoosePlaylistDialogOnline by rememberSaveable {
        mutableStateOf(false)
    }

    var isProgressStarted by rememberSaveable {
        mutableStateOf(false)
    }

    var progressPercentage by rememberSaveable {
        mutableIntStateOf(0)
    }

    // Login cookie backup state
    var includeLoginCookies by rememberSaveable { mutableStateOf(true) }
    var activeLoginSummary by remember { mutableStateOf(ActiveLoginSummary()) }
    var refreshLoginCounter by remember { mutableIntStateOf(0) }

    // Optional encryption passphrase dialog state for backup
    var showBackupPassphraseDialog by remember { mutableStateOf(false) }
    var pendingBackupMode by remember { mutableStateOf(PendingBackupMode.FULL_BACKUP) }
    var backupPassphraseInput by remember { mutableStateOf("") }
    var activeBackupPassphrase by remember { mutableStateOf<String?>(null) }

    // Passphrase prompt dialog state for encrypted restore
    var showRestorePassphraseDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreMode by remember { mutableStateOf(PendingRestoreMode.FULL_RESTORE) }
    var restorePassphraseInput by remember { mutableStateOf("") }
    var restorePassphraseError by remember { mutableStateOf<String?>(null) }

    // CSV column mapping state
    var csvImportState by remember { mutableStateOf<CsvImportState?>(null) }
    var showCsvColumnMapping by rememberSaveable { mutableStateOf(false) }
    var showCsvImportProgress by rememberSaveable { mutableStateOf(false) }
    var csvImportProgress by rememberSaveable { mutableIntStateOf(0) }
    val csvRecentLogs = remember { mutableStateListOf<ConvertedSongLog>() }
    var pendingCsvUri by remember { mutableStateOf<Uri?>(null) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(refreshLoginCounter) {
        activeLoginSummary = SessionBackupManager.getActiveLoginSummary(context)
    }

    val backupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            val pass = activeBackupPassphrase
            activeBackupPassphrase = null
            if (uri != null) {
                viewModel.backup(
                    context = context,
                    uri = uri,
                    includeLoginCookies = includeLoginCookies,
                    passphrase = pass,
                )
            }
        }
    val restoreLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                viewModel.restore(
                    context = context,
                    uri = uri,
                    onRequiresPassphrase = {
                        pendingRestoreUri = uri
                        pendingRestoreMode = PendingRestoreMode.FULL_RESTORE
                        restorePassphraseInput = ""
                        restorePassphraseError = null
                        showRestorePassphraseDialog = true
                    },
                    onWrongPassphrase = {
                        restorePassphraseError = "Sandi backup salah, coba lagi"
                    },
                )
            }
        }
    val backupSessionsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            val pass = activeBackupPassphrase
            activeBackupPassphrase = null
            if (uri != null) {
                viewModel.backupSessionsOnly(
                    context = context,
                    uri = uri,
                    passphrase = pass,
                )
            }
        }
    val restoreSessionsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                viewModel.restoreSessionsOnly(
                    context = context,
                    uri = uri,
                    onRequiresPassphrase = {
                        pendingRestoreUri = uri
                        pendingRestoreMode = PendingRestoreMode.SESSIONS_ONLY
                        restorePassphraseInput = ""
                        restorePassphraseError = null
                        showRestorePassphraseDialog = true
                    },
                    onWrongPassphrase = {
                        restorePassphraseError = "Sandi backup salah, coba lagi"
                    },
                    onSuccess = {
                        refreshLoginCounter++
                    },
                )
            }
        }
    val exportStatsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    val ok = MusicJourneyManager.exportAllStatsToUri(context, uri)
                    Toast.makeText(
                        context,
                        if (ok) "Semua statistik berhasil dicadangkan ke file!" else "Gagal mencadangkan statistik",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    val importStatsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    val ok = MusicJourneyManager.importAllStatsFromUri(context, uri)
                    Toast.makeText(
                        context,
                        if (ok) "Semua statistik berhasil dipulihkan dari file!" else "File statistik tidak valid",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    val importPlaylistFromCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            pendingCsvUri = uri
            val previewState = viewModel.previewCsvFile(context, uri)
            csvImportState = previewState
            showCsvColumnMapping = true
        }
    val importM3uLauncherOnline = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val result = viewModel.loadM3UOnline(context, uri)
        importedSongs.clear()
        importedSongs.addAll(result)

        if (importedSongs.isNotEmpty()) {
            showChoosePlaylistDialogOnline = true
        }
    }

    fun launchBackupFilePicker(mode: PendingBackupMode, passphrase: String?) {
        activeBackupPassphrase = passphrase?.trim()?.takeIf { it.isNotEmpty() }
        val formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
        when (mode) {
            PendingBackupMode.FULL_BACKUP -> {
                backupLauncher.launch(
                    "${context.getString(R.string.app_name)}_${
                        LocalDateTime.now().format(formatter)
                    }.backup"
                )
            }
            PendingBackupMode.SESSIONS_ONLY -> {
                backupSessionsLauncher.launch(
                    "${context.getString(R.string.app_name)}_Login_${
                        LocalDateTime.now().format(formatter)
                    }.auth"
                )
            }
        }
    }

    Column(
        Modifier
            .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(
            Modifier.windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Top
                )
            )
        )

        HomeStreakCard(
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Login Cookies & Sessions Backup Toggle Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.person),
                            contentDescription = "Sesi Login",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                        Column {
                            Text(
                                text = "Sertakan Cookie & Sesi Login",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Simpan cookie YouTube Music & Spotify di file .backup agar tidak perlu login ulang setelah update aplikasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = includeLoginCookies,
                        onCheckedChange = { includeLoginCookies = it },
                        modifier = Modifier.testTag("toggle_include_login_cookies"),
                    )
                }

                val badges = activeLoginSummary.toDisplayBadges()
                Text(
                    text = if (badges.isNotEmpty()) {
                        "Akun aktif siap dicadangkan: ${badges.joinToString(" • ")}"
                    } else {
                        "Belum ada akun aktif yang login saat ini."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (badges.isNotEmpty()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        Material3SettingsGroup(
            items = listOf(
                Material3SettingsItem(
                    title = { Text(stringResource(R.string.action_backup)) },
                    description = {
                        Text(
                            if (includeLoginCookies) {
                                "Termasuk database, pengaturan, cookie login YT Music & Spotify, profil, dan statistik"
                            } else {
                                "Termasuk database, pengaturan, profil, dan statistik (tanpa cookie login)"
                            }
                        )
                    },
                    icon = painterResource(R.drawable.backup),
                    onClick = {
                        if (includeLoginCookies && activeLoginSummary.hasAnyLogin) {
                            pendingBackupMode = PendingBackupMode.FULL_BACKUP
                            backupPassphraseInput = ""
                            showBackupPassphraseDialog = true
                        } else {
                            launchBackupFilePicker(PendingBackupMode.FULL_BACKUP, null)
                        }
                    },
                ),
                Material3SettingsItem(
                    title = { Text(stringResource(R.string.action_restore)) },
                    description = {
                        Text("Pulihkan database, pengaturan, cookie login YT Music & Spotify, profil, dan statistik dari file .backup")
                    },
                    icon = painterResource(R.drawable.restore),
                    onClick = {
                        restoreLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                    },
                ),
                Material3SettingsItem(
                    title = { Text("Cadangkan Cookie Login Saja (.auth)") },
                    description = {
                        Text("Ekspor khusus sesi login YouTube Music & Spotify ke file ringan untuk pindah/update cepat")
                    },
                    icon = painterResource(R.drawable.person),
                    onClick = {
                        if (!activeLoginSummary.hasAnyLogin) {
                            Toast.makeText(
                                context,
                                "Belum ada akun YouTube Music atau Spotify yang login",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            pendingBackupMode = PendingBackupMode.SESSIONS_ONLY
                            backupPassphraseInput = ""
                            showBackupPassphraseDialog = true
                        }
                    },
                ),
                Material3SettingsItem(
                    title = { Text("Pulihkan Cookie Login (.auth / .backup)") },
                    description = {
                        Text("Langsung login kembali ke YouTube Music & Spotify dari file cadangan tanpa menimpa database")
                    },
                    icon = painterResource(R.drawable.restore),
                    onClick = {
                        restoreSessionsLauncher.launch(arrayOf("application/octet-stream", "application/json", "*/*"))
                    },
                ),
                Material3SettingsItem(
                    title = { Text("Cadangkan Semua Statistik (.json)") },
                    description = { Text("Simpan Streak, Level XP, Rekor Harian/Bulanan, Ringkasan, & Top Lagu ke file") },
                    icon = painterResource(R.drawable.backup),
                    onClick = {
                        val formatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")
                        exportStatsLauncher.launch(
                            "Statistik_Musik_${LocalDateTime.now().format(formatter)}.json"
                        )
                    },
                ),
                Material3SettingsItem(
                    title = { Text("Pulihkan Semua Statistik (.json / .backup)") },
                    description = { Text("Muat kembali seluruh statistik perjalanan musik dari file cadangan") },
                    icon = painterResource(R.drawable.restore),
                    onClick = {
                        importStatsLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                    },
                ),
                Material3SettingsItem(
                    title = { Text(stringResource(R.string.import_online)) },
                    icon = painterResource(R.drawable.playlist_add),
                    onClick = {
                        importM3uLauncherOnline.launch(arrayOf("audio/*"))
                    }
                ),
                Material3SettingsItem(
                    title = { Text(stringResource(R.string.import_csv)) },
                    icon = painterResource(R.drawable.playlist_add),
                    onClick = {
                        importPlaylistFromCsv.launch(arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain"))
                    }
                )
            )
        )

        Spacer(Modifier.height(24.dp))
    }

    TopAppBar(
        title = { Text(stringResource(R.string.backup_restore)) },
        navigationIcon = {
            IconButton(
                onClick = navController::navigateUp,
                onLongClick = navController::backToMain,
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = "Kembali",
                )
            }
        }
    )

    // Optional Passphrase Dialog when backing up login cookies
    if (showBackupPassphraseDialog) {
        AlertDialog(
            onDismissRequest = { showBackupPassphraseDialog = false },
            title = { Text("Cadangkan Cookie Login") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "File backup ini akan menyimpan cookie login akun Anda agar tidak perlu login ulang setelah update aplikasi. Simpan di tempat pribadi dan jangan bagikan ke orang lain.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = backupPassphraseInput,
                        onValueChange = { backupPassphraseInput = it },
                        label = { Text("Sandi / PIN Backup (Opsional)") },
                        placeholder = { Text("Kosongkan untuk backup cepat") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_passphrase_input"),
                    )
                    Text(
                        text = "Jika diisi, cookie login akan dienkripsi menggunakan AES-256 dan hanya bisa dipulihkan dengan sandi tersebut.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mode = pendingBackupMode
                        val pass = backupPassphraseInput
                        showBackupPassphraseDialog = false
                        launchBackupFilePicker(mode, pass)
                    },
                    modifier = Modifier.testTag("confirm_backup_with_cookies_button"),
                ) {
                    Text("Pilih Lokasi File")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupPassphraseDialog = false }) {
                    Text("Batal")
                }
            },
        )
    }

    // Passphrase Unlock Dialog when restoring an encrypted backup
    if (showRestorePassphraseDialog && pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = {
                showRestorePassphraseDialog = false
                pendingRestoreUri = null
                restorePassphraseError = null
            },
            title = { Text("Masukkan Sandi Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Cookie login di dalam file backup ini dilindungi sandi. Masukkan sandi yang Anda buat saat mencadangkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = restorePassphraseInput,
                        onValueChange = {
                            restorePassphraseInput = it
                            restorePassphraseError = null
                        },
                        label = { Text("Sandi / PIN Backup") },
                        singleLine = true,
                        isError = restorePassphraseError != null,
                        supportingText = restorePassphraseError?.let { err -> { Text(err) } },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_passphrase_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = pendingRestoreUri ?: return@Button
                        val pass = restorePassphraseInput
                        if (pass.isBlank()) {
                            restorePassphraseError = "Sandi tidak boleh kosong"
                            return@Button
                        }
                        when (pendingRestoreMode) {
                            PendingRestoreMode.FULL_RESTORE -> {
                                viewModel.restore(
                                    context = context,
                                    uri = uri,
                                    passphrase = pass,
                                    onWrongPassphrase = {
                                        restorePassphraseError = "Sandi backup salah, coba lagi"
                                    },
                                )
                            }
                            PendingRestoreMode.SESSIONS_ONLY -> {
                                viewModel.restoreSessionsOnly(
                                    context = context,
                                    uri = uri,
                                    passphrase = pass,
                                    onWrongPassphrase = {
                                        restorePassphraseError = "Sandi backup salah, coba lagi"
                                    },
                                    onSuccess = {
                                        showRestorePassphraseDialog = false
                                        pendingRestoreUri = null
                                        restorePassphraseInput = ""
                                        restorePassphraseError = null
                                        refreshLoginCounter++
                                    },
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_restore_passphrase_button"),
                ) {
                    Text("Pulihkan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRestorePassphraseDialog = false
                        pendingRestoreUri = null
                        restorePassphraseError = null
                    }
                ) {
                    Text("Batal")
                }
            },
        )
    }

    AddToPlaylistDialogOnline(
        isVisible = showChoosePlaylistDialogOnline,
        allowSyncing = false,
        initialTextFieldValue = importedTitle,
        songs = importedSongs,
        onDismiss = { showChoosePlaylistDialogOnline = false },
        onProgressStart = { newVal -> isProgressStarted = newVal },
        onPercentageChange = { newPercentage -> progressPercentage = newPercentage }
    )

    LaunchedEffect(progressPercentage, isProgressStarted) {
        if (isProgressStarted && progressPercentage == 99) {
            delay(10000)
            if (progressPercentage == 99) {
                isProgressStarted = false
                progressPercentage = 0
            }
        }
    }

    LoadingScreen(
        isVisible = isProgressStarted,
        value = progressPercentage,
    )

    // CSV column mapping dialog
    csvImportState?.let { state ->
        CsvColumnMappingDialog(
            isVisible = showCsvColumnMapping,
            csvState = state,
            onDismiss = {
                showCsvColumnMapping = false
                csvImportState = null
            },
            onConfirm = { mappingState ->
                showCsvColumnMapping = false
                csvImportState = mappingState
                pendingCsvUri?.let { uri ->
                    showCsvImportProgress = true
                    coroutineScope.launch(Dispatchers.Default) {
                        val result = viewModel.importPlaylistFromCsv(
                            context,
                            uri,
                            mappingState,
                            onProgress = { progress ->
                                csvImportProgress = progress
                            },
                            onLogUpdate = { logs ->
                                csvRecentLogs.clear()
                                csvRecentLogs.addAll(logs)
                            },
                        )
                        importedSongs.clear()
                        importedSongs.addAll(result)
                        if (result.isNotEmpty()) {
                            showCsvImportProgress = false
                            csvImportProgress = 0
                            csvRecentLogs.clear()
                            showChoosePlaylistDialogOnline = true
                        }
                    }
                }
            },
        )
    }

    // CSV import progress dialog
    CsvImportProgressDialog(
        isVisible = showCsvImportProgress,
        progress = csvImportProgress,
        recentLogs = csvRecentLogs.toList(),
        onDismiss = {
            // Cannot dismiss while importing
        },
    )
}
