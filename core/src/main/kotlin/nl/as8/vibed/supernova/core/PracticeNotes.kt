package nl.as8.vibed.supernova.core

/** Which notes Practice and Speed rounds use, and quick ways to pick them. */
object PracticeNotes {
    enum class Preset(val label: String) { ALL("All"), TREBLE("Treble"), BASS("Bass"), LANDMARKS("Landmarks"), LEDGER("Ledger lines"), ACCIDENTALS("Sharps & flats"), KEYS("Key signatures"), CHORDS("Chords") }

    fun clef(c: Clef): Set<String> = Curriculum.allNotes.filter { it.clef == c }.map { it.id }.toSet()

    /** The selection a preset stands for; null = all notes, including ones added to the app later. */
    fun of(p: Preset): Set<String>? = when (p) {
        Preset.ALL -> null
        Preset.TREBLE -> clef(Clef.TREBLE)
        Preset.BASS -> clef(Clef.BASS)
        Preset.LANDMARKS -> Landmarks.all.map { it.card.id }.toSet()
        Preset.LEDGER -> Curriculum.allNotes.filter { it.ledgerLines.isNotEmpty() }.map { it.id }.toSet()
        Preset.ACCIDENTALS -> Curriculum.allNotes.filter { it.key == null && it.pitch.accidental != 0 }.map { it.id }.toSet()
        Preset.KEYS -> Curriculum.allNotes.filter { it.key != null && it.chord == null }.map { it.id }.toSet()
        Preset.CHORDS -> Curriculum.allNotes.filter { it.chord != null }.map { it.id }.toSet()
    }

    /** The preset that [selection] matches exactly, if any. */
    fun presetOf(selection: Set<String>?): Preset? = Preset.entries.firstOrNull { of(it) == selection }

    fun isOn(s: GameState, card: NoteCard) = s.practiceNotes?.contains(card.id) ?: true

    /** Turns one note on or off. Turning a note off from "all" keeps every other note on. */
    fun toggle(selection: Set<String>?, card: NoteCard): Set<String>? {
        val current = selection ?: Curriculum.allNotes.map { it.id }.toSet()
        val next = if (card.id in current) current - card.id else current + card.id
        return if (next == Curriculum.allNotes.map { it.id }.toSet()) null else next
    }

    /** [cards] that are selected, or all of [cards] when none of them are, so a round is never empty. */
    fun filter(s: GameState, cards: List<NoteCard>): List<NoteCard> {
        val sel = s.practiceNotes ?: return cards
        return cards.filter { it.id in sel }.ifEmpty { cards }
    }

    /** Selected notes you have met: what a practice round will actually ask. */
    fun usable(s: GameState): List<NoteCard> = s.introducedCards.filter { isOn(s, it) }

    /** Short description for the home screen, e.g. "All notes", "Treble", "7 notes". */
    fun summary(s: GameState): String {
        presetOf(s.practiceNotes)?.let { return if (it == Preset.ALL) "All notes" else it.label }
        val n = usable(s).size
        return if (n == 0) "All notes" else if (n == 1) "1 note" else "$n notes"
    }
}
