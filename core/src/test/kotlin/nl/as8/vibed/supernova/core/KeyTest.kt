package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class KeyTest {
    @Test fun signatures() {
        assertEquals(listOf(Letter.F, Letter.C), MajorKey.D.signature)
        assertEquals(listOf(Letter.B, Letter.E), MajorKey.BB.signature)
        assertEquals("F♯ and C♯", MajorKey.D.signatureNames)
        assertEquals("G A B C D E F♯ G", MajorKey.G.scale)
        assertEquals("B♭ C D E♭ F G A B♭", MajorKey.BB.scale)
        assertEquals("B♭ major", MajorKey.BB.label)
        assertEquals("two flats", MajorKey.BB.signatureWords)
        // The tricks the hints teach really hold.
        for (k in MajorKey.entries.filter { it.count > 0 }) {
            val last = Pitch.of(k.signature.last(), 4, 1).midi
            assertEquals(0, Math.floorMod(last + 1 - Pitch.of(k.tonic, 4, k.tonicAccidental).midi, 12))
        }
        for (k in MajorKey.entries.filter { it.count < -1 }) assertEquals(k.tonic, k.signature[k.signature.size - 2])
    }

    @Test fun notesUnderASignature() {
        val f = NoteCard(Clef.TREBLE, Pitch.parse("F4"), MajorKey.G)
        assertEquals(Pitch.parse("F#4"), f.sounding)
        assertTrue(f.accepts(66))
        assertFalse(f.accepts(65))
        assertEquals("F♯4 in G major", f.label)
        assertEquals(f, NoteCard.parse(f.id))
        val b = NoteCard(Clef.TREBLE, Pitch.parse("B4"), MajorKey.G)
        assertEquals(71, b.sounding.midi)
        assertEquals(Pitch.parse("Bb2"), NoteCard(Clef.BASS, Pitch.parse("B2"), MajorKey.F).sounding)
        assertTrue(keyNoteHint(f).startsWith("The key signature has F♯: every F is played F♯"))
        assertTrue(mistakeHint(f, 65).startsWith("You played F, but the key signature makes every F an F♯."))
    }

    @Test fun nameTheKey() {
        val k = NoteCard.keyName(Clef.BASS, MajorKey.BB)
        assertEquals(k, NoteCard.parse(k.id))
        assertEquals("B♭ major", k.label)
        assertTrue(k.accepts(46) && k.accepts(58) && k.accepts(70))
        assertFalse(k.accepts(47))
        assertTrue(keyNameHint(MajorKey.D).contains("C♯ → D"))
        assertTrue(keyNameHint(MajorKey.BB).contains("second-to-last flat"))
        // Tapping the last sign instead of the key gets its own hint.
        assertEquals("C♯ is the last sharp. The key is a half step higher: D.", mistakeHint(NoteCard.keyName(Clef.TREBLE, MajorKey.D), 61))
        assertEquals("E♭ is the last flat. The key is the flat before it: B♭.", mistakeHint(k, 63))
        assertTrue(keyIntro(MajorKey.G).startsWith("The G major scale is G A B C D E F♯ G."))
        assertTrue(Curriculum.stage("keyG").newNotes.any { it.askKey && it.key == MajorKey.C })
    }

    @Test fun keyStages() {
        for (k in listOf(MajorKey.G, MajorKey.F, MajorKey.D, MajorKey.BB)) {
            val st = Curriculum.stage("key${k.code}")
            assertEquals(2, st.newNotes.count { it.askKey && it.key == k })
            assertTrue(st.newNotes.count { !it.askKey && it.sounding.accidental != 0 } >= 2)
            assertTrue(st.newNotes.any { !it.askKey && it.sounding.accidental == 0 })
            // Every plain partner exists earlier, so it can be mixed in.
            for (c in st.newNotes) Curriculum.partnerOf(c)?.let { assertTrue("${it.id} not taught", it in Curriculum.notesUpTo("finale")) }
        }
        val mix = Curriculum.mixPool(Curriculum.stage(Curriculum.KEY_MIX))
        assertTrue(mix.any { it.askKey } && mix.any { it.key == null })
    }

    @Test fun comingSoonStagesDontBlock() {
        val before = Curriculum.notesUpTo("keyG").filter { it.key == null }.associate { it.id to NoteMemory(box = 2) }
        val mixes = Curriculum.stages.filter { it.newNotes.isEmpty() }.associate { it.id to 2 }
        val s = GameState(memory = before, stageLessons = mixes)
        // "Chords in C" is coming soon; the key of G opens anyway.
        assertTrue(Progress.isUnlocked(s, Curriculum.stage("keyG")))
        assertEquals("keyG", Progress.frontier(s).id)
        val plan = Planner.plan(s, LessonKind.LESSON, Curriculum.stage("keyG"), 0L, Random(2))
        assertTrue(plan.intro.first().askKey)
        assertTrue(plan.questions.any { it.key == null })
    }
}
