/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.games

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.nanzbeatles.nanas.constants.GameStatsJsonKey
import com.nanzbeatles.nanas.streak.MusicJourneyManager
import com.nanzbeatles.nanas.utils.dataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean

enum class MusicGameType {
    RHYTHM_MEMORY,
    MISSING_LYRICS,
    BEAT_CATCHER,
}

data class MusicGameStats(
    val rhythmBestScore: Int = 0,
    val rhythmBestRound: Int = 0,
    val lyricsBestScore: Int = 0,
    val lyricsBestStreak: Int = 0,
    val catcherBestScore: Int = 0,
    val catcherBestAccuracy: Int = 0,
    val totalGamesPlayed: Int = 0,
    val dailyExpEpochDay: Long = LocalDate.now().toEpochDay(),
    val dailyGameXpEarned: Int = 0,
) {
    val dailyCapRemaining: Int
        get() = (MusicGameManager.DAILY_GAME_XP_CAP - dailyGameXpEarned).coerceAtLeast(0)
}

data class GameSessionReward(
    val score: Int,
    val isNewHighScore: Boolean,
    val rawXpEarned: Int,
    val grantedXp: Int,
    val remainingDailyCap: Int,
    val leveledUpFrom: Int? = null,
    val leveledUpTo: Int? = null,
)

/**
 * Manages persistent mini-game High Scores and capped daily EXP rewards integrated with [MusicJourneyManager].
 */
object MusicGameManager {

    const val DAILY_GAME_XP_CAP = 150

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val initialized = AtomicBoolean(false)

    private val _stats = MutableStateFlow(MusicGameStats())
    val stats: StateFlow<MusicGameStats> = _stats.asStateFlow()

    fun ensureInitialized(context: Context) {
        val appContext = context.applicationContext
        if (initialized.compareAndSet(false, true)) {
            scope.launch {
                loadStats(appContext)
            }
        }
    }

