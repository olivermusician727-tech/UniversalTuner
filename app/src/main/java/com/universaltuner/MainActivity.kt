package com.universaltuner

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.universaltuner.ui.AdvancedScreen
import com.universaltuner.ui.FrequencyScreen
import com.universaltuner.ui.HelpScreen
import com.universaltuner.ui.InstrumentScreen
import com.universaltuner.ui.MainScreen
import com.universaltuner.ui.MenuScreen
import com.universaltuner.ui.StringScreen
import com.universaltuner.ui.TunerTheme

enum class Screen { Main, Menu, Instruments, Strings, Frequency, Advanced, Help }

class MainActivity : ComponentActivity() {
    private val vm: TunerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TunerTheme { TunerApp(vm) }
        }
    }

    override fun onPause() {
        vm.stopAll()
        super.onPause()
    }

    override fun onStop() {
        vm.stopAll()
        super.onStop()
    }
}

@Composable
private fun TunerApp(vm: TunerViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    var screen by rememberSaveable { mutableStateOf(Screen.Main) }

    // Keep the screen on while live listening is active.
    DisposableEffect(state.listening) {
        val window = (context as ComponentActivity).window
        if (state.listening) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Short haptic pulse when a note reaches "in tune".
    LaunchedEffect(Unit) {
        vm.inTuneEvents.collect { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.setLive(true) else vm.showMessage("Microphone permission denied.")
    }

    fun goMain() {
        vm.stopTone()
        screen = Screen.Main
    }

    fun goMenu() {
        vm.stopTone()
        screen = Screen.Menu
    }

    BackHandler(enabled = screen != Screen.Main) { goMain() }

    when (screen) {
        Screen.Main -> MainScreen(
            state = state,
            onMenu = { screen = Screen.Menu },
            onBeep = vm::toggleBeep,
            onChromatic = vm::toggleChromatic,
            onLive = {
                if (state.listening) {
                    vm.setLive(false)
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED
                ) {
                    vm.setLive(true)
                } else {
                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        )
        Screen.Menu -> MenuScreen(
            onUp = ::goMain,
            onInstruments = { screen = Screen.Instruments },
            onStrings = { screen = Screen.Strings },
            onFrequency = { screen = Screen.Frequency },
            onAdvanced = {
                vm.refreshMicDevices()
                screen = Screen.Advanced
            },
            onHelp = { screen = Screen.Help },
        )
        Screen.Instruments -> InstrumentScreen(
            state = state,
            onUp = ::goMain,
            onPick = {
                vm.selectInstrument(it)
                goMain()
            },
        )
        Screen.Strings -> StringScreen(
            state = state,
            onMenu = ::goMenu,
            onUp = ::goMain,
            onTuning = vm::selectTuning,
            onString = vm::playString,
            onPlayPause = vm::togglePlay,
        )
        Screen.Frequency -> FrequencyScreen(
            state = state,
            onMenu = ::goMenu,
            onUp = ::goMain,
            onFreq = { vm.setCustomFreq(it) },
            onStep = vm::stepCustomFreq,
            onPlayPause = vm::toggleFreqPlay,
        )
        Screen.Advanced -> AdvancedScreen(
            state = state,
            onUp = ::goMain,
            onSampleRate = vm::setSampleRate,
            onA4 = vm::setA4,
            onGap = vm::setGap,
            onBeep = vm::setBeepDuration,
            onDuration = vm::setDuration,
            onRealistic = vm::setRealisticSound,
            onMic = vm::setMicDevice,
            onReset = vm::resetToDefaults,
        )
        Screen.Help -> HelpScreen(onUp = ::goMain)
    }
}
