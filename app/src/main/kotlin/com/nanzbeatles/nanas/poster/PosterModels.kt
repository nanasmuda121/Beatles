/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.poster

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.palette.graphics.Palette
import com.nanzbeatles.innertube.models.SongItem
import com.nanzbeatles.nanas.db.entities.Song
import kotlin.math.max
import kotlin.math.min

enum class PosterStep { MODE, SONGS, PHOTOS, CUTOUT, BACKGROUND, EDITOR }

enum class PosterMode { COLLAGE, PHOTO3D }

enum class PosterAspect(val label: String, val ratio: Float) {
    ORIGINAL("Asli Foto", 9f / 16f),
    STORY("9:16", 9f / 16f),
    RATIO_3_4("3:4", 3f / 4f),
    PORTRAIT("4:5", 4f / 5f),
    COLLAGE("Poster", 1080f / 1526f),
    SQUARE("1:1", 1f),
    LANDSCAPE_4_3("4:3", 4f / 3f),
    WIDE_16_9("16:9", 16f / 9f),
}

enum class BackgroundMode { PHOTO, SOLID, GRADIENT }

enum class ElementKind { BACKGROUND, CARD, CUTOUT, STICKER }

val STAR_STICKER_RES = listOf(
    com.nanzbeatles.nanas.R.drawable.sticker_star_01,
    com.nanzbeatles.nanas.R.drawable.sticker_star_02,
    com.nanzbeatles.nanas.R.drawable.sticker_star_03,
    com.nanzbeatles.nanas.R.drawable.sticker_star_04,
    com.nanzbeatles.nanas.R.drawable.sticker_star_05,
    com.nanzbeatles.nanas.R.drawable.sticker_star_06,
    com.nanzbeatles.nanas.R.drawable.sticker_star_07,
    com.nanzbeatles.nanas.R.drawable.sticker_star_08,
    com.nanzbeatles.nanas.R.drawable.sticker_star_09,
    com.nanzbeatles.nanas.R.drawable.sticker_star_10,
    com.nanzbeatles.nanas.R.drawable.sticker_star_11,
    com.nanzbeatles.nanas.R.drawable.sticker_star_12,
    com.nanzbeatles.nanas.R.drawable.sticker_star_13,
    com.nanzbeatles.nanas.R.drawable.sticker_star_14,
)

enum class SlotStatus { LOADING, DONE, ERROR }

@Immutable
data class PosterSong(
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Int,
    val thumbnailUrl: String?,
)

fun Song.toPosterSong() = PosterSong(
    id = song.id,
    title = song.title,
    artist = artists.joinToString(", ") { it.name }.ifBlank { "Artis tidak diketahui" },
    durationSec = song.duration.takeIf { it > 0 } ?: 200,
    thumbnailUrl = song.thumbnailUrl,
)

fun SongItem.toPosterSong() = PosterSong(
    id = id,
    title = title,
    artist = artists.joinToString(", ") { it.name }.ifBlank { "Artis tidak diketahui" },
    durationSec = duration?.takeIf { it > 0 } ?: 200,
    thumbnailUrl = thumbnail,
)

/**
 * Menyimpan konteks daftar putar (playlist) yang dipilih user saat menekan titik 3 -> "Buat Poster".
 */
object PosterSession {
    var playlistName: String = ""
        private set
    var playlistId: String? = null
        private set
    var browseId: String? = null
        private set
    var songs: List<PosterSong> = emptyList()
        private set
    var sessionVersion: Int = 0
        private set

    var navigateCallback: (() -> Unit)? = null

    fun openFromPlaylist(
        name: String,
        songs: List<PosterSong>,
        playlistId: String? = null,
        browseId: String? = null,
    ) {
        this.playlistName = name
        this.songs = songs
        this.playlistId = playlistId
        this.browseId = browseId
        this.sessionVersion++
        navigateCallback?.invoke()
    }
}

/**
 * Tema kartu khusus Mode 2 (Poster Foto 3D) dan Mode 2 (FotoLive):
 * - [DEFAULT_ACRYLIC]: Kartu kaca akrilik gelap 3D klasik Beatles
 * - [GLASSMORPHISM]: Kartu Glassmorphism kristal buram (frosted glass blur + iridescent specular rim + floating glass pill controls)
 */
enum class Mode2CardTheme(val label: String, val subtitle: String) {
    DEFAULT_ACRYLIC(
        label = "Akrilik Klasik",
        subtitle = "Kaca akrilik gelap 3D dengan bezel metalik",
    ),
    GLASSMORPHISM(
        label = "Glassmorphism Card",
        subtitle = "Kaca kristal buram (frosted glass) transparan berlapis cahaya",
    ),
}

