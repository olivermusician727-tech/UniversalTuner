package com.universaltuner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
    IconButton(onClick = onUp) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate up")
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

@Composable
private fun SelectableRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    )
    HorizontalDivider()
}

@Composable
private fun ToggleButton(
    label: String,
    spoken: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val desc = "$spoken, ${if (on) "on" else "off"}"
    val sem = modifier
        .height(56.dp)
        .semantics { contentDescription = desc }
    if (on) {
        Button(onClick = onClick, modifier = sem, contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp)) {
            Text(label, fontSize = 13.sp, maxLines = 1)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = sem, contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp)) {
            Text(label, fontSize = 13.sp, maxLines = 1)
        }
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
                    .semantics { contentDescription = "Menu" },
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
    onAdvanced: () -> Unit,
    onHelp: () -> Unit,
) {
    SafeColumn {
        SecondaryHeader("Menu", onUp)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            val entries = listOf(
                "Choose your instrument" to onInstruments,
                "Tune with string" to onStrings,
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
        val names = remember { INSTRUMENTS.keys.toList() }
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
    onUp: () -> Unit,
    onTuning: (String) -> Unit,
    onString: (Int) -> Unit,
    onPlayPause: () -> Unit,
) {
    SafeColumn {
        var menuOpen by remember { mutableStateOf(false) }
        SecondaryHeader(
            "Tune with string",
            onUp,
            middle = {
                Box {
                    TextButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.semantics { contentDescription = "Tuning, ${state.tuning}" },
                    ) { Text("Tuning") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        getTuningsFor(state.instrument).keys.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t) },
                                onClick = {
                                    menuOpen = false
                                    onTuning(t)
                                },
                            )
                        }
                    }
                }
            },
        )
        Text(
            "${state.instrument}, ${state.tuning}",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        val labels = remember(state.instrument, state.tuning) { buildStringLabels(state.instrument, state.tuning) }
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(labels.size) { i ->
                SelectableRow(labels[i], i == state.selectedIndex) { onString(i) }
            }
        }
        val playing = state.playingIndex != null
        Button(
            onClick = onPlayPause,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(72.dp),
        ) {
            Text(if (playing) "Pause" else "Play", style = MaterialTheme.typography.titleLarge)
        }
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
fun AdvancedScreen(
    state: UiState,
    onUp: () -> Unit,
    onSampleRate: (Int) -> Unit,
    onA4: (Double) -> Unit,
    onGap: (Double) -> Unit,
    onBeep: (Double) -> Unit,
    onDuration: (Double) -> Unit,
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
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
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
    "Tune with string" to "Use the Tuning menu next to the title to pick a tuning. " +
        "Tap a string to select it and hear its reference tone. Play and Pause at the bottom start and stop the selected string. " +
        "The selected string is also the target for live listening when Chromatic is off.",
    "Advanced settings" to "Sample rate, A4 reference pitch (400 to 480 Hz), gap between tone repeats, beep length, " +
        "reference tone length, and microphone device. Reset to defaults restores them all.",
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
