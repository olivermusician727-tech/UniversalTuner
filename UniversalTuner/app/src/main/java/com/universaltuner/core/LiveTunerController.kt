package com.universaltuner.core

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder

/** Owns the AudioRecord capture thread and feeds [LiveTunerCore]. Callbacks arrive on background threads. */
class LiveTunerController(
    context: Context,
    private val onResult: (TuningResult, Boolean) -> Unit,
    private val onLost: () -> Unit,
) {
    companion object {
        private const val CHUNK_SAMPLES = 2205 // 50 ms at 44100 Hz
        private const val WATCHDOG_INTERVAL_MS = 1000L
        private const val MAX_SILENCE_SECONDS = 3.0
    }

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val core = LiveTunerCore(LiveTunerCore.CAPTURE_RATE)
    private val lock = Any()

    @Volatile private var running = false
    @Volatile private var lastChunkNanos = 0L
    @Volatile private var suppressUntilNanos = 0L
    @Volatile var lastError: String? = null
        private set
    private var captureThread: Thread? = null
    private var watchdogThread: Thread? = null

    val isRunning: Boolean get() = running

    fun configureTarget(freq: Double, note: String?) = synchronized(lock) {
        core.configureTarget(freq, note)
        core.reset()
    }

    fun configureChromatic(a4: Double) = synchronized(lock) {
        core.configureChromatic(a4)
        core.reset()
    }

    /** Ignore microphone input for [seconds] (our own tone/beep is playing). */
    fun suppressFor(seconds: Double) {
        suppressUntilNanos = System.nanoTime() + (seconds * 1e9).toLong()
    }

    fun findInputDevice(name: String): AudioDeviceInfo? {
        if (name.isEmpty()) return null
        return audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.productName.toString() == name }
    }

    @SuppressLint("MissingPermission")
    fun start(deviceName: String): Boolean {
        if (running) return true
        lastError = null
        val minBuf = AudioRecord.getMinBufferSize(
            LiveTunerCore.CAPTURE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            lastError = "No microphone available"
            return false
        }
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                LiveTunerCore.CAPTURE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, CHUNK_SAMPLES * 2 * 4),
            )
        } catch (e: Exception) {
            lastError = e.message
            return false
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            lastError = "Microphone could not be opened"
            return false
        }
        findInputDevice(deviceName)?.let { record.setPreferredDevice(it) }
        try {
            record.startRecording()
        } catch (e: Exception) {
            record.release()
            lastError = e.message
            return false
        }
        synchronized(lock) { core.reset() }
        running = true
        lastChunkNanos = System.nanoTime()
        captureThread = Thread { captureLoop(record) }.apply { isDaemon = true; start() }
        watchdogThread = Thread { watchdogLoop() }.apply { isDaemon = true; start() }
        return true
    }

    fun stop() {
        running = false
        captureThread?.let { try { it.join(1000) } catch (_: InterruptedException) {} }
        captureThread = null
        watchdogThread?.interrupt()
        watchdogThread = null
        synchronized(lock) { core.reset() }
    }

    private fun captureLoop(record: AudioRecord) {
        val buf = ShortArray(CHUNK_SAMPLES)
        var needsReset = false
        try {
            while (running) {
                val n = record.read(buf, 0, buf.size)
                if (n < 0) {
                    if (running) die()
                    break
                }
                if (n == 0) continue
                val now = System.nanoTime()
                lastChunkNanos = now
                if (now < suppressUntilNanos) {
                    needsReset = true
                    continue
                }
                if (needsReset) {
                    synchronized(lock) { core.reset() }
                    needsReset = false
                }
                val floats = FloatArray(n) { buf[it] / 32768f }
                val (result, speak) = synchronized(lock) { core.processChunk(floats, now / 1e9) }
                if (result != null) onResult(result, speak)
            }
        } catch (_: Exception) {
            if (running) die()
        } finally {
            try { record.stop() } catch (_: Exception) {}
            record.release()
        }
    }

    private fun watchdogLoop() {
        try {
            while (running) {
                Thread.sleep(WATCHDOG_INTERVAL_MS)
                if (!running) return
                val silent = (System.nanoTime() - lastChunkNanos) / 1e9
                if (silent > MAX_SILENCE_SECONDS) {
                    die()
                    return
                }
            }
        } catch (_: InterruptedException) {
        }
    }

    private fun die() {
        if (running) {
            running = false
            onLost()
        }
    }
}
