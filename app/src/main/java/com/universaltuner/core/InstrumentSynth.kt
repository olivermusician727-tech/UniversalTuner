package com.universaltuner.core

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

enum class TimbreKind { PLUCKED, BOWED, HARMONIC }

/**
 * Describes how an instrument should sound.
 * @param sustain plucked: approximate T60 (seconds to decay by 60 dB) for a note around 220 Hz.
 * @param brightness plucked: 0..1, how bright the initial noise burst is.
 * @param pick plucked: pick/pluck position along the string (0..0.5), shapes the attack colour.
 * @param cutoffMult bowed: low-pass cutoff as a multiple of the note frequency.
 */
data class Timbre(
    val kind: TimbreKind,
    val sustain: Double = 3.0,
    val brightness: Double = 0.5,
    val pick: Double = 0.18,
    val cutoffMult: Double = 6.0,
)

private val PLUCKED_PRESETS: List<Pair<String, Timbre>> = listOf(
    "guitar" to Timbre(TimbreKind.PLUCKED, sustain = 4.5, brightness = 0.50, pick = 0.16),
    "bass" to Timbre(TimbreKind.PLUCKED, sustain = 6.0, brightness = 0.35, pick = 0.22),
    "ukulele" to Timbre(TimbreKind.PLUCKED, sustain = 1.8, brightness = 0.45, pick = 0.15),
    "banjo" to Timbre(TimbreKind.PLUCKED, sustain = 1.3, brightness = 0.90, pick = 0.12),
    "mandolin" to Timbre(TimbreKind.PLUCKED, sustain = 1.6, brightness = 0.80, pick = 0.15),
    "mandola" to Timbre(TimbreKind.PLUCKED, sustain = 1.6, brightness = 0.80, pick = 0.15),
    "mandocello" to Timbre(TimbreKind.PLUCKED, sustain = 2.0, brightness = 0.70, pick = 0.15),
    "bouzouki" to Timbre(TimbreKind.PLUCKED, sustain = 1.8, brightness = 0.75, pick = 0.15),
    "oud" to Timbre(TimbreKind.PLUCKED, sustain = 2.2, brightness = 0.55, pick = 0.17),
    "tar" to Timbre(TimbreKind.PLUCKED, sustain = 2.2, brightness = 0.65, pick = 0.15),
    "setar" to Timbre(TimbreKind.PLUCKED, sustain = 2.0, brightness = 0.60, pick = 0.15),
    "sitar" to Timbre(TimbreKind.PLUCKED, sustain = 3.0, brightness = 0.85, pick = 0.12),
    "pipa" to Timbre(TimbreKind.PLUCKED, sustain = 1.8, brightness = 0.70, pick = 0.14),
    "charango" to Timbre(TimbreKind.PLUCKED, sustain = 1.4, brightness = 0.70, pick = 0.14),
    "balalaika" to Timbre(TimbreKind.PLUCKED, sustain = 1.5, brightness = 0.70, pick = 0.14),
    "cavaquinho" to Timbre(TimbreKind.PLUCKED, sustain = 1.3, brightness = 0.70, pick = 0.14),
    "cuatro" to Timbre(TimbreKind.PLUCKED, sustain = 1.8, brightness = 0.50, pick = 0.15),
    "dulcimer" to Timbre(TimbreKind.PLUCKED, sustain = 2.5, brightness = 0.60, pick = 0.15),
    "phin" to Timbre(TimbreKind.PLUCKED, sustain = 1.8, brightness = 0.60, pick = 0.15),
    "seung" to Timbre(TimbreKind.PLUCKED, sustain = 1.8, brightness = 0.60, pick = 0.15),
    "jakhe" to Timbre(TimbreKind.PLUCKED, sustain = 2.5, brightness = 0.50, pick = 0.15),
    "harp" to Timbre(TimbreKind.PLUCKED, sustain = 4.0, brightness = 0.50, pick = 0.20),
)

