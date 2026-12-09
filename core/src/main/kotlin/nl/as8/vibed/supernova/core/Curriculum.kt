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
    if (card.chord != null) return ChordHelp.intro(card)
    if (card.askKey) return keyNameHint(card.key!!)
    if (card.key != null) return keyNoteHint(card)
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
 * For a sharp or flat: first read the note as if the sign weren't there, then move a half
 * step. A flat also names the sharp you already know for the same black key.
 */
fun accidentalHint(card: NoteCard): String {
    val nat = card.pitch.natural
    val sharp = card.pitch.accidental > 0
    val move = if (sharp) "A sharp (♯) raises a note a half step, to the very next key on the right"
        else "A flat (♭) lowers a note a half step, to the very next key on the left"
    val same = if (sharp) "" else Pitch.whiteKeyForMidi(card.pitch.midi - 1)
        ?.let { " ${card.pitch.letterLabel} is the same black key as ${Pitch(it.diatonic, 1).letterLabel}, which you already know." } ?: ""
    return "Read it without the sign: ${nat.label}, ${fromLandmark(NoteCard(card.clef, nat))}. $move: ${card.pitch.label}.$same"
}

/** How to recognise a major key from its signature. */
fun keyNameHint(key: MajorKey): String {
    val n = key.signatureWords.replaceFirstChar { it.uppercase() }
    if (key.minor) {
        val major = key.relativeMajor
        val sixth = Pitch(Pitch.of(major.tonic, 4, major.tonicAccidental).diatonic + 5)
        return "$n${if (key.count != 0) " (${key.signatureNames})" else ""} is ${major.label} or its relative minor, ${key.label}. " +
            "The minor key is 3 half steps below the major one (${minorThirdDown(major)}), or the 6th note of the ${major.label} scale: ${sixth.letter.name}."
    }
    return when {
        key.count == 0 -> "No sharps or flats means C major: its scale uses only white keys."
        key == MajorKey.F -> "One flat (B♭) means F major. This is the one flat key to know by heart."
        key.count > 0 -> "$n (${key.signatureNames}) means ${key.label}. Trick: the key is a half step above the last sharp: " +
            "${key.signature.last().name}♯ → ${key.short}." + (if (key.count >= 2) " Sharps always come in the order F C G D A E B." else "")
        else -> "$n (${key.signatureNames}) means ${key.label}. Trick: the second-to-last flat names the key: ${key.short}. " +
            "Flats always come in the order B E A D G C F."
    }
}

/** "D E F G A B♭ C♯ D": the minor scale with its 7th raised. */
fun harmonicMinor(key: MajorKey): String = (0..7).joinToString(" ") { i ->
    val l = Letter.entries[(key.tonic.ordinal + i) % 7]
    l.name + when (key.alter(l) + if (l == key.leadingLetter) 1 else 0) { 1 -> "♯"; -1 -> "♭"; else -> "" }
}

/** "F, E, E♭, D": three half steps down from a major key's home note to its relative minor's. */
fun minorThirdDown(major: MajorKey): String {
    val top = Pitch.of(major.tonic, 4, major.tonicAccidental).midi
    val names = mapOf(0 to "C", 1 to "C♯", 2 to "D", 3 to "E♭", 4 to "E", 5 to "F", 6 to "F♯", 7 to "G", 8 to "A♭", 9 to "A", 10 to "B♭", 11 to "B")
    return (0..3).joinToString("\u00A0→\u00A0") { names.getValue(Math.floorMod(top - it, 12)) }
}

/** The first time you meet a key: why it has its signs, then how to recognise it. */
fun keyIntro(key: MajorKey): String =
    if (key.minor) keyNameHint(key) + " In the music, minor pieces usually start and end on ${key.short}, and use its raised 7th, " +
        "${Pitch.of(key.leadingLetter, 4, key.alter(key.leadingLetter) + 1).letterLabel}: the harmonic minor scale, ${harmonicMinor(key)}."
    else if (key.count == 0) keyNameHint(key) + " Every other major key needs some sharps or flats."
    else "The ${key.label} scale is ${key.scale}. To sound major it needs ${key.signatureNames}; instead of writing " +
        "${if (Math.abs(key.count) == 1) "that sign" else "those signs"} every time, ${if (Math.abs(key.count) == 1) "it goes" else "they go"} " +
        "once at the start of each line: the key signature. " + keyNameHint(key)

