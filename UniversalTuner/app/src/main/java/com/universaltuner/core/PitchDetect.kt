package com.universaltuner.core

/** YIN pitch detector: unwindowed difference function, CMNDF, absolute threshold, parabolic interpolation. */
object PitchDetect {

    fun detectPitch(
        samples: FloatArray,
        sampleRate: Int,
        fmin: Double = 35.0,
        fmax: Double = 1500.0,
        confidenceThreshold: Double = 0.35,
    ): Double? {
        val n = samples.size
        if (n < 32) return null

        var sum = 0.0
        for (s in samples) sum += s
        val mean = sum / n
        val x = DoubleArray(n) { samples[it] - mean }

        var energy = 0.0
        for (v in x) energy += v * v
        energy /= n
        if (energy < 1e-7) return null

        val minLag = maxOf(1, (sampleRate / fmax).toInt())
        val maxLag = minOf(n - 2, (sampleRate / fmin).toInt())
        if (maxLag <= minLag) return null

        // Step 1: difference function via prefix sums of squares.
        val prefixSq = DoubleArray(n + 1)
        for (i in 0 until n) prefixSq[i + 1] = prefixSq[i] + x[i] * x[i]
        val count = maxLag - minLag + 1
        val diffs = DoubleArray(count)
        for (k in 0 until count) {
            val lag = minLag + k
            val limit = n - lag
            var cross = 0.0
            for (i in 0 until limit) cross += x[i] * x[i + lag]
            val energyA = prefixSq[limit]
            val energyB = prefixSq[n] - prefixSq[lag]
            diffs[k] = energyA + energyB - 2.0 * cross
        }

        // Step 2: cumulative mean normalized difference.
        val cmndf = DoubleArray(count)
        var running = 0.0
        for (k in 0 until count) {
            running += diffs[k]
            val meanSoFar = running / (k + 1)
            cmndf[k] = if (meanSoFar <= 1e-12) 1.0 else diffs[k] / meanSoFar
        }

        // Steps 3-4: absolute threshold + descend to local minimum.
        val yinThreshold = 1.0 - confidenceThreshold
        var idx = -1
        for (i in 0 until count) {
            if (cmndf[i] < yinThreshold) {
                var j = i
                while (j + 1 < count && cmndf[j + 1] <= cmndf[j]) j++
                idx = j
                break
            }
        }
        if (idx < 0) {
            idx = 0
            for (k in 1 until count) if (cmndf[k] < cmndf[idx]) idx = k
        }
        var bestLag = (minLag + idx).toDouble()
        val confidence = 1.0 - cmndf[idx]
        if (confidence < confidenceThreshold) return null

        // Parabolic interpolation.
        if (idx > 0 && idx < count - 1) {
            val y0 = cmndf[idx - 1]
            val y1 = cmndf[idx]
            val y2 = cmndf[idx + 1]
            val denom = y0 - 2 * y1 + y2
            if (denom != 0.0) {
                val shift = 0.5 * (y0 - y2) / denom
                if (shift > -1.0 && shift < 1.0) bestLag += shift
            }
        }
        if (bestLag <= 0) return null
        return sampleRate / bestLag
    }

    /** Box-filter decimation over the first [length] samples. */
    fun decimate(samples: FloatArray, length: Int, factor: Int): FloatArray {
        if (factor <= 1) return samples.copyOf(length)
        val outLen = length / factor
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val start = i * factor
            var acc = 0f
            for (j in 0 until factor) acc += samples[start + j]
            out[i] = acc / factor
        }
        return out
    }
}
