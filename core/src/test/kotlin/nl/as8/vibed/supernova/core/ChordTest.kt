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
        assertEquals("F7 (V7 in B♭ major)", Curriculum.stage("chordsBb").newNotes[1].chord!!.title)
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

    @Test fun allChordsArePlayedBeforeTheyAreNamedOrNumbered() {
        val asks = Curriculum.stage("chordsC").newNotes.map { it.ask }
        assertEquals(List(3) { ChordAsk.PLAY } + List(3) { ChordAsk.NAME } + List(3) { ChordAsk.NUMERAL }, asks)
        assertEquals("C (I) · G7 (V7) · F (IV)", Curriculum.stage("chordsC").subtitle)
    }

    @Test fun oneIntroPerChordAndPerNewQuestion() {
        val c = Curriculum.stage("chordsC").newNotes
        assertEquals(listOf(c[1], c[2], c[3]), ChordHelp.shownIntro(listOf(c[1], c[2], c[3], c[4]), listOf(c[0])))
        // Once naming has been met, a new chord's name card needs no intro.
        assertEquals(listOf(c[6]), ChordHelp.shownIntro(listOf(c[5], c[6], c[7]), c.take(5)))
    }

    @Test fun hintsPointAtTheActualSlip() {
        val d7 = Curriculum.stage("chordsG").newNotes[1] // F♯ C D
        assertTrue(mistakeHint(d7, Pitch.parse("F2").midi).startsWith("You played F, but the key signature makes every F an F♯."))
        assertTrue(mistakeHint(d7, Pitch.parse("D4").midi).startsWith("Right note, wrong octave"))
        val g7 = Curriculum.stage("chordsC").newNotes[1]
        val about = ChordHelp.about(g7.chord!!)
        assertTrue(about, about.contains("the upper one, G, is the root") && about.contains("F is the chord's 7th") && about.contains("From C E G: C→B, E→F, G stays."))
        val iv = Curriculum.stage("chordsC").newNotes[2]
        assertTrue(ChordHelp.about(iv.chord!!).contains("C stays, E→F, G→A"))
        assertTrue(ChordHelp.about(Curriculum.stage("inversions").newNotes.first { it.chord!!.degree == Degree.V }.chord!!).contains("G7 without its 7th"))
    }

    @Test fun minorKeysFollowFAndC() {
        val ids = Curriculum.stages.map { it.id }
        assertTrue(ids.indexOf("chordsF") < ids.indexOf("keyminor"))
        assertEquals(ids.indexOf("keyminor") + 1, ids.indexOf("chordsDm"))
        assertEquals(ids.indexOf("keyminor") + 2, ids.indexOf("chordsAm"))
        assertTrue(ids.indexOf("chordsAm") < ids.indexOf("keyD"))
        val chords = (Curriculum.stage("chordsDm").newNotes + Curriculum.stage("chordsAm").newNotes).map { it.chord!! }.distinct()
        assertEquals(listOf("Dm", "A7", "Gm", "Am", "E7", "Dm"), chords.map { it.name })
        assertEquals(listOf("i", "V7", "iv", "i", "V7", "iv"), chords.map { it.degree.romanIn(it.key) })
        assertEquals(listOf("A", "C♯", "E", "G"), chords[1].tones)
        assertEquals(listOf("C♯", "G", "A"), chords[1].played.split(" "))
        assertEquals(listOf("G", "B♭", "D"), chords[2].tones)
        assertEquals("Dm (iv in A minor)", chords[5].title)
        assertEquals("Chords in D minor", Curriculum.stage("chordsDm").title)
        assertEquals("D E F G A B♭ C♯ D", harmonicMinor(MajorKey.DM))
        assertTrue(ChordHelp.about(chords[1]).contains("From D F A: D→C♯, F→G, A stays."))
        val a7 = Curriculum.stage("chordsDm").newNotes[1]
        assertTrue(mistakeHint(a7, Pitch.parse("C3").midi).startsWith("You played C, but there's a sharp in front of it: C♯."))
    }

    @Test fun minorKeyNames() {
        val dm = NoteCard.keyName(Clef.TREBLE, MajorKey.DM)
        assertEquals("D minor", dm.label)
        assertTrue(dm.accepts(Pitch.parse("D5").midi))
        assertTrue(mistakeHint(dm, Pitch.parse("F4").midi).startsWith("F is the major key with this signature"))
        assertTrue(keyNameHint(MajorKey.AM).replace('\u00A0', ' ').contains("C → B → B♭ → A") && keyNameHint(MajorKey.AM).contains("6th note of the C major scale: A"))
        val cs = Curriculum.stage("keyminor").newNotes.first { it.pitch == Pitch.parse("C#5") }
        assertEquals(Pitch.parse("C#5"), cs.sounding)
        assertTrue(mistakeHint(cs, Pitch.parse("C5").midi).contains("raised to C♯"))
        assertEquals(cs, NoteCard.parse(cs.id))
        assertEquals(MajorKey.F, MajorKey.DM.relativeMajor)
    }
}
