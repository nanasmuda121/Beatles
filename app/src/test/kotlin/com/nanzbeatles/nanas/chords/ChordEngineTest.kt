/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.chords

import com.nanzbeatles.nanas.lyrics.LyricsEntry
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

class ChordEngineTest {

    private fun synthChordProgression(
        sampleRate: Double = 11025.0,
        chordsMidi: List<Pair<IntArray, Double>>,
    ): FloatArray {
        val totalSamples = chordsMidi.sumOf { (_, sec) -> (sec * sampleRate).toInt() }
        val out = FloatArray(totalSamples)
        var cursor = 0
        for ((midis, sec) in chordsMidi) {
            val len = (sec * sampleRate).toInt()
            for (n in 0 until len) {
                val t = n / sampleRate
                var sample = 0.0
                for (m in midis) {
                    val freq = 440.0 * 2.0.pow((m - 69) / 12.0)
                    // Fundamental + light 2nd and 3rd harmonics to match real instruments
                    sample += 0.65 * sin(2.0 * PI * freq * t) +
                        0.25 * sin(2.0 * PI * freq * 2.0 * t) +
                        0.12 * sin(2.0 * PI * freq * 3.0 * t)
                }
                out[cursor + n] = (sample / midis.size).toFloat()
            }
            cursor += len
        }
        return out
    }

    @Test
    fun dspEngine_detectsProgressionChordsAndKey() = runBlocking {
        // C major (C3 E3 G3) -> Am (A2 E3 C4) -> F (F2 C3 A3) -> G (G2 D3 B3)
        val sr = 11025.0
        val samples = synthChordProgression(
            sampleRate = sr,
            chordsMidi = listOf(
                intArrayOf(48, 52, 55) to 2.5,
                intArrayOf(45, 52, 60) to 2.5,
                intArrayOf(41, 48, 57) to 2.5,
                intArrayOf(43, 50, 59) to 2.5,
            ),
        )

        val analysis = ChordAnalysisEngine.analyzeSamples(
            samples = samples,
            sampleRate = sr,
            durationMs = 10_000L,
        )

        val detectedRoots = analysis.segments.mapNotNull { it.chord }.map { it.normalizedRoot to it.quality }
        assertTrue("Expected C Major in $detectedRoots", (0 to ChordQuality.MAJ) in detectedRoots)
        assertTrue("Expected A Minor in $detectedRoots", (9 to ChordQuality.MIN) in detectedRoots)
        assertTrue("Expected F Major in $detectedRoots", (5 to ChordQuality.MAJ) in detectedRoots)
        assertTrue("Expected G Major in $detectedRoots", (7 to ChordQuality.MAJ) in detectedRoots)
        assertEquals(MusicalKey(0, false), analysis.key)
    }

    @Test
    fun enharmonicSpelling_followsCircleOfFifths() {
        val fMaj = MusicalKey(5, false) // Bb flat key
        assertEquals("Bb", Chord(10, ChordQuality.MAJ).format(fMaj))
        val dMin = MusicalKey(2, true) // relative major F -> uses flats
        assertEquals("Bb", Chord(10, ChordQuality.MAJ).format(dMin))

        val gMaj = MusicalKey(7, false) // F# sharp key
        assertEquals("F#m", Chord(6, ChordQuality.MIN).format(gMaj))
    }

    @Test
    fun capoOptimizer_recommendsFriendlyOpenGuitarCapo() {
        // Song in Ab Major -> Ab, Fm, Db, Eb -> Capo 1 gives G, Em, C, D!
        val segments = listOf(
            ChordSegment(0L, 4000L, Chord(8, ChordQuality.MAJ)),
            ChordSegment(4000L, 8000L, Chord(5, ChordQuality.MIN)),
            ChordSegment(8000L, 12000L, Chord(1, ChordQuality.MAJ)),
            ChordSegment(12000L, 16000L, Chord(3, ChordQuality.MAJ)),
        )
        val rec = CapoOptimizer.recommendBestCapo(segments, simplify = true)
        assertEquals("Capo 1 turns Ab/Fm/Db/Eb into open G/Em/C/D", 1, rec.capo)
    }

    @Test
    fun guitarVoicings_returnsOpenAndBarreShapes() {
        val cMaj = GuitarVoicings.voicingFor(Chord(0, ChordQuality.MAJ))
        assertNotNull(cMaj)
        assertEquals(listOf(-1, 3, 2, 0, 1, 0), cMaj!!.frets.toList())

        val fSharp = GuitarVoicings.voicingFor(Chord(6, ChordQuality.MAJ))
        assertNotNull(fSharp)
        assertEquals("F# uses E-shape barre at fret 2", 2, fSharp!!.barreFret)
    }

    @Test
    fun chordLyricsAligner_alignsSyncedLyricsAndInsertsIntro() {
        val entries = listOf(
            LyricsEntry(time = 5000L, text = "First lyric line"),
            LyricsEntry(time = 10000L, text = "Second lyric line"),
        )
        val chords = listOf(
            DisplayChord(0L, 5000L, Chord(0, ChordQuality.MAJ), Chord(0, ChordQuality.MAJ)),
            DisplayChord(5000L, 8000L, Chord(9, ChordQuality.MIN), Chord(9, ChordQuality.MIN)),
            DisplayChord(8000L, 10000L, Chord(5, ChordQuality.MAJ), Chord(5, ChordQuality.MAJ)),
            DisplayChord(10000L, 15000L, Chord(7, ChordQuality.MAJ), Chord(7, ChordQuality.MAJ)),
        )

        val aligned = ChordLyricsAligner.align(
            rawLyrics = "[00:05.00]First lyric line\n[00:10.00]Second lyric line",
            parsedEntries = entries,
            displayChords = chords,
            displayKey = MusicalKey(0, false),
            simplify = false,
            durationMs = 15_000L,
        )

        assertEquals(LyricsChordAlignmentMode.SYNCED_LYRICS, aligned.mode)
        assertEquals(3, aligned.lines.size)
        assertTrue(aligned.lines[0].isInstrumental)
        assertEquals(listOf("C"), aligned.lines[0].chords.map { it.label })
        assertEquals(listOf("Am", "F"), aligned.lines[1].chords.map { it.label })
        assertEquals(listOf("G"), aligned.lines[2].chords.map { it.label })
    }

    @Test
    fun jsonRoundtrip_preservesAnalysisAndUserSettings() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val analysis = ChordAnalysis(
            durationMs = 123456L,
            key = MusicalKey(7, false),
            tuningCents = -6,
            bpm = 118.5,
            segments = listOf(ChordSegment(0L, 2000L, Chord(7, ChordQuality.DOM7))),
        )
        val decoded = json.decodeFromString<ChordAnalysis>(json.encodeToString(analysis))
        assertEquals(analysis, decoded)
    }
}
