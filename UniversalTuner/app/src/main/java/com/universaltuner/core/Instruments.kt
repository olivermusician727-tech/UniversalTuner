package com.universaltuner.core

import kotlin.math.pow

val INSTRUMENTS: LinkedHashMap<String, LinkedHashMap<String, List<String>>> = linkedMapOf(
    "Guitar 6-string" to linkedMapOf(
        "Standard E A D G B E" to listOf("E2", "A2", "D3", "G3", "B3", "E4"),
        "Eb Tuning D# G# C# F# A# D#" to listOf("D#2", "G#2", "C#3", "F#3", "A#3", "D#4"),
        "Drop D D A D G B E" to listOf("D2", "A2", "D3", "G3", "B3", "E4"),
        "Drop C C G C F A D" to listOf("C2", "G2", "C3", "F3", "A3", "D4"),
        "Drop B B F# B E G# C#" to listOf("B1", "F#2", "B2", "E3", "G#3", "C#4"),
        "D Standard D G C F A D" to listOf("D2", "G2", "C3", "F3", "A3", "D4"),
        "C Standard C F A# D# G C" to listOf("C2", "F2", "A#2", "D#3", "G3", "C4"),
        "Open G D G D G B D" to listOf("D2", "G2", "D3", "G3", "B3", "D4"),
        "Open D D A D F# A D" to listOf("D2", "A2", "D3", "F#3", "A3", "D4"),
        "Open C C G C G C E" to listOf("C2", "G2", "C3", "G3", "C4", "E4"),
        "DADGAD D A D G A D" to listOf("D2", "A2", "D3", "G3", "A3", "D4"),
        "Double Drop D D A D G B D" to listOf("D2", "A2", "D3", "G3", "B3", "D4"),
        "Open E E B E G# B E" to listOf("E2", "B2", "E3", "G#3", "B3", "E4"),
        "Open A E A E A C# E" to listOf("E2", "A2", "E3", "A3", "C#4", "E4"),
        "All Fourths E A D G C F" to listOf("E2", "A2", "D3", "G3", "C4", "F4"),
    ),
    "Guitar 12-string" to linkedMapOf(
        "Standard E A D G B E" to listOf("E2", "A2", "D3", "G3", "B3", "E4"),
        "Eb Tuning D# G# C# F# A# D#" to listOf("D#2", "G#2", "C#3", "F#3", "A#3", "D#4"),
        "Drop D D A D G B E" to listOf("D2", "A2", "D3", "G3", "B3", "E4"),
    ),
    "Guitar 7-string" to linkedMapOf(
        "Standard B E A D G B E" to listOf("B1", "E2", "A2", "D3", "G3", "B3", "E4"),
        "Drop A A E A D G B E" to listOf("A1", "E2", "A2", "D3", "G3", "B3", "E4"),
        "A Standard A D G C F A D" to listOf("A1", "D2", "G2", "C3", "F3", "A3", "D4"),
    ),
    "Guitar 8-string" to linkedMapOf(
        "Standard F# B E A D G B E" to listOf("F#1", "B1", "E2", "A2", "D3", "G3", "B3", "E4"),
        "Drop E E B E A D G B E" to listOf("E1", "B1", "E2", "A2", "D3", "G3", "B3", "E4"),
    ),
    "Guitar Baritone" to linkedMapOf(
        "Standard B E A D F# B" to listOf("B1", "E2", "A2", "D3", "F#3", "B3"),
    ),
    "Guitar Requinto" to linkedMapOf(
        "Standard A D G C E A" to listOf("A2", "D3", "G3", "C4", "E4", "A4"),
    ),
    "Guitar Tenor" to linkedMapOf(
        "Irish Fifths G D A E" to listOf("G2", "D3", "A3", "E4"),
        "Chicago D G B E" to listOf("D3", "G3", "B3", "E4"),
        "Fifths C G D A" to listOf("C3", "G3", "D4", "A4"),
    ),
    "Bass 4-string" to linkedMapOf(
        "Standard E A D G" to listOf("E1", "A1", "D2", "G2"),
        "Drop D D A D G" to listOf("D1", "A1", "D2", "G2"),
        "Drop C C G C F" to listOf("C1", "G1", "C2", "F2"),
        "BEAD B E A D" to listOf("B0", "E1", "A1", "D2"),
        "Eb Standard D# G# C# F#" to listOf("D#1", "G#1", "C#2", "F#2"),
    ),
    "Bass 5-string" to linkedMapOf(
        "Standard B E A D G" to listOf("B0", "E1", "A1", "D2", "G2"),
        "High C E A D G C" to listOf("E1", "A1", "D2", "G2", "C3"),
        "Drop A A E A D G" to listOf("A0", "E1", "A1", "D2", "G2"),
    ),
    "Bass 6-string" to linkedMapOf(
        "Standard B E A D G C" to listOf("B0", "E1", "A1", "D2", "G2", "C3"),
    ),
    "Double Bass" to linkedMapOf(
        "Standard E A D G" to listOf("E1", "A1", "D2", "G2"),
    ),
    "Ukulele Soprano" to linkedMapOf(
        "Standard G C E A" to listOf("G4", "C4", "E4", "A4"),
        "Low G G C E A" to listOf("G3", "C4", "E4", "A4"),
        "D Tuning A D F# B" to listOf("A4", "D4", "F#4", "B4"),
        "Slack-Key G B D G" to listOf("G4", "B3", "D4", "G4"),
    ),
    "Ukulele Concert" to linkedMapOf(
        "Standard G C E A" to listOf("G4", "C4", "E4", "A4"),
        "Low G G C E A" to listOf("G3", "C4", "E4", "A4"),
        "D Tuning A D F# B" to listOf("A4", "D4", "F#4", "B4"),
        "Slack-Key G B D G" to listOf("G4", "B3", "D4", "G4"),
    ),
    "Ukulele Tenor" to linkedMapOf(
        "Standard G C E A" to listOf("G4", "C4", "E4", "A4"),
        "Low G G C E A" to listOf("G3", "C4", "E4", "A4"),
        "D Tuning A D F# B" to listOf("A4", "D4", "F#4", "B4"),
        "Slack-Key G B D G" to listOf("G4", "B3", "D4", "G4"),
    ),
    "Ukulele Baritone" to linkedMapOf(
        "Standard D G B E" to listOf("D3", "G3", "B3", "E4"),
    ),
    "Violin" to linkedMapOf(
        "Standard G D A E" to listOf("G3", "D4", "A4", "E5"),
        "Cross A E A E" to listOf("A3", "E4", "A4", "E5"),
        "Cross G D G D" to listOf("G3", "D4", "G4", "D5"),
        "A D A E" to listOf("A3", "D4", "A4", "E5"),
    ),
    "Viola" to linkedMapOf(
        "Standard C G D A" to listOf("C3", "G3", "D4", "A4"),
        "Scordatura D G D A" to listOf("D3", "G3", "D4", "A4"),
    ),
    "Cello" to linkedMapOf(
        "Standard C G D A" to listOf("C2", "G2", "D3", "A3"),
    ),
    "Mandolin" to linkedMapOf(
        "Standard G D A E" to listOf("G3", "D4", "A4", "E5"),
    ),
    "Mandola" to linkedMapOf(
        "Standard C G D A" to listOf("C3", "G3", "D4", "A4"),
    ),
    "Octave Mandolin" to linkedMapOf(
        "Standard G D A E" to listOf("G2", "D3", "A3", "E4"),
    ),
    "Irish Bouzouki" to linkedMapOf(
        "Standard G D A D" to listOf("G2", "D3", "A3", "D4"),
        "A D A D" to listOf("A2", "D3", "A3", "D4"),
    ),
    "Mandocello" to linkedMapOf(
        "Standard C G D A" to listOf("C2", "G2", "D3", "A3"),
    ),
    "Charango" to linkedMapOf(
        "Standard G C E A E" to listOf("G4", "C5", "E5", "A4", "E5"),
    ),
    "Oud" to linkedMapOf(
        "Arabic Standard C F A D G C" to listOf("C2", "F2", "A2", "D3", "G3", "C4"),
    ),
    "Balalaika Prima" to linkedMapOf(
        "Standard E E A" to listOf("E4", "E4", "A4"),
    ),
    "Erhu" to linkedMapOf(
        "Standard D A" to listOf("D4", "A4"),
    ),
    "Pipa" to linkedMapOf(
        "Standard A D E A" to listOf("A2", "D3", "E3", "A3"),
    ),
    "Cavaquinho" to linkedMapOf(
        "Standard D G B D" to listOf("D4", "G4", "B4", "D5"),
    ),
    "Cuatro Venezolano" to linkedMapOf(
        "Standard A D F# B" to listOf("A3", "D4", "F#4", "B3"),
    ),
    "Mountain Dulcimer" to linkedMapOf(
        "DAD Mixolydian D A D" to listOf("D3", "A3", "D4"),
        "DAA D A A" to listOf("D3", "A3", "A4"),
    ),
    "Banjo 4-string" to linkedMapOf(
        "Standard C G D A" to listOf("C3", "G3", "D4", "A4"),
        "Irish G D A E" to listOf("G3", "D4", "A4", "E5"),
    ),
    "Banjo 5-string" to linkedMapOf(
        "Standard Open G g D G B D" to listOf("G4", "D3", "G3", "B3", "D4"),
        "Double C g C G C D" to listOf("G4", "C3", "G3", "C4", "D4"),
        "Sawmill G Modal g D G C D" to listOf("G4", "D3", "G3", "C4", "D4"),
        "Open D f# D F# A D" to listOf("F#4", "D3", "F#3", "A3", "D4"),
    ),
    "Banjo 6-string" to linkedMapOf(
        "Standard E A D G B E" to listOf("E2", "A2", "D3", "G3", "B3", "E4"),
    ),
    "Phin" to linkedMapOf(
        "Standard E A E" to listOf("E3", "A3", "E4"),
        "A Tuning A D A" to listOf("A3", "D4", "A4"),
        "D Tuning D G D" to listOf("D3", "G3", "D4"),
    ),
    "Seung" to linkedMapOf(
        "Standard G C D G" to listOf("G3", "C4", "D4", "G4"),
    ),
    "Saw Duang" to linkedMapOf(
        "Standard D A" to listOf("D4", "A4"),
    ),
    "Saw U" to linkedMapOf(
        "Standard G D" to listOf("G3", "D4"),
    ),
    "Saw Sam Sai" to linkedMapOf(
        "Standard G D G" to listOf("G3", "D4", "G4"),
    ),
    "Jakhe" to linkedMapOf(
        "Standard C G C" to listOf("C3", "G3", "C4"),
    ),
    "Khim" to linkedMapOf(
        "C Major Scale" to listOf("C4", "D4", "E4", "F4", "G4", "A4", "B4"),
        "G Major Scale" to listOf("G3", "A3", "B3", "C4", "D4", "E4", "F#4"),
        "D Major Scale" to listOf("D4", "E4", "F#4", "G4", "A4", "B4", "C#5"),
    ),
    "Drum Kit Reference" to linkedMapOf(
        "Kick Low" to listOf("E1"),
        "Kick Punch" to listOf("F1"),
        "Snare Low" to listOf("D3"),
        "Snare Medium" to listOf("E3"),
        "Snare High" to listOf("F3"),
        "Tom 10 inch" to listOf("C3"),
        "Tom 12 inch" to listOf("A2"),
        "Floor Tom 14 inch" to listOf("F2"),
    ),
)

