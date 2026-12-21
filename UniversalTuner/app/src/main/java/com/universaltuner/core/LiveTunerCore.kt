package com.universaltuner.core

import kotlin.math.abs

/** Pure decision logic for discrete-round live tuning (no threading, no Android). */
class LiveTunerCore(private val captureRate: Int = CAPTURE_RATE) {

    companion object {
        const val CAPTURE_RATE = 44100
        const val DECIMATE_FACTOR = 5
        const val ANALYSIS_WINDOW_SECONDS = 0.22
        const val CHROMATIC_FMIN = 27.0
        const val CHROMATIC_FMAX = 2000.0
        const val TARGETED_RANGE_RATIO = 1.6
        const val ROUND_SECONDS = 2.0
        const val DETECTION_INTERVAL_SECONDS = 0.15
        const val STABILITY_TOLERANCE_CENTS = 4.0
        const val STABILITY_MIN_COUNT = 2
        const val CONFIDENCE_THRESHOLD = 0.85
        const val ANNOUNCE_REPEAT_TOLERANCE_CENTS = 3.0
    }

    private val maxRollingLen = (captureRate * ANALYSIS_WINDOW_SECONDS).toInt()
    private val rolling = FloatArray(maxRollingLen)
    private var rollingCount = 0

    var chromatic = false
        private set
    private var targetFreq: Double? = null
    private var targetNote: String? = null
    private var a4 = 440.0

    private var lastDetectionAttempt: Double? = null
    private var lastRawFreq: Double? = null
    private var stableCount = 0
    private var roundStart: Double? = null
    private var roundCandidate: TuningResult? = null
    private var lastAnnounced: TuningResult? = null

    fun configureTarget(freq: Double, noteName: String?) {
        chromatic = false
        targetFreq = freq
        targetNote = noteName
    }

    fun configureChromatic(a4: Double = 440.0) {
        chromatic = true
        targetFreq = null
        targetNote = null
        this.a4 = a4
    }

    fun reset() {
        rollingCount = 0
        lastDetectionAttempt = null
        lastRawFreq = null
        stableCount = 0
        roundStart = null
        roundCandidate = null
        lastAnnounced = null
    }

    private fun isSameAsLastAnnounced(result: TuningResult): Boolean {
        val prev = lastAnnounced ?: return false
        if (result.noteName != prev.noteName) return false
        if (result.direction != prev.direction) return false
        return abs(result.cents - prev.cents) <= ANNOUNCE_REPEAT_TOLERANCE_CENTS
    }

    private fun updateStability(detected: Double): Boolean {
        val last = lastRawFreq
        stableCount = if (last != null) {
            val drift = abs(freqToCents(detected, last) ?: 0.0)
            if (drift <= STABILITY_TOLERANCE_CENTS) stableCount + 1 else 1
        } else 1
        lastRawFreq = detected
        return stableCount >= STABILITY_MIN_COUNT
    }

    private fun resolveTarget(detected: Double): Pair<Double?, String?> {
        if (chromatic) {
            val nearest = nearestNoteFrequency(detected, a4)
            val name = nearest?.let { midiToNoteName(it.second) }
            return Pair(nearest?.first, name)
        }
        return Pair(targetFreq, targetNote)
    }

    private fun append(chunk: FloatArray) {
        val max = maxRollingLen
        if (chunk.size >= max) {
            System.arraycopy(chunk, chunk.size - max, rolling, 0, max)
            rollingCount = max
            return
        }
        val total = rollingCount + chunk.size
        if (total <= max) {
            System.arraycopy(chunk, 0, rolling, rollingCount, chunk.size)
            rollingCount = total
        } else {
            val drop = total - max
            System.arraycopy(rolling, drop, rolling, 0, rollingCount - drop)
            System.arraycopy(chunk, 0, rolling, rollingCount - drop, chunk.size)
            rollingCount = max
        }
    }

    /**
     * @param now seconds on any monotonic clock.
     * @return (result for live display or null, shouldSpeak). shouldSpeak is true only at a round boundary.
     */
    fun processChunk(floats: FloatArray, now: Double): Pair<TuningResult?, Boolean> {
        if (roundStart == null) roundStart = now
        append(floats)

        var liveResult: TuningResult? = null
        val lastAttempt = lastDetectionAttempt
        val shouldAttempt = lastAttempt == null || (now - lastAttempt) >= DETECTION_INTERVAL_SECONDS

        if (rollingCount >= maxRollingLen && shouldAttempt) {
            lastDetectionAttempt = now
            val tf = targetFreq
            val fmin: Double
            val fmax: Double
            if (!chromatic && tf != null && tf > 0) {
                fmin = maxOf(20.0, tf / TARGETED_RANGE_RATIO)
                fmax = tf * TARGETED_RANGE_RATIO
            } else {
                fmin = CHROMATIC_FMIN
                fmax = CHROMATIC_FMAX
            }
            val decimated = PitchDetect.decimate(rolling, rollingCount, DECIMATE_FACTOR)
            val analysisRate = captureRate / DECIMATE_FACTOR
            val detected = PitchDetect.detectPitch(decimated, analysisRate, fmin, fmax, CONFIDENCE_THRESHOLD)
            if (detected != null && updateStability(detected)) {
                val (compareTarget, noteName) = resolveTarget(detected)
                if (compareTarget != null && compareTarget > 0) {
                    val result = describeTuning(detected, compareTarget, noteName)
                    if (result != null) {
                        roundCandidate = result
                        liveResult = result
                    }
                }
            }
        }

        if ((now - (roundStart ?: now)) >= ROUND_SECONDS) {
            val finalResult = roundCandidate
            roundStart = now
            roundCandidate = null
            stableCount = 0
            lastRawFreq = null

            if (finalResult == null) {
                lastAnnounced = null
                return Pair(null, false)
            }
            if (isSameAsLastAnnounced(finalResult)) return Pair(finalResult, false)
            lastAnnounced = finalResult
            return Pair(finalResult, true)
        }
        return Pair(liveResult, false)
    }
}
