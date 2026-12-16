/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.ui.screens.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.nanzbeatles.nanas.LocalPlayerAwareWindowInsets
import com.nanzbeatles.nanas.games.MusicGameManager
import com.nanzbeatles.nanas.streak.MusicJourneyManager
import com.nanzbeatles.nanas.ui.screens.Screens
import com.nanzbeatles.nanas.ui.screens.story.HamburgerModeButton
import com.nanzbeatles.nanas.ui.screens.story.LocalOpenModeMenu
import com.nanzbeatles.nanas.ui.theme.onColorFor
import com.nanzbeatles.nanas.utils.AppLocaleManager

@Composable
fun GameHomeScreen(navController: NavController) {
    val context = LocalContext.current
    val openModeMenu = LocalOpenModeMenu.current
    val bottomAware = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    val gameStats by MusicGameManager.stats.collectAsState()
    val journeyState by MusicJourneyManager.state.collectAsState()

    LaunchedEffect(Unit) {
        MusicGameManager.ensureInitialized(context)
        MusicJourneyManager.ensureInitialized(context)
    }

    val bg = MaterialTheme.colorScheme.background
    val fg = onColorFor(bg, minContrast = 4.5f)
    val primary = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
    ) {
        // Header matching Story Mode with Hamburger Mode Switcher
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
                        text = AppLocaleManager.localized("Game Mode", "Mode Game"),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = fg,
                    )
                    Text(
                        text = AppLocaleManager.localized(
                            "Play music mini-games & earn EXP",
                            "Mainkan mini-game musik & kumpulkan EXP",
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = primary,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Lv.${journeyState.levelSpec.level}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = primary,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Daily Arcade EXP Banner
            val bannerBg = MaterialTheme.colorScheme.surfaceContainerHigh
            val bannerFg = onColorFor(bannerBg, minContrast = 4.5f)
            val dailyFrac = (gameStats.dailyGameXpEarned.toFloat() / MusicGameManager.DAILY_GAME_XP_CAP.toFloat()).coerceIn(0f, 1f)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = bannerBg,
                border = BorderStroke(1.dp, primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
                            Text(
                                text = AppLocaleManager.localized("Daily Arcade EXP", "Kuota EXP Game Hari Ini"),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = bannerFg,
                            )
                        }
                        Text(
                            text = "${gameStats.dailyGameXpEarned} / ${MusicGameManager.DAILY_GAME_XP_CAP} EXP",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = primary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { dailyFrac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                    Text(
                        text = AppLocaleManager.localized(
                            "${journeyState.levelSpec.title} • ${journeyState.xp} total EXP • ${gameStats.totalGamesPlayed} games played",
                            "${journeyState.levelSpec.title} • ${journeyState.xp} total EXP • ${gameStats.totalGamesPlayed} sesi dimainkan",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = bannerFg.copy(alpha = 0.72f),
                    )
                }
            }

            // 1. Rhythm Memory
            ArcadeGameCard(
                badge = "01",
                title = "Rhythm Memory",
                description = AppLocaleManager.localized(
                    "Listen carefully to the note sequence and repeat it back accurately.",
                    "Ingat urutan nada yang dimainkan, lalu ulangi urutannya dengan benar.",
                ),
                statLabel = AppLocaleManager.localized(
                    "Best Score: ${gameStats.rhythmBestScore} • Round ${gameStats.rhythmBestRound}",
                    "Rekor Skor: ${gameStats.rhythmBestScore} • Ronde ${gameStats.rhythmBestRound}",
                ),
                accentColor = Color(0xFF8B5CF6),
                icon = Icons.Rounded.MusicNote,
                onClick = { navController.navigate(Screens.GameRhythm.route) },
            )

            // 2. Missing Lyrics
            ArcadeGameCard(
                badge = "02",
                title = "Missing Lyrics",
                description = AppLocaleManager.localized(
                    "Fill in the missing words from your favorite songs and classic hits.",
                    "Lengkapi lirik lagu yang beberapa katanya sengaja dihilangkan.",
                ),
                statLabel = AppLocaleManager.localized(
                    "Best Score: ${gameStats.lyricsBestScore} • Streak ${gameStats.lyricsBestStreak}x",
                    "Rekor Skor: ${gameStats.lyricsBestScore} • Streak ${gameStats.lyricsBestStreak}x",
                ),
                accentColor = Color(0xFF06B6D4),
                icon = Icons.Rounded.Lyrics,
                onClick = { navController.navigate(Screens.GameLyrics.route) },
            )

            // 3. Beat Catcher
            ArcadeGameCard(
                badge = "03",
                title = "Beat Catcher",
                description = AppLocaleManager.localized(
                    "Catch glowing objects synced to the music beat. Sharper timing gives higher points!",
                    "Tangkap objek yang muncul mengikuti beat musik. Semakin tepat timing, semakin tinggi skor!",
                ),
                statLabel = AppLocaleManager.localized(
                    "Best Score: ${gameStats.catcherBestScore} • Accuracy ${gameStats.catcherBestAccuracy}%",
                    "Rekor Skor: ${gameStats.catcherBestScore} • Akurasi ${gameStats.catcherBestAccuracy}%",
                ),
                accentColor = Color(0xFFF59E0B),
                icon = Icons.Rounded.Bolt,
                onClick = { navController.navigate(Screens.GameCatcher.route) },
            )

            Spacer(Modifier.height(bottomAware + 24.dp))
        }
    }
}

@Composable
private fun ArcadeGameCard(
    badge: String,
    title: String,
    description: String,
    statLabel: String,
    accentColor: Color,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = onColorFor(cardBg, minContrast = 4.5f)
    val badgeFg = onColorFor(accentColor, minContrast = 3.5f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.42f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accentColor.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                    ),
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accentColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.18f),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