/**
 * Mode animasi khusus **Mode 2 (FotoLive)**:
 * - [WAVE_AND_FLIP]: Gabungan (kartu terbang masuk dari luar layar sambil berputar flip 3D, lalu mengayun gelombang naik-turun sebelum berhenti)
 * - [FLIPPED]: Flipped saja (kartu terbang masuk dari luar layar sambil berputar flip 3D 1,5 putaran, lalu langsung berhenti tepat di posisinya)
 * - [WAVE]: Wave saja (kartu sudah berada di posisinya sejak awal, lalu mengayun naik-turun seperti gelombang yang mengalir lembut sebelum berhenti)
 */
enum class FotoLiveAnimMode(val label: String, val subtitle: String) {
    WAVE_AND_FLIP(
        label = "Wave + Flip",
        subtitle = "Gabungan terbang masuk + flip 3D lalu mengayun gelombang naik-turun",
    ),
    FLIPPED(
        label = "Flipped",
        subtitle = "Kartu terbang masuk dari luar layar sambil berputar 3D lalu berhenti",
    ),
    WAVE(
        label = "Wave",
        subtitle = "Kartu mengayun naik-turun seperti gelombang lalu berhenti",
    ),
}

/** Data satu kartu lagu di poster. [color] null = ikut warna dominan cover. */
@Immutable
data class PosterCardData(
    val song: PosterSong,
    val cover: Bitmap?,
    val autoColor: Int,
    val color: Int? = null,
    val progress: Float = 0.1f,
    val blurredCover: Bitmap? = null,
) {
    val effectiveColor: Int get() = color ?: autoColor
}

/**
 * Satu elemen yang bisa digeser/diputar/di-zoom. Posisi [cx]/[cy] adalah pecahan lebar/tinggi poster.
 * Urutan di list = urutan layer (indeks 0 paling belakang).
 */
@Immutable
data class PosterElement(
    val id: String,
    val kind: ElementKind,
    val refIndex: Int,
    val cx: Float,
    val cy: Float,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val flipX: Boolean = false,
    /** Hanya dipakai kind BACKGROUND: jumlah pita background (tinggi pita = tinggi poster / bgCount). */
    val bgCount: Int = 1,
    /** Kemiringan 3D: rotX = atas/bawah, rotY = kiri/kanan (derajat). Dipakai kartu Mode 2. */
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    /** Posisi kilau kartu Mode 2: 0 = kanan-atas, 1 = kiri-atas, 2 = kanan-atas + kanan-bawah. */
    val sparkleStyle: Int = 0,
    /** Elemen dengan group sama bergerak bersama (null = bergerak terpisah secara independen). */
    val group: String? = null,
    /** true = elemen menutupi seluruh poster (crop). */
    val fill: Boolean = false,
)

object PosterMetrics {
    const val CARD_W = 0.63f          // Mode 1: lebar kartu = 63% lebar poster (sesuai referensi 680/1080)
    const val CARD_ASPECT = 0.66f     // Mode 1: tinggi kartu = 66% lebar kartu (sesuai referensi 460/680)
    const val CUTOUT_H = 0.45f        // Mode 1: tinggi dasar cutout
    const val V_CARD_W = 0.44f        // Mode 2: kartu vertikal, lebar 44% lebar poster (sesuai referensi)
    const val V_CARD_ASPECT = 1.52f   // Mode 2: tinggi kartu = 1.52 x lebar kartu agar kontrol pause/prev/next & volume utuh
    const val MAX_V_SONGS = Int.MAX_VALUE
    const val MAX_PHOTOS = 3
    const val MAX_BACKGROUNDS = 3
    const val SONG_COUNT = 3
}

class PhotoSlot(val id: String, val uri: android.net.Uri) {
    var status by mutableStateOf(SlotStatus.LOADING)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var engineLabel by mutableStateOf<String?>(null)
    var isCloudCutout by mutableStateOf(false)
    var statusMessage by mutableStateOf<String?>(null)
    var original: Bitmap? = null
    var editor by mutableStateOf<CutoutEditor?>(null)
    var keepOriginal by mutableStateOf(false)
    /** Hasil akhir cutout karakter yang sudah dipangkas rapat ke batas karakter. */
    var finalBitmap: Bitmap? = null
    /** Background bersih yang sudah dihapus karakternya (inpainted) agar background & karakter benar-benar terpisah. */
    var cleanBackground: Bitmap? = null
    /** Bounds karakter relatif terhadap foto asli: [cxFrac, cyFrac, wFrac, hFrac]. */
    var cutoutBoundsInOriginal: FloatArray? = null
}

