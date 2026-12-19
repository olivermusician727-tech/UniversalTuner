package com.universaltuner.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

const val IN_TUNE_CENTS_TOLERANCE = 5.0

enum class Direction { IN_TUNE, SHARP, FLAT }

data class TuningResult(
    val cents: Double,
    val percent: Double,
    val direction: Direction,
    val detectedFreq: Double,
    val targetFreq: Double,
    val noteName: String?,
    val message: String,
)

private fun log2(v: Double): Double = ln(v) / ln(2.0)

/** Positive = sharp, negative = flat. */
fun freqToCents(detected: Double, target: Double): Double? {
    if (detected <= 0 || target <= 0) return null
    return 1200.0 * log2(detected / target)
}

/** 100% = 1 semitone = 100 cents. */
fun centsToPercent(cents: Double): Double = cents

/** Returns (frequency, midi) of the nearest 12-TET note, or null if [freq] <= 0. */
fun nearestNoteFrequency(freq: Double, a4: Double = 440.0): Pair<Double, Int>? {
    if (freq <= 0) return null
    val midiFloat = 69 + 12 * log2(freq / a4)
    val midiNearest = Math.rint(midiFloat).toInt() // banker's rounding, same as Python round()
    val nearestFreq = a4 * 2.0.pow((midiNearest - 69) / 12.0)
    return Pair(nearestFreq, midiNearest)
}

fun describeTuning(detected: Double, target: Double, noteName: String? = null): TuningResult? {
    val cents = freqToCents(detected, target) ?: return null
    val percent = centsToPercent(cents)
    val direction = when {
        abs(cents) <= IN_TUNE_CENTS_TOLERANCE -> Direction.IN_TUNE
        cents > 0 -> Direction.SHARP
        else -> Direction.FLAT
    }
    val pct = String.format(Locale.US, "%.1f", abs(percent))
    val message = if (noteName != null) {
        when (direction) {
            Direction.IN_TUNE -> "Note $noteName. In tune."
            Direction.SHARP -> "Note $noteName. Sharp by plus $pct percent."
            Direction.FLAT -> "Note $noteName. Flat by minus $pct percent."
        }
    } else {
        when (direction) {
            Direction.IN_TUNE -> "In tune."
            Direction.SHARP -> "Sharp by plus $pct percent."
            Direction.FLAT -> "Flat by minus $pct percent."
        }
    }
    return TuningResult(cents, percent, direction, detected, target, noteName, message)
}
