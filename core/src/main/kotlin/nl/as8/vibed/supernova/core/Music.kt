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

/**
 * A key, by its key signature. [count] is the number of sharps (positive) or flats
 * (negative). Sharps are always added in the order F C G D A E B, flats in B E A D G C F.
 * A [minor] key shares its signature with its relative major, a minor 3rd higher.
 * (Named MajorKey because the majors came first; the stored ids depend on it.)
 */
enum class MajorKey(val code: String, val tonic: Letter, val tonicAccidental: Int, val count: Int, val minor: Boolean = false) {
    C("C", Letter.C, 0, 0),
    G("G", Letter.G, 0, 1),
    D("D", Letter.D, 0, 2),
    A("A", Letter.A, 0, 3),
    F("F", Letter.F, 0, -1),
    BB("Bb", Letter.B, -1, -2),
    EB("Eb", Letter.E, -1, -3),
    DM("Dm", Letter.D, 0, -1, true),
    AM("Am", Letter.A, 0, 0, true);

    /** "major" or "minor". */
    val mode: String get() = if (minor) "minor" else "major"

    /** The major key with the same signature: F for D minor. */
    val relativeMajor: MajorKey get() = if (!minor) this else entries.first { !it.minor && it.count == count }

    /** A minor key raises its 7th note in V and V7 (C to C♯ in D minor), so V leads home. */
    val leadingLetter: Letter get() = Letter.entries[(tonic.ordinal + 6) % 7]

    /** The letters the signature changes, in the order they are written. */
    val signature: List<Letter> get() =
        if (count >= 0) SHARP_ORDER.take(count) else FLAT_ORDER.take(-count)

    /** +1, -1 or 0: what the signature does to [letter]. */
    fun alter(letter: Letter): Int = if (letter in signature) Integer.signum(count) else 0

    /** "G", "B♭". */
    val short: String get() = tonic.name + when (tonicAccidental) { 1 -> "♯"; -1 -> "♭"; else -> "" }
    val label: String get() = "$short $mode"

    /** "one sharp", "two flats". */
    val signatureWords: String get() {
        val n = Math.abs(count)
        val num = listOf("no", "one", "two", "three", "four", "five", "six", "seven")[n]
        val kind = if (count >= 0) "sharp" else "flat"
        return if (n == 1) "$num $kind" else "$num ${kind}s"
    }

    /** The signature's signs as names: "F♯ and C♯". */
    val signatureNames: String get() = andList(signature.map { it.name + if (count > 0) "♯" else "♭" })

    /** The letters it changes: "F and C". */
    val signatureLetters: String get() = andList(signature.map { it.name })

    /** The major scale of this key, as names: "G A B C D E F♯ G". */
    val scale: String get() {
        val start = tonic.ordinal
        val notes = (0..7).map { Letter.entries[(start + it) % 7] }
        return notes.joinToString(" ") { it.name + when (alter(it)) { 1 -> "♯"; -1 -> "♭"; else -> "" } }
    }

    companion object {
        val SHARP_ORDER = listOf(Letter.F, Letter.C, Letter.G, Letter.D, Letter.A, Letter.E, Letter.B)
        val FLAT_ORDER = listOf(Letter.B, Letter.E, Letter.A, Letter.D, Letter.G, Letter.C, Letter.F)
        fun fromCode(code: String) = entries.first { it.code == code }
        private fun andList(xs: List<String>) = if (xs.size <= 1) xs.joinToString("") else xs.dropLast(1).joinToString(", ") + " and " + xs.last()
    }
}

/**
 * One thing to recognise: a note in a particular clef (the same pitch in another clef looks
 * different), optionally under a key signature [key]. With [askKey], the card shows only the
 * signature and asks which major key it is: tap the key's own note, in any octave.
 */
