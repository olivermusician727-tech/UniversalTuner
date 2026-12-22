package com.universaltuner.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.math.BigDecimal
import java.math.RoundingMode
import com.universaltuner.MAX_CUSTOM_FREQ
import com.universaltuner.MIN_CUSTOM_FREQ
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.universaltuner.UiState
import com.universaltuner.core.SAMPLE_RATES
import com.universaltuner.core.TunerSettings
import com.universaltuner.core.buildStringLabels
import com.universaltuner.core.getTuningsFor
import com.universaltuner.core.INSTRUMENTS
import java.util.Locale
import kotlin.math.roundToInt

/**
 * One merged accessibility node: concise label + role + click action.
 * Used for every button so TalkBack always says "<label>, button" (or "drop down list" for the tuning menu).
 */
private fun Modifier.speakAs(
    label: String,
    role: Role = Role.Button,
    action: () -> Unit,
): Modifier = clearAndSetSemantics {
    contentDescription = label
    this.role = role
    onClick(label = null) {
        action()
        true
    }
}

/** Common safe-area container used by every screen. */
@Composable
private fun SafeColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars),
        content = content,
    )
}

@Composable
private fun NavigateUpButton(onUp: () -> Unit) {
    IconButton(onClick = onUp, modifier = Modifier.speakAs("Navigate up", action = onUp)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
    }
}

@Composable
private fun SecondaryHeader(
    title: String,
    onUp: () -> Unit,
    middle: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        middle()
        NavigateUpButton(onUp)
    }
    HorizontalDivider()
}

/** Top bar for screens with their own controls: [start] controls on the left, Navigate up at the far right. */
@Composable
private fun ActionHeader(
    onUp: () -> Unit,
    start: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        start()
        Spacer(Modifier.weight(1f))
        NavigateUpButton(onUp)
    }
    HorizontalDivider()
}

@Composable
private fun HeaderButton(label: String, spoken: String = label, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .height(48.dp)
            .speakAs(spoken, action = onClick),
    ) { Text(label, maxLines = 1) }
}

@Composable
private fun SelectableRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    )
    HorizontalDivider()
}

/** Announces [message] whenever [key] changes (not on first composition), so TalkBack users hear the new state at once. */
@Composable
private fun AnnounceOnChange(key: Boolean, message: String) {
    val view = LocalView.current
    val seen = remember { booleanArrayOf(false) }
    LaunchedEffect(key) {
        if (seen[0]) view.announceForAccessibility(message) else seen[0] = true
    }
}

/**
 * One persistent [Button] whose look changes with [on]. It is never swapped for a different composable,
 * so the accessibility node survives and TalkBack focus stays on the button the user tapped.
 */
@Composable
private fun ToggleButton(
    label: String,
    spoken: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = if (on) "on" else "off"
    AnnounceOnChange(on, "$spoken $state")
    Button(
        onClick = onClick,
        modifier = modifier
            .height(56.dp)
            .speakAs("$spoken, $state", action = onClick),
        colors = if (on) ButtonDefaults.buttonColors()
        else ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        border = if (on) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = if (on) ButtonDefaults.buttonElevation() else null,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
    ) {
        Text(label, fontSize = 13.sp, maxLines = 1)
    }
}

// ---------------------------------------------------------------------------------------------
// Main screen
// ---------------------------------------------------------------------------------------------

