/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.ui.screens.settings

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.nanzbeatles.nanas.LocalPlayerConnection
import com.nanzbeatles.nanas.R
import com.nanzbeatles.nanas.constants.ActiveLauncherIconAliasKey
import com.nanzbeatles.nanas.constants.AppVisualStyle
import com.nanzbeatles.nanas.constants.AppVisualStyleKey
import com.nanzbeatles.nanas.constants.CustomAppIconUriKey
import com.nanzbeatles.nanas.constants.CustomLogoColorKey
import com.nanzbeatles.nanas.constants.DarkModeKey
import com.nanzbeatles.nanas.constants.DynamicIslandTheme
import com.nanzbeatles.nanas.constants.DynamicIslandThemeKey
import com.nanzbeatles.nanas.constants.DynamicThemeKey
import com.nanzbeatles.nanas.constants.EnableDynamicIconKey
import com.nanzbeatles.nanas.constants.LiquidGlassApplyNavBarKey
import com.nanzbeatles.nanas.constants.LiquidGlassApplyPlayerKey
import com.nanzbeatles.nanas.constants.LiquidGlassEffectKey
import com.nanzbeatles.nanas.constants.LogoColorMode
import com.nanzbeatles.nanas.constants.LogoColorModeKey
import com.nanzbeatles.nanas.constants.PureBlackKey
import com.nanzbeatles.nanas.constants.PureBlackMiniPlayerKey
import com.nanzbeatles.nanas.constants.SelectedThemeColorKey
import com.nanzbeatles.nanas.constants.SoftLightModeKey
import com.nanzbeatles.nanas.constants.SyncHomeLauncherIconKey
import com.nanzbeatles.nanas.constants.ThemePaletteStyle
import com.nanzbeatles.nanas.constants.ThemePaletteStyleKey
import com.nanzbeatles.nanas.constants.UseMaterialYouKey
import com.nanzbeatles.nanas.ui.component.BeatlesLogo
import com.nanzbeatles.nanas.ui.component.BeatlesLogoBadge
import com.nanzbeatles.nanas.ui.theme.AuraMusicTheme
import com.nanzbeatles.nanas.ui.theme.DefaultThemeColor
import com.nanzbeatles.nanas.ui.theme.LocalExtendedThemeColors
import com.nanzbeatles.nanas.ui.theme.colorToHexString
import com.nanzbeatles.nanas.ui.theme.colorToHsv
import com.nanzbeatles.nanas.ui.theme.contrastRatio
import com.nanzbeatles.nanas.ui.theme.extractThemeColor
import com.nanzbeatles.nanas.ui.theme.hsvToColor
import com.nanzbeatles.nanas.ui.theme.onColorFor
import com.nanzbeatles.nanas.ui.theme.parseHexColor
import com.nanzbeatles.nanas.ui.utils.frostedGlassSurface
import com.nanzbeatles.nanas.utils.AppLocaleManager
import com.nanzbeatles.nanas.utils.IconUtils
import com.nanzbeatles.nanas.utils.LauncherIconAlias
import com.nanzbeatles.nanas.utils.dataStore
import com.nanzbeatles.nanas.utils.rememberEnumPreference
import com.nanzbeatles.nanas.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

data class ThemeColorPreset(
    val nameEn: String,
    val nameId: String,
    val color: Color,
)