/** For a note under a key signature: does the signature change it, and to what? */
fun keyNoteHint(card: NoteCard): String {
    val key = card.key!!
    val p = card.pitch
    val s = card.sounding
    if (p.accidental != 0) {
        // The raised 7th of a minor key: a sign in the music, not in the signature.
        return "In ${key.label} the 7th note, ${p.letter.name}, is usually raised to ${p.letterLabel}. It isn't in the key signature, " +
            "so the music writes the ${if (p.accidental > 0) "♯" else "♮"} wherever it's needed (it lasts to the end of the bar). Read ${p.natural.label}, then go a half step up: ${p.label}."
    }
    return if (s.accidental != 0) {
        "The key signature has ${p.letter.name}${if (s.accidental > 0) "♯" else "♭"}: every ${p.letter.name} is played " +
            "${s.letterLabel}, in every octave and both clefs. So this ${p.label} is ${s.label}."
    } else {
        "${key.label} only changes ${key.signatureLetters}. " +
            "This note stays ${p.label}: ${fromLandmark(NoteCard(card.clef, p))}."
    }
}

/**
 * The hint after a wrong answer. Playing the plain note instead of the sharp or flat is the
 * most common slip, so that one gets its own first sentence.
 */
fun mistakeHint(card: NoteCard, givenMidi: Int): String {
    if (card.chord != null) return ChordHelp.hint(card, givenMidi)
    if (card.key != null && !card.askKey && card.sounding.accidental != 0 && givenMidi == card.pitch.midi) {
        val s = card.sounding
        return "You played ${card.pitch.letterLabel}, but the key signature makes every ${card.pitch.letter.name} ${article(s.letterLabel)} ${s.letterLabel}. " +
            "Check the signature before you play."
    }
    if (card.askKey && card.key!!.minor) {
        val key = card.key!!
        val major = key.relativeMajor
        if (Math.floorMod(givenMidi - Pitch.of(major.tonic, 4, major.tonicAccidental).midi, 12) == 0)
            return "${major.short} is the major key with this signature. The question asks for the minor key: 3 half steps lower, ${minorThirdDown(major)}."
        return keyNameHint(key)
    }
    if (card.askKey) {
        // The usual slips: playing the last sign itself instead of the key it points to.
        val key = card.key!!
        val last = key.signature.lastOrNull()
        if (last != null && Math.floorMod(givenMidi - Pitch.of(last, 4, Integer.signum(key.count)).midi, 12) == 0) {
            val name = last.name + if (key.count > 0) "♯" else "♭"
            return if (key.count > 0) "$name is the last sharp. The key is a half step higher: ${key.short}."
            else if (key.count < -1) "$name is the last flat. The key is the flat before it: ${key.short}."
            else keyNameHint(key)
        }
    }
    if (card.key != null) return landmarkHint(card)
    val p = card.pitch
    if (p.accidental != 0 && givenMidi == p.natural.midi) {
        val dir = if (p.accidental > 0) "♯ means one key to the right" else "♭ means one key to the left"
        return "You played ${p.natural.letterLabel}, the note without its ${if (p.accidental > 0) "sharp" else "flat"}. The $dir: ${p.letterLabel}."
    }
    return landmarkHint(card)
}

/** "a" or "an" before a note name, by how the letter is said: "an F♯", "a B♭". */
fun article(name: String): String = if (name.first() in "AEF") "an" else "a"

