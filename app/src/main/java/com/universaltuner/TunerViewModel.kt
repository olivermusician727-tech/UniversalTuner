package com.universaltuner

import android.app.Application
import android.media.AudioManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.universaltuner.core.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class UiState(
    val settings: TunerSettings,
    val instrument: String,
    val tuning: String,
    val selectedIndex: Int = 0,
    val playingIndex: Int? = null,
    val listening: Boolean = false,
    val statusVisible: String = STATUS_OFF,
    val statusAnnounced: String = STATUS_OFF,
    val freqText: String = NO_READING,
    val targetText: String = "",
    val micDevices: List<String> = emptyList(),
    val customFreq: Double = 440.0,
    val freqPlaying: Boolean = false,
    val freqLive: Boolean = false,
) {
    companion object {
        const val STATUS_OFF = "Live listening is off."
        const val NO_READING = "No reading"
    }
}

const val MIN_CUSTOM_FREQ = 20.0
const val MAX_CUSTOM_FREQ = 20000.0

class TunerViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val engine = ToneEngine()
    private val audioManager = app.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager

    private val tuner = LiveTunerController(
        app,
        onResult = { r, speak -> viewModelScope.launch { onLiveResult(r, speak) } },
        onLost = { viewModelScope.launch { onLiveLost() } },
    )

    private val _state: MutableStateFlow<UiState> = MutableStateFlow(loadInitialState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _inTuneEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val inTuneEvents: SharedFlow<Unit> = _inTuneEvents

    private var pendingAnnounce: Job? = null
    private var announceParity = false
    private var lastWasInTune = false
    private var lastResultNanos = 0L
    @Volatile private var freqMode = false

    private fun loadInitialState(): UiState {
        val s = store.load()
        val tuning = if (s.lastTuning in getTuningsFor(s.lastInstrument)) s.lastTuning
        else getTuningsFor(s.lastInstrument).keys.first()
        return UiState(settings = s, instrument = s.lastInstrument, tuning = tuning, customFreq = s.a4)
    }

    init {
        applyEngineParams(_state.value.settings)
        refreshMicDevices()
        pushTarget()
        viewModelScope.launch {
            engine.playing.collect { playing ->
                _state.update {
                    if (freqMode) it.copy(freqPlaying = playing)
                    else it.copy(playingIndex = if (playing) it.playingIndex ?: it.selectedIndex else null)
                }
            }
        }
    }

    // ---- helpers -------------------------------------------------------------------------

    private fun applyEngineParams(s: TunerSettings) {
        engine.setParams(s.sampleRate, s.duration, s.gap, s.volume)
        engine.timbre = if (s.realisticSound) timbreFor(_state.value.instrument) else null
    }

    private fun physicalNotes(st: UiState = _state.value) = getPhysicalNotesFor(st.instrument, st.tuning)

    private fun soundingNote(st: UiState, index: Int): String? {
        val notes = physicalNotes(st)
        val note = notes.getOrNull(index) ?: return null
        return applyCapo(st.instrument, note, st.settings.capo)
    }

    private fun freqOf(note: String, a4: Double): Double? =
        NOTE_TO_MIDI[note]?.let { midiToFreq(it, a4) }

    private fun pushTarget() {
        val st = _state.value
        if (st.settings.chromaticMode) {
            tuner.configureChromatic(st.settings.a4)
        } else {
            val note = soundingNote(st, st.selectedIndex)
            val f = note?.let { freqOf(it, st.settings.a4) }
            if (note != null && f != null) tuner.configureTarget(f, note)
        }
        updateIdleReadout()
    }

    private fun updateIdleReadout() {
        val st = _state.value
        if (st.listening) return
        val target = if (st.settings.chromaticMode) "" else {
            soundingNote(st, st.selectedIndex)?.let { n ->
                freqOf(n, st.settings.a4)?.let { "Target: " + fmtHz(it) }
            } ?: ""
        }
        _state.update { it.copy(targetText = target) }
    }

    private fun fmtHz(v: Double) = String.format(Locale.US, "%.2f Hz", v)

    private fun saveSettings() = store.save(_state.value.settings)

    private fun updateSettings(save: Boolean = true, block: (TunerSettings) -> TunerSettings) {
        _state.update { it.copy(settings = block(it.settings)) }
        applyEngineParams(_state.value.settings)
        if (save) saveSettings()
    }

    private fun setStatus(text: String, announce: Boolean = true) {
        _state.update {
            it.copy(statusVisible = text, statusAnnounced = if (announce) text else it.statusAnnounced)
        }
    }

    // ---- instrument / tuning / string selection ------------------------------------------

    fun selectInstrument(name: String) {
        if (name !in INSTRUMENTS) return
        stopTone()
        val tunings = getTuningsFor(name)
        val tuning = if (name == _state.value.instrument && _state.value.tuning in tunings) _state.value.tuning
        else tunings.keys.first()
        _state.update { it.copy(instrument = name, tuning = tuning, selectedIndex = 0) }
        updateSettings { it.copy(lastInstrument = name, lastTuning = tuning) }
        pushTarget()
    }

    fun selectTuning(tuning: String) {
        if (tuning !in getTuningsFor(_state.value.instrument)) return
        stopTone()
        _state.update { it.copy(tuning = tuning, selectedIndex = 0) }
        updateSettings { it.copy(lastTuning = tuning) }
        pushTarget()
    }

    fun playString(index: Int) {
        val st = _state.value
        val note = soundingNote(st, index) ?: return
        val f = freqOf(note, st.settings.a4) ?: return
        _state.update { it.copy(selectedIndex = index) }
        pushTarget()
        if (st.listening) {
            playCue(f)
        } else {
            freqMode = false
            _state.update { it.copy(playingIndex = index, freqPlaying = false) }
            engine.start(f)
        }
    }

    fun togglePlay() {
        if (engine.playing.value) stopTone() else playString(_state.value.selectedIndex)
    }

    fun stopTone() {
        engine.stop()
        _state.update { it.copy(playingIndex = null, freqPlaying = false) }
    }

    // ---- tune with frequency ----------------------------------------------------------------

    fun setCustomFreq(v: Double, fromStep: Boolean = false) {
        val f = Math.round(v.coerceIn(MIN_CUSTOM_FREQ, MAX_CUSTOM_FREQ) * 100.0) / 100.0
        _state.update { it.copy(customFreq = f, freqLive = fromStep) }
        if (freqMode && _state.value.freqPlaying) engine.setContinuousFrequency(f)
    }

    fun stepCustomFreq(delta: Double) = setCustomFreq(_state.value.customFreq + delta, fromStep = true)

    fun toggleFreqPlay() {
        if (_state.value.freqPlaying) {
            stopTone()
            return
        }
        val st = _state.value
        if (st.listening) {
            playCue(st.customFreq)
            return
        }
        freqMode = true
        _state.update { it.copy(freqPlaying = true, playingIndex = null) }
        engine.startContinuous(st.customFreq)
    }

    private fun playCue(freq: Double) {
        val seconds = 0.6
        tuner.suppressFor(seconds + 0.25)
        engine.playOnce(freq, seconds)
    }

    // ---- main screen toggles --------------------------------------------------------------

    fun toggleBeep() {
        updateSettings { it.copy(beepEnabled = !it.beepEnabled) }
        if (!_state.value.settings.beepEnabled) engine.cancelOnce()
    }

    fun toggleChromatic() {
        updateSettings { it.copy(chromaticMode = !it.chromaticMode) }
        pushTarget()
        val st = _state.value
        if (st.listening) setStatus(if (st.settings.chromaticMode) "Listening. Chromatic." else listeningText(st))
    }

    private fun listeningText(st: UiState): String {
        val note = soundingNote(st, st.selectedIndex)
        return if (note != null) "Listening for $note." else "Listening."
    }

    /** Caller must hold RECORD_AUDIO permission before passing true. Returns an error message or null. */
    fun setLive(on: Boolean): String? {
        if (on) {
            stopTone()
            val st = _state.value
            pushTarget()
            if (!tuner.start(st.settings.micDeviceName)) {
                val msg = "Could not start the microphone" + (tuner.lastError?.let { ": $it" } ?: "") + "."
                setStatus(msg)
                return msg
            }
            lastWasInTune = false
            _state.update {
                it.copy(listening = true, freqText = UiState.NO_READING)
            }
            val cur = _state.value
            setStatus(if (cur.settings.chromaticMode) "Listening. Chromatic." else listeningText(cur))
            _state.update { it.copy(targetText = "") }
        } else {
            tuner.stop()
            pendingAnnounce?.cancel()
            engine.cancelOnce()
            _state.update { it.copy(listening = false, freqText = UiState.NO_READING) }
            setStatus(UiState.STATUS_OFF)
            updateIdleReadout()
        }
        return null
    }

    fun showMessage(text: String) = setStatus(text)

    private fun onLiveLost() {
        if (!_state.value.listening) return
        tuner.stop()
        pendingAnnounce?.cancel()
        _state.update { it.copy(listening = false, freqText = UiState.NO_READING) }
        setStatus("Microphone lost. Live listening stopped.")
        updateIdleReadout()
    }

    private fun onLiveResult(r: TuningResult, speak: Boolean) {
        if (!_state.value.listening) return
        val now = System.nanoTime()
        val gapSeconds = (now - lastResultNanos) / 1e9
        lastResultNanos = now
        if (gapSeconds > 1.0) lastWasInTune = false

        val inTune = r.direction == Direction.IN_TUNE
        if (inTune && !lastWasInTune) _inTuneEvents.tryEmit(Unit)
        lastWasInTune = inTune

        _state.update {
            it.copy(
                statusVisible = r.message,
                freqText = fmtHz(r.detectedFreq),
                targetText = "Target: " + fmtHz(r.targetFreq),
            )
        }
        if (speak) announce(r)
    }

    private fun announce(r: TuningResult) {
        pendingAnnounce?.cancel()
        val s = _state.value.settings
        if (r.direction == Direction.IN_TUNE && s.beepEnabled && r.targetFreq > 0) {
            tuner.suppressFor(s.beepDuration + 0.3)
            engine.playOnce(r.targetFreq, s.beepDuration)
            pendingAnnounce = viewModelScope.launch {
                delay((s.beepDuration * 1000).toLong() + 80)
                setAnnounced(r.message)
            }
        } else {
            setAnnounced(r.message)
        }
    }

    private fun setAnnounced(msg: String) {
        // Alternate a trailing space so an identical repeated message is still announced.
        announceParity = !announceParity
        val text = if (announceParity) msg else "$msg "
        _state.update { it.copy(statusAnnounced = text) }
    }

    // ---- advanced settings ----------------------------------------------------------------

    fun setSampleRate(v: Int) {
        if (v !in SAMPLE_RATES) return
        updateSettings { it.copy(sampleRate = v) }
    }

    fun setA4(v: Double) {
        updateSettings { it.copy(a4 = v.coerceIn(400.0, 480.0)) }
        pushTarget()
    }

    fun setGap(v: Double) = updateSettings { it.copy(gap = v.coerceIn(0.0, 5.0)) }
    fun setBeepDuration(v: Double) = updateSettings { it.copy(beepDuration = v.coerceIn(0.1, 5.0)) }
    fun setRealisticSound(on: Boolean) = updateSettings { it.copy(realisticSound = on) }

    fun setDuration(v: Double) = updateSettings { it.copy(duration = v.coerceIn(0.2, 10.0)) }

    fun setMicDevice(name: String) {
        updateSettings { it.copy(micDeviceName = name) }
        if (_state.value.listening) {
            // The device only changes on the next start, so restart capture.
            tuner.stop()
            if (!tuner.start(name)) onLiveLost()
        }
    }

    fun refreshMicDevices() {
        val names = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
            .map { it.productName.toString() }
            .filter { it.isNotBlank() }
            .distinct()
        _state.update { it.copy(micDevices = names) }
    }

    fun resetToDefaults() {
        val d = TunerSettings()
        updateSettings {
            it.copy(
                a4 = d.a4, volume = d.volume, duration = d.duration, gap = d.gap,
                sampleRate = d.sampleRate, beepDuration = d.beepDuration, micDeviceName = d.micDeviceName,
                realisticSound = d.realisticSound,
            )
        }
        pushTarget()
    }

    // ---- lifecycle --------------------------------------------------------------------------

    /** Stops microphone capture and all audio playback (called from onPause / onStop). */
    fun stopAll() {
        pendingAnnounce?.cancel()
        engine.stop()
        engine.cancelOnce()
        if (_state.value.listening) {
            tuner.stop()
            _state.update { it.copy(listening = false, freqText = UiState.NO_READING) }
            setStatus(UiState.STATUS_OFF, announce = false)
        }
        _state.update { it.copy(playingIndex = null, freqPlaying = false) }
        updateIdleReadout()
    }

    override fun onCleared() {
        tuner.stop()
        engine.shutdown()
        super.onCleared()
    }
}