    suspend fun loadStats(context: Context): MusicGameStats = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        mutex.withLock {
            loadLocked(appContext)
        }
    }

    private suspend fun loadLocked(appContext: Context): MusicGameStats {
        val today = LocalDate.now().toEpochDay()
        val raw = runCatching { appContext.dataStore.data.first()[GameStatsJsonKey] }.getOrNull()
        val parsed = parseJson(raw) ?: MusicGameStats(dailyExpEpochDay = today)
        val rolled = rollOverDay(parsed, today)
        _stats.value = rolled
        if (rolled != parsed) {
            persistLocked(appContext, rolled)
        }
        return rolled
    }

    /**
     * Records a completed game session, updates high scores, and grants capped daily EXP
     * toward the user's Listener Level in [MusicJourneyManager].
     */
    suspend fun recordGameResult(
        context: Context,
        gameType: MusicGameType,
        score: Int,
        secondaryMetric: Int,
        requestedXp: Int,
    ): GameSessionReward = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val today = LocalDate.now().toEpochDay()
        val safeScore = score.coerceAtLeast(0)
        val safeMetric = secondaryMetric.coerceAtLeast(0)
        val safeXp = requestedXp.coerceAtLeast(0)

        var previousLevel = 1
        var grantedXp = 0
        var isNewHighScore = false
        var remainingCap = DAILY_GAME_XP_CAP

        mutex.withLock {
            if (initialized.compareAndSet(false, true)) {
                loadLocked(appContext)
            }
            val current = rollOverDay(_stats.value, today)
            val alreadyEarned = current.dailyGameXpEarned.coerceIn(0, DAILY_GAME_XP_CAP)
            val available = (DAILY_GAME_XP_CAP - alreadyEarned).coerceAtLeast(0)
            grantedXp = minOf(safeXp, available)
            remainingCap = (available - grantedXp).coerceAtLeast(0)

            val updated = when (gameType) {
                MusicGameType.RHYTHM_MEMORY -> {
                    isNewHighScore = safeScore > current.rhythmBestScore
                    current.copy(
                        rhythmBestScore = maxOf(current.rhythmBestScore, safeScore),
                        rhythmBestRound = maxOf(current.rhythmBestRound, safeMetric),
                        totalGamesPlayed = current.totalGamesPlayed + 1,
                        dailyExpEpochDay = today,
                        dailyGameXpEarned = alreadyEarned + grantedXp,
                    )
                }

                MusicGameType.MISSING_LYRICS -> {
                    isNewHighScore = safeScore > current.lyricsBestScore
                    current.copy(
                        lyricsBestScore = maxOf(current.lyricsBestScore, safeScore),
                        lyricsBestStreak = maxOf(current.lyricsBestStreak, safeMetric),
                        totalGamesPlayed = current.totalGamesPlayed + 1,
                        dailyExpEpochDay = today,
                        dailyGameXpEarned = alreadyEarned + grantedXp,
                    )
                }

                MusicGameType.BEAT_CATCHER -> {
                    isNewHighScore = safeScore > current.catcherBestScore
                    current.copy(
                        catcherBestScore = maxOf(current.catcherBestScore, safeScore),
                        catcherBestAccuracy = maxOf(current.catcherBestAccuracy, safeMetric.coerceIn(0, 100)),
                        totalGamesPlayed = current.totalGamesPlayed + 1,
                        dailyExpEpochDay = today,
                        dailyGameXpEarned = alreadyEarned + grantedXp,
                    )
                }
            }
            _stats.value = updated
            persistLocked(appContext, updated)
        }

        var leveledFrom: Int? = null
        var leveledTo: Int? = null
        if (grantedXp > 0) {
            MusicJourneyManager.ensureInitialized(appContext)
            previousLevel = MusicJourneyManager.state.value.levelSpec.level
            MusicJourneyManager.grantMissionXp(appContext, grantedXp)
            val newLevel = MusicJourneyManager.state.value.levelSpec.level
            if (newLevel > previousLevel) {
                leveledFrom = previousLevel
                leveledTo = newLevel
            }
        }

        GameSessionReward(
            score = safeScore,
            isNewHighScore = isNewHighScore,
            rawXpEarned = safeXp,
            grantedXp = grantedXp,
            remainingDailyCap = remainingCap,
            leveledUpFrom = leveledFrom,
            leveledUpTo = leveledTo,
        )
    }

    internal fun computeRewardXp(gameType: MusicGameType, score: Int, secondaryMetric: Int): Int {
        if (score <= 0) return 0
        return when (gameType) {
            MusicGameType.RHYTHM_MEMORY -> (6 + secondaryMetric * 4 + (score / 180)).coerceIn(8, 55)
            MusicGameType.MISSING_LYRICS -> (6 + secondaryMetric * 5 + (score / 150)).coerceIn(8, 55)
            MusicGameType.BEAT_CATCHER -> (6 + (secondaryMetric / 8) + (score / 220)).coerceIn(8, 55)
        }
    }

    private fun rollOverDay(stats: MusicGameStats, today: Long): MusicGameStats =
        if (stats.dailyExpEpochDay == today) stats
        else stats.copy(dailyExpEpochDay = today, dailyGameXpEarned = 0)

    private suspend fun persistLocked(appContext: Context, stats: MusicGameStats) {
        try {
            val json = JSONObject().apply {
                put("rhythmBestScore", stats.rhythmBestScore)
                put("rhythmBestRound", stats.rhythmBestRound)
                put("lyricsBestScore", stats.lyricsBestScore)
                put("lyricsBestStreak", stats.lyricsBestStreak)
                put("catcherBestScore", stats.catcherBestScore)
                put("catcherBestAccuracy", stats.catcherBestAccuracy)
                put("totalGamesPlayed", stats.totalGamesPlayed)
                put("dailyExpEpochDay", stats.dailyExpEpochDay)
                put("dailyGameXpEarned", stats.dailyGameXpEarned)
            }.toString()
            appContext.dataStore.edit { prefs ->
                prefs[GameStatsJsonKey] = json
            }
        } catch (t: Throwable) {
            Timber.tag("MusicGameManager").w(t, "Failed to persist game stats")
        }
    }

    private fun parseJson(raw: String?): MusicGameStats? = runCatching {
        if (raw.isNullOrBlank()) return@runCatching null
        val obj = JSONObject(raw)
        MusicGameStats(
            rhythmBestScore = obj.optInt("rhythmBestScore", 0),
            rhythmBestRound = obj.optInt("rhythmBestRound", 0),
            lyricsBestScore = obj.optInt("lyricsBestScore", 0),
            lyricsBestStreak = obj.optInt("lyricsBestStreak", 0),
            catcherBestScore = obj.optInt("catcherBestScore", 0),
            catcherBestAccuracy = obj.optInt("catcherBestAccuracy", 0),
            totalGamesPlayed = obj.optInt("totalGamesPlayed", 0),
            dailyExpEpochDay = obj.optLong("dailyExpEpochDay", LocalDate.now().toEpochDay()),
            dailyGameXpEarned = obj.optInt("dailyGameXpEarned", 0),
        )
    }.getOrNull()
}