@Composable
fun MainScreen(
    state: UiState,
    onMenu: () -> Unit,
    onBeep: () -> Unit,
    onChromatic: () -> Unit,
    onLive: () -> Unit,
) {
    SafeColumn {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onMenu,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .speakAs("Menu", action = onMenu),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
            ) { Text("Menu", fontSize = 13.sp, maxLines = 1) }
            ToggleButton("Beep", "Beep", state.settings.beepEnabled, onBeep, Modifier.weight(1f))
            ToggleButton("Chromatic", "Chromatic", state.settings.chromaticMode, onChromatic, Modifier.weight(1f))
            ToggleButton("Live", "Live listening", state.listening, onLive, Modifier.weight(1f))
        }

        Card(
            modifier = Modifier
                .weight(0.6f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = state.statusAnnounced
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    state.statusVisible,
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        Card(
            modifier = Modifier
                .weight(0.4f)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        ) {
            // No live region here: TalkBack reads changes only while this block has accessibility focus.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(state.freqText, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
                if (state.targetText.isNotEmpty()) {
                    Text(state.targetText, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Menu
// ---------------------------------------------------------------------------------------------

@Composable
fun MenuScreen(
    onUp: () -> Unit,
    onInstruments: () -> Unit,
    onStrings: () -> Unit,
    onFrequency: () -> Unit,
    onAdvanced: () -> Unit,
    onHelp: () -> Unit,
) {
    SafeColumn {
        SecondaryHeader("Menu", onUp)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            val entries = listOf(
                "Choose your instrument" to onInstruments,
                "Tune with string" to onStrings,
                "Tune with frequency" to onFrequency,
                "Advanced settings" to onAdvanced,
                "Help" to onHelp,
            )
            items(entries) { (label, action) ->
                Text(
                    label,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = action)
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                )
                HorizontalDivider()
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Choose your instrument
// ---------------------------------------------------------------------------------------------

@Composable
fun InstrumentScreen(state: UiState, onUp: () -> Unit, onPick: (String) -> Unit) {
    SafeColumn {
        SecondaryHeader("Choose your instrument", onUp)
        val names = remember { INSTRUMENTS.keys.sortedBy { it.lowercase() } }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(names) { name ->
                SelectableRow(name, name == state.instrument) { onPick(name) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Tune with string
// ---------------------------------------------------------------------------------------------

@Composable
fun StringScreen(
    state: UiState,
    onMenu: () -> Unit,
    onUp: () -> Unit,
    onTuning: (String) -> Unit,
    onString: (Int) -> Unit,
    onPlayPause: () -> Unit,
) {
    SafeColumn {
        var pickerOpen by rememberSaveable { mutableStateOf(false) }
        ActionHeader(onUp) {
            HeaderButton("Menu", onClick = onMenu)
            HeaderButton("Tuning", spoken = "Tuning, ${state.tuning}", onClick = { pickerOpen = true })
        }
        Text(
            "Tune with string",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                .semantics { heading() },
        )
        Text(
            "${state.instrument}, ${state.tuning}",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        val labels = remember(state.instrument, state.tuning) { buildStringLabels(state.instrument, state.tuning) }
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(labels.size, key = { "${state.instrument}|${state.tuning}|$it" }) { i ->
                SelectableRow(labels[i], i == state.selectedIndex) { onString(i) }
            }
        }
        PlayPauseButton(playing = state.playingIndex != null, onClick = onPlayPause)

        if (pickerOpen) {
            TuningPickerDialog(
                instrument = state.instrument,
                current = state.tuning,
                onPick = {
                    onTuning(it)
                    pickerOpen = false
                },
                onCancel = { pickerOpen = false },
            )
        }
    }
}

/** Full-screen modal: its own window, so TalkBack focus cannot leave it until a tuning is picked or it is dismissed. */
@Composable
private fun TuningPickerDialog(
    instrument: String,
    current: String,
    onPick: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val tunings = remember(instrument) { getTuningsFor(instrument).keys.toList() }
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .semantics { paneTitle = "Choose tuning" },
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                Text(
                    "Choose tuning",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .padding(16.dp)
                        .semantics { heading() },
                )
                HorizontalDivider()
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(tunings, key = { it }) { t ->
                        SelectableRow(t, t == current) { onPick(t) }
                    }
                }
                Button(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(56.dp)
                        .speakAs("Cancel", action = onCancel),
                ) { Text("Cancel") }
            }
        }
    }
}

@Composable
private fun PlayPauseButton(playing: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(72.dp)
            .speakAs(if (playing) "Pause" else "Play", action = onClick),
    ) {
        Text(if (playing) "Pause" else "Play", style = MaterialTheme.typography.titleLarge)
    }
}

// ---------------------------------------------------------------------------------------------
// Tune with frequency
// ---------------------------------------------------------------------------------------------

private fun fmtFreq(v: Double): String =
    BigDecimal(v).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

@Composable
private fun StepButton(label: String, spoken: String, delta: Double, onStep: (Double) -> Unit, modifier: Modifier) {
    OutlinedButton(
        onClick = { onStep(delta) },
        modifier = modifier
            .height(56.dp)
            .speakAs(spoken) { onStep(delta) },
        contentPadding = PaddingValues(4.dp),
    ) { Text(label, fontSize = 14.sp, maxLines = 1) }
}

@Composable
fun FrequencyScreen(
    state: UiState,
    onMenu: () -> Unit,
    onUp: () -> Unit,
    onFreq: (Double) -> Unit,
    onStep: (Double) -> Unit,
    onPlayPause: () -> Unit,
) {
    SafeColumn {
        val focus = LocalFocusManager.current
        ActionHeader(onUp) { HeaderButton("Menu", onClick = onMenu) }

        var text by remember { mutableStateOf(fmtFreq(state.customFreq)) }
        LaunchedEffect(state.customFreq) {
            val typed = text.replace(',', '.').toDoubleOrNull()
            if (typed == null || Math.abs(typed - state.customFreq) > 0.004) text = fmtFreq(state.customFreq)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Tune with frequency",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            )
            val shown = fmtFreq(state.customFreq)
            Text(
                "$shown Hz",
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {
                        contentDescription = "$shown hertz"
                        if (state.freqLive) liveRegion = LiveRegionMode.Polite
                    },
            )
            OutlinedTextField(
                value = text,
                onValueChange = { v ->
                    text = v
                    val f = v.replace(',', '.').toDoubleOrNull()
                    if (f != null && f >= MIN_CUSTOM_FREQ && f <= MAX_CUSTOM_FREQ) onFreq(f)
                },
                label = { Text("Frequency in hertz") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    text = fmtFreq(state.customFreq)
                    focus.clearFocus()
                }),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StepButton("-10", "Down 10 hertz", -10.0, onStep, Modifier.weight(1f))
                StepButton("-1", "Down 1 hertz", -1.0, onStep, Modifier.weight(1f))
                StepButton("-0.1", "Down 0.1 hertz", -0.1, onStep, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StepButton("+0.1", "Up 0.1 hertz", 0.1, onStep, Modifier.weight(1f))
                StepButton("+1", "Up 1 hertz", 1.0, onStep, Modifier.weight(1f))
                StepButton("+10", "Up 10 hertz", 10.0, onStep, Modifier.weight(1f))
            }
        }
        PlayPauseButton(playing = state.freqPlaying, onClick = onPlayPause)
    }
}

// ---------------------------------------------------------------------------------------------
// Advanced settings
// ---------------------------------------------------------------------------------------------

@Composable
private fun SettingSlider(
    label: String,
    value: Double,
    unit: String,
    range: ClosedFloatingPointRange<Double>,
    step: Double,
    onChange: (Double) -> Unit,
) {
    val steps = ((range.endInclusive - range.start) / step).roundToInt() - 1
    val shown = String.format(Locale.US, "%.1f %s", value, unit)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            "$label: $shown",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics { heading() },
        )
        Slider(
            value = value.toFloat(),
            onValueChange = {
                val snapped = range.start + ((it - range.start) / step).roundToInt() * step
                onChange(snapped.coerceIn(range.start, range.endInclusive))
            },
            valueRange = range.start.toFloat()..range.endInclusive.toFloat(),
            steps = steps.coerceAtLeast(0),
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = shown
            },
        )
    }
    HorizontalDivider()
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    AnnounceOnChange(checked, "$label ${if (checked) "on" else "off"}")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
    HorizontalDivider()
}

@Composable
fun AdvancedScreen(
    state: UiState,
    onUp: () -> Unit,
    onSampleRate: (Int) -> Unit,
    onA4: (Double) -> Unit,
    onGap: (Double) -> Unit,
    onBeep: (Double) -> Unit,
    onDuration: (Double) -> Unit,
    onRealistic: (Boolean) -> Unit,
    onMic: (String) -> Unit,
    onReset: () -> Unit,
) {
    val s: TunerSettings = state.settings
    SafeColumn {
        SecondaryHeader("Advanced settings", onUp)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                Text(
                    "Sample rate",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp).semantics { heading() },
                )
                HorizontalDivider()
            }
            items(SAMPLE_RATES) { rate ->
                SelectableRow("$rate Hz", rate == s.sampleRate) { onSampleRate(rate) }
            }
            item { SettingSlider("A4 reference", s.a4, "Hz", 400.0..480.0, 1.0, onA4) }
            item { SettingSlider("Gap between repeats", s.gap, "seconds", 0.0..5.0, 0.1, onGap) }
            item { SettingSlider("Beep length", s.beepDuration, "seconds", 0.1..5.0, 0.1, onBeep) }
            item { SettingSlider("Tone length", s.duration, "seconds", 0.2..10.0, 0.2, onDuration) }
            item { SettingSwitch("Realistic instrument sound", s.realisticSound, onRealistic) }
            item {
                Text(
                    "Microphone device",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp).semantics { heading() },
                )
                HorizontalDivider()
            }
            item { SelectableRow("System default", s.micDeviceName.isEmpty()) { onMic("") } }
            items(state.micDevices) { name ->
                SelectableRow(name, name == s.micDeviceName) { onMic(name) }
            }
            item {
                Button(
                    onClick = onReset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(56.dp)
                        .speakAs("Reset to defaults", action = onReset),
                ) { Text("Reset to defaults") }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Help
// ---------------------------------------------------------------------------------------------

private val HELP_ITEMS = listOf(
    "Beep" to "Turns the in-tune confirmation beep on or off. When live listening reports a note that is in tune, " +
        "a beep at the target pitch plays first, then the result is announced. Off means the result is announced without a beep.",
    "Chromatic" to "On: the tuner compares what you play with the nearest note, whatever it is. " +
        "Off: it compares with the string you selected in Tune with string.",
    "Live listening" to "Uses the microphone to listen while you play. About every two seconds it reports one result: " +
        "in tune, or sharp or flat by a percentage, where 100 percent is one semitone. Turning it on stops any reference tone. " +
        "The microphone permission is requested the first time.",
    "Choose your instrument" to "Pick an instrument from the list. You return to the main screen, " +
        "and the first tuning of that instrument is used until you change it.",
    "Tune with string" to "Use the Tuning button next to Menu to open the tuning list, and pick one. " +
        "Tap a string to select it and hear its reference tone. Play and Pause at the bottom start and stop the selected string. " +
        "The selected string is also the target for live listening when Chromatic is off.",
    "Tune with frequency" to "Type a frequency in hertz, or change it with the step buttons: 10, 1 or 0.1 hertz down or up. " +
        "Play and Pause at the bottom start and stop a continuous sine tone at exactly that frequency. The pitch follows your changes while it plays.",
    "Advanced settings" to "Sample rate, A4 reference pitch (400 to 480 Hz), gap between tone repeats, beep length, " +
        "reference tone length, realistic instrument sound, and microphone device. Reset to defaults restores them all. " +
        "Realistic instrument sound plays reference tones and in-tune beeps with the timbre of the selected instrument " +
        "(plucked, bowed or soft harmonic). Tune with frequency always stays a pure sine.",
    "Navigate up" to "Found at the top right of every menu screen. Returns to the main screen and stops any reference tone.",
)

@Composable
fun HelpScreen(onUp: () -> Unit) {
    SafeColumn {
        SecondaryHeader("Help", onUp)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(HELP_ITEMS) { (title, body) ->
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(body, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
                }
                HorizontalDivider()
            }
        }
    }
}