val PAIRED_INSTRUMENT_MODES: Map<String, String> = mapOf(
    "Guitar 12-string" to "guitar12",
    "Mandolin" to "unison_pairs",
    "Mandola" to "unison_pairs",
    "Octave Mandolin" to "unison_pairs",
    "Irish Bouzouki" to "unison_pairs",
    "Mandocello" to "unison_pairs",
    "Oud" to "unison_pairs",
    "Charango" to "charango",
)

const val MAX_CAPO_FRETS = 9

val CAPO_ELIGIBLE_INSTRUMENTS: Set<String> = setOf(
    "Balalaika Prima",
    "Banjo 4-string",
    "Banjo 5-string",
    "Banjo 6-string",
    "Bass 4-string",
    "Bass 5-string",
    "Bass 6-string",
    "Cavaquinho",
    "Charango",
    "Cuatro Venezolano",
    "Guitar 12-string",
    "Guitar 6-string",
    "Guitar 7-string",
    "Guitar 8-string",
    "Guitar Baritone",
    "Guitar Requinto",
    "Guitar Tenor",
    "Irish Bouzouki",
    "Jakhe",
    "Mandocello",
    "Mandola",
    "Mandolin",
    "Mountain Dulcimer",
    "Octave Mandolin",
    "Phin",
    "Pipa",
    "Seung",
    "Ukulele Baritone",
    "Ukulele Concert",
    "Ukulele Soprano",
    "Ukulele Tenor",
)

