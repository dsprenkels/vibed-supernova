package nl.as8.vibed.supernova.core

/** The main chords of a major key: on the 1st, 4th and 5th note of its scale. */
enum class Degree(val roman: String, val step: Int, val seventh: Boolean) {
    I("I", 0, false),
    IV("IV", 3, false),
    V("V", 4, false),
    V7("V7", 4, true);

    /** The numeral as written in [key]: minor chords in lower case (i, iv in a minor key). */
    fun romanIn(key: MajorKey): String = if (key.minor && !isDominant) roman.lowercase() else roman

    /** V and V7 stay major in a minor key too (their 3rd is raised). */
    val isDominant: Boolean get() = this == V || this == V7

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

    /** Minor: i and iv of a minor key. */
    val isMinorChord: Boolean get() = key.minor && !degree.isDominant

    /** "G7", "B♭", "Dm". Major keys: all major (V7 a dominant 7th); minor keys: i and iv minor. */
    val name: String get() = root.letterLabel + (if (isMinorChord) "m" else "") + if (degree.seventh) "7" else ""

    /** What you play: the written notes with the key signature applied. */
    val sounding: List<Pitch> get() = notes.map { if (it.accidental == 0) Pitch(it.diatonic, key.alter(it.letter)) else it }

    /** How a chord tone on [letter] sounds: the key signature, plus the raised 7th in V of a minor key. */
    private fun toneAlter(letter: Letter): Int = key.alter(letter) + if (key.minor && degree.isDominant && letter == key.leadingLetter) 1 else 0

    /** The chord's own notes from the root up, as names: "G B D F". */
    val tones: List<String> get() {
        val steps = if (degree.seventh) listOf(0, 2, 4, 6) else listOf(0, 2, 4)
        return steps.map { val p = Pitch(root.diatonic + it); Pitch(p.diatonic, toneAlter(p.letter)).letterLabel }
    }

    val inversionName: String get() = when {
        handPosition -> "short form"
        inversion == 0 -> "root position"
        inversion == 1 -> "1st inversion"
        else -> "2nd inversion"
    }

    /** "G7 (V7 in C major)". */
    val title: String get() = "$name (${degree.romanIn(key)} in ${key.label})"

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
    /** What the chord is built from: "I is the chord on the key's home note: C E G. ..." */
    fun build(c: ChordSpec): String = if (c.key.minor) buildMinor(c) else when (c.degree) {
        Degree.I -> "I is the chord on the key's home note: ${c.tones.joinToString(" ")}. Like IV and V, it is a major chord (a major 3rd and a perfect 5th)."
        Degree.IV -> "IV is the chord on the 4th note of the ${c.key.short} scale: ${c.tones.joinToString(" ")}."
        Degree.V -> "V is the chord on the 5th note of the ${c.key.short} scale: ${c.tones.joinToString(" ")}. It is ${c.name}7 without its 7th."
        Degree.V7 -> "V7 is the chord on the 5th note of the ${c.key.short} scale with a 7th on top: ${c.tones.joinToString(" ")}. A major chord plus a 7th: a \"dominant 7th\"."
    }

    private fun buildMinor(c: ChordSpec): String {
        val t = c.tones.joinToString(" ")
        val raised = Pitch(Pitch.of(c.key.leadingLetter, 4).diatonic, 1).letterLabel
        return when (c.degree) {
            Degree.I -> "i is the chord on the home note of ${c.key.label}: $t. Lower-case numerals mean minor chords: " +
                "a minor 3rd and a perfect 5th, which sounds darker than major."
            Degree.IV -> "iv is the chord on the 4th note of the ${c.key.label} scale: $t, also minor. " +
                "Same chord, different job: ${c.name} is also i in ${c.root.letterLabel} minor."
            else -> "V7 is built on the 5th note of the ${c.key.label} scale: $t. Its $raised is the key's 7th note raised a half step. " +
                "It isn't in the signature, so the music writes the ♯. That raised note leads up to the home note ${c.key.short}."
        }
    }

