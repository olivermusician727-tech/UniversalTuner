package com.universaltuner.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.sin

/** Synthesizes sine tones in memory and plays them with AudioTrack (looping reference tone + one-shot beeps). */
class ToneEngine {
    @Volatile var sampleRate = 44100
    @Volatile var duration = 5.0
    @Volatile var gap = 2.0
    @Volatile var volume = 0.22

    /** When set, looping tones and beeps use this instrument timbre; the continuous tone is always a pure sine. */
    @Volatile var timbre: Timbre? = null

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing

    private val lock = Any()
    private var loopLatch: CountDownLatch? = null
    @Volatile private var loopTrack: AudioTrack? = null
    private var onceLatch: CountDownLatch? = null
    @Volatile private var onceTrack: AudioTrack? = null

    @Volatile private var contToken: Any? = null
    @Volatile private var contFreq = 440.0

    private val cache = object : LinkedHashMap<String, ShortArray>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ShortArray>?): Boolean = size > 24
    }

    fun setParams(sampleRate: Int? = null, duration: Double? = null, gap: Double? = null, volume: Double? = null) {
        if (sampleRate != null) this.sampleRate = sampleRate
        if (duration != null) this.duration = duration.coerceIn(0.2, 10.0)
        if (gap != null) this.gap = gap.coerceIn(0.0, 5.0)
        if (volume != null) this.volume = volume.coerceIn(0.01, 1.0)
    }

    private fun render(freq: Double, sr: Int, seconds: Double, vol: Double): ShortArray {
        val tb = timbre
        val key = "%.3f|%d|%.3f|%.3f|%s".format(java.util.Locale.US, freq, sr, seconds, vol, tb?.toString() ?: "sine")
        synchronized(cache) { cache[key]?.let { return it } }
        if (tb != null) {
            val synthesized = InstrumentSynth.render(tb, freq, sr, seconds, vol)
            synchronized(cache) { cache[key] = synthesized }
            return synthesized
        }
        val frames = maxOf(1, (sr * seconds).toInt())
        val fadeLen = maxOf(1, (sr * 0.01).toInt())
        val out = ShortArray(frames)
        for (i in 0 until frames) {
            val s = sin(2.0 * PI * freq * i.toDouble() / sr)
            val gain = when {
                i < fadeLen -> i.toDouble() / fadeLen
                i >= frames - fadeLen -> maxOf(0, frames - i - 1).toDouble() / fadeLen
                else -> 1.0
            }
            out[i] = (s * vol * gain).coerceIn(-1.0, 1.0).times(32767.0).toInt().toShort()
        }
        synchronized(cache) { cache[key] = out }
        return out
    }

    private fun buildTrack(buf: ShortArray, sr: Int): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sr)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(buf.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(buf, 0, buf.size)
        return track
    }

    private fun silence(t: AudioTrack?) {
        try { t?.pause(); t?.flush(); t?.stop() } catch (_: Exception) {}
    }

    private fun release(t: AudioTrack?) {
        try { t?.release() } catch (_: Exception) {}
    }

    /** Start (or restart at a new frequency) the looping reference tone. */
    fun start(freq: Double) {
        stop()
        val latch = CountDownLatch(1)
        synchronized(lock) { loopLatch = latch }
        _playing.value = true
        Thread {
            try {
                while (latch.count > 0L) {
                    val sr = sampleRate
                    val seconds = duration
                    val buf = render(freq, sr, seconds, volume)
                    val track = buildTrack(buf, sr)
                    loopTrack = track
                    track.play()
                    val stopped = latch.await((seconds * 1000).toLong(), TimeUnit.MILLISECONDS)
                    silence(track)
                    release(track)
                    loopTrack = null
                    if (stopped) break
                    if (latch.await((gap * 1000).toLong(), TimeUnit.MILLISECONDS)) break
                }
            } catch (_: Exception) {
            } finally {
                synchronized(lock) {
                    if (loopLatch === latch) {
                        loopLatch = null
                        _playing.value = false
                    }
                }
            }
        }.apply { isDaemon = true }.start()
    }

    /** Start a clean, phase-continuous sine at [freq] (streamed, no gaps, no repeats). */
    fun startContinuous(freq: Double) {
        stop()
        val token = Any()
        contFreq = freq
        contToken = token
        _playing.value = true
        Thread {
            var track: AudioTrack? = null
            try {
                val sr = sampleRate
                val chunk = 1024
                val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val t = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, chunk * 2 * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track = t
                t.play()
                val buf = ShortArray(chunk)
                val twoPi = 2.0 * PI
                val ramp = 1.0 / (sr * 0.015)
                var phase = 0.0
                var gain = 0.0
                while (true) {
                    val on = contToken === token
                    if (!on && gain <= 0.0) break
                    val inc = twoPi * contFreq / sr
                    val vol = volume
                    for (i in buf.indices) {
                        gain = if (on) minOf(1.0, gain + ramp) else maxOf(0.0, gain - ramp)
                        buf[i] = (sin(phase) * vol * gain * 32767.0).toInt().toShort()
                        phase += inc
                        if (phase >= twoPi) phase -= twoPi
                    }
                    if (t.write(buf, 0, chunk) < 0) break
                }
            } catch (_: Exception) {
            } finally {
                try { track?.pause(); track?.flush(); track?.stop() } catch (_: Exception) {}
                release(track)
                synchronized(lock) {
                    if (contToken === token) {
                        contToken = null
                        _playing.value = false
                    }
                }
            }
        }.apply { isDaemon = true }.start()
    }

    /** Change the pitch of a running continuous tone without a click. */
    fun setContinuousFrequency(freq: Double) {
        contFreq = freq
    }

    fun stop() {
        contToken = null
        val latch: CountDownLatch?
        synchronized(lock) {
            latch = loopLatch
            loopLatch = null
        }
        latch?.countDown()
        silence(loopTrack)
        _playing.value = false
    }

    /** Play a single beep and return immediately. */
    fun playOnce(freq: Double, seconds: Double) {
        cancelOnce()
        val latch = CountDownLatch(1)
        synchronized(lock) { onceLatch = latch }
        Thread {
            try {
                val sr = sampleRate
                val buf = render(freq, sr, seconds.coerceAtLeast(0.05), volume)
                val track = buildTrack(buf, sr)
                onceTrack = track
                track.play()
                latch.await((seconds * 1000).toLong() + 50, TimeUnit.MILLISECONDS)
                silence(track)
                release(track)
                onceTrack = null
            } catch (_: Exception) {
            }
        }.apply { isDaemon = true }.start()
    }

    fun cancelOnce() {
        val latch: CountDownLatch?
        synchronized(lock) {
            latch = onceLatch
            onceLatch = null
        }
        latch?.countDown()
        silence(onceTrack)
    }

    fun shutdown() {
        stop()
        cancelOnce()
    }
}
