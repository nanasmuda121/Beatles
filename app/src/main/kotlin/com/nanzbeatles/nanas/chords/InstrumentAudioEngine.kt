/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.chords

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Low-latency on-device polyphonic AudioTrack synthesizer for interactive Piano and Guitar playback.
 *
 * Uses zero-allocation fixed voice pools:
 * - Piano: 4-partial Chebyshev harmonic synthesis with hammer attack & sustain/damper envelopes.
 * - Guitar: Karplus-Strong physical plucked-string delay-line modeling per 6-string fretboard.
 */
object InstrumentAudioEngine {
    const val SAMPLE_RATE = 44_100
    private const val CHUNK_SAMPLES = 256
    private const val MAX_VOICES = 24
    private const val KS_BUFFER_SIZE = 1024

    /** Standard E2-A2-D3-G3-B3-E4 open guitar MIDI notes indexed from low string 0 to high string 5. */
    val GUITAR_OPEN_MIDI = intArrayOf(40, 45, 50, 55, 59, 64)

    fun midiToFrequencyHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    fun guitarStringFretToMidi(stringIndex: Int, fret: Int): Int? {
        if (stringIndex !in GUITAR_OPEN_MIDI.indices || fret < 0) return null
        return GUITAR_OPEN_MIDI[stringIndex] + fret
    }

    private enum class VoiceKind { PIANO, GUITAR }

    private class SynthVoice {
        var active = false
        var kind = VoiceKind.PIANO
        var midi = 60
        var guitarString = -1
        var delaySamples = 0
        var ageSamples = 0
        var held = false
        var releaseStartSample = -1
        var amplitude = 0.35f

        // Piano oscillator phase
        var phase = 0.0
        var phaseInc = 0.0
        var brightDecay = 3.5

        // Guitar Karplus-Strong state
        val ksBuffer = FloatArray(KS_BUFFER_SIZE)
        var ksLength = 200
        var ksReadIdx = 0
        var ksFeedback = 0.996f
        var ksFastDamp = false

        fun resetCommon(kind: VoiceKind, midi: Int, delaySamples: Int, amp: Float) {
            this.active = true
            this.kind = kind
            this.midi = midi
            this.delaySamples = max(0, delaySamples)
            this.ageSamples = 0
            this.held = kind == VoiceKind.PIANO
            this.releaseStartSample = -1
            this.amplitude = amp
            this.ksFastDamp = false
        }
    }

    private val lock = Any()
    private val voices = Array(MAX_VOICES) { SynthVoice() }
    private var retainCount = 0
    @Volatile
    private var running = false
    @Volatile
    private var sustainPedal = false
    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var rngState = 0x5A17C0DE

    private fun nextRandBipolar(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return ((x ushr 16) / 32768f) - 1f
    }

    fun retain() {
        synchronized(lock) {
            retainCount++
            if (retainCount == 1) startAudioLoopLocked()
        }
    }

    fun release() {
        val threadToJoin: Thread?
        synchronized(lock) {
            retainCount = (retainCount - 1).coerceAtLeast(0)
            if (retainCount > 0) return
            running = false
            threadToJoin = audioThread
            audioThread = null
            sustainPedal = false
            for (v in voices) v.active = false
        }
        try {
            threadToJoin?.join(250L)
        } catch (_: InterruptedException) {
        }
        synchronized(lock) {
            runCatching { audioTrack?.pause() }
            runCatching { audioTrack?.flush() }
            runCatching { audioTrack?.release() }
            audioTrack = null
        }
    }

    fun setSustain(enabled: Boolean) {
        synchronized(lock) {
            sustainPedal = enabled
            if (!enabled) {
                for (v in voices) {
                    if (v.active && v.kind == VoiceKind.PIANO && !v.held && v.releaseStartSample < 0) {
                        v.releaseStartSample = v.ageSamples
                    }
                }
            }
        }
    }

    fun allNotesOff() {
        synchronized(lock) {
            for (v in voices) {
                if (v.active) {
                    v.held = false
                    if (v.releaseStartSample < 0) v.releaseStartSample = v.ageSamples
                    v.ksFastDamp = true
                }
            }
        }
    }

    fun noteOnPiano(midi: Int, velocity: Float = 0.78f, delayMs: Int = 0, held: Boolean = true) {
        val clampedMidi = midi.coerceIn(24, 108)
        val freq = midiToFrequencyHz(clampedMidi)
        val delaySamples = ((delayMs.coerceAtLeast(0) / 1000.0) * SAMPLE_RATE).roundToInt()
        synchronized(lock) {
            if (!running) startAudioLoopLocked()
            // Gently damp any ringing copy of the same piano key to avoid muddy phase phasing
            for (v in voices) {
                if (v.active && v.kind == VoiceKind.PIANO && v.midi == clampedMidi && v.releaseStartSample < 0) {
                    v.held = false
                    v.releaseStartSample = v.ageSamples
                }
            }
            val slot = allocateVoiceLocked()
            slot.resetCommon(VoiceKind.PIANO, clampedMidi, delaySamples, velocity.coerceIn(0.15f, 1.0f))
            slot.held = held
            slot.guitarString = -1
            slot.phase = 0.0
            slot.phaseInc = 2.0 * PI * freq / SAMPLE_RATE
            slot.brightDecay = 2.6 + (freq / 380.0).coerceAtMost(6.5)
        }
    }