    /** How this written shape relates to the chord: inversion, short form, and how to find the root. */
    fun shape(c: ChordSpec): String {
        val root = c.root.letterLabel
        return when {
            c.handPosition -> {
                val seventh = c.tones.last()
                "Near the ${Degree.I.romanIn(c.key)} chord you play its short form, ${c.played}: the 5th is left out. $seventh is the chord's 7th. " +
                    "Two notes that touch (a 2nd) give it away: the upper one, $root, is the root. ${movesFromI(c)}"
            }
            c.inversion == 0 -> "Root position: the root $root is at the bottom, the notes stacked line-line-line or space-space-space."
            c.inversion == 1 -> "1st inversion: the 3rd is at the bottom (${c.played}). The root is the top note of the wide gap (a 4th)."
            c.degree == Degree.IV -> "It's ${c.tones.joinToString(" ")} rearranged as ${c.played} (2nd inversion), so your hand barely moves from the ${Degree.I.romanIn(c.key)} chord. ${movesFromI(c)} " +
                "The root is the top note of the wide gap (a 4th)."
            else -> "2nd inversion: the 5th is at the bottom (${c.played}). The root is the top note of the wide gap (a 4th)."
        }
    }

    fun about(c: ChordSpec): String = build(c) + " " + shape(c)

    /** The text on a chord card's intro: the chord itself, or the new kind of question. */
    fun intro(card: NoteCard): String {
        val c = card.chord!!
        return when (card.ask) {
            ChordAsk.PLAY -> about(c)
            ChordAsk.NAME -> "A chord is named after its root. To name ${c.name}, tap any ${c.root.letterLabel}. " + shape(c)
            ChordAsk.NUMERAL -> "Count up the ${c.key.label} scale: " + numeralLadder(c.key) + " " +
                listOf(Degree.I, Degree.IV, Degree.V7).joinToString(", ") { "${nameOf(c.key, it)} is ${it.romanIn(c.key)}" } +
                ". Letters say which notes; numbers say what the chord does in its key."
        }
    }

    /** One intro per chord (when you first play it), plus one the first time each kind of question comes up. */
    fun shownIntro(intro: List<NoteCard>, met: List<NoteCard>): List<NoteCard> {
        val seen = met.filter { it.chord != null }.map { it.ask }.toMutableSet()
        return intro.filter { it.chord == null || it.ask == ChordAsk.PLAY || seen.add(it.ask) }
    }

    /** "From C E G: C→B, E→F, G stays." The I chord in root position on the nearest home note. */
    fun movesFromI(c: ChordSpec): String {
        val low = c.notes.first()
        var t = Pitch(low.diatonic)
        while (t.letter != c.key.tonic) t = Pitch(t.diatonic + 1)
        val i = listOf(0, 2, 4).map { val p = Pitch(t.diatonic + it); Pitch(p.diatonic, c.key.alter(p.letter)) }
        val moves = i.zip(c.sounding).joinToString(", ") { (a, b) -> if (a == b) "${a.letterLabel} stays" else "${a.letterLabel}→${b.letterLabel}" }
        return "From ${i.joinToString(" ") { it.letterLabel }}: $moves."
    }

    fun hint(card: NoteCard, given: Int): String {
        val c = card.chord!!
        return when (card.ask) {
            ChordAsk.PLAY -> {
                val sounding = c.sounding
                val slip = sounding.firstOrNull { it.accidental != 0 && it.natural.midi == given }
                val octave = sounding.firstOrNull { it.midi != given && Math.floorMod(it.midi - given, 12) == 0 }
                val signed = c.notes.firstOrNull { it.accidental != 0 && it.natural.midi == given }
                val first = when {
                    signed != null -> "You played ${signed.natural.letterLabel}, but there's a ${if (signed.accidental > 0) "sharp" else "flat"} in front of it: ${signed.letterLabel}. "
                    slip != null -> "You played ${slip.natural.letterLabel}, but the key signature makes every ${slip.letter.name} ${article(slip.letterLabel)} ${slip.letterLabel}. "
                    octave != null -> "Right note, wrong octave: play the ${octave.letterLabel} that is written. "
                    else -> ""
                }
                first + "Play ${c.played}. " + if (first.isEmpty()) shape(c) else ""
            }
            ChordAsk.NAME -> "${c.name}: its root is ${c.root.letterLabel}. " + shape(c)
            ChordAsk.NUMERAL -> {
                val wrong = Degree.fromAnswer(given)
                "Count up the scale from ${c.key.short}: " + numeralLadder(c.key) +
                    " ${c.root.letterLabel} is ${c.degree.romanIn(c.key).removeSuffix("7")}." +
                    (if (wrong != null) " (${wrong.romanIn(c.key)} would be ${nameOf(c.key, wrong)}.)" else "")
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
