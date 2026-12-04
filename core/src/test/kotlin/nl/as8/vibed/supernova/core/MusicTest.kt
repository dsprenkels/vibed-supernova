package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicTest {
    @Test fun midiNumbers() {
        assertEquals(60, Pitch.parse("C4").midi)
        assertEquals(69, Pitch.parse("A4").midi)
        assertEquals(43, Pitch.parse("G2").midi)
        assertEquals(61, Pitch.parse("C#4").midi)
        assertEquals(70, Pitch.parse("Bb4").midi)
        assertEquals(Pitch.parse("B3"), Pitch.parse("C4").step(-1))
    }

    @Test fun whiteKeys() {
        assertEquals(Pitch.parse("C4"), Pitch.whiteKeyForMidi(60))
        assertEquals(Pitch.parse("B3"), Pitch.whiteKeyForMidi(59))
        assertNull(Pitch.whiteKeyForMidi(61))
    }

    @Test fun staffPositions() {
        assertEquals(0, Clef.TREBLE.position(Pitch.parse("E4")))
        assertEquals(2, Clef.TREBLE.position(Pitch.parse("G4")))
        assertEquals(8, Clef.TREBLE.position(Pitch.parse("F5")))
        assertEquals(-2, Clef.TREBLE.position(Pitch.parse("C4")))
        assertEquals(6, Clef.BASS.position(Pitch.parse("F3")))
        assertEquals(10, Clef.BASS.position(Pitch.parse("C4")))
    }

    @Test fun ledgerLines() {
        assertEquals(listOf(-2), NoteCard.treble("C4").ledgerLines)
        assertEquals(listOf(-2), NoteCard.treble("B3").ledgerLines)
        assertEquals(listOf(-2, -4, -6), NoteCard.treble("E3").ledgerLines)
        assertEquals(listOf(10, 12), NoteCard.treble("C6").ledgerLines)
        assertEquals(listOf(10, 12, 14), NoteCard.treble("F6").ledgerLines)
        assertEquals(emptyList<Int>(), NoteCard.treble("D4").ledgerLines)
        assertEquals(listOf(-2, -4, -6), NoteCard.bass("G1").ledgerLines)
        assertEquals(listOf(10, 12, 14), NoteCard.bass("A4").ledgerLines)
    }

    @Test fun everyNoteStaysWithinThreeLedgerLines() {
        for (c in Curriculum.allNotes) assert(c.ledgerLines.size <= 3) { c.id }
        assertEquals(Curriculum.allNotes.size, Curriculum.allNotes.toSet().size)
    }

    @Test fun cardIds() {
        val c = NoteCard.bass("F3")
        assertEquals("B:F3", c.id)
        assertEquals(c, NoteCard.parse(c.id))
    }

    @Test fun landmarkHints() {
        assertEquals("A4: one step up from Treble G (G4).", landmarkHint(NoteCard.treble("A4")))
        assertEquals("D3: one step up from Bass C (C3).", landmarkHint(NoteCard.bass("D3")))
        assertEquals("E3: one step down from Bass F (F3).", landmarkHint(NoteCard.bass("E3")))
        assertEquals("E5: a skip up (line to line, or space to space) from Treble C (C5).", landmarkHint(NoteCard.treble("E5")))
        assert(landmarkHint(NoteCard.treble("G4")).startsWith("G4 is a landmark: Treble G"))
        assertEquals("D5: one step up from Treble C (C5).", landmarkHint(NoteCard.treble("D5")))
        assertEquals("D4: one step up from Middle C (C4).", landmarkHint(NoteCard.treble("D4")))
        assertEquals("B1: one step down from Low C (C2).", landmarkHint(NoteCard.bass("B1")))
    }
}