val CARD_COLOR_PRESETS: List<Int> = listOf(
    0xFF3E3E3E.toInt(), 0xFF5A2023.toInt(), 0xFF4E5329.toInt(), 0xFF1F3B5C.toInt(),
    0xFF3D2B56.toInt(), 0xFF1E4D3B.toInt(), 0xFF23252A.toInt(), 0xFFEDEDED.toInt(),
)

val SOLID_BG_PRESETS: List<Int> = listOf(
    0xFF101217.toInt(), 0xFF1F3B5C.toInt(), 0xFF5E2227.toInt(), 0xFF2B2B2B.toInt(),
    0xFFE8DCC8.toInt(), 0xFF3D2B56.toInt(),
)

val GRADIENT_BG_PRESETS: List<Pair<Int, Int>> = listOf(
    0xFF2B1055.toInt() to 0xFF7597DE.toInt(),
    0xFF0F2027.toInt() to 0xFF2C5364.toInt(),
    0xFF8E2DE2.toInt() to 0xFF4A00E0.toInt(),
    0xFFFF512F.toInt() to 0xFFDD2476.toInt(),
    0xFF134E5E.toInt() to 0xFF71B280.toInt(),
)

object PosterColors {
    private const val FALLBACK = 0xFF3E3E3E.toInt()

    /** Warna kartu otomatis dari cover: diambil dari Palette lalu digelapkan agar teks putih terbaca seperti referensi. */
    fun autoCardColor(cover: Bitmap?): Int {
        if (cover == null) return FALLBACK
        return try {
            val p = Palette.from(cover).maximumColorCount(24).generate()
            val rgb = p.darkVibrantSwatch?.rgb
                ?: p.darkMutedSwatch?.rgb
                ?: p.vibrantSwatch?.rgb
                ?: p.mutedSwatch?.rgb
                ?: p.dominantSwatch?.rgb
                ?: return FALLBACK
            val hsv = FloatArray(3)
            Color.colorToHSV(rgb, hsv)
            hsv[1] = min(hsv[1], 0.72f)
            hsv[2] = max(0.22f, min(hsv[2], 0.36f))
            Color.HSVToColor(hsv)
        } catch (_: Exception) {
            FALLBACK
        }
    }
}

object PosterBlur {
    /**
     * Blur foto background. [level] 0..1. Hasil berukuran maks 480px sisi terpanjang
     * (cukup, karena tampil buram) kecuali level ~0 (mengikuti ukuran asli, maks 1280px).
     */
    fun blur(src: Bitmap, level: Float): Bitmap {
        val maxSide = if (level < 0.02f) 1280 else 480
        val s = min(1f, maxSide.toFloat() / max(src.width, src.height))
        val w = max(1, (src.width * s).toInt())
        val h = max(1, (src.height * s).toInt())
        val small = if (w == src.width && h == src.height) src else Bitmap.createScaledBitmap(src, w, h, true)
        if (level < 0.02f) return small

        val n = w * h
        val px = IntArray(n)
        small.getPixels(px, 0, w, 0, 0, w, h)
        val radius = (1 + level * 26f).toInt().coerceAtLeast(1)
        fun channel(shift: Int): FloatArray {
            var arr = FloatArray(n) { ((px[it] shr shift) and 255).toFloat() }
            repeat(3) { arr = MaskRefiner.boxFilter(arr, w, h, radius) }
            return arr
        }
        val r = channel(16)
        val g = channel(8)
        val b = channel(0)
        val out = IntArray(n) {
            (0xFF shl 24) or
                (r[it].toInt().coerceIn(0, 255) shl 16) or
                (g[it].toInt().coerceIn(0, 255) shl 8) or
                b[it].toInt().coerceIn(0, 255)
        }
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(out, 0, w, 0, 0, w, h)
        if (small !== src) small.recycle()
        return result
    }
}

/**
 * Status transformasi animasi per kartu untuk fitur "Foto Live" Mode 2 (1,5 detik • 4:5 • 60fps).
 */
