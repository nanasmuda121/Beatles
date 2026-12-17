/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.lyricvideo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextPaint
import android.text.TextUtils
import com.nanzbeatles.nanas.lyrics.LyricsEntry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Native Android Canvas renderer ported faithfully from `MultiApp_LyricVideo_35s_Kit`:
 * - Virtual 828x576 camera viewport mapped seamlessly across any clip duration (15s / 30s / 35s / full)
 * - 6 choreographed scenes driven by actual song lyrics, cover art, title & artist metadata:
 *   1. iPadOS Caustic Water Desktop: Dark Apple Notes -> Horizontal Whip Pan -> Google Search + Messages Notification Drop
 *   2. Dark iMessage Thread with blue chat bubbles & bottom bar
 *   3. Apple Music Burgundy glow with artwork & word-by-word highlight tracking
 *   4. Sharp hard cut -> Cream Lined Notebook (`Bebas Neue` red uppercase phrases with dynamic camera angles)
 *   5. YouTube Search -> Sky-blue twilight player (`Caveat Bold` white handwritten lyric + red seek bar)
 *   6. Mirrored-Stacked Kinetic Outro with horizontal whip motion blur & fade to black
 * - Crisp Beatles Music watermark anchored cleanly on dark and bright scenes alike
 */
internal class MultiAppStyleRenderer(
    private val width: Int = 832,
    private val height: Int = 576,
    private val appLogoBitmap: Bitmap? = null,
    private val fonts: LyricVideoFontBundle = LyricVideoFontBundle.fallback(),
) {
    private companion object {
        const val VW = 828f
        const val VH = 576f
        const val TOTAL_SCORE_SEC = 35f

        const val DESK_W = 1360
        const val DESK_H = 760
        const val CHAT_W = 1100
        const val CHAT_H = 820
        const val AM_W = 1200
        const val AM_H = 820
        const val NB_W = 1400
        const val NB_H = 960
        const val YT_W = 1100
        const val YT_H = 760
        const val STRIP_W = 1500
        const val STRIP_H = 420
    }

    private val watermarkPainter = BeatlesWatermarkPainter()

    // Cached static layer bitmaps
    private var desktopBaseBitmap: Bitmap? = null
    private var desktopWorkBitmap: Bitmap? = null
    private var desktopWorkCanvas: Canvas? = null

    private var chatWorkBitmap: Bitmap? = null
    private var chatWorkCanvas: Canvas? = null

    private var amWorkBitmap: Bitmap? = null
    private var amWorkCanvas: Canvas? = null

    private var nbPaperBitmap: Bitmap? = null
    private var nbWorkBitmap: Bitmap? = null
    private var nbWorkCanvas: Canvas? = null

    private var ytSkyBaseBitmap: Bitmap? = null
    private var ytWorkBitmap: Bitmap? = null
    private var ytWorkCanvas: Canvas? = null

    private var outroStripBitmap: Bitmap? = null
    private var outroStripCanvas: Canvas? = null
    private var outroMirrorBitmap: Bitmap? = null
    private var outroMirrorCanvas: Canvas? = null

    // Reusable paints & math arrays
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val mirrorPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 92 }
    private val whipPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rectF = RectF()
    private val srcQuad = FloatArray(8)
    private val dstQuad = FloatArray(8)
    private val camMatrix = Matrix()

    private val noteWordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.interBold
        textSize = 60f
    }
    private val searchTypedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.interMedium
        textSize = 28f
        color = Color.rgb(32, 33, 36)
    }
    private val notifSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.interMedium
        textSize = 19f
        color = Color.WHITE
    }
    private val notifSmallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.interMedium
        textSize = 15f
    }
    private val chatBubblePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.interMedium
        textSize = 33f
    }
    private val amWordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.interBold
        textSize = 54f
    }
    private val amHdrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.interBold
        textSize = 24f
        color = Color.WHITE
    }
    private val amSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.interMedium
        textSize = 19f
        color = Color.rgb(208, 168, 172)
    }
    private val nbTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.bebasNeue
        textSize = 102f
    }
    private val ytQueryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.interMedium
        textSize = 28f
        color = Color.rgb(245, 246, 250)
    }
    private val ytScriptPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.caveatBold
        textSize = 94f
    }
    private val outroTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = fonts.bebasNeue
        textSize = 148f
        color = Color.WHITE
    }
    private val fadeOverlayPaint = Paint()

    private fun easeOut(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        val inv = 1f - c
        return 1f - inv * inv * inv
    }

    private fun easeIo(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return 0.5f - 0.5f * cos(PI.toFloat() * c)
    }

    private fun ensureCausticDesktopBase(): Bitmap {
        desktopBaseBitmap?.let { if (!it.isRecycled) return it }

        // Render caustic water at half res (680x380) and upscale nicely to 1360x760 for instant startup
        val cw = DESK_W / 2
        val ch = DESK_H / 2
        val waterHalf = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(cw * ch)
        val specs = arrayOf(
            floatArrayOf(0.064f, 0.038f, 0.0f),
            floatArrayOf(-0.050f, 0.068f, 1.4f),
            floatArrayOf(0.096f, -0.044f, 2.7f),
            floatArrayOf(0.028f, 0.104f, 0.9f),
            floatArrayOf(-0.116f, -0.036f, 3.3f),
        )
        for (y in 0 until ch) {
            val yf = y.toFloat()
            val row = y * cw
            for (x in 0 until cw) {
                val xf = x.toFloat()
                var cSum = 0f
                for (s in specs) {
                    val fx = s[0]
                    val fy = s[1]
                    val ph = s[2]
                    val waveV = sin(xf * fx + yf * fy + ph + 1.6f * cos(xf * fy * 0.8f - yf * fx * 0.7f))
                    val invAbs = (1f - abs(waveV)).coerceIn(0f, 1f)
                    cSum += invAbs * invAbs * invAbs
                }
                val cNorm = (cSum / 2.2f).coerceIn(0f, 1f)
                val bright = cNorm.pow(2.2f)
                val r = (16f + 75f * cNorm + 150f * bright).roundToInt().coerceIn(0, 255)
                val g = (66f + 115f * cNorm + 125f * bright).roundToInt().coerceIn(0, 255)
                val b = (112f + 108f * cNorm + 90f * bright).roundToInt().coerceIn(0, 255)
                pixels[row + x] = Color.rgb(r, g, b)
            }
        }
        waterHalf.setPixels(pixels, 0, cw, 0, 0, cw, ch)

        val bmp = Bitmap.createBitmap(DESK_W, DESK_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawBitmap(waterHalf, null, Rect(0, 0, DESK_W, DESK_H), bitmapPaint)
        waterHalf.recycle()

        // Status bar
        val sbPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.interMedium
            textSize = 16f
            color = Color.argb(240, 245, 250, 255)
        }
        c.drawText("15:12  Thu 1 Oct", 24f, 26f, sbPaint)
        c.drawText("41%", DESK_W - 92f, 26f, sbPaint)
        paint.color = Color.argb(220, 245, 250, 255)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        c.drawRoundRect(RectF(DESK_W - 48f, 16f, DESK_W - 20f, 30f), 3f, 3f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(230, 245, 250, 255)
        c.drawRect(DESK_W - 45f, 19f, DESK_W - 33f, 27f, paint)

        // Left Dark Apple Notes Window (42..610, 108..620)
        val nx0 = 42f
        val ny0 = 108f
        val nx1 = 610f
        val ny1 = 620f
        paint.color = Color.argb(250, 22, 23, 27)
        c.drawRoundRect(RectF(nx0, ny0, nx1, ny1), 24f, 24f, paint)
        val lights = intArrayOf(Color.rgb(255, 95, 86), Color.rgb(255, 189, 46), Color.rgb(39, 201, 63))
        floatArrayOf(nx0 + 28f, nx0 + 50f, nx0 + 72f).forEachIndexed { idx, lx ->
            paint.color = lights[idx]
            c.drawCircle(lx, ny0 + 28f, 6f, paint)
        }
        paint.color = Color.rgb(44, 46, 52)
        c.drawRoundRect(RectF(nx1 - 190f, ny0 + 14f, nx1 - 24f, ny0 + 48f), 16f, 16f, paint)
        sbPaint.color = Color.rgb(220, 224, 230)
        c.drawText("Aa", nx1 - 168f, ny0 + 36f, sbPaint)
        paint.color = Color.rgb(195, 200, 210)
        paint.strokeWidth = 2f
        listOf(ny0 + 23f to nx1 - 110f, ny0 + 31f to nx1 - 96f, ny0 + 39f to nx1 - 104f).forEach { (sy, kx) ->
            paint.style = Paint.Style.STROKE
            c.drawLine(nx1 - 122f, sy, nx1 - 86f, sy, paint)
            paint.style = Paint.Style.FILL
            c.drawCircle(kx, sy, 3f, paint)
        }
        paint.style = Paint.Style.STROKE
        c.drawRoundRect(RectF(nx1 - 68f, ny0 + 21f, nx1 - 44f, ny0 + 41f), 3f, 3f, paint)
        paint.style = Paint.Style.FILL

        // Right White Google Window (560..1300, 86..622)
        val gx0 = 560f
        val gy0 = 86f
        val gx1 = 1300f
        val gy1 = 622f
        paint.color = Color.argb(95, 0, 0, 0)
        c.drawRoundRect(RectF(gx0 - 12f, gy0 + 10f, gx1 + 8f, gy1 + 14f), 24f, 24f, paint)
        paint.color = Color.WHITE
        c.drawRoundRect(RectF(gx0, gy0, gx1, gy1), 24f, 24f, paint)

        // Chrome dark header + rounded corners top
        c.save()
        val gClip = Path().apply { addRoundRect(RectF(gx0, gy0, gx1, gy1), 24f, 24f, Path.Direction.CW) }
        c.clipPath(gClip)
        paint.color = Color.rgb(36, 37, 41)
        c.drawRect(gx0, gy0, gx1, gy0 + 52f, paint)
        floatArrayOf(gx0 + 28f, gx0 + 50f, gx0 + 72f).forEachIndexed { idx, lx ->
            paint.color = lights[idx]
            c.drawCircle(lx, gy0 + 26f, 6f, paint)
        }
        paint.color = Color.rgb(56, 58, 63)
        c.drawRoundRect(RectF(gx0 + 190f, gy0 + 10f, gx1 - 190f, gy0 + 42f), 14f, 14f, paint)
        c.drawText("google.co.id", gx0 + 318f, gy0 + 31f, sbPaint)

        // Google Logo
        val gLogoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.interBold
            textSize = 74f
        }
        val gLetters = arrayOf(
            "G" to Color.rgb(66, 133, 244),
            "o" to Color.rgb(234, 67, 53),
            "o" to Color.rgb(251, 188, 5),
            "g" to Color.rgb(66, 133, 244),
            "l" to Color.rgb(52, 168, 83),
            "e" to Color.rgb(234, 67, 53),
        )
        val totalGWidth = gLetters.sumOf { gLogoPaint.measureText(it.first).toDouble() }.toFloat()
        var lx = (gx0 + gx1 - totalGWidth) * 0.5f
        for ((ch, col) in gLetters) {
            gLogoPaint.color = col
            c.drawText(ch, lx, gy0 + 174f, gLogoPaint)
            lx += gLogoPaint.measureText(ch)
        }

        // Google Search Bar & Buttons
        paint.color = Color.WHITE
        c.drawRoundRect(RectF(gx0 + 95f, gy0 + 220f, gx1 - 95f, gy0 + 288f), 34f, 34f, paint)
        paint.color = Color.rgb(218, 220, 224)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        c.drawRoundRect(RectF(gx0 + 95f, gy0 + 220f, gx1 - 95f, gy0 + 288f), 34f, 34f, paint)
        paint.style = Paint.Style.FILL

        val plusPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.interMedium
            textSize = 28f
            color = Color.rgb(95, 99, 104)
        }
        c.drawText("+", gx0 + 124f, gy0 + 263f, plusPaint)

        val btnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.interMedium
            textSize = 16f
            color = Color.rgb(60, 64, 67)
        }
        paint.color = Color.rgb(248, 249, 250)
        c.drawRoundRect(RectF(gx0 + 215f, gy0 + 318f, gx0 + 360f, gy0 + 360f), 6f, 6f, paint)
        c.drawText("Google Search", gx0 + 234f, gy0 + 344f, btnPaint)
        c.drawRoundRect(RectF(gx0 + 380f, gy0 + 318f, gx0 + 525f, gy0 + 360f), 6f, 6f, paint)
        c.drawText("I'm Feeling Lucky", gx0 + 392f, gy0 + 344f, btnPaint)

        paint.color = Color.rgb(242, 242, 242)
        c.drawRect(gx0, gy1 - 52f, gx1, gy1, paint)
        btnPaint.color = Color.rgb(112, 117, 122)
        c.drawText("Indonesia   •   About   Advertising   Business   How Search works", gx0 + 32f, gy1 - 21f, btnPaint)
        c.restore()

        // Bottom Frosted Dock
        val dockX0 = 270f
        val dockY0 = 648f
        val dockX1 = DESK_W - 270f
        val dockY1 = 738f
        paint.color = Color.argb(72, 255, 255, 255)
        c.drawRoundRect(RectF(dockX0, dockY0, dockX1, dockY1), 26f, 26f, paint)
        paint.color = Color.argb(110, 255, 255, 255)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f
        c.drawRoundRect(RectF(dockX0, dockY0, dockX1, dockY1), 26f, 26f, paint)
        paint.style = Paint.Style.FILL

        val dockIcons = intArrayOf(
            Color.rgb(32, 34, 40), Color.rgb(14, 148, 255), Color.rgb(255, 255, 255),
            Color.rgb(142, 142, 147), Color.rgb(38, 132, 255), Color.rgb(255, 214, 10),
            Color.rgb(37, 211, 102), Color.rgb(234, 67, 53), Color.rgb(90, 200, 250),
        )
        dockIcons.forEachIndexed { idx, col ->
            val ix = dockX0 + 26f + idx * 86f
            paint.color = col
            c.drawRoundRect(RectF(ix, dockY0 + 16f, ix + 58f, dockY0 + 74f), 15f, 15f, paint)
        }
        paint.color = Color.rgb(255, 59, 48)
        c.drawOval(RectF(dockX0 + 26f + 7f * 86f + 38f, dockY0 + 8f, dockX0 + 26f + 7f * 86f + 66f, dockY0 + 30f), paint)
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.interBold
            textSize = 12f
            color = Color.WHITE
        }
        c.drawText("12", dockX0 + 26f + 7f * 86f + 44f, dockY0 + 23f, badgePaint)

        desktopBaseBitmap = bmp
        return bmp
    }

    private fun ensureNotebookPaperBase(): Bitmap {
        nbPaperBitmap?.let { if (!it.isRecycled) return it }
        val bmp = Bitmap.createBitmap(NB_W, NB_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(244, 241, 232))
        paint.color = Color.rgb(224, 218, 204)
        paint.style = Paint.Style.FILL
        var y = 44f
        while (y < NB_H) {
            c.drawRect(0f, y, NB_W.toFloat(), y + 3f, paint)
            y += 58f
        }
        nbPaperBitmap = bmp
        return bmp
    }

    private fun ensureYouTubeSkyBase(): Bitmap {
        ytSkyBaseBitmap?.let { if (!it.isRecycled) return it }
        val bmp = Bitmap.createBitmap(YT_W, YT_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(12, 13, 18))
        for (yy in 120 until 700) {
            val rp = (yy - 120) / 580f
            val r = (20f + 65f * rp + 135f * (rp * rp * rp * rp)).roundToInt().coerceIn(0, 255)
            val g = (78f + 95f * rp + 30f * (rp * rp * rp)).roundToInt().coerceIn(0, 255)
            val b = (172f + 52f * rp - 55f * (rp * rp * rp * rp)).roundToInt().coerceIn(0, 255)
            paint.color = Color.rgb(r, g, b)
            c.drawLine(48f, yy.toFloat(), YT_W - 48f, yy.toFloat(), paint)
        }
        // Iconic red YouTube emblem & empty rounded search capsule
        paint.color = Color.rgb(255, 0, 0)
        c.drawRoundRect(RectF(54f, 42f, 114f, 82f), 10f, 10f, paint)
        paint.color = Color.WHITE
        val play = Path().apply {
            moveTo(78f, 52f)
            lineTo(78f, 72f)
            lineTo(96f, 62f)
            close()
        }
        c.drawPath(play, paint)

        paint.color = Color.rgb(28, 30, 36)
        c.drawRoundRect(RectF(148f, 34f, YT_W - 140f, 90f), 28f, 28f, paint)
        paint.color = Color.rgb(72, 76, 86)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        c.drawRoundRect(RectF(148f, 34f, YT_W - 140f, 90f), 28f, 28f, paint)
        paint.style = Paint.Style.FILL

        ytSkyBaseBitmap = bmp
        return bmp
    }

    private fun ensureCanvasPair(
        currentBmp: Bitmap?,
        currentCvs: Canvas?,
        w: Int,
        h: Int,
        assign: (Bitmap, Canvas) -> Unit,
    ): Pair<Bitmap, Canvas> {
        if (currentBmp != null && currentCvs != null && !currentBmp.isRecycled && currentBmp.width == w && currentBmp.height == h) {
            return currentBmp to currentCvs
        }
        currentBmp?.let { if (!it.isRecycled) it.recycle() }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cvs = Canvas(bmp)
        assign(bmp, cvs)
        return bmp to cvs
    }

    private fun drawCameraView(
        outCanvas: Canvas,
        srcBitmap: Bitmap,
        cx: Float,
        cy: Float,
        zoom: Float,
        angleDeg: Float,
        perspX: Float,
        bgColor: Int,
        motionBlurPx: Float = 0f,
    ) {
        outCanvas.drawColor(bgColor)
        val rad = Math.toRadians(angleDeg.toDouble())
        val hw = (VW * 0.5f) / zoom
        val hh = (VH * 0.5f) / zoom
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        val lx = floatArrayOf(-hw, hw, hw, -hw)
        val ly = floatArrayOf(-hh, -hh, hh, hh)
        for (i in 0 until 4) {
            srcQuad[i * 2] = cx + lx[i] * cosA - ly[i] * sinA
            srcQuad[i * 2 + 1] = cy + lx[i] * sinA + ly[i] * cosA
        }

        dstQuad[0] = perspX
        dstQuad[1] = 0f
        dstQuad[2] = VW - 1f - perspX
        dstQuad[3] = 0f
        dstQuad[4] = VW - 1f + perspX
        dstQuad[5] = VH - 1f
        dstQuad[6] = -perspX
        dstQuad[7] = VH - 1f

        camMatrix.setPolyToPoly(srcQuad, 0, dstQuad, 0, 4)

        if (motionBlurPx >= 3f) {
            val offsets = floatArrayOf(-motionBlurPx, -motionBlurPx * 0.5f, 0f, motionBlurPx * 0.5f, motionBlurPx)
            whipPaint.alpha = 56
            for (dx in offsets) {
                val s = outCanvas.save()
                outCanvas.translate(dx, 0f)
                outCanvas.drawBitmap(srcBitmap, camMatrix, whipPaint)
                outCanvas.restoreToCount(s)
            }
        } else {
            outCanvas.drawBitmap(srcBitmap, camMatrix, bitmapPaint)
        }
    }

    private fun extractClipLines(
        lyrics: List<LyricsEntry>?,
        clipStartMs: Long,
        clipDurationMs: Long,
        songTitle: String,
        songArtist: String,
    ): List<String> {
        val rawAll = lyrics.orEmpty()
            .sortedBy { it.time }
            .mapNotNull { it.text.lineSequence().firstOrNull()?.trim()?.takeIf { l -> l.isNotBlank() } }

        val endMs = clipStartMs + clipDurationMs
        val inWindow = lyrics.orEmpty()
            .sortedBy { it.time }
            .filter { it.text.isNotBlank() && it.time in (clipStartMs - 1500L)..(endMs + 500L) }
            .mapNotNull { it.text.lineSequence().firstOrNull()?.trim()?.takeIf { l -> l.isNotBlank() } }

        val base = when {
            inWindow.size >= 4 -> inWindow
            rawAll.isNotEmpty() -> rawAll
            else -> listOf(
                songTitle.ifBlank { "Music" },
                songArtist.ifBlank { "Beatles" },
                songTitle.ifBlank { "Now Playing" },
                "Every melody stays",
                "Feel the rhythm tonight",
                songTitle.ifBlank { "Beatles Music" },
            )
        }

        // Pad cyclically if a short verse has fewer than 8 lines
        val out = ArrayList<String>(10)
        var idx = 0
        while (out.size < 10) {
            out.add(base[idx % base.size])
            idx++
        }
        return out
    }

    private fun splitIntoChunks(line: String, count: Int): List<String> {
        val words = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return List(count) { "" }
        if (words.size <= count) {
            return List(count) { idx -> words[idx % words.size] }
        }
        val out = ArrayList<String>(count)
        var cursor = 0
        for (i in 0 until count) {
            val remainingSlots = count - i
            val remainingWords = words.size - cursor
            val take = max(1, ceil(remainingWords.toFloat() / remainingSlots).toInt())
            val end = (cursor + take).coerceAtMost(words.size)
            out.add(words.subList(cursor, end).joinToString(" "))
            cursor = end
        }
        return out
    }

    private fun drawBubble(canvas: Canvas, x1: Float, y: Float, text: String, alphaInt: Int) {
        val fitted = TextUtils.ellipsize(text, chatBubblePaint, 720f, TextUtils.TruncateAt.END).toString()
        val bw = chatBubblePaint.measureText(fitted) + 52f
        val bh = 74f
        val x0 = x1 - bw
        paint.color = Color.argb(alphaInt, 10, 132, 255)
        paint.style = Paint.Style.FILL
        rectF.set(x0, y, x1, y + bh)
        canvas.drawRoundRect(rectF, 37f, 37f, paint)
        val tail = Path().apply {
            moveTo(x1 - 24f, y + bh - 12f)
            lineTo(x1 - 2f, y + bh - 14f)
            lineTo(x1 + 10f, y + bh + 4f)
            close()
        }
        canvas.drawPath(tail, paint)
        chatBubblePaint.color = Color.argb(alphaInt, 255, 255, 255)
        canvas.drawText(fitted, x0 + 26f, y + 48f, chatBubblePaint)
    }

    private fun drawBurgundyBg(canvas: Canvas, w: Int, h: Int, pulse: Float) {
        paint.shader = RadialGradient(
            w * 0.52f,
            h * 0.42f,
            h * 0.65f,
            intArrayOf(
                Color.rgb((102 + 28 * pulse).roundToInt().coerceIn(0, 255), 20, 28),
                Color.rgb(42, 9, 14),
                Color.rgb(18, 5, 9),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
    }

    fun renderFrame(
        canvas: Canvas,
        currentTimeMs: Long,
        clipStartTimeMs: Long,
        clipDurationMs: Long,
        amplitude: Float,
        coverBitmap: Bitmap?,
        lyrics: List<LyricsEntry>?,
        songTitle: String,
        songArtist: String,
        jedagJedugEnabled: Boolean,
    ) {
        val localMs = (currentTimeMs - clipStartTimeMs).coerceAtLeast(0L)
        val durMs = clipDurationMs.coerceAtLeast(1000L)
        val progress = (localMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
        // Map any clip duration smoothly across the 35-second choreographed Multi-App timeline
        val t = progress * TOTAL_SCORE_SEC
        val pulse = (amplitude.coerceIn(0f, 1.3f) * if (jedagJedugEnabled) 1.0f else 0.4f)

        val cues = extractClipLines(lyrics, clipStartTimeMs, durMs, songTitle, songArtist)
        val cleanTitle = songTitle.ifBlank { "Music" }
        val cleanArtist = songArtist.ifBlank { "Beatles" }

        val save = canvas.save()
        canvas.scale(width / VW, height / VH)

        var darkWatermarkCanvas = true
        var outroFade = 1f

        when {
            // 0.00 - 6.40s: iPadOS Desktop (Notes -> Whip -> Google + Messages Notification)
            t < 6.40f -> {
                val baseDesk = ensureCausticDesktopBase()
                val (deskBmp, deskCvs) = ensureCanvasPair(desktopWorkBitmap, desktopWorkCanvas, DESK_W, DESK_H) { b, cv ->
                    desktopWorkBitmap = b
                    desktopWorkCanvas = cv
                }
                deskCvs.drawBitmap(baseDesk, 0f, 0f, bitmapPaint)

                // Notes words progressive reveal
                val words = cues[0].split(Regex("\\s+")).filter { it.isNotEmpty() }.take(6)
                var wx = 84f
                var wy = 238f
                val maxNotesX = 568f
                val wordCount = max(1, words.size)
                words.forEachIndexed { idx, wd ->
                    val tw = noteWordPaint.measureText("$wd ")
                    if (wx + tw > maxNotesX && wx > 84f) {
                        wx = 84f
                        wy += 72f
                    }
                    if (wy < 570f) {
                        val wt = idx * (1.5f / wordCount)
                        noteWordPaint.color = when {
                            t >= wt -> Color.WHITE
                            t >= wt - 0.3f -> Color.rgb(95, 98, 106)
                            else -> Color.rgb(48, 50, 56)
                        }
                        deskCvs.drawText(wd, wx, wy, noteWordPaint)
                        wx += tw
                    }
                }

                // Google Search typing
                if (t >= 2.53f) {
                    val gp = ((t - 2.53f) / 1.9f).coerceIn(0f, 1f)
                    val gLen = max(1, ceil(cues[1].length * gp).toInt()).coerceAtMost(cues[1].length)
                    val typedQuery = TextUtils.ellipsize(cues[1].substring(0, gLen), searchTypedPaint, 450f, TextUtils.TruncateAt.END).toString()
                    deskCvs.drawText(typedQuery, 718f, 349f, searchTypedPaint)
                }

                val cx: Float
                val cy: Float
                val zoom: Float
                val ang: Float
                val px: Float
                var blur = 0f
                when {
                    t < 2.28f -> {
                        val p = easeIo(t / 2.28f)
                        cx = 220f + 130f * p
                        cy = 285f + 25f * p
                        zoom = 1.56f - 0.16f * p
                        ang = -3.8f + 1.0f * p
                        px = -14f
                    }
                    t < 2.56f -> {
                        val p = easeIo((t - 2.28f) / 0.28f)
                        cx = 350f + 380f * p
                        cy = 310f + 75f * p
                        zoom = 1.40f - 0.45f * p
                        ang = -2.8f + 5.2f * p
                        px = -14f + 28f * p
                        blur = 19f * sin(p * PI.toFloat())
                    }
                    else -> {
                        val p = easeIo((t - 2.56f) / 3.27f)
                        cx = 730f + 210f * p
                        cy = 385f - 50f * p
                        zoom = 0.95f + 0.62f * p
                        ang = 2.4f - 4.2f * p
                        px = 14f - 22f * p
                    }
                }
                drawCameraView(canvas, deskBmp, cx, cy, zoom, ang, px, Color.rgb(18, 65, 110), blur)

                // iOS Messages banner notification drop at tail
                if (t >= 5.55f) {
                    val np = easeOut((t - 5.55f) / 0.30f)
                    val ny = -95f + 118f * np
                    rectF.set(70f, ny, VW - 70f, ny + 82f)
                    paint.color = Color.argb(232, 75, 108, 225)
                    canvas.drawRoundRect(rectF, 24f, 24f, paint)
                    paint.color = Color.argb(160, 180, 200, 255)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 1f
                    canvas.drawRoundRect(rectF, 24f, 24f, paint)
                    paint.style = Paint.Style.FILL

                    paint.color = Color.rgb(52, 199, 89)
                    canvas.drawRoundRect(RectF(94f, ny + 18f, 140f, ny + 64f), 12f, 12f, paint)
                    paint.color = Color.WHITE
                    canvas.drawCircle(117f, ny + 40f, 11f, paint)

                    canvas.drawText("Messages", 158f, ny + 35f, notifSubPaint)
                    notifSmallPaint.color = Color.argb(225, 215, 225, 255)
                    canvas.drawText("now", VW - 135f, ny + 34f, notifSmallPaint)
                    notifSmallPaint.color = Color.argb(240, 235, 240, 255)
                    val bannerBody = TextUtils.ellipsize(cues[2], notifSmallPaint, VW - 260f, TextUtils.TruncateAt.END).toString()
                    canvas.drawText(bannerBody, 158f, ny + 61f, notifSmallPaint)
                }
            }

            // 6.40 - 11.80s: Dark iMessage Blue Bubbles
            t < 11.80f -> {
                val lt = t - 6.40f
                val (chatBmp, chatCvs) = ensureCanvasPair(chatWorkBitmap, chatWorkCanvas, CHAT_W, CHAT_H) { b, cv ->
                    chatWorkBitmap = b
                    chatWorkCanvas = cv
                }
                chatCvs.drawColor(Color.rgb(4, 5, 8))
                notifSmallPaint.color = Color.rgb(130, 136, 148)
                chatCvs.drawText("Today 19:42", 495f, 124f, notifSmallPaint)

                val bubblePhrases = splitIntoChunks(cues[2], 3)
                val bubbleSpecs = arrayOf(
                    0.15f to 260f,
                    1.55f to 365f,
                    2.85f to 470f,
                )
                bubbleSpecs.forEachIndexed { idx, (bTime, bY) ->
                    if (lt >= bTime) {
                        val bp = easeOut((lt - bTime) / 0.35f)
                        drawBubble(chatCvs, 960f, bY + (1f - bp) * 24f, bubblePhrases[idx], (255f * bp).roundToInt().coerceIn(0, 255))
                    }
                }

                // Bottom iMessage composer pill
                paint.color = Color.rgb(24, 26, 32)
                chatCvs.drawRoundRect(RectF(110f, 620f, 990f, 690f), 35f, 35f, paint)
                paint.color = Color.rgb(60, 64, 72)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f
                chatCvs.drawRoundRect(RectF(110f, 620f, 990f, 690f), 35f, 35f, paint)
                paint.style = Paint.Style.FILL
                amSubPaint.color = Color.rgb(115, 122, 136)
                chatCvs.drawText("iMessage", 146f, 662f, amSubPaint)

                val p = easeIo(lt / 5.4f)
                drawCameraView(
                    canvas,
                    chatBmp,
                    cx = 760f - 40f * p,
                    cy = 290f + 215f * p,
                    zoom = 1.25f - 0.14f * sin(lt * 0.8f),
                    angleDeg = -4.2f + 7.2f * p,
                    perspX = 16f,
                    bgColor = Color.rgb(4, 5, 8),
                )
            }

            // 11.80 - 15.87s: Apple Music Burgundy Word-Tracking
            t < 15.87f -> {
                val lt = t - 11.80f
                val (amBmp, amCvs) = ensureCanvasPair(amWorkBitmap, amWorkCanvas, AM_W, AM_H) { b, cv ->
                    amWorkBitmap = b
                    amWorkCanvas = cv
                }
                drawBurgundyBg(amCvs, AM_W, AM_H, pulse)

                // Song thumbnail + Title + Artist
                val artRect = RectF(120f, 120f, 214f, 214f)
                if (coverBitmap != null && !coverBitmap.isRecycled) {
                    val clip = Path().apply { addRoundRect(artRect, 14f, 14f, Path.Direction.CW) }
                    amCvs.save()
                    amCvs.clipPath(clip)
                    val sz = min(coverBitmap.width, coverBitmap.height)
                    val l = (coverBitmap.width - sz) / 2
                    val tp = (coverBitmap.height - sz) / 2
                    amCvs.drawBitmap(coverBitmap, Rect(l, tp, l + sz, tp + sz), artRect, bitmapPaint)
                    amCvs.restore()
                } else {
                    paint.color = Color.rgb(195, 36, 40)
                    amCvs.drawRoundRect(artRect, 14f, 14f, paint)
                    amCvs.drawText(cleanTitle.take(3).uppercase(), 140f, 174f, amHdrPaint)
                }

                val hdrTitle = TextUtils.ellipsize(cleanTitle, amHdrPaint, 820f, TextUtils.TruncateAt.END).toString()
                amCvs.drawText(hdrTitle, 238f, 158f, amHdrPaint)
                amSubPaint.color = Color.rgb(208, 168, 172)
                val hdrArtist = TextUtils.ellipsize(cleanArtist, amSubPaint, 820f, TextUtils.TruncateAt.END).toString()
                amCvs.drawText(hdrArtist, 238f, 190f, amSubPaint)

                val amLines = arrayOf(
                    Triple(cues[2], -1f, -1f),
                    Triple(cues[3], 0.05f, 2.05f),
                    Triple(cues[4], 2.05f, 4.07f),
                    Triple(cues[5], 9f, 12f),
                )
                amLines.forEachIndexed { li, (txt, ls, le) ->
                    val yyL = 330f + li * 105f
                    val fitted = TextUtils.ellipsize(txt, amWordPaint, 980f, TextUtils.TruncateAt.END).toString()
                    val words = fitted.split(" ")
                    var wx = 120f
                    words.forEachIndexed { wi, wd ->
                        amWordPaint.color = if (lt in ls..le) {
                            val activeW = (((lt - ls) / max(0.1f, le - ls)) * words.size).toInt()
                            if (wi <= activeW) Color.WHITE else Color.argb(125, 195, 160, 165)
                        } else {
                            Color.argb(110, 185, 148, 152)
                        }
                        amCvs.drawText(wd, wx, yyL, amWordPaint)
                        wx += amWordPaint.measureText("$wd ")
                    }
                }

                val p = easeIo(lt / 4.07f)
                drawCameraView(
                    canvas,
                    amBmp,
                    cx = 360f + 280f * sin(p * PI.toFloat() * 0.85f),
                    cy = 340f + 135f * p,
                    zoom = 1.22f + 0.14f * sin(p * PI.toFloat()),
                    angleDeg = -3.0f + 4.5f * p,
                    perspX = -14f,
                    bgColor = Color.rgb(18, 5, 9),
                )
            }

            // 15.87 - 21.17s: Cream Lined Notebook 3D Red (Bebas Neue)
            t < 21.17f -> {
                darkWatermarkCanvas = false
                val lt = t - 15.87f
                val paper = ensureNotebookPaperBase()
                val (nbBmp, nbCvs) = ensureCanvasPair(nbWorkBitmap, nbWorkCanvas, NB_W, NB_H) { b, cv ->
                    nbWorkBitmap = b
                    nbWorkCanvas = cv
                }
                nbCvs.drawBitmap(paper, 0f, 0f, bitmapPaint)

                val nbChunks = splitIntoChunks(cues[5].uppercase(), 3)
                val specs = arrayOf(
                    Triple(0.0f, 1.75f, 680f to 330f),
                    Triple(1.75f, 3.45f, 700f to 490f),
                    Triple(3.45f, 5.40f, 690f to 650f),
                )
                specs.forEachIndexed { idx, (gs, ge, pos) ->
                    if (lt >= gs) {
                        val gp = easeOut((lt - gs) / 0.28f)
                        val phrase = nbChunks[idx]
                        nbTextPaint.textSize = 102f
                        while (nbTextPaint.textSize > 52f && nbTextPaint.measureText(phrase) > 1180f) {
                            nbTextPaint.textSize -= 4f
                        }
                        val tw = nbTextPaint.measureText(phrase)
                        val alphaBase = if (lt < ge) 255f else 88f
                        nbTextPaint.color = Color.argb((alphaBase * gp).roundToInt().coerceIn(0, 255), 182, 22, 28)
                        nbCvs.drawText(phrase, pos.first - tw * 0.5f, pos.second + (1f - gp) * 24f, nbTextPaint)
                    }
                }

                val cx: Float
                val cy: Float
                val ang: Float
                val zoom: Float
                when {
                    lt < 1.75f -> {
                        cx = 680f
                        cy = 315f
                        ang = -7.0f + 3.0f * easeIo(lt / 1.75f)
                        zoom = 1.08f + 0.06f * easeOut(lt / 0.5f)
                    }
                    lt < 3.45f -> {
                        val p = easeIo((lt - 1.75f) / 1.70f)
                        cx = 700f
                        cy = 465f
                        ang = 6.0f - 4.0f * p
                        zoom = 1.06f
                    }
                    else -> {
                        val p = easeIo((lt - 3.45f) / 1.95f)
                        cx = 690f
                        cy = 540f
                        ang = -5.0f + 7.0f * p
                        zoom = 1.02f + 0.08f * p
                    }
                }
                drawCameraView(canvas, nbBmp, cx, cy, zoom, ang, 22f, Color.rgb(244, 241, 232))
            }

            // 21.17 - 29.50s: YouTube Search -> Sky Blue Handwritten Player
            t < 29.50f -> {
                val lt = t - 21.17f
                val skyBase = ensureYouTubeSkyBase()
                val (ytBmp, ytCvs) = ensureCanvasPair(ytWorkBitmap, ytWorkCanvas, YT_W, YT_H) { b, cv ->
                    ytWorkBitmap = b
                    ytWorkCanvas = cv
                }
                ytCvs.drawBitmap(skyBase, 0f, 0f, bitmapPaint)

                // Typed query in dark YouTube search bar
                val qp = (lt / 2.6f).coerceIn(0f, 1f)
                val qLine = cues[6]
                val qLen = max(1, ceil(qLine.length * qp).toInt()).coerceAtMost(qLine.length)
                val typedQ = TextUtils.ellipsize(qLine.substring(0, qLen), ytQueryPaint, 720f, TextUtils.TruncateAt.END).toString()
                ytCvs.drawText(typedQ, 180f, 70f, ytQueryPaint)

                // Centered Caveat Bold handwritten lyric over sky gradient
                if (lt > 3.2f) {
                    val sp = easeOut((lt - 3.2f) / 0.7f)
                    val skyLine = cues[6]
                    ytScriptPaint.textSize = 94f
                    while (ytScriptPaint.textSize > 48f && ytScriptPaint.measureText(skyLine) > 920f) {
                        ytScriptPaint.textSize -= 4f
                    }
                    val sw = ytScriptPaint.measureText(skyLine)
                    ytScriptPaint.color = Color.argb((255f * sp).roundToInt().coerceIn(0, 255), 255, 255, 255)
                    ytCvs.drawText(skyLine, (YT_W - sw) * 0.5f, 415f + (1f - sp) * 20f, ytScriptPaint)
                }

                // Bottom red progress bar
                paint.color = Color.argb(95, 255, 255, 255)
                ytCvs.drawRect(48f, 692f, YT_W - 48f, 700f, paint)
                paint.color = Color.rgb(255, 0, 0)
                val progRight = 48f + (YT_W - 96f) * (lt / 8.3f).coerceIn(0f, 1f)
                ytCvs.drawRect(48f, 692f, progRight, 700f, paint)

                val p = easeIo(max(0f, lt - 2.6f) / 4.2f)
                drawCameraView(
                    canvas,
                    ytBmp,
                    cx = 340f + 210f * p,
                    cy = 95f + 295f * p,
                    zoom = 1.56f - 0.64f * p,
                    angleDeg = -2.5f + 2.5f * p,
                    perspX = 10f,
                    bgColor = Color.rgb(12, 13, 18),
                )
            }

            // 29.50 - 35.00s: High-speed Mirrored-Stacked Kinetic Outro w/ Motion Blur & Fade-Out
            else -> {
                val lt = t - 29.50f
                drawBurgundyBg(canvas, VW.toInt(), VH.toInt(), pulse * 1.5f)

                val shotPhrases = arrayOf(
                    cues[7].uppercase(),
                    cues[8].uppercase(),
                    cues[9].uppercase(),
                    splitIntoChunks(cues[9].uppercase(), 2).last(),
                )
                val timings = arrayOf(
                    Triple(0.0f, 1.4f, -6.0f),
                    Triple(1.4f, 2.8f, 5.0f),
                    Triple(2.8f, 4.0f, -4.0f),
                    Triple(4.0f, 6.0f, 2.0f),
                )

                timings.forEachIndexed { idx, (s0, s1, ang) ->
                    if (lt >= s0 && lt < s1) {
                        val sp = easeOut((lt - s0) / 0.22f)
                        val (stripBmp, stripCvs) = ensureCanvasPair(outroStripBitmap, outroStripCanvas, STRIP_W, 190) { b, cv ->
                            outroStripBitmap = b
                            outroStripCanvas = cv
                        }
                        stripBmp.eraseColor(Color.TRANSPARENT)

                        val phrase = shotPhrases[idx]
                        outroTextPaint.textSize = 148f
                        while (outroTextPaint.textSize > 72f && outroTextPaint.measureText(phrase) > 1340f) {
                            outroTextPaint.textSize -= 6f
                        }
                        val tw = outroTextPaint.measureText(phrase)
                        stripCvs.drawText(phrase, (STRIP_W - tw) * 0.5f, 146f, outroTextPaint)

                        val (comboBmp, comboCvs) = ensureCanvasPair(outroMirrorBitmap, outroMirrorCanvas, STRIP_W, STRIP_H) { b, cv ->
                            outroMirrorBitmap = b
                            outroMirrorCanvas = cv
                        }
                        comboBmp.eraseColor(Color.TRANSPARENT)

                        val slideX = (1f - sp) * 260f - (lt - s0) * 145f
                        // Flipped semi-transparent mirror above main strip
                        comboCvs.save()
                        comboCvs.translate(-slideX * 0.75f, 202f)
                        comboCvs.scale(1f, -1f)
                        comboCvs.drawBitmap(stripBmp, 0f, 0f, mirrorPaint)
                        comboCvs.restore()

                        // Main bright strip
                        comboCvs.drawBitmap(stripBmp, slideX, 195f, bitmapPaint)

                        val rad = Math.toRadians(ang.toDouble())
                        val sc = 0.92f + 0.14f * sp + 0.08f * pulse
                        val hw = STRIP_W * 0.5f * sc
                        val hh = 210f * sc
                        val cosR = cos(rad).toFloat()
                        val sinR = sin(rad).toFloat()
                        val cxs = floatArrayOf(-hw, hw, hw, -hw)
                        val cys = floatArrayOf(-hh, -hh, hh, hh)
                        for (ci in 0 until 4) {
                            dstQuad[ci * 2] = VW * 0.5f + cxs[ci] * cosR - cys[ci] * sinR
                            dstQuad[ci * 2 + 1] = VH * 0.5f + cxs[ci] * sinR + cys[ci] * cosR
                        }
                        srcQuad[0] = 0f; srcQuad[1] = 0f
                        srcQuad[2] = (STRIP_W - 1).toFloat(); srcQuad[3] = 0f
                        srcQuad[4] = (STRIP_W - 1).toFloat(); srcQuad[5] = (STRIP_H - 1).toFloat()
                        srcQuad[6] = 0f; srcQuad[7] = (STRIP_H - 1).toFloat()
                        camMatrix.setPolyToPoly(srcQuad, 0, dstQuad, 0, 4)

                        if (lt - s0 < 0.25f) {
                            val blurDx = 13f * (1f - (lt - s0) / 0.25f)
                            whipPaint.alpha = 56
                            for (dx in floatArrayOf(-blurDx, -blurDx * 0.5f, 0f, blurDx * 0.5f, blurDx)) {
                                val bs = canvas.save()
                                canvas.translate(dx, 0f)
                                canvas.drawBitmap(comboBmp, camMatrix, whipPaint)
                                canvas.restoreToCount(bs)
                            }
                        } else {
                            canvas.drawBitmap(comboBmp, camMatrix, bitmapPaint)
                        }
                    }
                }

                if (t >= 34.4f) {
                    outroFade = ((35.0f - t) / 0.6f).coerceIn(0f, 1f)
                }
            }
        }

        // Crisp Beatles Music Watermark (adapts to Cream Notebook light paper vs dark scenes)
        watermarkPainter.drawBottomWatermark(
            canvas = canvas,
            width = VW.toInt(),
            height = VH.toInt(),
            appLogoBitmap = appLogoBitmap,
            isDarkCanvas = darkWatermarkCanvas,
            badgeSizeFraction = 0.042f,
            bottomMarginFraction = 0.025f,
        )

        if (outroFade < 0.999f) {
            fadeOverlayPaint.color = Color.argb(((1f - outroFade) * 255f).roundToInt().coerceIn(0, 255), 0, 0, 0)
            canvas.drawRect(0f, 0f, VW, VH, fadeOverlayPaint)
        }

        canvas.restoreToCount(save)
    }

    fun release() {
        listOf(
            desktopBaseBitmap,
            desktopWorkBitmap,
            chatWorkBitmap,
            amWorkBitmap,
            nbPaperBitmap,
            nbWorkBitmap,
            ytSkyBaseBitmap,
            ytWorkBitmap,
            outroStripBitmap,
            outroMirrorBitmap,
        ).forEach { bmp ->
            bmp?.let { if (!it.isRecycled) it.recycle() }
        }
        desktopBaseBitmap = null
        desktopWorkBitmap = null
        desktopWorkCanvas = null
        chatWorkBitmap = null
        chatWorkCanvas = null
        amWorkBitmap = null
        amWorkCanvas = null
        nbPaperBitmap = null
        nbWorkBitmap = null
        nbWorkCanvas = null
        ytSkyBaseBitmap = null
        ytWorkBitmap = null
        ytWorkCanvas = null
        outroStripBitmap = null
        outroStripCanvas = null
        outroMirrorBitmap = null
        outroMirrorCanvas = null
    }
}
