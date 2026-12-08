package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test fun sharpsAndFlats() {
        assertEquals(66, NoteCard.treble("F#4").pitch.midi)
        assertEquals(46, NoteCard.bass("Bb2").pitch.midi)
        assertEquals("F♯4", Pitch.parse("F#4").label)
        assertEquals(NoteCard.treble("F4").position, NoteCard.treble("F#4").position)
        assertEquals(NoteCard.treble("F#4"), NoteCard.parse(NoteCard.treble("F#4").id))
        // Only the common spellings: no E♯, B♯, C♭ or F♭.
        for (st in listOf("sharps", "flats")) for (c in Curriculum.stage(st).newNotes) {
            assertTrue(c.pitch.accidental != 0)
            assertTrue(c.pitch.letter !in if (c.pitch.accidental > 0) listOf(Letter.E, Letter.B) else listOf(Letter.C, Letter.F))
        }
        assertEquals(
            "Read it without the sign: F4, one step down from Treble G (G4). A sharp (♯) raises a note a half step, to the very next key on the right: F♯4.",
            landmarkHint(NoteCard.treble("F#4")),
        )
        assertTrue(landmarkHint(NoteCard.treble("Bb4")).endsWith("B♭ is the same black key as A♯, which you already know."))
        assertEquals("You played F, the note without its sharp. The ♯ means one key to the right: F♯.", mistakeHint(NoteCard.treble("F#4"), 65))
        assertEquals(landmarkHint(NoteCard.treble("F#4")), mistakeHint(NoteCard.treble("F#4"), 67))
        assertEquals("B-flat", spoken(Pitch.parse("Bb2")))
        // A test-out to the sharps stage covers every natural note, nothing more.
        assertTrue(Planner.testOutNotes(Curriculum.stage("sharps")).all { it.pitch.accidental == 0 })
    }
}