@Immutable
data class PosterLiveCardAnimState(
    val visible: Boolean,
    val cx: Float,
    val cy: Float,
    val scale: Float,
    val rotationZ: Float,
    val rotX: Float,
    val rotY: Float,
    val motionBlurDxFrac: Float,
    val motionBlurDyFrac: Float,
    val motionBlurRotYDeg: Float,
    val motionBlurStrength: Float,
    val landingEdgeGlow: Float,
    /**
     * Posisi sapuan kilau cahaya (shine sweep) dari kiri-bawah (`0f`) menuju kanan-atas (`1f`),
     * atau `-1f` saat tidak sedang menyapu.
     */
    val shineProgress: Float = -1f,
)

/**
 * Perhitungan animasi Mode 2 (FotoLive):
 * - Durasi: 3,2 detik, resolusi & rasio mengikuti gambar asli, 30fps (96 frame).
 * - Di awal klip, keempat kartu pemutar musik belum terlihat (berada di luar layar).
 * - Fase 1 (Terbang Masuk & Flip 3D, 0,0s..1,50s): Dua kartu kiri terbang masuk dari tepi kiri,
 *   dua kartu kanan dari tepi kanan, dengan jeda 0,14 detik antar kartu. Saat terbang, setiap kartu
 *   berputar pada sumbu vertikalnya (rotY) satu setengah putaran (540°), disertai sedikit rotasi sumbu Z,
 *   motion blur lembut, deselerasi halus + sedikit overshoot, dan kilau halus di tepi kartu saat mendarat.
 * - Fase 2 (Gelombang Naik-Turun, setelah mendarat s/d 2,92s): Keempat kartu bergerak naik-turun
 *   seperti gelombang yang mengalir lembut antar kartu, disertai sapuan cahaya shine dari kiri-bawah
 *   ke kanan-atas, lalu mereda mulus dan berhenti tepat di posisi aslinya.
 * - Fase 3 (2,92s..3,20s): Berakhir dengan frame yang benar-benar diam dan 100% identik dengan poster statis.
 */
object PosterLivePhotoSpec {
    const val DURATION_SEC = 3.2f
    const val DURATION_MS = 3200L
    const val FPS = 30
    const val TOTAL_FRAMES = 96
    const val STAGGER_SEC = 0.14f
    const val FIRST_CARD_DELAY_SEC = 0.03f
    const val FLIGHT_DURATION_SEC = 1.02f
    const val WAVE_END_SEC = 2.92f
    const val SETTLED_STATIC_SEC = 2.92f