    fun noteOffPiano(midi: Int) {
        synchronized(lock) {
            for (v in voices) {
                if (v.active && v.kind == VoiceKind.PIANO && v.midi == midi && v.held) {
                    v.held = false
                    if (!sustainPedal && v.releaseStartSample < 0) {
                        v.releaseStartSample = v.ageSamples
                    }
                }
            }
        }
    }

    fun pluckGuitarString(stringIndex: Int, fret: Int, velocity: Float = 0.85f, delayMs: Int = 0) {
        val midi = guitarStringFretToMidi(stringIndex, fret) ?: return
        val freq = midiToFrequencyHz(midi)
        val period = (SAMPLE_RATE / freq).roundToInt().coerceIn(24, KS_BUFFER_SIZE - 1)
        val delaySamples = ((delayMs.coerceAtLeast(0) / 1000.0) * SAMPLE_RATE).roundToInt()

        synchronized(lock) {
            if (!running) startAudioLoopLocked()
            // Re-plucking the same physical string damps its prior vibration like a real guitar
            for (v in voices) {
                if (v.active && v.kind == VoiceKind.GUITAR && v.guitarString == stringIndex) {
                    v.ksFastDamp = true
                }
            }
            val slot = allocateVoiceLocked()
            slot.resetCommon(VoiceKind.GUITAR, midi, delaySamples, velocity.coerceIn(0.2f, 1.0f))
            slot.guitarString = stringIndex
            slot.ksLength = period
            slot.ksReadIdx = 0
            // Slight body-warmth damping scaling by register
            slot.ksFeedback = (0.9968f - (midi - 40).coerceAtLeast(0) * 0.00012f).coerceIn(0.988f, 0.9972f)

            // Seed delay buffer with low-pass warm pluck transient + slight fundamental body tone
            var prevNoise = 0f
            val invPeriod = 1f / period.toFloat()
            for (i in 0 until period) {
                val raw = nextRandBipolar()
                prevNoise = prevNoise * 0.58f + raw * 0.42f
                val body = sin(2.0 * PI * i * invPeriod).toFloat() * 0.25f
                slot.ksBuffer[i] = (prevNoise * 0.80f + body).coerceIn(-1f, 1f)
            }
        }
    }

    fun muteGuitarString(stringIndex: Int) {
        if (stringIndex !in 0..5) return
        synchronized(lock) {
            for (v in voices) {
                if (v.active && v.kind == VoiceKind.GUITAR && v.guitarString == stringIndex) {
                    v.ksFastDamp = true
                }
            }
        }
    }

    fun strumGuitar(frets: IntArray, downStroke: Boolean = true, stepDelayMs: Int = 18) {
        if (frets.size != 6) return
        val order = if (downStroke) 0..5 else 5 downTo 0
        var delay = 0
        for (stringIdx in order) {
            val fret = frets[stringIdx]
            if (fret >= 0) {
                pluckGuitarString(stringIdx, fret, velocity = if (downStroke) 0.78f else 0.72f, delayMs = delay)
                delay += stepDelayMs
            } else {
                muteGuitarString(stringIdx)
            }
        }
    }

    fun playGuitarArpeggio(frets: IntArray, stepDelayMs: Int = 125) {
        if (frets.size != 6) return
        val bassString = (0..2).firstOrNull { frets[it] >= 0 } ?: (0..5).firstOrNull { frets[it] >= 0 } ?: return
        val pattern = listOf(bassString, 3, 4, 5, 4, 3).filter { frets[it] >= 0 }
        pattern.forEachIndexed { idx, sIdx ->
            pluckGuitarString(sIdx, frets[sIdx], velocity = 0.75f, delayMs = idx * stepDelayMs)
        }
    }

    fun playChordPreview(chord: Chord, instrument: ChordInstrument, pianoInversion: Int = 0) {
        when (instrument) {
            ChordInstrument.PIANO -> {
                val voicing = PianoVoicings.voicingFor(chord, inversion = pianoInversion) ?: return
                noteOnPiano(voicing.leftHandBassMidi, velocity = 0.72f, delayMs = 0, held = false)
                voicing.rightHandMidis.forEachIndexed { idx, midi ->
                    noteOnPiano(midi, velocity = 0.68f, delayMs = 14 + idx * 14, held = false)
                }
            }
            ChordInstrument.GUITAR -> {
                val voicing = GuitarVoicings.voicingFor(chord) ?: return
                strumGuitar(voicing.frets, downStroke = true, stepDelayMs = 18)
            }
        }
    }