val CuratedThemeColorPresets = listOf(
    ThemeColorPreset("Default Mono", "Bawaan Mono", DefaultThemeColor),
    ThemeColorPreset("Beatles Gold", "Emas Beatles", Color(0xFFF59E0B)),
    ThemeColorPreset("Electric Blue", "Biru Elektrik", Color(0xFF1E90FF)),
    ThemeColorPreset("Emerald", "Zamrud", Color(0xFF10B981)),
    ThemeColorPreset("Rose Neon", "Merah Muda", Color(0xFFF43F5E)),
    ThemeColorPreset("Royal Violet", "Ungu Royal", Color(0xFF8B5CF6)),
    ThemeColorPreset("Cyan Pulse", "Sian Cerah", Color(0xFF06B6D4)),
    ThemeColorPreset("Sunset Orange", "Oranye Senja", Color(0xFFFB923C)),
    ThemeColorPreset("Crimson Red", "Merah Kirmizi", Color(0xFFEF4444)),
    ThemeColorPreset("Lime Punch", "Hijau Limau", Color(0xFF84CC16)),
    ThemeColorPreset("Sakura Pink", "Pink Sakura", Color(0xFFEC4899)),
    ThemeColorPreset("Indigo Deep", "Indigo", Color(0xFF6366F1)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val mediaMetadata by (playerConnection?.mediaMetadata ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) }).collectAsState()

    val (darkMode, onDarkModeChange) = rememberEnumPreference(DarkModeKey, DarkMode.ON)
    val (visualStyle, _) = rememberEnumPreference(
        AppVisualStyleKey,
        AppVisualStyle.LIQUID_GLASS
    )
    val (pureBlack, onPureBlackChange) = rememberPreference(PureBlackKey, defaultValue = true)
    val (selectedThemeColorInt, onSelectedThemeColorChange) = rememberPreference(
        SelectedThemeColorKey,
        DefaultThemeColor.toArgb()
    )
    val (dynamicTheme, onDynamicThemeChange) = rememberPreference(DynamicThemeKey, defaultValue = false)
    val (useMaterialYou, onUseMaterialYouChange) = rememberPreference(UseMaterialYouKey, defaultValue = false)
    val (paletteStyle, onPaletteStyleChange) = rememberEnumPreference(
        ThemePaletteStyleKey,
        ThemePaletteStyle.VIBRANT
    )
    val (logoColorMode, onLogoColorModeChange) = rememberEnumPreference(
        LogoColorModeKey,
        LogoColorMode.FOLLOW_THEME
    )
    val (customLogoColorInt, onCustomLogoColorChange) = rememberPreference(
        CustomLogoColorKey,
        DefaultThemeColor.toArgb()
    )
    val (enableDynamicIcon, onEnableDynamicIconChange) = rememberPreference(
        EnableDynamicIconKey,
        defaultValue = false
    )
    val (customAppIconUri, onCustomAppIconUriChange) = rememberPreference(
        CustomAppIconUriKey,
        defaultValue = ""
    )
    val (syncHomeLauncherIcon, onSyncHomeLauncherIconChange) = rememberPreference(
        SyncHomeLauncherIconKey,
        defaultValue = false
    )
    val (activeLauncherIconAliasName, onActiveLauncherIconAliasChange) = rememberPreference(
        ActiveLauncherIconAliasKey,
        defaultValue = LauncherIconAlias.DEFAULT.name
    )
    val (softLightMode, _) = rememberPreference(
        SoftLightModeKey,
        defaultValue = true
    )

    val selectedSeedColor = remember(selectedThemeColorInt) { Color(selectedThemeColorInt) }
    val customLogoColor = remember(customLogoColorInt) { Color(customLogoColorInt) }

    val coroutineScope = rememberCoroutineScope()
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val isDarkSelected = if (darkMode == DarkMode.AUTO) isSystemInDarkTheme else darkMode == DarkMode.ON

    val pickCustomIconLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val savedUri = IconUtils.saveCustomAppIconFromUri(context, uri)
                if (savedUri != null) {
                    onCustomAppIconUriChange(savedUri)
                    onLogoColorModeChange(LogoColorMode.CUSTOM_IMAGE)
                    (context as? Activity)?.let { act ->
                        IconUtils.updateRecentsTaskDescription(act, selectedSeedColor, savedUri)
                    }
                    Toast.makeText(
                        context,
                        AppLocaleManager.localized(
                            "Custom icon image applied across the app!",
                            "Gambar icon kustom berhasil diterapkan di seluruh aplikasi!"
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        AppLocaleManager.localized(
                            "Failed to load selected image",
                            "Gagal memuat gambar yang dipilih"
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val launchPickCustomIcon: () -> Unit = {
        IconUtils.suppressNextBackgroundFlush = true
        pickCustomIconLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val clearCustomIcon: () -> Unit = {
        IconUtils.clearCustomAppIcon(context)
        onCustomAppIconUriChange("")
        if (logoColorMode == LogoColorMode.CUSTOM_IMAGE) {
            onLogoColorModeChange(LogoColorMode.FOLLOW_THEME)
        }
        Toast.makeText(
            context,
            AppLocaleManager.localized(
                "Custom icon removed, restored to Beatles vector logo",
                "Gambar kustom dihapus, kembali ke logo vektor Beatles"
            ),
            Toast.LENGTH_SHORT
        ).show()
    }

    val selectVisualStyle: (AppVisualStyle) -> Unit = { style ->
        val enableGlass = style == AppVisualStyle.LIQUID_GLASS
        coroutineScope.launch {
            context.dataStore.edit { prefs ->
                prefs[AppVisualStyleKey] = style.name
                prefs[LiquidGlassEffectKey] = enableGlass
                prefs[LiquidGlassApplyNavBarKey] = enableGlass
                prefs[LiquidGlassApplyPlayerKey] = enableGlass
                prefs[DynamicIslandThemeKey] = (if (enableGlass) DynamicIslandTheme.LIQUID_GLASS else DynamicIslandTheme.NORMAL).name
            }
        }
    }

    // Notice: Switching dark/light/system modes preserves SelectedThemeColorKey!
    val selectBlackTheme: () -> Unit = {
        coroutineScope.launch {
            context.dataStore.edit { prefs ->
                prefs[DarkModeKey] = DarkMode.ON.name
                prefs[PureBlackKey] = true
                prefs[PureBlackMiniPlayerKey] = true
            }
        }
    }

    val selectSoftLightTheme: () -> Unit = {
        coroutineScope.launch {
            context.dataStore.edit { prefs ->
                prefs[DarkModeKey] = DarkMode.OFF.name
                prefs[SoftLightModeKey] = true
                prefs[PureBlackKey] = false
                prefs[PureBlackMiniPlayerKey] = false
            }
        }
    }

    val selectWhiteTheme: () -> Unit = {
        coroutineScope.launch {
            context.dataStore.edit { prefs ->
                prefs[DarkModeKey] = DarkMode.OFF.name
                prefs[SoftLightModeKey] = false
                prefs[PureBlackKey] = false
                prefs[PureBlackMiniPlayerKey] = false
            }
        }
    }

    val selectSystemTheme: () -> Unit = {
        coroutineScope.launch {
            context.dataStore.edit { prefs ->
                prefs[DarkModeKey] = DarkMode.AUTO.name
            }
        }
    }

    val resetToDefaultTheme: () -> Unit = {
        coroutineScope.launch {
            IconUtils.clearCustomAppIcon(context)
            context.dataStore.edit { prefs ->
                prefs[SelectedThemeColorKey] = DefaultThemeColor.toArgb()
                prefs[UseMaterialYouKey] = false
                prefs[DynamicThemeKey] = false
                prefs[ThemePaletteStyleKey] = ThemePaletteStyle.VIBRANT.name
                prefs[LogoColorModeKey] = LogoColorMode.FOLLOW_THEME.name
                prefs[CustomLogoColorKey] = DefaultThemeColor.toArgb()
                prefs[CustomAppIconUriKey] = ""
                prefs[SyncHomeLauncherIconKey] = false
                prefs[ActiveLauncherIconAliasKey] = LauncherIconAlias.DEFAULT.name
            }
            IconUtils.scheduleLauncherIconAlias(context, LauncherIconAlias.DEFAULT)
            Toast.makeText(
                context,
                AppLocaleManager.localized(
                    "Theme & logo colors reset to default",
                    "Warna tema & logo dikembalikan ke bawaan"
                ),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    var extractedAlbumColor by remember { mutableStateOf<Color?>(null) }

    LaunchedEffect(mediaMetadata?.thumbnailUrl) {
        val url = mediaMetadata?.thumbnailUrl
        if (url != null) {
            withContext(Dispatchers.IO) {
                try {
                    val result = context.imageLoader.execute(
                        ImageRequest.Builder(context)
                            .data(url)
                            .allowHardware(false)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .build()
                    )
                    extractedAlbumColor = result.image?.toBitmap()?.extractThemeColor()
                } catch (_: Exception) {
                    extractedAlbumColor = null
                }
            }
        } else {
            extractedAlbumColor = null
        }
    }

    val effectivePreviewColor by animateColorAsState(
        targetValue = if (dynamicTheme && extractedAlbumColor != null) {
            extractedAlbumColor!!
        } else {
            selectedSeedColor
        },
        animationSpec = tween(280),
        label = "effectivePreviewColor"
    )

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val systemBarsPadding = WindowInsets.systemBars.asPaddingValues()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = systemBarsPadding.calculateTopPadding())
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = AppLocaleManager.localized("Appearance & Colors", "Tampilan & Warna"),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${visualStyle.title} • ${
                            when {
                                darkMode == DarkMode.AUTO -> AppLocaleManager.localized("System", "Sistem")
                                isDarkSelected -> if (pureBlack) "AMOLED" else AppLocaleManager.localized("Dark", "Gelap")
                                softLightMode -> AppLocaleManager.localized("Soft Light", "Cerah Lembut")
                                else -> AppLocaleManager.localized("White", "Putih")
                            }
                        } • ${colorToHexString(effectivePreviewColor)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = { navController.navigateUp() },
                    modifier = Modifier.testTag("theme_back_button")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_back),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            actions = {
                TextButton(
                    onClick = resetToDefaultTheme,
                    modifier = Modifier.testTag("theme_reset_default_button")
                ) {
                    Text(
                        text = AppLocaleManager.localized("Reset", "Reset Bawaan"),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent
            )
        )

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxHeight()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .heightIn(max = 320.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ThemeMockupPortrait(
                            isDark = isDarkSelected,
                            pureBlack = pureBlack,
                            softLight = softLightMode,
                            visualStyle = visualStyle,
                            themeColor = effectivePreviewColor,
                            useMaterialYou = useMaterialYou,
                            paletteStyle = paletteStyle,
                            logoColorMode = logoColorMode,
                            customLogoColor = customLogoColor,
                            customIconUri = customAppIconUri,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LiveInteractivePreviewCard(
                        songTitle = mediaMetadata?.title ?: "Here Comes The Sun",
                        songArtist = mediaMetadata?.artists?.joinToString { it.name } ?: "The Beatles",
                        thumbnailUrl = mediaMetadata?.thumbnailUrl,
                    )

                    ThemeSeedColorCustomizationCard(
                        selectedSeedColor = selectedSeedColor,
                        onSelectSeedColor = { color ->
                            onSelectedThemeColorChange(color.toArgb())
                            if (dynamicTheme) onDynamicThemeChange(false)
                            if (useMaterialYou) onUseMaterialYouChange(false)
                        },
                        paletteStyle = paletteStyle,
                        onSelectPaletteStyle = onPaletteStyleChange,
                        useMaterialYou = useMaterialYou,
                        onUseMaterialYouChange = { enabled ->
                            onUseMaterialYouChange(enabled)
                            if (enabled && dynamicTheme) onDynamicThemeChange(false)
                        },
                    )

                    LogoColorCustomizationCard(
                        logoColorMode = logoColorMode,
                        onLogoColorModeChange = { mode ->
                            if (mode == LogoColorMode.CUSTOM_IMAGE && customAppIconUri.isBlank()) {
                                launchPickCustomIcon()
                            } else {
                                onLogoColorModeChange(mode)
                            }
                        },
                        customLogoColor = customLogoColor,
                        onCustomLogoColorChange = { onCustomLogoColorChange(it.toArgb()) },
                        customIconUri = customAppIconUri,
                        onPickCustomIconClick = launchPickCustomIcon,
                        onClearCustomIconClick = clearCustomIcon,
                        onPinCustomIconToHomeClick = {
                            val accent = if (logoColorMode == LogoColorMode.CUSTOM) customLogoColor else effectivePreviewColor
                            IconUtils.pinCustomImageToHomeScreen(context, accentColor = accent)
                        },
                        syncHomeLauncherIcon = syncHomeLauncherIcon,
                        onSyncHomeLauncherIconChange = onSyncHomeLauncherIconChange,
                        activeLauncherIconAliasName = activeLauncherIconAliasName,
                        onSelectLauncherIconAlias = { alias ->
                            onSyncHomeLauncherIconChange(false)
                            onActiveLauncherIconAliasChange(alias.name)
                            IconUtils.scheduleLauncherIconAlias(context, alias)
                            Toast.makeText(
                                context,
                                AppLocaleManager.localized(
                                    "Home Screen icon (${alias.titleEn}) will update when you leave the app",
                                    "Icon Home Screen (${alias.titleId}) akan diterapkan saat keluar dari aplikasi"
                                ),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        enableDynamicIcon = enableDynamicIcon,
                        onEnableDynamicIconChange = { enabled ->
                            onEnableDynamicIconChange(enabled)
                            IconUtils.scheduleIcon(context, enabled)
                        }
                    )

                    VisualStyleSelectorCard(
                        selectedStyle = visualStyle,
                        onSelectStyle = selectVisualStyle
                    )

                    BlackWhiteThemeSelectorCard(
                        darkMode = darkMode,
                        isDarkSelected = isDarkSelected,
                        isSoftLightSelected = !isDarkSelected && softLightMode,
                        pureBlack = pureBlack,
                        onPureBlackChange = { enabled ->
                            onPureBlackChange(enabled)
                        },
                        onSelectBlack = selectBlackTheme,
                        onSelectSoftLight = selectSoftLightTheme,
                        onSelectWhite = selectWhiteTheme,
                        onSelectSystem = selectSystemTheme,
                    )

                    DynamicAlbumThemeCard(
                        dynamicTheme = dynamicTheme,
                        onDynamicThemeChange = { enabled ->
                            onDynamicThemeChange(enabled)
                            if (enabled && useMaterialYou) onUseMaterialYouChange(false)
                        },
                        songTitle = mediaMetadata?.title,
                        songArtist = mediaMetadata?.artists?.joinToString { it.name },
                        thumbnailUrl = mediaMetadata?.thumbnailUrl,
                        extractedColor = extractedAlbumColor
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 140.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Preview Mockup + Live Interactive Song/Logo/Button Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(118.dp)
                            .height(228.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ThemeMockupPortrait(
                            isDark = isDarkSelected,
                            pureBlack = pureBlack,
                            softLight = softLightMode,
                            visualStyle = visualStyle,
                            themeColor = effectivePreviewColor,
                            useMaterialYou = useMaterialYou,
                            paletteStyle = paletteStyle,
                            logoColorMode = logoColorMode,
                            customLogoColor = customLogoColor,
                            customIconUri = customAppIconUri,
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiveInteractivePreviewCard(
                            songTitle = mediaMetadata?.title ?: "Here Comes The Sun",
                            songArtist = mediaMetadata?.artists?.joinToString { it.name } ?: "The Beatles",
                            thumbnailUrl = mediaMetadata?.thumbnailUrl,
                        )
                    }
                }

                // 1. KOSTUMISASI WARNA TEMA (SEED COLOR + MATERIAL YOU + PALETTE STYLE + HSV/HEX)
                ThemeSeedColorCustomizationCard(
                    selectedSeedColor = selectedSeedColor,
                    onSelectSeedColor = { color ->
                        onSelectedThemeColorChange(color.toArgb())
                        if (dynamicTheme) onDynamicThemeChange(false)
                        if (useMaterialYou) onUseMaterialYouChange(false)
                    },
                    paletteStyle = paletteStyle,
                    onSelectPaletteStyle = onPaletteStyleChange,
                    useMaterialYou = useMaterialYou,
                    onUseMaterialYouChange = { enabled ->
                        onUseMaterialYouChange(enabled)
                        if (enabled && dynamicTheme) onDynamicThemeChange(false)
                    },
                )

                // 2. KOSTUMISASI WARNA LOGO BEATLES & GAMBAR ICON KUSTOM + HOME LAUNCHER ICON
                LogoColorCustomizationCard(
                    logoColorMode = logoColorMode,
                    onLogoColorModeChange = { mode ->
                        if (mode == LogoColorMode.CUSTOM_IMAGE && customAppIconUri.isBlank()) {
                            launchPickCustomIcon()
                        } else {
                            onLogoColorModeChange(mode)
                        }
                    },
                    customLogoColor = customLogoColor,
                    onCustomLogoColorChange = { onCustomLogoColorChange(it.toArgb()) },
                    customIconUri = customAppIconUri,
                    onPickCustomIconClick = launchPickCustomIcon,
                    onClearCustomIconClick = clearCustomIcon,
                    onPinCustomIconToHomeClick = {
                        val accent = if (logoColorMode == LogoColorMode.CUSTOM) customLogoColor else effectivePreviewColor
                        IconUtils.pinCustomImageToHomeScreen(context, accentColor = accent)
                    },
                    syncHomeLauncherIcon = syncHomeLauncherIcon,
                    onSyncHomeLauncherIconChange = onSyncHomeLauncherIconChange,
                    activeLauncherIconAliasName = activeLauncherIconAliasName,
                    onSelectLauncherIconAlias = { alias ->
                        onSyncHomeLauncherIconChange(false)
                        onActiveLauncherIconAliasChange(alias.name)
                        IconUtils.scheduleLauncherIconAlias(context, alias)
                        Toast.makeText(
                            context,
                            AppLocaleManager.localized(
                                "Home Screen icon (${alias.titleEn}) will update when you leave the app",
                                "Icon Home Screen (${alias.titleId}) akan diterapkan saat keluar dari aplikasi"
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    enableDynamicIcon = enableDynamicIcon,
                    onEnableDynamicIconChange = { enabled ->
                        onEnableDynamicIconChange(enabled)
                        IconUtils.scheduleIcon(context, enabled)
                    }
                )

                // 3. WARNA COVER LAGU OTOMATIS
                DynamicAlbumThemeCard(
                    dynamicTheme = dynamicTheme,
                    onDynamicThemeChange = { enabled ->
                        onDynamicThemeChange(enabled)
                        if (enabled && useMaterialYou) onUseMaterialYouChange(false)
                    },
                    songTitle = mediaMetadata?.title,
                    songArtist = mediaMetadata?.artists?.joinToString { it.name },
                    thumbnailUrl = mediaMetadata?.thumbnailUrl,
                    extractedColor = extractedAlbumColor
                )

                // 4. MODE TEMA DASAR: HITAM / AMOLED / CERAH LEMBUT / PUTIH / SISTEM
                BlackWhiteThemeSelectorCard(
                    darkMode = darkMode,
                    isDarkSelected = isDarkSelected,
                    isSoftLightSelected = !isDarkSelected && softLightMode,
                    pureBlack = pureBlack,
                    onPureBlackChange = { enabled ->
                        onPureBlackChange(enabled)
                    },
                    onSelectBlack = selectBlackTheme,
                    onSelectSoftLight = selectSoftLightTheme,
                    onSelectWhite = selectWhiteTheme,
                    onSelectSystem = selectSystemTheme,
                )

                // 5. GAYA TEMA VISUAL: 1. LIQUID GLASS / 2. EDITORIAL
                VisualStyleSelectorCard(
                    selectedStyle = visualStyle,
                    onSelectStyle = selectVisualStyle
                )

                // 6. WIDGET LAYAR UTAMA: VERSI LIQUID GLASS (4x2 & 4x1 PILL)
                LiquidGlassWidgetShowcaseCard(
                    songTitle = mediaMetadata?.title ?: AppLocaleManager.localized("No Song Playing", "Belum Ada Lagu Diputar"),
                    songArtist = mediaMetadata?.artists?.joinToString { it.name }
                        ?: AppLocaleManager.localized("Tap to add widget to Home Screen", "Ketuk untuk memasang widget di Layar Utama"),
                    thumbnailUrl = mediaMetadata?.thumbnailUrl
                )

                // 7. TOMBOL RESET KE BAWAAN
                OutlinedButton(
                    onClick = resetToDefaultTheme,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("theme_bottom_reset_button")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.restore),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = AppLocaleManager.localized(
                            "Reset Theme & Logo Colors to Default",
                            "Reset Warna Tema & Logo ke Bawaan"
                        ),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Real-time interactive preview card showing:
 * - Tinted BeatlesLogo in header
 * - Mini song card with cover, title, artist
 * - Primary CTA button with automatic onPrimary text contrast
 * - Live WCAG contrast ratio badge
 */
@Composable
private fun LiveInteractivePreviewCard(
    songTitle: String,
    songArtist: String,
    thumbnailUrl: String?,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extendedColors = LocalExtendedThemeColors.current
    val primaryContrast = remember(colorScheme.onPrimary, colorScheme.primary) {
        contrastRatio(colorScheme.onPrimary, colorScheme.primary)
    }
    val surfaceContrast = remember(colorScheme.onSurface, colorScheme.surface) {
        contrastRatio(colorScheme.onSurface, colorScheme.surface)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlassSurface(shape = RoundedCornerShape(22.dp))
            .padding(14.dp)
            .testTag("live_theme_preview_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header with live BeatlesLogo + Brand + Contrast Ratio pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BeatlesLogoBadge(
                    size = 30.dp,
                    containerColor = colorScheme.surfaceContainerHigh,
                    logoTint = extendedColors.logoColor,
                )
                Column {
                    Text(
                        text = "Beatles",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = AppLocaleManager.localized("Live Preview", "Pratinjau Langsung"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = colorScheme.primaryContainer,
            ) {
                Text(
                    text = "WCAG ${"%.1f".format(primaryContrast)}:1 ✓",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    ),
                    color = colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Mini Song Card inside preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colorScheme.surfaceContainerHigh)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (!thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = songTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    BeatlesLogo(
                        tint = colorScheme.onPrimaryContainer,
                        backgroundForContrast = colorScheme.primaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = songTitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = songArtist,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Primary Action Button & Teks Kontras Info
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {},
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.play),
                    contentDescription = null,
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = AppLocaleManager.localized("Play Now", "Putar Sekarang"),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onPrimary,
                    maxLines = 1
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.secondaryContainer,
                modifier = Modifier.height(38.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    Text(
                        text = "${"%.1f".format(surfaceContrast)}:1",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

/**
 * Card for selecting Theme Seed Color:
 * - Material You (Android 12+) toggle
 * - Palette Style (Vibrant / Tonal / Monochrome)
 * - 12 Curated Color Presets
 * - Interactive HSV Sliders + Hex #RRGGBB input
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeSeedColorCustomizationCard(
    selectedSeedColor: Color,
    onSelectSeedColor: (Color) -> Unit,
    paletteStyle: ThemePaletteStyle,
    onSelectPaletteStyle: (ThemePaletteStyle) -> Unit,
    useMaterialYou: Boolean,
    onUseMaterialYouChange: (Boolean) -> Unit,
) {
    var showCustomPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlassSurface(shape = RoundedCornerShape(24.dp))
            .padding(20.dp)
            .testTag("theme_seed_color_card"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = AppLocaleManager.localized("Theme Color (Seed Color)", "Warna Tema (Warna Dasar)"),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = AppLocaleManager.localized(
                        "Pick a preset or custom color; all surfaces and text contrast adapt automatically.",
                        "Pilih warna siap pakai atau kustom; seluruh permukaan dan kontras teks menyesuaikan otomatis."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp
                )
            }

            Spacer(Modifier.width(8.dp))

            // Active Seed Swatch Pill
            val swatchText = onColorFor(selectedSeedColor)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(selectedSeedColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = colorToHexString(selectedSeedColor),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    ),
                    color = swatchText
                )
            }
        }

        // Material You (Android 12+) Switch
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                    .clickable { onUseMaterialYouChange(!useMaterialYou) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("material_you_switch_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppLocaleManager.localized("Material You (Android 12+)", "Material You (Android 12+)"),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = AppLocaleManager.localized(
                            "Follow system wallpaper color (overrides custom seed color)",
                            "Ikuti warna wallpaper sistem Android (mengabaikan warna dasar manual)"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = useMaterialYou,
                    onCheckedChange = onUseMaterialYouChange,
                    modifier = Modifier.testTag("material_you_switch")
                )
            }
        }

        // Palette Style Selector (Vibrant / Tonal / Monochrome)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = AppLocaleManager.localized("Palette Style", "Gaya Palet"),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemePaletteStyle.entries.forEach { style ->
                    val selected = paletteStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPaletteStyle(style) },
                        label = {
                            Text(
                                text = AppLocaleManager.localized(style.titleEn, style.titleId),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("palette_style_${style.name.lowercase()}")
                    )
                }
            }
        }

        // 12 Curated Color Presets Grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = AppLocaleManager.localized("Color Presets", "Preset Warna Siap Pakai"),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CuratedThemeColorPresets.forEach { preset ->
                    val isSelected = !useMaterialYou && selectedSeedColor.toArgb() == preset.color.toArgb()
                    ColorPresetSwatchItem(
                        label = AppLocaleManager.localized(preset.nameEn, preset.nameId),
                        color = preset.color,
                        isSelected = isSelected,
                        onClick = { onSelectSeedColor(preset.color) }
                    )
                }
            }
        }

        // Toggle Custom HSV & Hex Color Picker
        OutlinedButton(
            onClick = { showCustomPicker = !showCustomPicker },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("toggle_custom_theme_color_picker")
        ) {
            Icon(
                painter = painterResource(R.drawable.palette),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (showCustomPicker) {
                    AppLocaleManager.localized("Hide Custom HSV / Hex Picker", "Sembunyikan Pemilih HSV / Hex")
                } else {
                    AppLocaleManager.localized("Custom Color (HSV Slider & Hex Code)", "Warna Bebas (Slider HSV & Kode Hex)")
                },
                fontWeight = FontWeight.SemiBold
            )
        }

        AnimatedVisibility(visible = showCustomPicker) {
            HsvAndHexColorPickerSection(
                currentColor = selectedSeedColor,
                onColorChanged = onSelectSeedColor,
                tagPrefix = "theme_seed"
            )
        }
    }
}

/**
 * Card for customizing the Beatles Logo color separately or following the theme color,
 * plus Android 13+ themed launcher icon toggle and OS limitation explanation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogoColorCustomizationCard(
    logoColorMode: LogoColorMode,
    onLogoColorModeChange: (LogoColorMode) -> Unit,
    customLogoColor: Color,
    onCustomLogoColorChange: (Color) -> Unit,
    customIconUri: String,
    onPickCustomIconClick: () -> Unit,
    onClearCustomIconClick: () -> Unit,
    onPinCustomIconToHomeClick: () -> Unit,
    syncHomeLauncherIcon: Boolean,
    onSyncHomeLauncherIconChange: (Boolean) -> Unit,
    activeLauncherIconAliasName: String,
    onSelectLauncherIconAlias: (LauncherIconAlias) -> Unit,
    enableDynamicIcon: Boolean,
    onEnableDynamicIconChange: (Boolean) -> Unit,
) {
    val extendedColors = LocalExtendedThemeColors.current
    var showCustomLogoHsv by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlassSurface(shape = RoundedCornerShape(24.dp))
            .padding(20.dp)
            .testTag("logo_color_customization_card"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = AppLocaleManager.localized(
                        "Beatles Logo, Custom Image & Home Icon",
                        "Warna Logo, Gambar Kustom & Icon Home"
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = AppLocaleManager.localized(
                        "Changes the icon on the Home header, profile, watermarks, and Android Home Screen launcher.",
                        "Mengubah icon di Beranda atas, profil, watermark poster/video, serta icon aplikasi di Layar Utama HP."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp
                )
            }
        }

        // Live Multi-Surface Beatles Logo / Custom Image Contrast Showcase
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BeatlesLogoBadge(
                    size = 46.dp,
                    containerColor = Color(0xFF0A0D12),
                    logoTint = extendedColors.logoColor,
                )
                Text(
                    text = AppLocaleManager.localized("Home Dark", "Beranda Gelap"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BeatlesLogoBadge(
                    size = 46.dp,
                    containerColor = Color(0xFFF4F6FA),
                    logoTint = extendedColors.logoColor,
                )
                Text(
                    text = AppLocaleManager.localized("Home Light", "Beranda Terang"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BeatlesLogoBadge(
                    size = 46.dp,
                    shape = RoundedCornerShape(12.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    logoTint = extendedColors.logoColor,
                )
                Text(
                    text = AppLocaleManager.localized("Launcher", "Icon HP"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Mode Toggle: Ikuti Tema | Warna Kustom | Gambar Kustom
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LogoColorMode.entries.forEach { mode ->
                val isSelected = logoColorMode == mode
                FilterChip(
                    selected = isSelected,
                    onClick = { onLogoColorModeChange(mode) },
                    label = {
                        Text(
                            text = AppLocaleManager.localized(mode.titleEn, mode.titleId),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("logo_color_mode_${mode.name.lowercase()}")
                )
            }
        }

        // Custom User Image Picker Section (Always accessible via dedicated card + highlighted when CUSTOM_IMAGE is active)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (logoColorMode == LogoColorMode.CUSTOM_IMAGE) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                    }
                )
                .border(
                    width = if (logoColorMode == LogoColorMode.CUSTOM_IMAGE) 1.5.dp else 1.dp,
                    color = if (logoColorMode == LogoColorMode.CUSTOM_IMAGE) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    },
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BeatlesLogoBadge(
                    size = 52.dp,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    logoTint = extendedColors.logoColor
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = AppLocaleManager.localized(
                            "Custom Icon Image (Your Own Photo)",
                            "Ubah Icon dengan Gambar Kustom"
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (customIconUri.isNotBlank()) {
                            AppLocaleManager.localized(
                                "Active: Your custom image is used as the app icon & watermark.",
                                "Aktif: Gambar milik Anda sedang dipakai sebagai icon aplikasi & watermark."
                            )
                        } else {
                            AppLocaleManager.localized(
                                "Pick any photo/logo from your gallery to replace the Beatles icon.",
                                "Pilih foto atau gambar milik Anda sendiri dari galeri untuk mengganti icon."
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 14.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPickCustomIconClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_custom_icon_image_button")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.palette),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (customIconUri.isNotBlank()) {
                            AppLocaleManager.localized("Change Image", "Ganti Gambar")
                        } else {
                            AppLocaleManager.localized("Choose Image", "Pilih Gambar")
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (customIconUri.isNotBlank()) {
                    OutlinedButton(
                        onClick = onClearCustomIconClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("clear_custom_icon_image_button")
                    ) {
                        Text(
                            text = AppLocaleManager.localized("Remove", "Hapus"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onPinCustomIconToHomeClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pin_custom_icon_to_home_button")
            ) {
                Icon(
                    painter = painterResource(R.drawable.add),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = AppLocaleManager.localized(
                        "Pin Custom Image Icon to Phone Home Screen",
                        "Pasang Icon Gambar Kustom ke Layar Utama HP"
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        AnimatedVisibility(visible = logoColorMode == LogoColorMode.CUSTOM) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = AppLocaleManager.localized("Choose Custom Logo Color", "Pilih Warna Logo Kustom"),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CuratedThemeColorPresets.forEach { preset ->
                        val isSelected = customLogoColor.toArgb() == preset.color.toArgb()
                        ColorPresetSwatchItem(
                            label = AppLocaleManager.localized(preset.nameEn, preset.nameId),
                            color = preset.color,
                            isSelected = isSelected,
                            onClick = { onCustomLogoColorChange(preset.color) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showCustomLogoHsv = !showCustomLogoHsv },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toggle_custom_logo_hsv_picker")
                ) {
                    Text(
                        text = if (showCustomLogoHsv) {
                            AppLocaleManager.localized("Hide Logo HSV / Hex Picker", "Sembunyikan Slider HSV / Hex Logo")
                        } else {
                            AppLocaleManager.localized("Fine-tune Logo Color (HSV & Hex)", "Atur Detail Warna Logo (HSV & Hex)")
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }

                AnimatedVisibility(visible = showCustomLogoHsv) {
                    HsvAndHexColorPickerSection(
                        currentColor = customLogoColor,
                        onColorChanged = onCustomLogoColorChange,
                        tagPrefix = "logo_custom"
                    )
                }
            }
        }

        // Home Screen Launcher Icon Color Sync + Preset Selector + Android 13+ Themed Icon
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppLocaleManager.localized(
                            "Auto-Sync Home Screen Icon Color",
                            "Sinkronkan Warna Icon Home Screen Otomatis"
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = AppLocaleManager.localized(
                            "Updates the phone Home Screen icon when you leave the app to match your theme/logo color",
                            "Icon aplikasi di layar utama HP mengikuti warna tema/logo (diterapkan saat keluar aplikasi)"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = syncHomeLauncherIcon,
                    onCheckedChange = onSyncHomeLauncherIconChange,
                    modifier = Modifier.testTag("sync_home_launcher_icon_switch")
                )
            }

            Text(
                text = AppLocaleManager.localized(
                    "Or choose a colored Home Screen icon directly:",
                    "Atau pilih langsung warna icon di Layar Utama HP:"
                ),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LauncherIconAlias.entries.forEach { alias ->
                    val isSelected = activeLauncherIconAliasName == alias.name
                    val onAliasColor = remember(alias.previewColor) { onColorFor(alias.previewColor) }
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
                            )
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectLauncherIconAlias(alias) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("launcher_icon_alias_${alias.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(alias.previewColor)
                                .border(1.dp, onAliasColor.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.app_logo),
                                contentDescription = null,
                                tint = onAliasColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = AppLocaleManager.localized(alias.titleEn, alias.titleId),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppLocaleManager.localized(
                            "Themed Monochrome Icon (Android 13+)",
                            "Ikon Adaptif Monokrom (Android 13+)"
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = AppLocaleManager.localized(
                            "Use Material You monochrome icon when default alias is active",
                            "Gunakan ikon adaptif monokrom Material You pada mode bawaan"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enableDynamicIcon,
                    onCheckedChange = onEnableDynamicIconChange,
                    modifier = Modifier.testTag("launcher_dynamic_icon_switch")
                )
            }
        }
    }
}

@Composable
private fun ColorPresetSwatchItem(
    label: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val onSwatch = remember(color) { onColorFor(color) }
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, onSwatch.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    painter = painterResource(R.drawable.check),
                    contentDescription = null,
                    tint = onSwatch,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Reusable HSV Sliders (Hue 0..360, Saturation 0..1, Value 0..1) + Validated #RRGGBB Hex input.
 */
@Composable
private fun HsvAndHexColorPickerSection(
    currentColor: Color,
    onColorChanged: (Color) -> Unit,
    tagPrefix: String,
) {
    val initialHsv = remember(currentColor) { colorToHsv(currentColor) }
    var hue by remember(currentColor) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(currentColor) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(currentColor) { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember(currentColor) { mutableStateOf(colorToHexString(currentColor)) }
    var hexError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hue Slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = AppLocaleManager.localized("Hue (Color Tone)", "Hue (Rona Warna)"),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${hue.roundToInt()}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Slider(
                value = hue,
                onValueChange = { newH ->
                    hue = newH
                    val updated = hsvToColor(hue, saturation.coerceAtLeast(0.15f), value.coerceAtLeast(0.2f))
                    hexInput = colorToHexString(updated)
                    hexError = false
                    onColorChanged(updated)
                },
                valueRange = 0f..360f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_hue_slider")
            )
        }

        // Saturation Slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = AppLocaleManager.localized("Saturation (Intensity)", "Saturasi (Kepekatan)"),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${(saturation * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Slider(
                value = saturation,
                onValueChange = { newS ->
                    saturation = newS
                    val updated = hsvToColor(hue, saturation, value)
                    hexInput = colorToHexString(updated)
                    hexError = false
                    onColorChanged(updated)
                },
                valueRange = 0f..1f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_saturation_slider")
            )
        }

        // Value / Brightness Slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = AppLocaleManager.localized("Brightness (Value)", "Kecerahan (Value)"),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${(value * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Slider(
                value = value,
                onValueChange = { newV ->
                    value = newV
                    val updated = hsvToColor(hue, saturation, value)
                    hexInput = colorToHexString(updated)
                    hexError = false
                    onColorChanged(updated)
                },
                valueRange = 0.1f..1f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_value_slider")
            )
        }

        // Hex Input Box (#RRGGBB) with live validation
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val filtered = raw.take(9)
                    hexInput = filtered
                    val parsed = parseHexColor(filtered)
                    if (parsed != null) {
                        hexError = false
                        onColorChanged(parsed)
                    } else {
                        hexError = filtered.removePrefix("#").length >= 6
                    }
                },
                label = {
                    Text(
                        text = if (hexError) {
                            AppLocaleManager.localized("Invalid Hex (#RRGGBB)", "Hex Tidak Valid (#RRGGBB)")
                        } else {
                            AppLocaleManager.localized("Hex Code (#RRGGBB)", "Kode Hex (#RRGGBB)")
                        }
                    )
                },
                isError = hexError,
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("${tagPrefix}_hex_input")
            )

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(currentColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                BeatlesLogo(
                    tint = onColorFor(currentColor),
                    backgroundForContrast = currentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun VisualStyleSelectorCard(
    selectedStyle: AppVisualStyle,
    onSelectStyle: (AppVisualStyle) -> Unit,
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlassSurface(
                shape = RoundedCornerShape(24.dp)
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = AppLocaleManager.localized("Choose Visual Style", "Pilih Gaya Visual"),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = AppLocaleManager.localized(
                    "Choose between 1. Liquid Glass (Clear 3D & Prismatic Water Lens) or 2. Editorial (Music Magazine Typography, Warm Paper & Bold Lines).",
                    "Pilih antara 1. Liquid Glass (3D Bening & Lensa Air Prismatic) atau 2. Editorial (Tipografi Majalah Musik, Kertas Hangat & Garis Tegas)."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. LIQUID GLASS
            VisualStyleOptionItem(
                numberBadge = "1",
                title = "Liquid Glass",
                subtitle = AppLocaleManager.localized("Clear 3D & Water Lens", "3D Bening & Lensa Air"),
                isLiquidGlass = true,
                isSelected = selectedStyle == AppVisualStyle.LIQUID_GLASS,
                isDarkSurface = isDarkSurface,
                onClick = { onSelectStyle(AppVisualStyle.LIQUID_GLASS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("visual_style_liquid_glass")
            )

            // 2. EDITORIAL
            VisualStyleOptionItem(
                numberBadge = "2",
                title = "Editorial",
                subtitle = AppLocaleManager.localized("Magazine & Bold Lines", "Majalah & Garis Tegas"),
                isLiquidGlass = false,
                isSelected = selectedStyle == AppVisualStyle.EDITORIAL,
                isDarkSurface = isDarkSurface,
                onClick = { onSelectStyle(AppVisualStyle.EDITORIAL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("visual_style_editorial")
            )
        }
    }
}

@Composable
private fun VisualStyleOptionItem(
    numberBadge: String,
    title: String,
    subtitle: String,
    isLiquidGlass: Boolean,
    isSelected: Boolean,
    isDarkSurface: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "visualStyleScale"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.2.dp else 1.dp,
        label = "visualStyleBorderWidth"
    )
    val cardCorner = if (isLiquidGlass) 20.dp else 10.dp
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        if (isDarkSurface) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.14f)
    }

    val cardBg = if (isSelected) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(cardCorner))
            .background(cardBg)
            .border(borderWidth, borderColor, RoundedCornerShape(cardCorner))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                onClick = onClick
            )
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isLiquidGlass) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDarkSurface) Color(0xFF07090E) else Color(0xFFF1F3F8))
                    .border(
                        1.dp,
                        if (isDarkSurface) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f),
                        RoundedCornerShape(16.dp)
                    )
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDarkSurface) Color(0xFF141822) else Color.White.copy(alpha = 0.85f)
                        )
                        .border(
                            0.8.dp,
                            if (isDarkSurface) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.12f),
                            CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDarkSurface) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.65f)
                        )
                        .border(
                            width = 1.8.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    Color.White,
                                    MaterialTheme.colorScheme.tertiary
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "3D",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkSurface) Color.White else Color(0xFF0A0C10)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isDarkSurface) Color(0xFF0B0B0E) else Color(0xFFFBF9F5))
                    .border(
                        1.dp,
                        if (isDarkSurface) Color(0xFFF5F2EB).copy(alpha = 0.28f) else Color(0xFF111111).copy(alpha = 0.25f),
                        RoundedCornerShape(6.dp)
                    )
                    .padding(8.dp)
            ) {
                val inkColor = if (isDarkSurface) Color(0xFFF5F2EB) else Color(0xFF111111)
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "ISSUE 01",
                            fontSize = 7.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            color = inkColor
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(inkColor.copy(alpha = 0.35f))
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .border(1.dp, inkColor.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        repeat(2) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .background(inkColor.copy(alpha = 0.45f))
                            )
                        }
                    }
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = numberBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BlackWhiteThemeSelectorCard(
    darkMode: DarkMode,
    isDarkSelected: Boolean,
    isSoftLightSelected: Boolean,
    pureBlack: Boolean,
    onPureBlackChange: (Boolean) -> Unit,
    onSelectBlack: () -> Unit,
    onSelectSoftLight: () -> Unit,
    onSelectWhite: () -> Unit,
    onSelectSystem: () -> Unit,
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlassSurface(
                shape = RoundedCornerShape(24.dp)
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = AppLocaleManager.localized(
                    "Theme Mode (Dark / Soft Light / White / System)",
                    "Mode Tema (Gelap / Cerah Lembut / Putih / Sistem)"
                ),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = AppLocaleManager.localized(
                    "Choose Dark, Soft Light (easy on the eyes), White, or Follow System, plus AMOLED pure black.",
                    "Tersedia mode Gelap, Cerah Lembut (nyaman di mata), Putih, Ikuti Sistem, serta hitam pekat AMOLED."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Option 1: TEMA HITAM / GELAP
            ThemeModeOptionCard(
                title = AppLocaleManager.localized("Dark", "Gelap"),
                subtitle = if (pureBlack) "AMOLED #000" else "Carbon Dark",
                previewBg = Color.Black,
                previewFg = Color.White,
                previewCard = Color(0xFF16181E),
                isSelected = darkMode == DarkMode.ON,
                isDarkSurface = isDarkSurface,
                onClick = onSelectBlack,
                modifier = Modifier
                    .weight(1f)
                    .testTag("theme_option_black")
            )

            // Option 2: TEMA CERAH LEMBUT
            ThemeModeOptionCard(
                title = AppLocaleManager.localized("Soft Light", "Cerah Lembut"),
                subtitle = AppLocaleManager.localized("Low Glare", "Tidak Silau"),
                previewBg = Color(0xFFE3E7EE),
                previewFg = Color(0xFF151922),
                previewCard = Color(0xFFD5DBE5),
                isSelected = darkMode == DarkMode.OFF && isSoftLightSelected,
                isDarkSurface = isDarkSurface,
                onClick = onSelectSoftLight,
                modifier = Modifier
                    .weight(1f)
                    .testTag("theme_option_soft_light")
            )

            // Option 3: TEMA PUTIH
            ThemeModeOptionCard(
                title = AppLocaleManager.localized("White", "Putih"),
                subtitle = AppLocaleManager.localized("Bright White", "Putih Cerah"),
                previewBg = Color(0xFFF6F8FC),
                previewFg = Color(0xFF0A0C10),
                previewCard = Color(0xFFE8ECF4),
                isSelected = darkMode == DarkMode.OFF && !isSoftLightSelected,
                isDarkSurface = isDarkSurface,
                onClick = onSelectWhite,
                modifier = Modifier
                    .weight(1f)
                    .testTag("theme_option_white")
            )
        }

        // System Auto + AMOLED Pure Black Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = darkMode == DarkMode.AUTO,
                onClick = onSelectSystem,
                label = {
                    Text(
                        text = AppLocaleManager.localized("Follow System", "Ikuti Sistem"),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("theme_option_system_auto")
            )

            if (isDarkSelected) {
                FilterChip(
                    selected = pureBlack,
                    onClick = { onPureBlackChange(!pureBlack) },
                    label = {
                        Text(
                            text = AppLocaleManager.localized("AMOLED Pure Black", "AMOLED Hitam Pekat"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("theme_option_amoled_pure_black")
                )
            }
        }
    }
}

@Composable
private fun ThemeModeOptionCard(
    title: String,
    subtitle: String,
    previewBg: Color,
    previewFg: Color,
    previewCard: Color,
    isSelected: Boolean,
    isDarkSurface: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "themeCardScale"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.2.dp else 1.dp,
        label = "themeCardBorderWidth"
    )
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        if (isDarkSurface) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
    }

    val cardBg = if (isSelected) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(borderWidth, borderColor, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                onClick = onClick
            )
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(previewBg)
                .border(
                    width = 1.dp,
                    color = if (previewBg.luminance() > 0.5f) Color.Black.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(previewFg)
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.check),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(previewCard)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(previewCard)
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DynamicAlbumThemeCard(
    dynamicTheme: Boolean,
    onDynamicThemeChange: (Boolean) -> Unit,
    songTitle: String?,
    songArtist: String?,
    thumbnailUrl: String?,
    extractedColor: Color?,
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val activeAccent = extractedColor ?: MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlassSurface(
                shape = RoundedCornerShape(24.dp)
            )
            .clickable { onDynamicThemeChange(!dynamicTheme) }
            .padding(16.dp)
            .testTag("dynamic_album_theme_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val iconBadgeBg = if (dynamicTheme && extractedColor != null) {
                        extractedColor
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                    val iconBadgeTint = onColorFor(iconBadgeBg)

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(iconBadgeBg)
                            .border(
                                1.dp,
                                if (isDarkSurface) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.14f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.palette),
                            contentDescription = null,
                            tint = iconBadgeTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = AppLocaleManager.localized("Follow Cover / Album Color", "Ikuti Warna Cover / Album"),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (dynamicTheme) {
                                AppLocaleManager.localized("On (Track Cover Color)", "Aktif (Warna Cover Lagu)")
                            } else {
                                AppLocaleManager.localized("Off (Use Selected Theme Color)", "Nonaktif (Pakai Warna Tema Pilihan)")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dynamicTheme) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Switch(
                    checked = dynamicTheme,
                    onCheckedChange = onDynamicThemeChange,
                    modifier = Modifier.testTag("dynamic_album_theme_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = onColorFor(activeAccent),
                        checkedTrackColor = activeAccent
                    )
                )
            }

            if (thumbnailUrl != null && !songTitle.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f))
                        .border(
                            1.dp,
                            activeAccent.copy(alpha = 0.38f),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = songTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = songTitle,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!songArtist.isNullOrBlank()) {
                            Text(
                                text = songArtist,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (extractedColor != null) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(extractedColor)
                                .border(
                                    1.5.dp,
                                    if (isDarkSurface) Color.White.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.25f),
                                    CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeMockupPortrait(
    isDark: Boolean,
    pureBlack: Boolean = isDark,
    softLight: Boolean = true,
    visualStyle: AppVisualStyle,
    themeColor: Color,
    useMaterialYou: Boolean = false,
    paletteStyle: ThemePaletteStyle = ThemePaletteStyle.VIBRANT,
    logoColorMode: LogoColorMode = LogoColorMode.FOLLOW_THEME,
    customLogoColor: Color = DefaultThemeColor,
    customIconUri: String = "",
) {
    val isEditorial = visualStyle == AppVisualStyle.EDITORIAL
    AuraMusicTheme(
        darkTheme = isDark,
        pureBlack = pureBlack,
        softLight = softLight,
        themeColor = themeColor,
        useDynamicColor = useMaterialYou,
        paletteStyle = paletteStyle,
        logoColorMode = logoColorMode,
        customLogoColor = customLogoColor,
        customIconUri = customIconUri,
        visualStyle = visualStyle.name
    ) {
        val borderTint = if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.18f)
        val itemShape = if (isEditorial) RoundedCornerShape(4.dp) else RoundedCornerShape(8.dp)
        val navShape = if (isEditorial) RoundedCornerShape(6.dp) else CircleShape
        val extendedColors = LocalExtendedThemeColors.current

        val mockupPrimary = MaterialTheme.colorScheme.primary

        Card(
            modifier = Modifier
                .fillMaxSize()
                .aspectRatio(9f / 17.5f),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.background
            ),
            border = BorderStroke(1.5.dp, mockupPrimary.copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (!isEditorial) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    mockupPrimary.copy(alpha = if (isDark) 0.26f else 0.16f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.25f, size.height * 0.2f),
                                radius = size.width * 0.75f
                            ),
                            center = Offset(size.width * 0.25f, size.height * 0.2f),
                            radius = size.width * 0.75f
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Mock Top Bar with BeatlesLogo
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BeatlesLogo(
                            tint = extendedColors.logoColor,
                            backgroundForContrast = MaterialTheme.colorScheme.background,
                            modifier = Modifier.size(14.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(10.dp)
                                .clip(if (isEditorial) RoundedCornerShape(3.dp) else CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(
                                    0.6.dp,
                                    borderTint,
                                    if (isEditorial) RoundedCornerShape(3.dp) else CircleShape
                                )
                        )
                    }

                    // Mock Hero Card + Grid
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isEditorial) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(borderTint)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(itemShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.70f)
                                        )
                                    )
                                )
                                .border(0.8.dp, borderTint, itemShape),
                            contentAlignment = Alignment.Center
                        ) {
                            BeatlesLogo(
                                tint = MaterialTheme.colorScheme.onPrimary,
                                backgroundForContrast = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(itemShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(0.6.dp, borderTint, itemShape)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(itemShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(0.6.dp, borderTint, itemShape)
                            )
                        }
                    }

                    // Mock MiniPlayer + 3-Item Navbar
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp)
                                .clip(itemShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f))
                                .border(0.6.dp, borderTint, itemShape)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(navShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(0.8.dp, borderTint, navShape)
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .fillMaxHeight()
                                    .clip(navShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            repeat(2) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(navShape)
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassWidgetShowcaseCard(
    songTitle: String,
    songArtist: String,
    thumbnailUrl: String?,
) {
    val context = LocalContext.current

    fun requestPinWidget(receiverClass: Class<*>, label: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(context)
            val provider = android.content.ComponentName(context, receiverClass)
            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                val pinned = appWidgetManager.requestPinAppWidget(provider, null, null)
                if (!pinned) {
                    Toast.makeText(
                        context,
                        "Tambahkan widget '$label' melalui menu Widget di Layar Utama",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } else {
                Toast.makeText(
                    context,
                    "Launcher tidak mendukung pin otomatis. Tekan lama Layar Utama > Widget > $label",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            Toast.makeText(
                context,
                "Tekan lama Layar Utama > Widget > $label",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val accentColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlassSurface(shape = RoundedCornerShape(24.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = AppLocaleManager.localized(
                        "Home Screen Widgets — Liquid Glass",
                        "Widget Layar Utama — Liquid Glass"
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(0.8.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "3D GLASS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor
                    )
                }
            }
            Text(
                text = AppLocaleManager.localized(
                    "2 transparent 3D Liquid Glass widget variants with album refraction effects, glass shine dome, and prismatic rim.",
                    "Tersedia 2 varian widget 3D Liquid Glass transparan dengan efek refraksi sampul lagu, kubah kilau kaca, dan rim prismatik."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }

        val onSurfaceText = MaterialTheme.colorScheme.onSurface
        val onSurfaceSub = MaterialTheme.colorScheme.onSurfaceVariant
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.14f),
                            accentColor.copy(alpha = 0.06f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.92f),
                            accentColor.copy(alpha = 0.68f),
                            Color.White.copy(alpha = 0.30f),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.62f)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .clickable {
                    requestPinWidget(
                        com.nanzbeatles.nanas.widget.LiquidGlassWidgetReceiver::class.java,
                        "Liquid Glass Player"
                    )
                }
                .testTag("pin_liquid_glass_player_widget")
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(1.2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            BeatlesLogo(
                                tint = accentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = songTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = onSurfaceText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppLocaleManager.localized("4×2 CLEAR", "4×2 BENING"),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accentColor
                            )
                        }
                        Text(
                            text = songArtist,
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(onSurfaceText.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color.White, accentColor, MaterialTheme.colorScheme.tertiary)
                                        )
                                    )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppLocaleManager.localized(
                            "Tap this card to add the 4×2 Widget",
                            "Ketuk kartu ini untuk pasang Widget 4×2"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceSub
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(1.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = AppLocaleManager.localized("+ Add 4×2", "+ Pasang 4×2"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = onSurfaceText
                        )
                    }
                }
            }
        }

        // Preview 2: Liquid Glass Pill (4x1 Wide)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.14f),
                            accentColor.copy(alpha = 0.06f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.92f),
                            accentColor.copy(alpha = 0.68f),
                            Color.White.copy(alpha = 0.30f),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.62f)
                        )
                    ),
                    shape = RoundedCornerShape(50)
                )
                .clickable {
                    requestPinWidget(
                        com.nanzbeatles.nanas.widget.LiquidGlassWideWidgetReceiver::class.java,
                        "Liquid Glass Pill"
                    )
                }
                .testTag("pin_liquid_glass_pill_widget")
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.5.dp, accentColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        BeatlesLogo(
                            tint = onSurfaceText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Liquid Glass Pill (4×1)",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = onSurfaceText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AppLocaleManager.localized(
                            "Crystal-clear liquid glass capsule",
                            "Kapsul kaca air super bening"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = AppLocaleManager.localized("+ Add 4×1", "+ Pasang 4×1"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = onSurfaceText
                    )
                }
            }
        }
    }
}
