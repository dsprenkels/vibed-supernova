package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordTest {
    private val chordCards = Curriculum.allNotes.filter { it.chord != null }

    @Test fun everyWrittenChordIsRight() {
        for (card in chordCards) {
            val c = card.chord!!
            val tones = c.tones
            val played = c.sounding.map { it.letterLabel }
            // Only the chord's own notes, each at most once, written low to high.
            assertTrue("${card.id}: $played vs $tones", played.all { it in tones })
            assertEquals(played.size, played.toSet().size)
            assertEquals(c.notes, c.notes.sortedBy { it.diatonic })
            if (c.handPosition) {
                // Short V7: 3rd at the bottom, root on top, no 5th.
                assertEquals(listOf(tones[1], tones[3], tones[0]), played)
            } else {
                assertEquals(tones.size, played.size)
                assertEquals(tones[listOf(0, 1, 2)[c.inversion]], played.first())
            }
            assertEquals(card, NoteCard.parse(card.id))
        }
    }

    @Test fun namesAndNumerals() {
        val g = Curriculum.stage("chordsG").newNotes.map { it.chord!! }.distinct()
        assertEquals(listOf("G", "D7", "C"), g.map { it.name })
        assertEquals("F♯ C D", g[1].played)
        assertEquals(listOf("B♭", "F7", "E♭"), Curriculum.stage("chordsBb").newNotes.map { it.chord!!.name }.distinct())
        assertEquals("F7 (V7 in B♭ major)", Curriculum.stage("chordsBb").newNotes[3].chord!!.title)
        assertEquals("C (1) D (2) E (3) F (4) G (5).", ChordHelp.numeralLadder(MajorKey.C))
    }

    @Test fun answering() {
        val c = ChordSpec(MajorKey.C, Degree.IV, 2, listOf("C3", "F3", "A3").map { Pitch.parse(it) })
        val play = NoteCard.chord(Clef.BASS, c, ChordAsk.PLAY)
        assertTrue(play.acceptsAll(listOf(57, 48, 53)))
        assertFalse(play.acceptsAll(listOf(48, 53)))
        assertFalse(play.acceptsAll(listOf(48, 53, 57, 60)))
        val name = NoteCard.chord(Clef.BASS, c, ChordAsk.NAME)
        assertTrue(name.accepts(65) && name.accepts(41))
        assertFalse(name.accepts(48))
        val num = NoteCard.chord(Clef.BASS, c, ChordAsk.NUMERAL)
        assertTrue(num.accepts(Degree.IV.answerCode))
        assertFalse(num.accepts(Degree.I.answerCode))
        assertTrue(ChordHelp.hint(num, Degree.V7.answerCode).contains("(V7 would be G7.)"))
        // A lesson session takes the whole chord as one answer.
        val session = LessonSession(LessonPlan(LessonKind.LESSON, "chordsC", emptyList(), listOf(play)), 5)
        assertTrue(session.answerAll(listOf(48, 53, 57), 3000).correct)
    }

    @Test fun chordStagesAndMix() {
        assertEquals(9, Curriculum.stage("chordsC").newNotes.size)
        assertTrue(Curriculum.stage("chordsC").newNotes.all { it.clef == Clef.BASS })
        assertEquals(15, Curriculum.stage("inversions").newNotes.size)
        val mix = Curriculum.mixPool(Curriculum.stage(Curriculum.CHORD_MIX))
        assertTrue(mix.isNotEmpty() && mix.all { it.chord != null })
        // Chords and key signatures stay apart.
        assertTrue(Curriculum.mixPool(Curriculum.stage(Curriculum.KEY_MIX)).none { it.chord != null })
        assertTrue(PracticeNotes.of(PracticeNotes.Preset.CHORDS)!!.size == chordCards.size)
    }
}
