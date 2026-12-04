package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardTest {
    @Test fun oneFixedWindowPerClef() {
        val cards = Curriculum.notesUpTo("bass")
        val k = KeyboardWindows(cards)
        for (clef in Clef.entries) {
            val ws = cards.filter { it.clef == clef }.map { k.forCard(it) }.toSet()
            assertEquals(clef.name, 1, ws.size)
            val w = ws.single()
            assertTrue(w.last - w.first + 1 in KeyboardWindows.MIN_KEYS..KeyboardWindows.MAX_KEYS)
        }
    }

    @Test fun everyNoteIsOnItsWindow() {
        for (st in Curriculum.playable) {
            val cards = Curriculum.notesUpTo(st.id)
            val k = KeyboardWindows(cards)
            for (c in cards) assertTrue("${st.id} ${c.id}", c.pitch.diatonic in k.forCard(c))
        }
        // Even every note of the game at once.
        val all = KeyboardWindows(Curriculum.allNotes)
        for (c in Curriculum.allNotes) assertTrue(c.id, c.pitch.diatonic in all.forCard(c))
    }

    @Test fun wideRangesSplitInTwo() {
        val ws = KeyboardWindows.fit(Pitch.parse("E3").diatonic, Pitch.parse("F6").diatonic)
        assertEquals(2, ws.size)
        assertTrue(ws.all { it.last - it.first + 1 == KeyboardWindows.MAX_KEYS })
    }
}