/** How to say a note: "F-sharp", "B-flat", "G". */
fun spoken(p: Pitch): String = p.letter.name + when (p.accidental) { 1 -> "-sharp"; -1 -> "-flat"; else -> "" }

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
        Stage("finale", "All naturals", "Every white-key note, full speed", emptyList()),
        // Black keys, in the order sharps and flats appear in key signatures (F C G D A, B E A D G),
        // so the key-signature stages build on them.
        Stage("sharps", "Sharps", "A half step up", t("F#4", "C#5") + b("F#3") + t("G#4") + b("C#3") + t("D#5") + b("G#2") + t("A#4")),
        Stage("flats", "Flats", "A half step down", t("Bb4") + b("Bb2") + t("Eb5", "Ab4") + b("Eb3") + t("Db5") + b("Ab2") + t("Gb4")),
        Stage(BLACK_MIX, "Black keys mix", "Sharps, flats and their plain notes", emptyList()),
        // Keys in the order of the classic adult method books: C, G, F, D, B♭. Each key first
        // gets its own key-signature stage, then (separately) its main chords.
        // The left-hand chord positions of the classic adult method books: I, V7 (short form)
        // and IV (2nd inversion) close together, in the bass clef. Written without sharps or
        // flats: the key signature applies.
        chordStage(MajorKey.C, i = "C3 E3 G3", v7 = "B2 F3 G3", iv = "C3 F3 A3"),
        keyStage(MajorKey.G, t("F4", "F5", "B4") + b("F3", "D3")),
        chordStage(MajorKey.G, i = "G2 B2 D3", v7 = "F2 C3 D3", iv = "G2 C3 E3"),
        keyStage(MajorKey.F, t("B4", "E5") + b("B2", "B3", "A2")),
        chordStage(MajorKey.F, i = "F3 A3 C4", v7 = "E3 B3 C4", iv = "F3 B3 D4"),
        inversionStage(),
        // Then, as in the adult method books, the relative minors of F and C, with the
        // raised 7th (C♯, G♯) that every minor piece uses. Written as a sign in the music.
        minorKeyStage(),
        chordStage(MajorKey.DM, i = "D3 F3 A3", v7 = "C#3 G3 A3", iv = "D3 G3 B3"),
        chordStage(MajorKey.AM, i = "A2 C3 E3", v7 = "G#2 D3 E3", iv = "A2 D3 F3"),
        keyStage(MajorKey.D, t("F4", "C5", "A4") + b("F3", "C3", "G2")),
        chordStage(MajorKey.D, i = "D3 F3 A3", v7 = "C3 G3 A3", iv = "D3 G3 B3"),
        keyStage(MajorKey.BB, t("B4", "E5", "D5") + b("B2", "E3", "F3")),
        chordStage(MajorKey.BB, i = "B2 D3 F3", v7 = "A2 E3 F3", iv = "B2 E3 G3"),
        Stage(KEY_MIX, "Key signature mix", "Every key so far, and C", emptyList()),
        Stage(CHORD_MIX, "Chord mix", "The main chords of every key so far", emptyList()),
        Stage("minor", "More minor keys", "E minor and G minor: coming later", emptyList(), StageKind.COMING_SOON),
    )

    val playable: List<Stage> get() = stages.filter { it.kind == StageKind.NOTES }

    fun stage(id: String) = stages.first { it.id == id }
    fun indexOf(id: String) = stages.indexOfFirst { it.id == id }

    /** Every note taught in [stageId] and the stages before it. */
    fun notesUpTo(stageId: String): List<NoteCard> =
        stages.take(indexOf(stageId) + 1).flatMap { it.newNotes }

    val allNotes: List<NoteCard> get() = stages.flatMap { it.newNotes }

    const val BLACK_MIX = "blackmix"
    const val KEY_MIX = "keymix"
    const val CHORD_MIX = "chordmix"

    private fun notes(s: String) = s.split(" ").map { Pitch.parse(it) }

    /**
     * A key's main chords in the left-hand position: first play I, V7 and IV, then name them
     * (tap the root), then say their Roman numerals.
     */
    private fun chordStage(key: MajorKey, i: String, v7: String, iv: String): Stage {
        val cards = chordCards(key, i, v7, iv)
        val names = cards.take(3).joinToString(" · ") { "${it.chord!!.name} (${it.chord.degree.romanIn(key)})" }
        return Stage("chords${key.code}", "Chords in ${if (key.minor) key.label else key.short}", names, cards)
    }

    private fun chordCards(key: MajorKey, i: String, v7: String, iv: String): List<NoteCard> {
        val chords = listOf(
            ChordSpec(key, Degree.I, 0, notes(i)),
            ChordSpec(key, Degree.V7, 1, notes(v7), handPosition = true),
            ChordSpec(key, Degree.IV, 2, notes(iv)),
        )
        // All three are played first, so naming and numbering always choose between chords you know.
        return ChordAsk.entries.flatMap { ask -> chords.map { NoteCard.chord(Clef.BASS, it, ask) } }
    }

    /**
     * The three main chords of C (C, F and G) in root position and both inversions, in the
     * treble: play each, and name the inverted ones by their root.
     */
    private fun inversionStage(): Stage {
        val shapes = listOf(
            Degree.I to listOf("C4 E4 G4", "E4 G4 C5", "G4 C5 E5"),
            Degree.IV to listOf("F4 A4 C5", "A4 C5 F5", "C5 F5 A5"),
            Degree.V to listOf("G4 B4 D5", "B4 D5 G5", "D5 G5 B5"),
        )
        val cards = shapes.flatMap { (d, vs) ->
            vs.mapIndexed { inv, n -> ChordSpec(MajorKey.C, d, inv, notes(n)) }.flatMap { c ->
                listOf(NoteCard.chord(Clef.TREBLE, c, ChordAsk.PLAY)) +
                    if (c.inversion > 0) listOf(NoteCard.chord(Clef.TREBLE, c, ChordAsk.NAME)) else emptyList()
            }
        }
        return Stage("inversions", "Inversions", "The home chords of C, F and G, turned around", cards)
    }

    /**
     * D minor and A minor: name the minor key (same signature as F and C major), and read the
     * raised 7th next to the plain note, so the sign in the music is what you look at.
     */
    private fun minorKeyStage(): Stage {
        val dm = MajorKey.DM
        val am = MajorKey.AM
        val cards = listOf(NoteCard.keyName(Clef.TREBLE, dm)) + t("C#5", "C5", "B4").map { it.copy(key = dm) } +
            NoteCard.keyName(Clef.TREBLE, am) + t("G#4", "G4").map { it.copy(key = am) } +
            NoteCard.keyName(Clef.BASS, dm) + b("C#3").map { it.copy(key = dm) } +
            NoteCard.keyName(Clef.BASS, am) + b("G#2").map { it.copy(key = am) }
        return Stage("keyminor", "D minor and A minor", "Relative minors of F and C, with C♯ and G♯", cards)
    }

    /**
     * A key-signature stage: name the key (in both clefs), then [notes] read under its
     * signature. The notes are a mix of ones the signature changes and ones it doesn't.
     */
    private fun keyStage(key: MajorKey, notes: List<NoteCard>): Stage {
        val read = notes.map { it.copy(key = key) }
        // Name the key first (in the treble, later in the bass, where the signs sit a line lower),
        // then the notes. The first key stage also names C major, for contrast.
        val contrast = if (key == MajorKey.G) listOf(NoteCard.keyName(Clef.TREBLE, MajorKey.C)) else emptyList()
        val ordered = listOf(NoteCard.keyName(Clef.TREBLE, key)) + read.take(2) + contrast + NoteCard.keyName(Clef.BASS, key) + read.drop(2)
        return Stage("key${key.code}", "Key of ${key.short}", "${key.signatureWords.replaceFirstChar { it.uppercase() }}: ${key.signatureNames}", ordered)
    }

    /**
     * The card that must be asked next to [card] so you look at what makes it different:
     * the plain note next to a sharp or flat (F with F♯), and the same note without a
     * signature next to a note under one.
     */
    fun partnerOf(card: NoteCard): NoteCard? = when {
        card.askKey || card.chord != null -> null
        card.key != null -> NoteCard(card.clef, card.pitch)
        card.pitch.accidental != 0 -> NoteCard(card.clef, card.pitch.natural)
        else -> null
    }

    /**
     * What a mix stage (no new notes) asks. Usually everything so far; the black-keys mix
     * asks the sharps and flats next to their plain notes, so the sign is what matters.
     */
    fun mixPool(stage: Stage): List<NoteCard> {
        val focus = when (stage.id) {
            BLACK_MIX -> stage("sharps").newNotes + stage("flats").newNotes
            KEY_MIX -> stages.take(indexOf(KEY_MIX)).flatMap { it.newNotes }.filter { it.key != null && it.chord == null }
            CHORD_MIX -> stages.take(indexOf(CHORD_MIX)).flatMap { it.newNotes }.filter { it.chord != null }
            else -> return notesUpTo(stage.id)
        }
        return focus + focus.mapNotNull { partnerOf(it) }.distinct()
    }
}
