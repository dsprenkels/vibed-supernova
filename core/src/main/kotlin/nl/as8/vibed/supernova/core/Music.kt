package nl.as8.vibed.supernova.core

/** The seven white-key letters, in order from C. */
enum class Letter(val semitone: Int) {
    C(0), D(2), E(4), F(5), G(7), A(9), B(11);
}

/**
 * A written note. [diatonic] counts staff steps: octave * 7 + letter, so C4 (middle C) is 28
 * and one step up on the staff is always +1. [accidental] is -1 (flat), 0 or +1 (sharp).
 */
data class Pitch(val diatonic: Int, val accidental: Int = 0) : Comparable<Pitch> {
    val letter: Letter get() = Letter.entries[Math.floorMod(diatonic, 7)]
    val octave: Int get() = Math.floorDiv(diatonic, 7)

    /** MIDI note number: middle C = 60. Also what a MIDI keyboard would send. */
    val midi: Int get() = 12 * (octave + 1) + letter.semitone + accidental

    /** Scientific pitch name, such as "C4" or "F#3". */
    val name: String get() = letter.name + accidentalSign + octave
    val accidentalSign: String get() = when (accidental) { 1 -> "#"; -1 -> "b"; else -> "" }

    /** The name to show people, with real sharp and flat signs: "F♯4". */
    val label: String get() = letter.name + when (accidental) { 1 -> "♯"; -1 -> "♭"; else -> "" } + octave

    /** The name without octave: "F♯". */
    val letterLabel: String get() = label.dropLast(octave.toString().length)

    /** The same letter and octave without sharp or flat: the white key it is read from. */
    val natural: Pitch get() = Pitch(diatonic)

    fun step(n: Int) = Pitch(diatonic + n, accidental)

    override fun compareTo(other: Pitch) = compareValuesBy(this, other, { it.diatonic }, { it.accidental })
    override fun toString() = name

    companion object {
        fun of(letter: Letter, octave: Int, accidental: Int = 0) = Pitch(octave * 7 + letter.ordinal, accidental)

        /** Parses "C4", "F#3", "Bb2". */
        fun parse(s: String): Pitch {
            val letter = Letter.valueOf(s.substring(0, 1))
            val rest = s.substring(1)
            val acc = when { rest.startsWith("#") -> 1; rest.startsWith("b") -> -1; else -> 0 }
            val octave = rest.substring(if (acc != 0) 1 else 0).toInt()
            return of(letter, octave, acc)
        }

        /** The white key for a MIDI number, or null for a black key. */
        fun whiteKeyForMidi(midi: Int): Pitch? {
            val octave = Math.floorDiv(midi, 12) - 1
            val semi = Math.floorMod(midi, 12)
            val letter = Letter.entries.firstOrNull { it.semitone == semi } ?: return null
            return of(letter, octave)
        }
    }
}

enum class Clef(val code: String, val bottomLine: Pitch, val label: String) {
    TREBLE("T", Pitch.parse("E4"), "treble"),
    BASS("B", Pitch.parse("G2"), "bass");

    /** Staff position: 0 = bottom line, 1 = first space, 2 = second line, ..., 8 = top line. */
    fun position(p: Pitch) = p.diatonic - bottomLine.diatonic

    fun pitchAt(position: Int) = Pitch(bottomLine.diatonic + position)

    companion object {
        fun fromCode(code: String) = entries.first { it.code == code }

        /** Positions of the ledger lines a note at [position] needs (none inside the staff). */
        fun ledgerLines(position: Int): List<Int> = when {
            position <= -2 -> (-2 downTo position step 2).toList()
            position >= 10 -> (10..position step 2).toList()
            else -> emptyList()
        }

        fun isLine(position: Int) = Math.floorMod(position, 2) == 0
    }
}

/** One thing to recognise: a note in a particular clef. The same pitch in another clef looks different. */
data class NoteCard(val clef: Clef, val pitch: Pitch) {
    val id: String get() = "${clef.code}:${pitch.name}"
    val position: Int get() = clef.position(pitch)
    val ledgerLines: List<Int> get() = Clef.ledgerLines(position)

    companion object {
        fun parse(id: String): NoteCard {
            val (c, p) = id.split(":")
            return NoteCard(Clef.fromCode(c), Pitch.parse(p))
        }
        fun treble(p: String) = NoteCard(Clef.TREBLE, Pitch.parse(p))
        fun bass(p: String) = NoteCard(Clef.BASS, Pitch.parse(p))
    }
}
