package nl.as8.vibed.supernova.core

import kotlin.math.abs

/** A landmark note: one you learn by heart and read the other notes from. */
data class Landmark(val card: NoteCard, val title: String, val why: String)

object Landmarks {
    val all: List<Landmark> = listOf(
        Landmark(NoteCard.treble("G4"), "Treble G", "The treble clef curls around this line. It is also called the G clef."),
        Landmark(NoteCard.bass("F3"), "Bass F", "The two dots of the bass clef sit around this line. It is also called the F clef."),
        Landmark(NoteCard.treble("C4"), "Middle C", "One ledger line below the treble staff. The C in the middle of the piano."),
        Landmark(NoteCard.bass("C4"), "Middle C", "One ledger line above the bass staff. The same key as middle C in the treble."),
        Landmark(NoteCard.treble("C5"), "Treble C", "The third space of the treble staff, an octave above middle C."),
        Landmark(NoteCard.bass("C3"), "Bass C", "The second space of the bass staff, an octave below middle C."),
        Landmark(NoteCard.treble("C6"), "High C", "Two ledger lines above the treble staff, two octaves above middle C."),
        Landmark(NoteCard.bass("C2"), "Low C", "Two ledger lines below the bass staff, two octaves below middle C."),
    )

    fun of(card: NoteCard): Landmark? = all.firstOrNull { it.card == card }

    /** The landmark in the same clef that is closest on the staff. Ties go to the one below. */
    fun nearest(card: NoteCard): Landmark =
        all.filter { it.card.clef == card.clef }
            .minWith(compareBy({ abs(it.card.pitch.diatonic - card.pitch.diatonic) }, { it.card.pitch.diatonic - card.pitch.diatonic > 0 }))
}

/**
 * How to read [card] from the nearest landmark, such as "A4: one step up from Treble G".
 * Shown after a wrong answer and on intro cards, so you learn to read by distance from a
 * landmark instead of counting lines from the bottom.
 */
fun landmarkHint(card: NoteCard): String {
    if (card.pitch.accidental != 0) return accidentalHint(card)
    Landmarks.of(card)?.let { return "${card.pitch.label} is a landmark: ${it.title}. ${it.why}" }
    return "${card.pitch.label}: ${fromLandmark(card)}."
}

/** Where a natural note is, seen from the nearest landmark: "one step up from Treble G (G4)". */
fun fromLandmark(card: NoteCard): String {
    Landmarks.of(card)?.let { return it.title }
    val lm = Landmarks.nearest(card)
    val d = card.pitch.diatonic - lm.card.pitch.diatonic
    val dir = if (d > 0) "up" else "down"
    val dist = when (abs(d)) {
        1 -> "one step $dir"
        2 -> "a skip $dir (line to line, or space to space)"
        3 -> "a fourth $dir"
        4 -> "a fifth $dir (a skip of two: line, line, line, or space, space, space)"
        else -> "${abs(d)} steps $dir"
    }
    return "$dist from ${lm.title} (${lm.card.pitch.label})"
}

/**
 * For a sharp or flat: first read the note as if the sign weren't there, then move one key.
 * Also names the other spelling of the same black key, a common confusion.
 */
fun accidentalHint(card: NoteCard): String {
    val nat = card.pitch.natural
    val sharp = card.pitch.accidental > 0
    val other = Pitch.whiteKeyForMidi(card.pitch.midi + if (sharp) 1 else -1)?.let { Pitch(it.diatonic, if (sharp) -1 else 1) }
    val letter = card.pitch.label.dropLast(1)
    val move = if (sharp) "The sharp (♯) raises it to the very next key on the right" else "The flat (♭) lowers it to the very next key on the left"
    val same = other?.let { " $letter is also called ${it.label.dropLast(1)}." } ?: ""
    return "Without the sign this is ${nat.label}, ${fromLandmark(NoteCard(card.clef, nat))}. $move: the black key ${card.pitch.label}.$same"
}

enum class StageKind { NOTES, COMING_SOON }

/**
 * A stop on the level map. [newNotes] are introduced a few at a time, in this order.
 * A stage with no new notes mixes everything before it.
 */
data class Stage(
    val id: String,
    val title: String,
    val subtitle: String,
    val newNotes: List<NoteCard>,
    val kind: StageKind = StageKind.NOTES,
)

object Curriculum {
    private fun t(vararg p: String) = p.map { NoteCard.treble(it) }
    private fun b(vararg p: String) = p.map { NoteCard.bass(it) }

    val stages: List<Stage> = listOf(
        Stage("clefs", "Clef landmarks", "Treble G, bass F, middle C", t("G4") + b("F3") + t("C4") + b("C4")),
        Stage("cs", "The Cs", "Treble C and bass C", t("C5") + b("C3")),
        Stage("treble", "Treble staff", "Steps from G and C", t("A4", "F4", "B4", "D5", "E4", "E5", "D4", "F5")),
        Stage("bass", "Bass staff", "Steps from F and C", b("E3", "G3", "D3", "B2", "A3", "A2", "G2", "B3")),
        Stage("mix1", "Grand staff mix", "Both clefs at once", emptyList()),
        Stage("middle", "Around middle C", "Notes the two staves share", t("B3", "A3") + b("D4", "E4")),
        Stage("highlow", "High C and low C", "Two ledger lines out", t("C6") + b("C2")),
        Stage("above", "Above the treble", "Ledger lines up high", t("G5", "A5", "B5", "D6", "E6", "F6")),
        Stage("below", "Below the bass", "Ledger lines down low", b("F2", "E2", "D2", "B1", "A1", "G1")),
        Stage("between", "Between the staves", "Three ledger lines in", t("G3", "F3", "E3") + b("F4", "G4", "A4")),
        Stage("finale", "Supernova", "Every note, full speed", emptyList()),
        // Black keys. The most common ones first, as in beginner method books: F♯ and B♭.
        Stage("sharps", "Sharps", "One key up, to the right", t("F#4", "C#5") + b("F#3") + t("G#4") + b("C#3") + t("D#5") + b("G#2") + t("A#4")),
        Stage("flats", "Flats", "One key down, to the left", t("Bb4") + b("Bb2") + t("Eb5", "Ab4") + b("Eb3") + t("Db5") + b("Ab2") + t("Gb4")),
        Stage("keys", "Key signatures", "Coming next: G, F, D, B♭ major", emptyList(), StageKind.COMING_SOON),
        Stage("chords", "Main chords", "Coming next: I, IV, V7 and inversions", emptyList(), StageKind.COMING_SOON),
        Stage("minor", "Minor keys", "Coming later", emptyList(), StageKind.COMING_SOON),
    )

    val playable: List<Stage> get() = stages.filter { it.kind == StageKind.NOTES }

    fun stage(id: String) = stages.first { it.id == id }
    fun indexOf(id: String) = stages.indexOfFirst { it.id == id }

    /** Every note taught in [stageId] and the stages before it. */
    fun notesUpTo(stageId: String): List<NoteCard> =
        stages.take(indexOf(stageId) + 1).flatMap { it.newNotes }

    val allNotes: List<NoteCard> get() = stages.flatMap { it.newNotes }
}
