/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.chords

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

/**
 * Pure hit-testing helpers for the multi-touch piano keyboard and 6-string guitar deck.
 */
object InstrumentTouchMath {
    /**
     * Resolves which MIDI key lies at canvas coordinate ([x], [y]) on a [width] x [height] piano.
     * Black keys take hit-test priority inside the top `62%` of the keyboard.
     */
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

    /**
     * Maps visual guitar string row index `0..5` (top high-e `5` to bottom low-E `0`)
     * from a Y coordinate on a [height]-tall string board.
     */
    fun hitTestGuitarString(y: Float, height: Float): Int? {
        if (height <= 0f || y < 0f || y > height) return null
        val visualRow = floor((y / height) * 6f).toInt().coerceIn(0, 5)
        return 5 - visualRow
    }

    fun visualRowToStringIndex(visualRow: Int): Int = (5 - visualRow).coerceIn(0, 5)
    fun stringIndexToVisualRow(stringIdx: Int): Int = (5 - stringIdx).coerceIn(0, 5)
}

/**
 * Multi-touch playable piano keyboard with sustain pedal, octave shifting, song/custom chord pads,
 * and glowing guide highlights for active song chords.
 */
@Composable
fun PlayablePianoKeyboard(
    activeChord: Chord? = null,
    activeChordLabel: String = "—",
    quickChords: List<Pair<Chord, String>> = emptyList(),
    keyContext: MusicalKey? = null,
    inversion: Int = 0,
    keyboardHeight: Dp = 152.dp,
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
    var baseOctave by remember { mutableIntStateOf(4) } // Octave 4: C4..B5 (14 white keys = fits RH guides)
    var sustainEnabled by remember { mutableStateOf(false) }

    val startMidi = remember(baseOctave) { (baseOctave + 1) * 12 } // C(baseOctave)
    val endMidi = remember(startMidi) { startMidi + 23 } // 2 full octaves (C..B + next C..B)

    val whiteMidis = remember(startMidi, endMidi) {
        (startMidi..endMidi).filter { !PianoVoicings.isBlackKey(it) }
    }

    val activePointers = remember { mutableStateMapOf<PointerId, Int>() }
    val pressedMidis = activePointers.values.toSet()

    // Guide keys for active song chord or tapped pad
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
    val surfaceBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = surfaceBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Controls row: Octave shift, Sustain, Live played notes indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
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
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                        Text(
                            text = "C$baseOctave–B${baseOctave + 1}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            ),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Text(
                            text = "›",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (baseOctave < 5) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .clickable(enabled = baseOctave < 5) { baseOctave = (baseOctave + 1).coerceAtMost(5) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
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
                            text = AppLocaleManager.localized("Sustain", "Sustain"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (sustainEnabled) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )

                val pressedSummary = remember(pressedMidis, preferFlat) {
                    if (pressedMidis.isEmpty()) {
                        guideChord?.let { c ->
                            "${AppLocaleManager.localized("Guide", "Panduan")}: ${c.format(keyContext)}"
                        } ?: AppLocaleManager.localized("Tap or slide keys", "Sentuh atau geser tuts")
                    } else {
                        pressedMidis.sorted().joinToString(" • ") { PianoVoicings.formatMidiNote(it, preferFlat) }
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
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quick Chord Companion Pads (tap to hear chord + light up key guide)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                resolvedQuickChords.forEach { (chordObj, label) ->
                    val isGuide = guideChord == chordObj || (activeChord != null && label == activeChordLabel)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isGuide) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isGuide) 1.5.dp else 1.dp,
                            color = if (isGuide) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                localSelectedPad = chordObj
                                InstrumentAudioEngine.playChordPreview(
                                    chord = chordObj,
                                    instrument = ChordInstrument.PIANO,
                                    pianoInversion = inversion,
                                )
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                color = if (isGuide) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Multi-touch playable piano canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(keyboardHeight)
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
                val corner = (whiteW * 0.16f).coerceIn(3f, 8f)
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
                        topLeft = Offset(left + 0.8f, if (isPressed) 2f else 0f),
                        size = Size((whiteW - 1.6f).coerceAtLeast(2f), whiteH - if (isPressed) 2f else 0f),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                    drawRoundRect(
                        color = if (isGuide && !isPressed) guideHighlight else whiteKeyBorder,
                        topLeft = Offset(left + 0.8f, if (isPressed) 2f else 0f),
                        size = Size((whiteW - 1.6f).coerceAtLeast(2f), whiteH - if (isPressed) 2f else 0f),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = if (isGuide && !isPressed) 2f else 1f),
                    )

                    if (isGuide && !isPressed) {
                        drawCircle(
                            color = guideHighlight,
                            radius = (whiteW * 0.17f).coerceIn(3f, 6f),
                            center = Offset(left + whiteW / 2f, whiteH * 0.77f),
                        )
                    }

                    val showLabel = NoteNames.normalizePitch(midi) == 0 || isPressed || isGuide
                    if (showLabel && whiteW >= 18f) {
                        textPaint.color = when {
                            isPressed -> pressedText.toArgb()
                            isGuide -> guideHighlight.toArgb()
                            else -> Color(0xFF6B7280).toArgb()
                        }
                        textPaint.textSize = (whiteW * 0.36f).coerceIn(9f, 20f)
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
                val blackW = whiteW * 0.62f
                val blackH = whiteH * 0.58f
                val blackCorner = (blackW * 0.22f).coerceIn(2f, 5f)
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
                        topLeft = Offset(bLeft, if (isPressed) 2f else 0f),
                        size = Size(blackW, blackH - if (isPressed) 2f else 0f),
                        cornerRadius = CornerRadius(blackCorner, blackCorner),
                    )
                    if (isPressed || isGuide) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.72f),
                            topLeft = Offset(bLeft, if (isPressed) 2f else 0f),
                            size = Size(blackW, blackH - if (isPressed) 2f else 0f),
                            cornerRadius = CornerRadius(blackCorner, blackCorner),
                            style = Stroke(width = 1.5f),
                        )
                    }
                    if ((isPressed || isGuide) && blackW >= 15f) {
                        textPaint.color = if (isPressed) pressedText.toArgb() else Color.White.toArgb()
                        textPaint.textSize = (blackW * 0.44f).coerceIn(8f, 16f)
                        drawContext.canvas.nativeCanvas.drawText(
                            NoteNames.noteName(m, preferFlat),
                            bLeft + blackW / 2f,
                            blackH * 0.82f,
                            textPaint,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive playable 6-string Guitar Board with:
 * - Song/practice chord pads
 * - Tappable fret cells (`0..5`) per string (`E2..E4`) to finger or pluck individual notes
 * - Interactive multi-touch 6-string strum/fingerpick deck with real-time vibrating strings
 * - Quick Down-strum, Up-strum, and Arpeggio fingerpick actions
 */
@Composable
fun PlayableGuitarBoard(
    activeChord: Chord? = null,
    activeChordLabel: String = "—",
    quickChords: List<Pair<Chord, String>> = emptyList(),
    keyContext: MusicalKey? = null,
    simplify: Boolean = false,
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

    // Track per-string vibration timestamp (nanos) for real-time string shake animation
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

    val stringLabels = remember { arrayOf("E", "A", "D", "G", "B", "e") }
    val pointerLastRow = remember { mutableMapOf<PointerId, Int>() }

    val surfaceBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val mutedColor = MaterialTheme.colorScheme.error
    val stringGold = Color(0xFFE0B46E)
    val stringSilver = Color(0xFFD6DCE6)
    val neckWood = Color(0xFF231D1A)
    val fretWire = Color(0xFF9CA3AF)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = surfaceBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // 1. Chord grip quick pads + Open/Reset
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (heldChord == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            heldChord = null
                            for (s in 0..5) heldFrets[s] = 0
                            baseFret = 1
                            triggerStrum(downStroke = true)
                        },
                ) {
                    Text(
                        text = AppLocaleManager.localized("Open", "Bebas"),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                resolvedQuickChords.forEach { (chordObj, label) ->
                    val selected = heldChord == chordObj || (activeChord != null && heldChord == activeChord && label == activeChordLabel)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) primaryColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 2. Quick strum/pick actions row + current fret position indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = primaryColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { triggerStrum(downStroke = true) },
                ) {
                    Text(
                        text = AppLocaleManager.localized("Strum ↓", "Genjreng ↓"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = onPrimaryColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { triggerStrum(downStroke = false) },
                ) {
                    Text(
                        text = AppLocaleManager.localized("Strum ↑", "Genjreng ↑"),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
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
                                .padding(horizontal = 8.dp, vertical = 4.dp),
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
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 3. Interactive Mini Fretboard (tap nut to toggle Open/Mute, tap any fret to toggle & pluck)
            val snapshotFrets = List(6) { heldFrets[it] }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(94.dp)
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
                                            val colW = w / 6f // Col 0 = Nut (Open/Mute), Col 1..5 = Fret baseFret..baseFret+4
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
                                                    triggerPluckVisual(stringIdx)
                                                } else {
                                                    InstrumentAudioEngine.muteGuitarString(stringIdx)
                                                }
                                            } else {
                                                val absFret = baseFret + col - 1
                                                val next = if (heldFrets[stringIdx] == absFret) 0 else absFret
                                                heldFrets[stringIdx] = next
                                                InstrumentAudioEngine.pluckGuitarString(stringIdx, next)
                                                triggerPluckVisual(stringIdx)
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

                // Nut background
                drawRect(
                    color = Color(0xFF141110),
                    topLeft = Offset.Zero,
                    size = Size(colW, h),
                )
                // Fret wires
                for (c in 1..5) {
                    val fx = c * colW
                    drawLine(
                        color = if (c == 1 && baseFret == 1) Color(0xFFF3EFEA) else fretWire,
                        start = Offset(fx, 0f),
                        end = Offset(fx, h),
                        strokeWidth = if (c == 1 && baseFret == 1) 4f else 2f,
                    )
                }

                // Inlay dots on frets 3, 5, 7, 9
                for (c in 1..5) {
                    val absFret = baseFret + c - 1
                    if (absFret in setOf(3, 5, 7, 9, 12)) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.14f),
                            radius = 5f,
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
                    val thickness = 1.4f + (5 - sIdx) * 0.42f

                    drawLine(
                        color = if (sIdx <= 2) stringGold.copy(alpha = 0.72f) else stringSilver.copy(alpha = 0.75f),
                        start = Offset(colW, sy),
                        end = Offset(w, sy),
                        strokeWidth = thickness,
                    )

                    // Left nut status: string name + o / ×
                    textPaint.textSize = (rowH * 0.55f).coerceIn(9f, 16f)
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
                            textPaint.color = Color.White.copy(alpha = 0.75f).toArgb()
                            drawContext.canvas.nativeCanvas.drawText(stringLabels[sIdx], colW * 0.5f, sy + textPaint.textSize * 0.35f, textPaint)
                        }
                    }

                    // Held fret dot
                    if (fret >= baseFret && fret <= baseFret + 4) {
                        val relCol = fret - baseFret + 1
                        val cx = (relCol + 0.5f) * colW
                        val dotR = (rowH * 0.38f).coerceIn(5f, 11f)
                        drawCircle(color = primaryColor, radius = dotR, center = Offset(cx, sy))
                        val midi = InstrumentAudioEngine.guitarStringFretToMidi(sIdx, fret)
                        if (midi != null && dotR >= 6.5f) {
                            textPaint.color = onPrimaryColor.toArgb()
                            textPaint.textSize = (dotR * 1.1f).coerceIn(7f, 12f)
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

            Spacer(modifier = Modifier.height(6.dp))

            // 4. Interactive 6-String Strum & Pick Zone (swipe vertically or tap strings)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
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
                                                // Fresh tap on string
                                                val f = heldFrets[curString]
                                                if (f >= 0) {
                                                    InstrumentAudioEngine.pluckGuitarString(curString, f, velocity = 0.88f)
                                                    triggerPluckVisual(curString)
                                                } else {
                                                    InstrumentAudioEngine.muteGuitarString(curString)
                                                }
                                            } else if (curString != prevString) {
                                                // Swiped across string(s): pluck every crossed string cleanly
                                                val step = if (curString > prevString) 1 else -1
                                                var s = prevString + step
                                                while (true) {
                                                    val f = heldFrets[s]
                                                    if (f >= 0) {
                                                        InstrumentAudioEngine.pluckGuitarString(s, f, velocity = 0.85f)
                                                        triggerPluckVisual(s)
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
                // Soundhole silhouette in center for guitar strumming context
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
                        (exp(-elapsedSec * 7.5) * sin(elapsedSec * 2.0 * PI * (18 + sIdx * 3))).toFloat() * 3.8f
                    } else 0f

                    val baseColor = when {
                        muted -> mutedColor.copy(alpha = 0.35f)
                        sIdx <= 2 -> stringGold
                        else -> stringSilver
                    }
                    val strokeW = 1.6f + (5 - sIdx) * 0.45f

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
                    color = android.graphics.Color.argb(120, 255, 255, 255)
                    textSize = (h * 0.14f).coerceIn(11f, 18f)
                    textAlign = android.graphics.Paint.Align.RIGHT
                }
                drawContext.canvas.nativeCanvas.drawText(
                    AppLocaleManager.localized("Swipe to strum • Tap to pick", "Gesek untuk genjreng • Ketuk senar"),
                    w - 12f,
                    h - 8f,
                    hintPaint,
                )
            }
        }
    }
}

/**
 * Standalone full-screen Interactive Piano & Guitar Studio dialog accessible from Quick Tools
 * so users can play instruments anytime without even needing an active song or lyrics.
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
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = AppLocaleManager.localized("Close", "Tutup"),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AppLocaleManager.localized("Piano & Guitar Studio", "Studio Piano & Gitar"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = AppLocaleManager.localized(
                                "Play interactive piano keys and guitar strings live",
                                "Mainkan tuts piano & senar gitar secara langsung",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { InstrumentAudioEngine.allNotesOff() }) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeOff,
                            contentDescription = AppLocaleManager.localized("Stop sound", "Hentikan suara"),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Instrument switcher + Transpose + Piano inversion
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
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

                        // Key / Transpose pill
                        Surface(
                            shape = RoundedCornerShape(10.dp),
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
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                                Text(
                                    text = "${AppLocaleManager.localized("Key", "Nada")} ${studioKey.format()}",
                                    style = MaterialTheme.typography.labelMedium.copy(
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
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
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
                            FilterChip(
                                selected = pianoInversion != 0,
                                onClick = { pianoInversion = PianoVoicings.nextInversion(pianoInversion) },
                                label = { Text(invLabel, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    // Active Studio Tip Banner
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (instrument == ChordInstrument.PIANO) {
                                    AppLocaleManager.localized(
                                        "Tap chord pads for harmony or play multi-touch melodies directly on the keys.",
                                        "Ketuk tombol chord di atas tuts atau mainkan nada langsung dengan multi-sentuh.",
                                    )
                                } else {
                                    AppLocaleManager.localized(
                                        "Pick a chord or fret custom notes, then swipe vertically across the 6 strings to strum.",
                                        "Pilih chord atau sentuh fret di leher gitar, lalu gesek 6 senar di bawah untuk menggenjreng.",
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (instrument == ChordInstrument.PIANO) {
                        PlayablePianoKeyboard(
                            quickChords = chordPads,
                            keyContext = studioKey,
                            inversion = pianoInversion,
                            keyboardHeight = 230.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        PlayableGuitarBoard(
                            quickChords = chordPads,
                            keyContext = studioKey,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
