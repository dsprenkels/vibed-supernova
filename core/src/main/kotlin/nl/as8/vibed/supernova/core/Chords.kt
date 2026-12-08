package nl.as8.vibed.supernova.core

/** The main chords of a major key: on the 1st, 4th and 5th note of its scale. */
enum class Degree(val roman: String, val step: Int, val seventh: Boolean) {
    I("I", 0, false),
    IV("IV", 3, false),
    V("V", 4, false),
    V7("V7", 4, true);

    /** The number used for a Roman-numeral answer (see [ChordAsk.NUMERAL]). */
    val answerCode: Int get() = -(ordinal + 1)

    companion object {
        fun fromAnswer(code: Int): Degree? = entries.firstOrNull { it.answerCode == code }
    }
}

/** What a chord card asks. */
enum class ChordAsk(val code: String) {
    /** Play every note of the written chord (exact keys, any order). */
    PLAY("play"),
    /** Which chord is it? Tap its root (letter name), in any octave. */
    NAME("name"),
    /** Which chord is it in this key? Answer I, IV or V7. */
    NUMERAL("num");

    companion object { fun fromCode(c: String) = entries.first { it.code == c } }
}

/**
 * A written chord in a key: [notes] are the written notes from low to high (the key
 * signature applies to them), [inversion] says which chord tone is at the bottom
 * (0 = root, 1 = third, 2 = fifth). [handPosition] marks the short V7 that beginners play
 * near the I chord (fifth left out).
 */
data class ChordSpec(val key: MajorKey, val degree: Degree, val inversion: Int, val notes: List<Pitch>, val handPosition: Boolean = false) {
    /** The root, with the key signature applied: "G" for V in C. */
    val root: Pitch get() {
        val tonic = Pitch.of(key.tonic, 4, key.tonicAccidental)
        val p = Pitch(tonic.diatonic + degree.step)
        return Pitch(p.diatonic, key.alter(p.letter))
    }

    /** "G7", "B♭", "F". All three main chords of a major key are major chords (V7 a dominant 7th). */
    val name: String get() = root.letterLabel + if (degree.seventh) "7" else ""

    /** What you play: the written notes with the key signature applied. */
    val sounding: List<Pitch> get() = notes.map { if (it.accidental == 0) Pitch(it.diatonic, key.alter(it.letter)) else it }

    /** The chord's own notes from the root up, as names: "G B D F". */
    val tones: List<String> get() {
        val steps = if (degree.seventh) listOf(0, 2, 4, 6) else listOf(0, 2, 4)
        return steps.map { val p = Pitch(root.diatonic + it); Pitch(p.diatonic, key.alter(p.letter)).letterLabel }
    }

    val inversionName: String get() = when {
        handPosition -> "short form"
        inversion == 0 -> "root position"
        inversion == 1 -> "1st inversion"
        else -> "2nd inversion"
    }

    /** "G7 (V7 in C major)". */
    val title: String get() = "$name (${degree.roman} in ${key.label})"

    /** "B F G": the written notes as played, low to high. */
    val played: String get() = sounding.joinToString(" ") { it.letterLabel }

    val code: String get() = "${key.code}.${degree.name}.$inversion.${if (handPosition) "h" else "f"}.${notes.joinToString("-") { it.name }}"

    companion object {
        fun parse(code: String): ChordSpec {
            val (k, d, inv, h, ns) = code.split(".")
            return ChordSpec(MajorKey.fromCode(k), Degree.valueOf(d), inv.toInt(), ns.split("-").map { Pitch.parse(it) }, h == "h")
        }
    }
}

/** Explanations for chord cards, after a mistake and on their intro card. */
object ChordHelp {
    fun about(c: ChordSpec): String {
        val build = when (c.degree) {
            Degree.I -> "I is the chord on the key's home note: ${c.tones.joinToString(" ")}."
            Degree.IV -> "IV is the chord on the 4th note of the ${c.key.short} scale: ${c.tones.joinToString(" ")}."
            Degree.V -> "V is the chord on the 5th note of the ${c.key.short} scale: ${c.tones.joinToString(" ")}."
            Degree.V7 -> "V7 is the chord on the 5th note of the ${c.key.short} scale with a 7th on top: ${c.tones.joinToString(" ")}."
        }
        val shape = when {
            c.handPosition -> " Near the I chord you play its short form, ${c.played}: the 5th is left out and ${c.root.letterLabel} sits on top."
            c.inversion == 0 -> " Root position: the root ${c.root.letterLabel} is at the bottom, the notes stacked line-line-line or space-space-space."
            c.inversion == 1 -> " 1st inversion: the 3rd is at the bottom (${c.played}). The root is the top note of the wide gap (a 4th)."
            else -> " 2nd inversion: the 5th is at the bottom (${c.played}). The root is the top note of the wide gap (a 4th)."
        }
        return build + shape
    }

    fun hint(card: NoteCard, given: Int): String {
        val c = card.chord!!
        return when (card.ask) {
            ChordAsk.PLAY -> "${c.name}, ${c.inversionName}: play ${c.played}. " + about(c)
            ChordAsk.NAME -> "It's ${c.name}. " + about(c)
            ChordAsk.NUMERAL -> {
                val wrong = Degree.fromAnswer(given)
                "It's ${c.name}, ${c.degree.roman} in ${c.key.label}. Count up the scale from ${c.key.short}: " +
                    numeralLadder(c.key) + (if (wrong != null) " (${wrong.roman} would be ${nameOf(c.key, wrong)}.)" else "")
            }
        }
    }

    /** "C (1) D (2) E (3) F (4) G (5)". */
    fun numeralLadder(key: MajorKey): String {
        val t = Pitch.of(key.tonic, 4, key.tonicAccidental)
        return (0..4).joinToString(" ") { i -> val p = Pitch(t.diatonic + i); Pitch(p.diatonic, key.alter(p.letter)).letterLabel + " (${i + 1})" } + "."
    }

    fun nameOf(key: MajorKey, d: Degree) = ChordSpec(key, d, 0, emptyList()).name
}
