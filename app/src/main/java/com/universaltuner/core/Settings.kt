package com.universaltuner.core

import android.content.Context

data class TunerSettings(
    val a4: Double = 440.0,
    val volume: Double = 0.22,
    val duration: Double = 5.0,
    val gap: Double = 2.0,
    val sampleRate: Int = 44100,
    val beepDuration: Double = 5.0,
    val beepEnabled: Boolean = true,
    val chromaticMode: Boolean = false,
    val lastInstrument: String = "Guitar 6-string",
    val lastTuning: String = "",
    val capo: Int = 0,
    val micDeviceName: String = "",
    val realisticSound: Boolean = false,
)

val SAMPLE_RATES = listOf(22050, 44100, 48000)

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("universal_tuner", Context.MODE_PRIVATE)

    fun load(): TunerSettings {
        val d = TunerSettings()
        return try {
            TunerSettings(
                a4 = prefs.getFloat("a4", d.a4.toFloat()).toDouble().coerceIn(400.0, 480.0),
                volume = prefs.getFloat("volume", d.volume.toFloat()).toDouble().coerceIn(0.01, 1.0),
                duration = prefs.getFloat("duration", d.duration.toFloat()).toDouble().coerceIn(0.2, 10.0),
                gap = prefs.getFloat("gap", d.gap.toFloat()).toDouble().coerceIn(0.0, 5.0),
                sampleRate = prefs.getInt("sampleRate", d.sampleRate).takeIf { it in SAMPLE_RATES } ?: d.sampleRate,
                beepDuration = prefs.getFloat("beepDuration", d.beepDuration.toFloat()).toDouble().coerceIn(0.1, 5.0),
                beepEnabled = prefs.getBoolean("beepEnabled", d.beepEnabled),
                chromaticMode = prefs.getBoolean("chromaticMode", d.chromaticMode),
                lastInstrument = (prefs.getString("lastInstrument", d.lastInstrument) ?: d.lastInstrument)
                    .takeIf { it in INSTRUMENTS } ?: d.lastInstrument,
                lastTuning = prefs.getString("lastTuning", d.lastTuning) ?: d.lastTuning,
                capo = prefs.getInt("capo", d.capo).coerceIn(0, MAX_CAPO_FRETS),
                micDeviceName = prefs.getString("micDeviceName", d.micDeviceName) ?: d.micDeviceName,
                realisticSound = prefs.getBoolean("realisticSound", d.realisticSound),
            )
        } catch (_: Exception) {
            d
        }
    }

    fun save(s: TunerSettings) {
        prefs.edit()
            .putFloat("a4", s.a4.toFloat())
            .putFloat("volume", s.volume.toFloat())
            .putFloat("duration", s.duration.toFloat())
            .putFloat("gap", s.gap.toFloat())
            .putInt("sampleRate", s.sampleRate)
            .putFloat("beepDuration", s.beepDuration.toFloat())
            .putBoolean("beepEnabled", s.beepEnabled)
            .putBoolean("chromaticMode", s.chromaticMode)
            .putString("lastInstrument", s.lastInstrument)
            .putString("lastTuning", s.lastTuning)
            .putInt("capo", s.capo)
            .putString("micDeviceName", s.micDeviceName)
            .putBoolean("realisticSound", s.realisticSound)
            .apply()
    }
}