private val BOWED_PRESETS: List<Pair<String, Timbre>> = listOf(
    "violin" to Timbre(TimbreKind.BOWED, cutoffMult = 8.0),
    "viola" to Timbre(TimbreKind.BOWED, cutoffMult = 7.0),
    "cello" to Timbre(TimbreKind.BOWED, cutoffMult = 6.0),
    "double bass" to Timbre(TimbreKind.BOWED, cutoffMult = 5.0),
    "kamancheh" to Timbre(TimbreKind.BOWED, cutoffMult = 7.0),
    "erhu" to Timbre(TimbreKind.BOWED, cutoffMult = 7.0),
    "saw " to Timbre(TimbreKind.BOWED, cutoffMult = 7.0),
)

private val DEFAULT_TIMBRE = Timbre(TimbreKind.HARMONIC)

/** Picks the timbre for an instrument name (matched case-insensitively by keyword). Unknown instruments get a soft harmonic tone. */
fun timbreFor(instrument: String): Timbre {
    val n = instrument.lowercase()
    BOWED_PRESETS.firstOrNull { n.contains(it.first) }?.let { return it.second }
    PLUCKED_PRESETS.firstOrNull { n.contains(it.first) }?.let { return it.second }
    return DEFAULT_TIMBRE
}

/**
 * Small offline instrument synthesizer. No samples, no libraries:
 * Karplus-Strong for plucked strings, filtered additive sawtooth for bowed strings, soft harmonics otherwise.
 * Every note has a short fade-in and fade-out, so there are no clicks.
 */
object InstrumentSynth {
    private const val TABLE_SIZE = 4096
    private const val TWO_PI = 2.0 * PI

    fun render(timbre: Timbre, freq: Double, sampleRate: Int, seconds: Double, volume: Double): ShortArray {
        val frames = max(1, (sampleRate * seconds).toInt())
        val raw = when (timbre.kind) {
            TimbreKind.PLUCKED -> pluck(timbre, freq, sampleRate, frames)
            TimbreKind.BOWED -> bowed(timbre, freq, sampleRate, frames)
            TimbreKind.HARMONIC -> harmonic(freq, sampleRate, frames)
        }
        return finish(raw, volume)
    }

    // ---- plucked: Karplus-Strong with a fractional-delay allpass so the pitch is exact ------

    private fun pluck(t: Timbre, freq: Double, sr: Int, frames: Int): DoubleArray {
        val period = sr / freq
        // Loop delay = n (buffer) + 0.5 (two-point average) + frac (allpass tuning).
        val total = period - 0.5
        val n = max(2, floor(total - 0.1).toInt())
        val frac = total - n
        val a = (1.0 - frac) / (1.0 + frac)

        // Excitation: noise burst, pluck-position comb, then a one-pole low-pass (brightness).
        val rnd = java.util.Random(freq.toBits())
        val noise = DoubleArray(n) { rnd.nextDouble() * 2.0 - 1.0 }
        val k = (t.pick * n).roundToInt().coerceIn(1, n - 1)
        val delay = DoubleArray(n) { i -> noise[i] - noise[(i - k + n) % n] }
        val b = t.brightness.coerceIn(0.05, 1.0)
        var y = 0.0
        for (i in 0 until n) {
            y += b * (delay[i] - y)
            delay[i] = y
        }
        val mean = delay.average()
        for (i in 0 until n) delay[i] -= mean

        // Per-pass loop gain from a target T60; low notes ring longer than high notes.
        val t60 = t.sustain * (220.0 / freq).pow(0.35).coerceIn(0.4, 2.0)
        val g = 10.0.pow(-3.0 / (freq * t60))

        val out = DoubleArray(frames)
        var idx = 0
        var prev = 0.0
        var apX = 0.0
        var apY = 0.0
        for (i in 0 until frames) {
            val s = delay[idx]
            out[i] = s
            val lp = g * 0.5 * (s + prev)
            prev = s
            val ap = a * lp + apX - a * apY
            apX = lp
            apY = ap
            delay[idx] = ap
            idx++
            if (idx == n) idx = 0
        }
        normalize(out)
        return out
    }

    // ---- bowed: sawtooth (1/k harmonics) + one-pole low-pass + soft attack/release ----------