private val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

val NOTE_TO_MIDI: Map<String, Int> = LinkedHashMap<String, Int>().also { map ->
    for (octave in 0..8) {
        val base = 12 + octave * 12
        for ((i, name) in NOTE_NAMES.withIndex()) map["$name$octave"] = base + i
    }
}

val MIDI_TO_NOTE: Map<Int, String> = LinkedHashMap<Int, String>().also { map ->
    for ((note, midi) in NOTE_TO_MIDI) map[midi] = note
}

fun midiToFreq(midi: Int, a4: Double = 440.0): Double = a4 * 2.0.pow((midi - 69) / 12.0)

fun midiToNoteName(midi: Int): String? = MIDI_TO_NOTE[midi]

fun getTuningsFor(instrument: String): Map<String, List<String>> =
    INSTRUMENTS[instrument] ?: INSTRUMENTS.getValue("Guitar 6-string")

fun getNotesFor(instrument: String, tuning: String): List<String> {
    val tunings = getTuningsFor(instrument)
    return tunings[tuning] ?: tunings.values.first()
}

fun getItemLabelFor(instrument: String): String = when (instrument) {
    "Khim" -> "Note"
    "Drum Kit Reference" -> "Voice"
    else -> "String"
}

fun getPhysicalNotesFor(instrument: String, tuning: String): List<String> {
    val courseNotes = getNotesFor(instrument, tuning)
    val mode = PAIRED_INSTRUMENT_MODES[instrument] ?: return courseNotes.toList()
    val physical = ArrayList<String>()
    for ((idx, note) in courseNotes.withIndex()) {
        val midi = NOTE_TO_MIDI[note]
        if (midi == null) {
            physical.add(note)
            continue
        }
        when (mode) {
            "guitar12" -> if (idx <= 3) {
                physical.add(note); physical.add(midiToNoteName(midi + 12) ?: note)
            } else {
                physical.add(note); physical.add(note)
            }
            "unison_pairs" -> { physical.add(note); physical.add(note) }
            "charango" -> if (idx == 2) {
                physical.add(note); physical.add(midiToNoteName(midi - 12) ?: note)
            } else {
                physical.add(note); physical.add(note)
            }
            else -> physical.add(note)
        }
    }
    return physical
}

/** Displayed string number for list index [index] (highest number first, as in the add-on). */
fun displayNumberFor(count: Int, index: Int): Int = count - index

fun buildStringLabels(instrument: String, tuning: String): List<String> {
    val notes = getPhysicalNotesFor(instrument, tuning)
    val label = getItemLabelFor(instrument)
    return notes.mapIndexed { idx, note -> "$label ${displayNumberFor(notes.size, idx)}, note $note" }
}

/** Applies the capo (in semitones) to an open-string note for fretted instruments. */
fun applyCapo(instrument: String, note: String, capo: Int): String {
    if (capo <= 0 || instrument !in CAPO_ELIGIBLE_INSTRUMENTS) return note
    val midi = NOTE_TO_MIDI[note] ?: return note
    return midiToNoteName(midi + capo) ?: note
}