    private fun allocateVoiceLocked(): SynthVoice {
        for (v in voices) {
            if (!v.active) return v
        }
        // Voice stealing: pick oldest releasing voice or oldest overall voice
        var oldest = voices[0]
        var bestScore = -1
        for (v in voices) {
            val score = v.ageSamples + if (v.releaseStartSample >= 0 || v.ksFastDamp) 100_000 else 0
            if (score > bestScore) {
                bestScore = score
                oldest = v
            }
        }
        return oldest
    }

    private fun startAudioLoopLocked() {
        if (running) return
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(CHUNK_SAMPLES * 4)
        val bufBytes = max(minBuf, 2048)

        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(bufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }

        val track = runCatching { builder.build() }.getOrNull() ?: return
        runCatching { track.play() }.onFailure {
            runCatching { track.release() }
            return
        }
        audioTrack = track
        running = true

        val t = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val mix = FloatArray(CHUNK_SAMPLES)
            val pcm = ShortArray(CHUNK_SAMPLES)

            while (running) {
                mix.fill(0f)
                var hasAnyActive = false

                synchronized(lock) {
                    for (v in voices) {
                        if (!v.active) continue
                        hasAnyActive = true
                        when (v.kind) {
                            VoiceKind.PIANO -> renderPianoVoice(v, mix)
                            VoiceKind.GUITAR -> renderGuitarVoice(v, mix)
                        }
                    }
                }

                if (!hasAnyActive) {
                    pcm.fill(0)
                } else {
                    for (i in 0 until CHUNK_SAMPLES) {
                        val limited = tanh((mix[i] * 0.42f).toDouble()).toFloat()
                        pcm[i] = (limited * 30_000f).roundToInt().coerceIn(-32767, 32767).toShort()
                    }
                }

                val written = runCatching { track.write(pcm, 0, CHUNK_SAMPLES) }.getOrDefault(-1)
                if (written < 0) break
            }
        }, "BeatlesInstrumentAudio").apply {
            isDaemon = true
            start()
        }
        audioThread = t
    }

    private fun renderPianoVoice(v: SynthVoice, out: FloatArray) {
        val sampleRateD = SAMPLE_RATE.toDouble()
        for (i in 0 until CHUNK_SAMPLES) {
            if (v.delaySamples > 0) {
                v.delaySamples--
                continue
            }
            val t = v.ageSamples / sampleRateD
            val attack = min(1.0, t / 0.0045)
            val sustainEnv = exp(-t * 1.15)
            val damperEnv = if (!v.held && v.releaseStartSample >= 0) {
                val relT = (v.ageSamples - v.releaseStartSample).coerceAtLeast(0) / sampleRateD
                exp(-relT / 0.085)
            } else if (!v.held && !sustainPedal) {
                // Preview / released without sustainPedal
                if (t > 0.65) exp(-(t - 0.65) / 0.25) else 1.0
            } else {
                1.0
            }

            val env = attack * sustainEnv * damperEnv
            if (env < 0.0008 && t > 0.05) {
                v.active = false
                return
            }

            // Single sin/cos + Chebyshev recursion for 4 acoustic-like piano harmonics
            val s1 = sin(v.phase)
            val c1 = cos(v.phase)
            val s2 = 2.0 * s1 * c1
            val c2 = 2.0 * c1 * c1 - 1.0
            val s3 = s1 * (2.0 * c2 + 1.0)
            val s4 = 2.0 * s2 * c2

            val bright = exp(-t * v.brightDecay)
            val wave = s1 + 0.44 * bright * s2 + 0.20 * bright * s3 + 0.09 * bright * bright * s4
            out[i] += (wave * env * v.amplitude * 0.52).toFloat()

            v.phase += v.phaseInc
            if (v.phase > 2.0 * PI) v.phase -= 2.0 * PI
            v.ageSamples++
        }
    }

    private fun renderGuitarVoice(v: SynthVoice, out: FloatArray) {
        val len = v.ksLength
        if (len <= 1) {
            v.active = false
            return
        }
        val buf = v.ksBuffer
        var idx = v.ksReadIdx
        val baseFb = if (v.ksFastDamp) 0.965f else v.ksFeedback

        for (i in 0 until CHUNK_SAMPLES) {
            if (v.delaySamples > 0) {
                v.delaySamples--
                continue
            }
            val prevIdx = if (idx == 0) len - 1 else idx - 1
            val sample = buf[idx]
            val nextVal = 0.5f * (sample + buf[prevIdx]) * baseFb
            buf[idx] = nextVal

            val t = v.ageSamples / SAMPLE_RATE.toFloat()
            val attack = min(1f, t / 0.002f)
            out[i] += sample * attack * v.amplitude * 0.92f

            idx++
            if (idx >= len) idx = 0
            v.ageSamples++

            if (v.ageSamples > SAMPLE_RATE * 5 || (v.ksFastDamp && kotlin.math.abs(sample) < 0.0005f && v.ageSamples > 512)) {
                v.ksReadIdx = idx
                v.active = false
                return
            }
        }
        v.ksReadIdx = idx
    }
}
