/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.chords

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.nanzbeatles.nanas.utils.AppLocaleManager
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

val DEFAULT_PRACTICE_CHORDS: List<Chord> = listOf(
    Chord(0, ChordQuality.MAJ),   // C
    Chord(7, ChordQuality.MAJ),   // G
    Chord(9, ChordQuality.MIN),   // Am
    Chord(5, ChordQuality.MAJ),   // F
    Chord(2, ChordQuality.MIN),   // Dm
    Chord(4, ChordQuality.MIN),   // Em
    Chord(2, ChordQuality.MAJ),   // D
    Chord(4, ChordQuality.MAJ),   // E
    Chord(9, ChordQuality.MAJ),   // A
    Chord(7, ChordQuality.DOM7),  // G7
    Chord(0, ChordQuality.MAJ7),  // Cmaj7
    Chord(5, ChordQuality.MAJ7),  // Fmaj7
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Switches the host activity into sensor landscape and hides system bars while active,
 * cleanly restoring orientation & system bars on disposal.
 */
@Composable
internal fun ImmersiveLandscapeEffect(enabled: Boolean = true) {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(enabled, view) {
        if (!enabled) return@DisposableEffect onDispose {}
        val activity = context.findActivity()
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val windows = listOfNotNull(dialogWindow, activity?.window).distinct()
        val controllers = windows.map { WindowCompat.getInsetsController(it, view) }
        controllers.forEach { ctrl ->
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onDispose {
            controllers.forEach { it.show(WindowInsetsCompat.Type.systemBars()) }
            if (activity != null) {
                activity.requestedOrientation = prevOrientation
            }
        }
    }
}

/**
 * Pure hit-testing helpers for the multi-touch piano keyboard and 6-string guitar deck.
 */
object InstrumentTouchMath {
    fun hitTestPianoKey(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        whiteMidis: List<Int>,
        startMidi: Int,
        endMidi: Int,
    ): Int? {
        if (width <= 0f || height <= 0f || whiteMidis.isEmpty()) return null
        if (x < 0f || x > width || y < 0f || y > height) return null

        val whiteW = width / whiteMidis.size.toFloat()
        val blackHitHeight = height * 0.62f
        val blackHitHalfW = whiteW * 0.34f

        if (y <= blackHitHeight) {
            for (m in startMidi..endMidi) {
                if (!PianoVoicings.isBlackKey(m)) continue
                val leftWhiteIdx = whiteMidis.indexOf(m - 1)
                if (leftWhiteIdx < 0) continue
                val pc = NoteNames.normalizePitch(m)
                val centerBias = when (pc) {
                    1, 6 -> 0.94f
                    3, 10 -> 1.06f
                    else -> 1.0f
                }
                val centerX = leftWhiteIdx * whiteW + whiteW * centerBias
                if (abs(x - centerX) <= blackHitHalfW) return m
            }
        }

        val whiteIdx = floor(x / whiteW).toInt().coerceIn(0, whiteMidis.lastIndex)
        return whiteMidis[whiteIdx]
    }

    fun hitTestGuitarString(y: Float, height: Float): Int? {
        if (height <= 0f || y < 0f || y > height) return null
        val visualRow = floor((y / height) * 6f).toInt().coerceIn(0, 5)
        return 5 - visualRow
    }

    fun visualRowToStringIndex(visualRow: Int): Int = (5 - visualRow).coerceIn(0, 5)
    fun stringIndexToVisualRow(stringIdx: Int): Int = (5 - stringIdx).coerceIn(0, 5)
}

/**
 * Multi-touch playable 2-octave (+ top C = 15 white keys) piano keyboard with sustain pedal,
 * octave shifting, song/custom chord pads, and glowing guide highlights.
 */
@Composable
fun PlayablePianoKeyboard(
    activeChord: Chord? = null,
    activeChordLabel: String = "—",
    quickChords: List<Pair<Chord, String>> = emptyList(),
    keyContext: MusicalKey? = null,
    inversion: Int = 0,
    keyboardHeight: Dp = 152.dp,
    fillKeyboardHeight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(Unit) {
        InstrumentAudioEngine.retain()
        onDispose {
            InstrumentAudioEngine.allNotesOff()
            InstrumentAudioEngine.release()
        }
    }

    val preferFlat = remember(keyContext) { NoteNames.shouldUseFlat(keyContext) }
    var baseOctave by remember { mutableIntStateOf(4) } // C4..C6 (15 white keys)

    val startMidi = remember(baseOctave) { (baseOctave + 1) * 12 }
    val endMidi = remember(startMidi) { startMidi + 24 } // 2 full octaves including closing C

    val whiteMidis = remember(startMidi, endMidi) {
        (startMidi..endMidi).filter { !PianoVoicings.isBlackKey(it) }
    }

    var sustainEnabled by remember { mutableStateOf(false) }
    val activePointers = remember { mutableStateMapOf<PointerId, Int>() }
    val pressedMidis = activePointers.values.toSet()

    var localSelectedPad by remember(activeChord) { mutableStateOf<Chord?>(activeChord) }
    val guideChord = localSelectedPad ?: activeChord
    val guideVoicing = remember(guideChord, inversion) {
        PianoVoicings.voicingFor(guideChord, inversion = inversion)
    }
    val guideMidis = remember(guideVoicing, startMidi, endMidi) {
        buildSet {
            guideVoicing?.let { v ->
                if (v.leftHandBassMidi in startMidi..endMidi) add(v.leftHandBassMidi)
                v.rightHandMidis.forEach { if (it in startMidi..endMidi) add(it) }
            }
        }
    }

    val resolvedQuickChords = remember(quickChords, keyContext) {
        quickChords.ifEmpty {
            DEFAULT_PRACTICE_CHORDS.map { it to it.format(keyContext, simplify = false) }
        }
    }

    val whiteKeyDefault = Color(0xFFFDFDFF)
    val whiteKeyBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val blackKeyDefault = Color(0xFF1A1F28)
    val pressedFill = MaterialTheme.colorScheme.primary
    val pressedText = MaterialTheme.colorScheme.onPrimary
    val guideHighlight = MaterialTheme.colorScheme.tertiary
    val surfaceBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = surfaceBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            // Controls + Quick Chord Pads strip (compact single horizontal row on wide landscape)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "‹",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (baseOctave > 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .clickable(enabled = baseOctave > 2) { baseOctave = (baseOctave - 1).coerceAtLeast(2) }
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                        )
                        Text(
                            text = "C$baseOctave–C${baseOctave + 2}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            ),
                            modifier = Modifier.padding(horizontal = 3.dp),
                        )
                        Text(
                            text = "›",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (baseOctave < 5) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .clickable(enabled = baseOctave < 5) { baseOctave = (baseOctave + 1).coerceAtMost(5) }
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                        )
                    }
                }

                FilterChip(
                    selected = sustainEnabled,
                    onClick = {
                        sustainEnabled = !sustainEnabled
                        InstrumentAudioEngine.setSustain(sustainEnabled)
                    },
                    label = {
                        Text(
                            text = "Sustain",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (sustainEnabled) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )

                val pressedSummary = remember(pressedMidis, preferFlat, guideChord) {
                    if (pressedMidis.isNotEmpty()) {
                        pressedMidis.sorted().joinToString(" • ") { PianoVoicings.formatMidiNote(it, preferFlat) }
                    } else if (guideChord != null) {
                        "${AppLocaleManager.localized("Guide", "Panduan")}: ${guideChord.format(keyContext)}"
                    } else {
                        AppLocaleManager.localized("Tap or slide", "Sentuh/geser")
                    }
                }
                Text(
                    text = pressedSummary,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (pressedMidis.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                resolvedQuickChords.forEach { (chordObj, label) ->
                    val isGuide = guideChord == chordObj || (activeChord != null && label == activeChordLabel)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isGuide) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isGuide) 1.5.dp else 1.dp,
                            color = if (isGuide) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                localSelectedPad = chordObj
                                InstrumentAudioEngine.playChordPreview(
                                    chord = chordObj,
                                    instrument = ChordInstrument.PIANO,
                                    pianoInversion = inversion,
                                )
                            },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = if (isGuide) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val canvasSizeModifier = if (fillKeyboardHeight) {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(keyboardHeight)
            }

            // Multi-touch playable piano canvas
            Canvas(
                modifier = canvasSizeModifier
                    .clip(RoundedCornerShape(10.dp))
                    .pointerInput(startMidi, endMidi) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()

                                for (change in event.changes) {
                                    val pid = change.id
                                    if (!change.pressed) {
                                        val prevMidi = activePointers.remove(pid)
                                        if (prevMidi != null && activePointers.values.none { it == prevMidi }) {
                                            InstrumentAudioEngine.noteOffPiano(prevMidi)
                                        }
                                        change.consume()
                                    } else {
                                        val newMidi = InstrumentTouchMath.hitTestPianoKey(
                                            x = change.position.x,
                                            y = change.position.y,
                                            width = w,
                                            height = h,
                                            whiteMidis = whiteMidis,
                                            startMidi = startMidi,
                                            endMidi = endMidi,
                                        )
                                        val prevMidi = activePointers[pid]
                                        if (newMidi != prevMidi) {
                                            if (prevMidi != null) {
                                                activePointers.remove(pid)
                                                if (activePointers.values.none { it == prevMidi }) {
                                                    InstrumentAudioEngine.noteOffPiano(prevMidi)
                                                }
                                            }
                                            if (newMidi != null) {
                                                activePointers[pid] = newMidi
                                                InstrumentAudioEngine.noteOnPiano(newMidi, velocity = 0.85f, held = true)
                                            }
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }
                    },
            ) {
                val totalWhite = whiteMidis.size
                if (totalWhite == 0) return@Canvas
                val whiteW = size.width / totalWhite.toFloat()
                val whiteH = size.height
                val corner = (whiteW * 0.14f).coerceIn(3f, 10f)
                val whiteXByMidi = HashMap<Int, Float>(totalWhite)

                val textPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }

                // 1. White keys
                whiteMidis.forEachIndexed { idx, midi ->
                    val left = idx * whiteW
                    whiteXByMidi[midi] = left
                    val isPressed = midi in pressedMidis
                    val isGuide = midi in guideMidis

                    val fill = when {
                        isPressed -> pressedFill
                        isGuide -> guideHighlight.copy(alpha = 0.24f)
                        else -> whiteKeyDefault
                    }

                    drawRoundRect(
                        color = fill,
                        topLeft = Offset(left + 1f, if (isPressed) 3f else 0f),
                        size = Size((whiteW - 2f).coerceAtLeast(2f), whiteH - if (isPressed) 3f else 0f),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                    drawRoundRect(
                        color = if (isGuide && !isPressed) guideHighlight else whiteKeyBorder,
                        topLeft = Offset(left + 1f, if (isPressed) 3f else 0f),
                        size = Size((whiteW - 2f).coerceAtLeast(2f), whiteH - if (isPressed) 3f else 0f),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = if (isGuide && !isPressed) 2.2f else 1f),
                    )

                    if (isGuide && !isPressed) {
                        drawCircle(
                            color = guideHighlight,
                            radius = (whiteW * 0.14f).coerceIn(4f, 8f),
                            center = Offset(left + whiteW / 2f, whiteH * 0.78f),
                        )
                    }

                    val showLabel = NoteNames.normalizePitch(midi) == 0 || isPressed || isGuide || whiteW >= 42f
                    if (showLabel && whiteW >= 18f) {
                        textPaint.color = when {
                            isPressed -> pressedText.toArgb()
                            isGuide -> guideHighlight.toArgb()
                            else -> Color(0xFF6B7280).toArgb()
                        }
                        textPaint.textSize = (whiteW * 0.30f).coerceIn(10f, 24f)
                        val label = if (NoteNames.normalizePitch(midi) == 0) {
                            PianoVoicings.formatMidiNote(midi, preferFlat)
                        } else {
                            NoteNames.noteName(midi, preferFlat)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            label,
                            left + whiteW / 2f,
                            whiteH * 0.92f,
                            textPaint,
                        )
                    }
                }

                // 2. Black keys
                val blackW = whiteW * 0.60f
                val blackH = whiteH * 0.58f
                val blackCorner = (blackW * 0.20f).coerceIn(2f, 6f)
                for (m in startMidi..endMidi) {
                    if (!PianoVoicings.isBlackKey(m)) continue
                    val leftWhiteX = whiteXByMidi[m - 1] ?: continue
                    val pc = NoteNames.normalizePitch(m)
                    val centerBias = when (pc) {
                        1, 6 -> 0.94f
                        3, 10 -> 1.06f
                        else -> 1.0f
                    }
                    val bLeft = leftWhiteX + whiteW * centerBias - blackW / 2f
                    val isPressed = m in pressedMidis
                    val isGuide = m in guideMidis

                    val fill = when {
                        isPressed -> pressedFill
                        isGuide -> guideHighlight
                        else -> blackKeyDefault
                    }

                    drawRoundRect(
                        color = fill,
                        topLeft = Offset(bLeft, if (isPressed) 3f else 0f),
                        size = Size(blackW, blackH - if (isPressed) 3f else 0f),
                        cornerRadius = CornerRadius(blackCorner, blackCorner),
                    )
                    if (isPressed || isGuide) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.75f),
                            topLeft = Offset(bLeft, if (isPressed) 3f else 0f),
                            size = Size(blackW, blackH - if (isPressed) 3f else 0f),
                            cornerRadius = CornerRadius(blackCorner, blackCorner),
                            style = Stroke(width = 1.6f),
                        )
                    }
                    if ((isPressed || isGuide || blackW >= 28f) && blackW >= 15f) {
                        textPaint.color = when {
                            isPressed -> pressedText.toArgb()
                            isGuide -> Color.White.toArgb()
                            else -> Color(0xFFB8C0CC).toArgb()
                        }
                        textPaint.textSize = (blackW * 0.38f).coerceIn(8f, 18f)
                        drawContext.canvas.nativeCanvas.drawText(
                            NoteNames.noteName(m, preferFlat),
                            bLeft + blackW / 2f,
                            blackH * 0.84f,
                            textPaint,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive playable 6-string Guitar Board.
 * Automatically switches from vertically stacked (portrait) to natural **two-hand Side-by-Side
 * Fretboard (Left) + Strum/Pick Strings (Right)** in landscape fullscreen.
 */
@Composable
fun PlayableGuitarBoard(
    activeChord: Chord? = null,
    activeChordLabel: String = "—",
    quickChords: List<Pair<Chord, String>> = emptyList(),
    keyContext: MusicalKey? = null,
    simplify: Boolean = false,
    fillBoardHeight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(Unit) {
        InstrumentAudioEngine.retain()
        onDispose {
            InstrumentAudioEngine.allNotesOff()
            InstrumentAudioEngine.release()
        }
    }

    val preferFlat = remember(keyContext) { NoteNames.shouldUseFlat(keyContext) }
    val resolvedQuickChords = remember(quickChords, keyContext, simplify) {
        quickChords.ifEmpty {
            DEFAULT_PRACTICE_CHORDS.map { it to it.format(keyContext, simplify) }
        }
    }

    var heldChord by remember(activeChord) { mutableStateOf(activeChord) }
    val heldFrets = remember { mutableStateListOf(0, 0, 0, 0, 0, 0) }
    var baseFret by remember { mutableIntStateOf(1) }

    LaunchedEffect(activeChord) {
        heldChord = activeChord
        val voicing = GuitarVoicings.voicingFor(activeChord)
        if (voicing != null) {
            for (s in 0..5) heldFrets[s] = voicing.frets[s]
            baseFret = voicing.baseFret
        }
    }

    val pluckNanos = remember { LongArray(6) }
    var animFrameNanos by remember { mutableLongStateOf(0L) }
    var anyVibrating by remember { mutableStateOf(false) }

    LaunchedEffect(anyVibrating) {
        if (!anyVibrating) return@LaunchedEffect
        while (anyVibrating) {
            withFrameNanos { now ->
                animFrameNanos = now
                val cutoff = 450_000_000L
                anyVibrating = pluckNanos.any { it > 0L && (now - it) in 0L until cutoff }
            }
        }
    }

    fun triggerPluckVisual(stringIdx: Int) {
        if (stringIdx in 0..5) {
            pluckNanos[stringIdx] = System.nanoTime()
            anyVibrating = true
        }
    }

    fun triggerStrum(downStroke: Boolean) {
        val snapshot = IntArray(6) { heldFrets[it] }
        InstrumentAudioEngine.strumGuitar(snapshot, downStroke = downStroke, stepDelayMs = 18)
        for (s in 0..5) {
            if (snapshot[s] >= 0) triggerPluckVisual(s)
        }
    }

    val surfaceBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)
    val primaryColor = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = surfaceBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillBoardHeight) Modifier.fillMaxHeight() else Modifier),
        ) {
            val sideBySide = maxWidth >= 520.dp

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillBoardHeight) Modifier.fillMaxHeight() else Modifier)
                    .padding(8.dp),
            ) {
                // 1. Chord grip pads + Strum/Pick + Fret position in one tight scrollable strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (heldChord == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                heldChord = null
                                for (s in 0..5) heldFrets[s] = 0
                                baseFret = 1
                                triggerStrum(downStroke = true)
                            },
                    ) {
                        Text(
                            text = AppLocaleManager.localized("Open", "Bebas"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }

                    resolvedQuickChords.forEach { (chordObj, label) ->
                        val selected = heldChord == chordObj || (activeChord != null && heldChord == activeChord && label == activeChordLabel)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) primaryColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    heldChord = chordObj
                                    val voicing = GuitarVoicings.voicingFor(chordObj)
                                    if (voicing != null) {
                                        for (s in 0..5) heldFrets[s] = voicing.frets[s]
                                        baseFret = voicing.baseFret
                                    }
                                    triggerStrum(downStroke = true)
                                },
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = primaryColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { triggerStrum(downStroke = true) },
                    ) {
                        Text(
                            text = AppLocaleManager.localized("Strum ↓", "Genjreng ↓"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { triggerStrum(downStroke = false) },
                    ) {
                        Text(
                            text = AppLocaleManager.localized("Strum ↑", "Genjreng ↑"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val snapshot = IntArray(6) { heldFrets[it] }
                                InstrumentAudioEngine.playGuitarArpeggio(snapshot, stepDelayMs = 125)
                                for (s in 0..5) {
                                    if (snapshot[s] >= 0) triggerPluckVisual(s)
                                }
                            },
                    ) {
                        Text(
                            text = AppLocaleManager.localized("Arpeggio", "Petik"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "‹",
                                fontWeight = FontWeight.Bold,
                                color = if (baseFret > 1) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .clickable(enabled = baseFret > 1) { baseFret = (baseFret - 1).coerceAtLeast(1) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                            Text(
                                text = "Fret $baseFret–${baseFret + 4}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            )
                            Text(
                                text = "›",
                                fontWeight = FontWeight.Bold,
                                color = if (baseFret < 9) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .clickable(enabled = baseFret < 9) { baseFret = (baseFret + 1).coerceAtMost(9) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 2. Side-by-Side (Landscape two-hand) vs Stacked (Portrait)
                if (sideBySide) {
                    val boardHeightModifier = if (fillBoardHeight) Modifier.weight(1f) else Modifier.height(186.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(boardHeightModifier),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GuitarFretboardCanvas(
                            heldFrets = heldFrets,
                            baseFret = baseFret,
                            preferFlat = preferFlat,
                            onPluckString = ::triggerPluckVisual,
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight(),
                        )
                        GuitarStringsDeckCanvas(
                            heldFrets = heldFrets,
                            pluckNanos = pluckNanos,
                            animFrameNanos = animFrameNanos,
                            anyVibrating = anyVibrating,
                            onPluckString = ::triggerPluckVisual,
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight(),
                        )
                    }
                } else {
                    GuitarFretboardCanvas(
                        heldFrets = heldFrets,
                        baseFret = baseFret,
                        preferFlat = preferFlat,
                        onPluckString = ::triggerPluckVisual,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(94.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    GuitarStringsDeckCanvas(
                        heldFrets = heldFrets,
                        pluckNanos = pluckNanos,
                        animFrameNanos = animFrameNanos,
                        anyVibrating = anyVibrating,
                        onPluckString = ::triggerPluckVisual,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GuitarFretboardCanvas(
    heldFrets: MutableList<Int>,
    baseFret: Int,
    preferFlat: Boolean,
    onPluckString: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stringLabels = remember { arrayOf("E", "A", "D", "G", "B", "e") }
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val mutedColor = MaterialTheme.colorScheme.error
    val stringGold = Color(0xFFE0B46E)
    val stringSilver = Color(0xFFD6DCE6)
    val neckWood = Color(0xFF231D1A)
    val fretWire = Color(0xFF9CA3AF)

    val snapshotFrets = List(6) { heldFrets[it] }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .pointerInput(baseFret) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        for (change in event.changes) {
                            if (change.pressed && !change.previousPressed) {
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                val stringIdx = InstrumentTouchMath.hitTestGuitarString(change.position.y, h)
                                if (stringIdx != null) {
                                    val colW = w / 6f
                                    val col = floor(change.position.x / colW).toInt().coerceIn(0, 5)
                                    if (col == 0) {
                                        val next = when {
                                            heldFrets[stringIdx] == -1 -> 0
                                            heldFrets[stringIdx] == 0 -> -1
                                            else -> 0
                                        }
                                        heldFrets[stringIdx] = next
                                        if (next >= 0) {
                                            InstrumentAudioEngine.pluckGuitarString(stringIdx, next)
                                            onPluckString(stringIdx)
                                        } else {
                                            InstrumentAudioEngine.muteGuitarString(stringIdx)
                                        }
                                    } else {
                                        val absFret = baseFret + col - 1
                                        val next = if (heldFrets[stringIdx] == absFret) 0 else absFret
                                        heldFrets[stringIdx] = next
                                        InstrumentAudioEngine.pluckGuitarString(stringIdx, next)
                                        onPluckString(stringIdx)
                                    }
                                }
                                change.consume()
                            }
                        }
                    }
                }
            },
    ) {
        val w = size.width
        val h = size.height
        drawRect(color = neckWood, size = Size(w, h))

        val colW = w / 6f
        val rowH = h / 6f

        drawRect(color = Color(0xFF141110), topLeft = Offset.Zero, size = Size(colW, h))
        for (c in 1..5) {
            val fx = c * colW
            drawLine(
                color = if (c == 1 && baseFret == 1) Color(0xFFF3EFEA) else fretWire,
                start = Offset(fx, 0f),
                end = Offset(fx, h),
                strokeWidth = if (c == 1 && baseFret == 1) 4f else 2f,
            )
        }

        for (c in 1..5) {
            val absFret = baseFret + c - 1
            if (absFret in setOf(3, 5, 7, 9, 12)) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = (rowH * 0.28f).coerceIn(4f, 8f),
                    center = Offset((c + 0.5f) * colW, h / 2f),
                )
            }
        }

        val textPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }

        for (visualRow in 0..5) {
            val sIdx = InstrumentTouchMath.visualRowToStringIndex(visualRow)
            val sy = (visualRow + 0.5f) * rowH
            val fret = snapshotFrets[sIdx]
            val thickness = 1.5f + (5 - sIdx) * 0.45f

            drawLine(
                color = if (sIdx <= 2) stringGold.copy(alpha = 0.72f) else stringSilver.copy(alpha = 0.75f),
                start = Offset(colW, sy),
                end = Offset(w, sy),
                strokeWidth = thickness,
            )

            textPaint.textSize = (rowH * 0.48f).coerceIn(10f, 18f)
            when {
                fret == -1 -> {
                    textPaint.color = mutedColor.toArgb()
                    drawContext.canvas.nativeCanvas.drawText("${stringLabels[sIdx]} ×", colW * 0.5f, sy + textPaint.textSize * 0.35f, textPaint)
                }
                fret == 0 -> {
                    textPaint.color = Color(0xFF9AE6B4).toArgb()
                    drawContext.canvas.nativeCanvas.drawText("${stringLabels[sIdx]} o", colW * 0.5f, sy + textPaint.textSize * 0.35f, textPaint)
                }
                else -> {
                    textPaint.color = Color.White.copy(alpha = 0.8f).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(stringLabels[sIdx], colW * 0.5f, sy + textPaint.textSize * 0.35f, textPaint)
                }
            }

            if (fret >= baseFret && fret <= baseFret + 4) {
                val relCol = fret - baseFret + 1
                val cx = (relCol + 0.5f) * colW
                val dotR = (rowH * 0.36f).coerceIn(6f, 15f)
                drawCircle(color = primaryColor, radius = dotR, center = Offset(cx, sy))
                val midi = InstrumentAudioEngine.guitarStringFretToMidi(sIdx, fret)
                if (midi != null && dotR >= 6.5f) {
                    textPaint.color = onPrimaryColor.toArgb()
                    textPaint.textSize = (dotR * 1.05f).coerceIn(8f, 15f)
                    drawContext.canvas.nativeCanvas.drawText(
                        NoteNames.noteName(midi, preferFlat),
                        cx,
                        sy + textPaint.textSize * 0.36f,
                        textPaint,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuitarStringsDeckCanvas(
    heldFrets: List<Int>,
    pluckNanos: LongArray,
    animFrameNanos: Long,
    anyVibrating: Boolean,
    onPluckString: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stringGold = Color(0xFFE0B46E)
    val stringSilver = Color(0xFFD6DCE6)
    val mutedColor = MaterialTheme.colorScheme.error
    val pointerLastRow = remember { mutableMapOf<PointerId, Int>() }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val h = size.height.toFloat()
                        for (change in event.changes) {
                            val pid = change.id
                            if (!change.pressed) {
                                pointerLastRow.remove(pid)
                                change.consume()
                            } else {
                                val curString = InstrumentTouchMath.hitTestGuitarString(change.position.y, h)
                                val prevString = pointerLastRow[pid]
                                if (curString != null) {
                                    if (prevString == null) {
                                        val f = heldFrets[curString]
                                        if (f >= 0) {
                                            InstrumentAudioEngine.pluckGuitarString(curString, f, velocity = 0.88f)
                                            onPluckString(curString)
                                        } else {
                                            InstrumentAudioEngine.muteGuitarString(curString)
                                        }
                                    } else if (curString != prevString) {
                                        val step = if (curString > prevString) 1 else -1
                                        var s = prevString + step
                                        while (true) {
                                            val f = heldFrets[s]
                                            if (f >= 0) {
                                                InstrumentAudioEngine.pluckGuitarString(s, f, velocity = 0.85f)
                                                onPluckString(s)
                                            }
                                            if (s == curString) break
                                            s += step
                                        }
                                    }
                                    pointerLastRow[pid] = curString
                                }
                                change.consume()
                            }
                        }
                    }
                }
            },
    ) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF171310), Color(0xFF281D16), Color(0xFF171310)),
            ),
            size = Size(w, h),
        )
        drawCircle(
            color = Color(0xFF0B0807),
            radius = h * 0.42f,
            center = Offset(w * 0.5f, h * 0.5f),
        )
        drawCircle(
            color = stringGold.copy(alpha = 0.25f),
            radius = h * 0.43f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = 2f),
        )

        val rowH = h / 6f
        val now = animFrameNanos
        val path = Path()

        for (visualRow in 0..5) {
            val sIdx = InstrumentTouchMath.visualRowToStringIndex(visualRow)
            val sy = (visualRow + 0.5f) * rowH
            val fret = heldFrets[sIdx]
            val muted = fret < 0
            val elapsedNs = if (pluckNanos[sIdx] > 0L) (now - pluckNanos[sIdx]).coerceAtLeast(0L) else 1_000_000_000L
            val elapsedSec = elapsedNs / 1_000_000_000.0
            val vibAmp = if (!muted && anyVibrating && elapsedSec < 0.45) {
                (exp(-elapsedSec * 7.5) * sin(elapsedSec * 2.0 * PI * (18 + sIdx * 3))).toFloat() * 4.5f
            } else 0f

            val baseColor = when {
                muted -> mutedColor.copy(alpha = 0.35f)
                sIdx <= 2 -> stringGold
                else -> stringSilver
            }
            val strokeW = 1.8f + (5 - sIdx) * 0.48f

            path.reset()
            path.moveTo(0f, sy)
            path.quadraticTo(w * 0.5f, sy + vibAmp, w, sy)
            drawPath(
                path = path,
                color = baseColor,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
        }

        val hintPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.argb(128, 255, 255, 255)
            textSize = (h * 0.08f).coerceIn(12f, 20f)
            textAlign = android.graphics.Paint.Align.RIGHT
        }
        drawContext.canvas.nativeCanvas.drawText(
            AppLocaleManager.localized("Swipe strings to strum • Tap to pick", "Gesek untuk genjreng • Ketuk senar"),
            w - 14f,
            h - 10f,
            hintPaint,
        )
    }
}

/**
 * Fullscreen Landscape standalone Interactive Piano & Guitar Studio dialog accessible from Quick Tools.
 */
@Composable
fun PlayableInstrumentStudioDialog(
    initialInstrument: ChordInstrument = ChordInstrument.PIANO,
    onDismiss: () -> Unit,
) {
    var instrument by remember { mutableStateOf(initialInstrument) }
    var transpose by remember { mutableIntStateOf(0) }
    var pianoInversion by remember { mutableIntStateOf(0) }

    val studioKey = remember(transpose) { MusicalKey(NoteNames.transposePitch(0, transpose), isMinor = false) }
    val chordPads = remember(transpose, studioKey) {
        DEFAULT_PRACTICE_CHORDS.map { raw ->
            val t = raw.transpose(transpose)
            t to t.format(studioKey, simplify = false)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        ImmersiveLandscapeEffect(enabled = true)

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            ) {
                // Ultra-slim single-row Landscape studio toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = AppLocaleManager.localized("Close", "Tutup"),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(16.dp),
                        )
                    }
                    Text(
                        text = AppLocaleManager.localized("Piano & Guitar Studio", "Studio Piano & Gitar"),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InstrumentSwitchBar(
                            selected = instrument,
                            onSelect = {
                                InstrumentAudioEngine.allNotesOff()
                                instrument = it
                            },
                        )

                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "−",
                                    fontWeight = FontWeight.Bold,
                                    color = if (transpose > -6) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier
                                        .clickable(enabled = transpose > -6) { transpose-- }
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                                Text(
                                    text = "${AppLocaleManager.localized("Key", "Nada")} ${studioKey.format()}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                )
                                Text(
                                    text = "+",
                                    fontWeight = FontWeight.Bold,
                                    color = if (transpose < 6) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier
                                        .clickable(enabled = transpose < 6) { transpose++ }
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        if (instrument == ChordInstrument.PIANO) {
                            val invLabel = when (pianoInversion) {
                                PianoVoicings.INVERSION_AUTO_SMOOTH -> AppLocaleManager.localized("Smooth", "Auto Mulus")
                                0 -> AppLocaleManager.localized("Root Pos", "Posisi Dasar")
                                1 -> AppLocaleManager.localized("1st Inv", "Inversi 1")
                                else -> AppLocaleManager.localized("2nd Inv", "Inversi 2")
                            }
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (pianoInversion != 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { pianoInversion = PianoVoicings.nextInversion(pianoInversion) },
                            ) {
                                Text(
                                    text = invLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { InstrumentAudioEngine.allNotesOff() },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeOff,
                            contentDescription = AppLocaleManager.localized("Stop sound", "Hentikan suara"),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                // Full remaining landscape canvas goes directly to the active instrument
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    if (instrument == ChordInstrument.PIANO) {
                        PlayablePianoKeyboard(
                            quickChords = chordPads,
                            keyContext = studioKey,
                            inversion = pianoInversion,
                            fillKeyboardHeight = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        PlayableGuitarBoard(
                            quickChords = chordPads,
                            keyContext = studioKey,
                            fillBoardHeight = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}