    private fun smoothStep01(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    fun computeCardState(
        el: PosterElement,
        cardOrderIndex: Int,
        timeSec: Float?,
        animMode: FotoLiveAnimMode = FotoLiveAnimMode.WAVE_AND_FLIP,
    ): PosterLiveCardAnimState {
        // Jika tidak sedang animasi atau sudah melewati fase akhir (menuju frame terakhir 3,2s),
        // kembalikan nilai statis 100% identik dengan poster asli tanpa perubahan apa pun.
        if (timeSec == null || timeSec >= SETTLED_STATIC_SEC) {
            return PosterLiveCardAnimState(
                visible = true,
                cx = el.cx,
                cy = el.cy,
                scale = el.scale,
                rotationZ = el.rotation,
                rotX = el.rotX,
                rotY = el.rotY,
                motionBlurDxFrac = 0f,
                motionBlurDyFrac = 0f,
                motionBlurRotYDeg = 0f,
                motionBlurStrength = 0f,
                landingEdgeGlow = 0f,
                shineProgress = -1f,
            )
        }

        val isLeft = el.cx < 0.5f

        // =========================================================================================
        // MODE 1: WAVE SAJA (Gelombang naik-turun di tempat + sapuan cahaya shine kiri-bawah ke kanan-atas)
        // =========================================================================================
        if (animMode == FotoLiveAnimMode.WAVE) {
            val waveDur = WAVE_END_SEC.coerceAtLeast(1.5f)
            val w = (timeSec / waveDur).coerceIn(0f, 1f)
            // Amplop sin^2(pi * w) agar mulai dari 0 secara mulus di frame awal dan kembali ke 0 mulus di akhir
            val sinEnv = kotlin.math.sin(w * Math.PI).toFloat()
            val env = sinEnv * sinEnv
            // 2,5 gelombang penuh naik-turun dengan beda fase antar kartu supaya mengalir seperti ombak
            val waveAngle = (w * 2.5f * 2f * Math.PI.toFloat()) - (cardOrderIndex * 0.78f)
            val waveSin = kotlin.math.sin(waveAngle.toDouble()).toFloat()
            val waveCos = kotlin.math.cos(waveAngle.toDouble()).toFloat()
            val waveDy = -0.044f * env * waveSin
            val waveRotX = 6.2f * env * waveSin
            val waveRotZ = (if (isLeft) -3.0f else 3.0f) * env * waveCos
            val edgeShimmer = (0.35f * env * ((waveSin + 1f) * 0.5f)).coerceIn(0f, 0.45f)

            // Sapuan shine diagonal dari kiri-bawah ke kanan-atas (2 kali sapuan lembut selama gelombang)
            val shineStart1 = 0.14f + cardOrderIndex * 0.12f
            val shineDur1 = 0.96f
            val shineStart2 = 1.56f + cardOrderIndex * 0.12f
            val shineDur2 = 0.96f
            val shineProg = when {
                timeSec in shineStart1..(shineStart1 + shineDur1) ->
                    smoothStep01((timeSec - shineStart1) / shineDur1)
                timeSec in shineStart2..(shineStart2 + shineDur2) ->
                    smoothStep01((timeSec - shineStart2) / shineDur2)
                else -> -1f
            }

            return PosterLiveCardAnimState(
                visible = true,
                cx = el.cx,
                cy = el.cy + waveDy,
                scale = el.scale,
                rotationZ = el.rotation + waveRotZ,
                rotX = el.rotX + waveRotX,
                rotY = el.rotY,
                motionBlurDxFrac = 0f,
                motionBlurDyFrac = 0f,
                motionBlurRotYDeg = 0f,
                motionBlurStrength = 0f,
                landingEdgeGlow = edgeShimmer,
                shineProgress = shineProg,
            )
        }

        // =========================================================================================
        // MODE 2 (FLIPPED SAJA) & MODE 3 (WAVE + FLIP GABUNGAN)
        // =========================================================================================
        val isFlippedOnly = (animMode == FotoLiveAnimMode.FLIPPED)
        val stagger = if (isFlippedOnly) 0.24f else STAGGER_SEC
        val flightDur = if (isFlippedOnly) 1.75f else FLIGHT_DURATION_SEC
        val tStart = FIRST_CARD_DELAY_SEC + cardOrderIndex * stagger

        if (timeSec <= tStart) {
            // Di awal klip sebelum jadwal kartu dilempar masuk, kartu belum terlihat di layar.
            return PosterLiveCardAnimState(
                visible = false,
                cx = el.cx,
                cy = el.cy,
                scale = el.scale,
                rotationZ = el.rotation,
                rotX = el.rotX,
                rotY = el.rotY,
                motionBlurDxFrac = 0f,
                motionBlurDyFrac = 0f,
                motionBlurRotYDeg = 0f,
                motionBlurStrength = 0f,
                landingEdgeGlow = 0f,
                shineProgress = -1f,
            )
        }

        val u = ((timeSec - tStart) / flightDur).coerceIn(0f, 1f)

        // Posisi awal di luar tepi layar: kartu kiri dari tepi kiri, kartu kanan dari tepi kanan
        val offscreenMargin = 0.52f * el.scale.coerceAtLeast(0.75f)
        val startCx = if (isLeft) -offscreenMargin else 1f + offscreenMargin
        val startCy = el.cy + (if (el.cy < 0.5f) -0.035f else 0.035f)

        // Kurva deselerasi halus dengan sedikit overshoot (easeOutBack lembut), berhenti tepat di 1.0f saat u == 1f
        val posFactor = if (u >= 1f) {
            1f
        } else {
            val inv = u - 1f
            val overshootTension = 1.08f
            1f + inv * inv * ((overshootTension + 1f) * inv + overshootTension)
        }

        val baseCx = if (u >= 1f) el.cx else startCx + (el.cx - startCx) * posFactor
        val baseCy = if (u >= 1f) el.cy else startCy + (el.cy - startCy) * posFactor

        // Flip 3D sumbu vertikal 1,5 putaran (540°): sempat terbalik (sekitar ±180° di tengah lintasan)
        // lalu kembali menghadap depan tepat di sudut kemiringan asli (el.rotY) saat mendarat.
        val rotYOffset = if (u >= 1f) {
            0f
        } else {
            val oneMinusU = 1f - u
            val spinRem = oneMinusU * oneMinusU * kotlin.math.sqrt(kotlin.math.sqrt(oneMinusU.toDouble())).toFloat()
            val fullOneAndHalfTurn = if (isLeft) -540f else 540f
            spinRem * fullOneAndHalfTurn
        }
        val baseRotY = el.rotY + rotYOffset

        // Sedikit rotasi sumbu Z saat dilempar yang mereda halus ke sudut asli (el.rotation)
        val rotZOffset = if (u >= 1f) {
            0f
        } else {
            (1f - posFactor) * (if (isLeft) -16f else 16f)
        }
        val baseRotZ = el.rotation + rotZOffset

        // Sedikit perspektif dinamis sumbu X saat melayang, kembali tepat ke el.rotX saat mendarat
        val rotXOffset = if (u >= 1f) {
            0f
        } else {
            kotlin.math.sin(u * Math.PI).toFloat() * (1f - u) * 4.5f
        }
        val baseRotX = el.rotX + rotXOffset

        // Fase 2 (hanya untuk WAVE_AND_FLIP): Setelah kartu mendarat (u >= 1f), kartu bergerak naik-turun
        // seperti gelombang dengan beda fase antar kartu, lalu mereda mulus hingga benar-benar berhenti.
        val tLand = tStart + flightDur
        var waveDy = 0f
        var waveRotX = 0f
        var waveRotZ = 0f
        if (!isFlippedOnly && timeSec > tLand && timeSec < WAVE_END_SEC) {
            val waveDur = (WAVE_END_SEC - tLand).coerceAtLeast(0.90f)
            val w = ((timeSec - tLand) / waveDur).coerceIn(0f, 1f)
            // Amplop sin^2(pi * w) agar mulai dari 0 secara mulus saat mendarat dan kembali ke 0 mulus di akhir
            val sinEnv = kotlin.math.sin(w * Math.PI).toFloat()
            val env = sinEnv * sinEnv
            // 2 gelombang penuh naik-turun yang tenang dengan beda fase antar kartu
            val waveAngle = (w * 2.0f * 2f * Math.PI.toFloat()) - (cardOrderIndex * 0.75f)
            val waveSin = kotlin.math.sin(waveAngle.toDouble()).toFloat()
            val waveCos = kotlin.math.cos(waveAngle.toDouble()).toFloat()
            waveDy = -0.038f * env * waveSin
            waveRotX = 5.5f * env * waveSin
            waveRotZ = (if (isLeft) -2.6f else 2.6f) * env * waveCos
        }

        // Motion blur lembut searah lintasan terbang saat kecepatan tinggi, memudar ke 0 saat melambat/mendarat
        val blurWindow = 0.86f
        val motionBlurStrength = if (u >= blurWindow) {
            0f
        } else {
            val rem = (blurWindow - u) / blurWindow
            rem * kotlin.math.sqrt(rem.toDouble()).toFloat()
        }
        val motionBlurDxFrac = (el.cx - startCx) * 0.082f * motionBlurStrength
        val motionBlurDyFrac = (el.cy - startCy) * 0.082f * motionBlurStrength
        val motionBlurRotYDeg = (if (isLeft) -22f else 22f) * motionBlurStrength

        // Kilau cahaya halus di tepi kartu tepat saat mendarat, lalu mereda ke 0 sebelum klip berakhir
        val landingPeakSec = tStart + flightDur * 0.95f
        val landingHalfWidthSec = if (isFlippedOnly) 0.34f else 0.24f
        val distFromLanding = kotlin.math.abs(timeSec - landingPeakSec) / landingHalfWidthSec
        val landingEdgeGlow = if (distFromLanding >= 1f) {
            0f
        } else {
            val x = 1f - distFromLanding
            x * x * (3f - 2f * x)
        }

        // Sapuan cahaya shine diagonal dari kiri-bawah ke kanan-atas saat/setelah kartu mendarat
        val shineStartSec = tStart + flightDur * 0.72f
        val shineDurSec = if (isFlippedOnly) 0.76f else 1.05f
        val shineProg = if (timeSec in shineStartSec..(shineStartSec + shineDurSec)) {
            smoothStep01((timeSec - shineStartSec) / shineDurSec)
        } else {
            -1f
        }

        return PosterLiveCardAnimState(
            visible = true,
            cx = baseCx,
            cy = baseCy + waveDy,
            scale = el.scale,
            rotationZ = baseRotZ + waveRotZ,
            rotX = baseRotX + waveRotX,
            rotY = baseRotY,
            motionBlurDxFrac = motionBlurDxFrac,
            motionBlurDyFrac = motionBlurDyFrac,
            motionBlurRotYDeg = motionBlurRotYDeg,
            motionBlurStrength = motionBlurStrength,
            landingEdgeGlow = landingEdgeGlow,
            shineProgress = shineProg,
        )
    }
}