data class NoteCard(
    val clef: Clef,
    val pitch: Pitch,
    val key: MajorKey? = null,
    val askKey: Boolean = false,
    /** For a chord card: the chord, and what is asked about it. [pitch] is then its lowest note. */
    val chord: ChordSpec? = null,
    val ask: ChordAsk = ChordAsk.PLAY,
) {
    val id: String get() = when {
        chord != null -> "${clef.code}:chord@${chord.code}@${ask.code}"
        askKey -> "${clef.code}:key@${key!!.code}"
        key != null -> "${clef.code}:${pitch.name}@${key.code}"
        else -> "${clef.code}:${pitch.name}"
    }
    val position: Int get() = clef.position(pitch)
    val ledgerLines: List<Int> get() = when {
        askKey -> emptyList()
        chord != null -> chord.notes.flatMap { Clef.ledgerLines(clef.position(it)) }.distinct()
        else -> Clef.ledgerLines(position)
    }

    /** Every written note: one, or all notes of a chord. */
    val written: List<Pitch> get() = chord?.notes ?: listOf(pitch)

    /** Every key to play: one, or all keys of a chord (signature applied). */
    val playMidis: List<Int> get() = chord?.sounding?.map { it.midi } ?: listOf(sounding.midi)

    /** What you play: the written note with the key signature applied. */
    val sounding: Pitch get() =
        if (key != null && !askKey && pitch.accidental == 0) Pitch(pitch.diatonic, key.alter(pitch.letter)) else pitch

    /** Whether pressing [midi] is right. */
    fun accepts(midi: Int): Boolean = when {
        chord != null -> when (ask) {
            ChordAsk.PLAY -> midi in playMidis
            ChordAsk.NAME -> Math.floorMod(midi - chord.root.midi, 12) == 0
            ChordAsk.NUMERAL -> midi == chord.degree.answerCode
        }
        askKey -> Math.floorMod(midi - sounding.midi, 12) == 0
        else -> midi == sounding.midi
    }

    /** For a chord to play: right only when exactly its keys were pressed. */
    fun acceptsAll(midis: List<Int>): Boolean =
        if (chord != null && ask == ChordAsk.PLAY) midis.toSet() == playMidis.toSet() else midis.size == 1 && accepts(midis[0])

    /** A short name for lists and feedback: "F♯4", "F♯4 in G", "G major". */
    val label: String get() = when {
        chord != null -> chord.title
        askKey -> key!!.label
        key != null -> "${sounding.label} in ${key.label}"
        else -> pitch.label
    }

    companion object {
        fun parse(id: String): NoteCard {
            val (c, rest) = id.split(":")
            val clef = Clef.fromCode(c)
            if (rest.startsWith("chord@")) {
                val (_, code, ask) = rest.split("@")
                return chord(clef, ChordSpec.parse(code), ChordAsk.fromCode(ask))
            }
            val at = rest.indexOf('@')
            if (at < 0) return NoteCard(clef, Pitch.parse(rest))
            val key = MajorKey.fromCode(rest.substring(at + 1))
            val p = rest.substring(0, at)
            return if (p == "key") keyName(clef, key) else NoteCard(clef, Pitch.parse(p), key)
        }
        fun chord(clef: Clef, c: ChordSpec, ask: ChordAsk) = NoteCard(clef, c.notes.first(), c.key, chord = c, ask = ask)
        fun treble(p: String) = NoteCard(Clef.TREBLE, Pitch.parse(p))
        fun bass(p: String) = NoteCard(Clef.BASS, Pitch.parse(p))

        /** "Which key is this signature?" The key's note sits mid-staff, for the keyboard window. */
        fun keyName(clef: Clef, key: MajorKey): NoteCard {
            val octave = when (clef) {
                Clef.TREBLE -> if (key.tonic == Letter.C) 5 else 4
                Clef.BASS -> if (key.tonic.ordinal <= Letter.F.ordinal) 3 else 2
            }
            return NoteCard(clef, Pitch.of(key.tonic, octave, key.tonicAccidental), key, askKey = true)
        }
    }
}
