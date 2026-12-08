package nl.as8.vibed.supernova.core

/**
 * Which white keys the on-screen piano shows. Each clef gets one fixed window for the
 * whole lesson, wide enough for every note of that clef in the lesson, so the keyboard
 * never scrolls and only moves when the clef changes. If a clef's notes don't fit in
 * [MAX_KEYS], it gets two fixed windows (low and high) instead.
 */
class KeyboardWindows(cards: List<NoteCard>) {
    private val windows: Map<Clef, List<IntRange>> = Clef.entries.associateWith { clef ->
        val d = cards.filter { it.clef == clef }.flatMap { c -> c.written.map { it.diatonic } }
        if (d.isEmpty()) listOf(home(clef)) else fit(d.min(), d.max())
    }

    /** The window (diatonic numbers of the lowest and highest white key) for [card]. */
    fun forCard(card: NoteCard): IntRange {
        val ws = windows.getValue(card.clef)
        val lo = card.written.minOf { it.diatonic }
        val hi = card.written.maxOf { it.diatonic }
        // Prefer the window where the note (or chord) sits furthest from the edge.
        return ws.filter { lo in it && hi in it }.maxByOrNull { minOf(lo - it.first, it.last - hi) } ?: ws.first()
    }

    companion object {
        const val MIN_KEYS = 11
        const val MAX_KEYS = 15

        /** The keys around a clef's own staff, used when a lesson has no notes in that clef. */
        fun home(clef: Clef): IntRange {
            val mid = clef.pitchAt(4).diatonic
            return (mid - MIN_KEYS / 2)..(mid + MIN_KEYS / 2)
        }

        /** One key of room on both sides, at least [MIN_KEYS] wide, split in two if wider than [MAX_KEYS]. */
        fun fit(lo0: Int, hi0: Int): List<IntRange> {
            var lo = lo0 - 1
            var hi = hi0 + 1
            while (hi - lo + 1 < MIN_KEYS) { lo--; if (hi - lo + 1 < MIN_KEYS) hi++ }
            if (hi - lo + 1 <= MAX_KEYS) return listOf(lo..hi)
            return listOf(lo..(lo + MAX_KEYS - 1), (hi - MAX_KEYS + 1)..hi)
        }
    }
}