    private fun bowed(t: Timbre, freq: Double, sr: Int, frames: Int): DoubleArray {
        val maxH = max(1, min(48, (sr * 0.45 / freq).toInt()))
        val amps = DoubleArray(maxH) { 1.0 / (it + 1) }
        val out = additive(freq, sr, frames, amps)

        // Gentle low-pass: warmer for lower notes and for cello/bass.
        val fc = min(freq * t.cutoffMult, sr * 0.45)
        val c = 1.0 - exp(-TWO_PI * fc / sr)
        var lp = 0.0
        for (i in out.indices) {
            lp += c * (out[i] - lp)
            out[i] = lp
        }
        normalize(out)

        val attack = (sr * 0.07).toInt()
        val release = min((sr * 0.09).toInt(), frames / 3)
        for (i in out.indices) {
            val up = if (i < attack) smooth(i.toDouble() / attack) else 1.0
            val down = if (i >= frames - release) smooth((frames - 1 - i).toDouble() / release) else 1.0
            out[i] *= up * down
        }
        return out
    }

    // ---- other instruments: fundamental + softly weighted overtones --------------------------

    private val HARMONIC_AMPS = doubleArrayOf(1.0, 0.45, 0.25, 0.14, 0.08, 0.05)

    private fun harmonic(freq: Double, sr: Int, frames: Int): DoubleArray {
        val count = max(1, min(HARMONIC_AMPS.size, (sr * 0.45 / freq).toInt()))
        val out = additive(freq, sr, frames, HARMONIC_AMPS.copyOf(count))
        normalize(out)

        val attack = (sr * 0.025).toInt()
        val release = min((sr * 0.06).toInt(), frames / 3)
        for (i in out.indices) {
            val time = i.toDouble() / sr
            val up = if (i < attack) smooth(i.toDouble() / attack) else 1.0
            val decay = 0.78 + 0.22 * exp(-time / 0.25) // settles from full level to a steady 78%
            val down = if (i >= frames - release) smooth((frames - 1 - i).toDouble() / release) else 1.0
            out[i] *= up * decay * down
        }
        return out
    }

    // ---- helpers -----------------------------------------------------------------------------

    /** Wavetable additive oscillator: exact frequency via a phase accumulator + linear interpolation. */
    private fun additive(freq: Double, sr: Int, frames: Int, amps: DoubleArray): DoubleArray {
        val table = DoubleArray(TABLE_SIZE + 1)
        for (k in amps.indices) {
            val h = (k + 1).toDouble()
            for (i in 0 until TABLE_SIZE) table[i] += amps[k] * sin(TWO_PI * h * i / TABLE_SIZE)
        }
        table[TABLE_SIZE] = table[0]
        normalize(table)

        val inc = TABLE_SIZE * freq / sr
        var phase = 0.0
        val out = DoubleArray(frames)
        for (i in 0 until frames) {
            val i0 = phase.toInt()
            val f = phase - i0
            out[i] = table[i0] + (table[i0 + 1] - table[i0]) * f
            phase += inc
            if (phase >= TABLE_SIZE) phase -= TABLE_SIZE
        }
        return out
    }

    private fun smooth(x: Double): Double {
        val v = x.coerceIn(0.0, 1.0)
        return v * v * (3.0 - 2.0 * v)
    }

    private fun normalize(a: DoubleArray) {
        var peak = 0.0
        for (v in a) if (kotlin.math.abs(v) > peak) peak = kotlin.math.abs(v)
        if (peak > 1e-12) for (i in a.indices) a[i] /= peak
    }

    /** Scale to the requested volume and apply short fade-in/fade-out so playback never clicks. */
    private fun finish(a: DoubleArray, volume: Double): ShortArray {
        val frames = a.size
        val fadeIn = min(max(1, frames / 50), 160)   // ~3 ms at 44.1 kHz
        val fadeOut = min(max(1, frames / 4), 880)    // ~20 ms
        val out = ShortArray(frames)
        for (i in 0 until frames) {
            val gain = when {
                i < fadeIn -> i.toDouble() / fadeIn
                i >= frames - fadeOut -> max(0, frames - i - 1).toDouble() / fadeOut
                else -> 1.0
            }
            out[i] = (a[i] * volume * gain).coerceIn(-1.0, 1.0).times(32767.0).toInt().toShort()
        }
        return out
    }
}
