package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TestOutTest {
    private val now = 1_800_000_000_000L
    private val today = now / DAY

    private fun run(s: GameState, target: Stage, wrong: Int): LessonOutcome {
        val plan = Planner.plan(s, LessonKind.TEST_OUT, target, now, Random(2))
        val session = LessonSession(plan, s.heartsNow(now))
        var errors = wrong
        while (!session.finished) {
            val c = session.current!!
            session.answer(if (errors-- > 0) c.pitch.midi + 2 else c.pitch.midi, 1500)
        }
        return Scoring.finish(s, session, now, today)
    }

    @Test fun planCoversEarlierStagesOnly() {
        val target = Curriculum.stage("mix1")
        val plan = Planner.plan(GameState(), LessonKind.TEST_OUT, target, now, Random(1))
        val allowed = Planner.testOutNotes(target).toSet()
        assertEquals(Planner.TEST_OUT_SIZE, plan.questions.size)
        assertTrue(plan.questions.all { it in allowed })
        assertEquals(plan.questions.size, plan.questions.toSet().size) // no repeats
        // Every earlier stage is checked.
        for (st in Curriculum.stages.take(Curriculum.indexOf("mix1"))) assertTrue(st.id, plan.questions.any { it in st.newNotes })
    }

    @Test fun passingUnlocksTheStage() {
        val target = Curriculum.stage("middle")
        assertFalse(Progress.isUnlocked(GameState(), target))
        val o = run(GameState(), target, wrong = 2)
        assertTrue(Progress.isUnlocked(o.state, target))
        assertEquals("middle", Progress.current(o.state).id)
        assertEquals(GameState.MAX_HEARTS, o.state.heartsNow(now))
        assertEquals(1, o.state.streak)
        // A missed note is due again right away.
        assertTrue(o.state.memory.values.any { it.dueAt == now })
    }

    @Test fun tooManyMistakesFails() {
        val target = Curriculum.stage("middle")
        val s = GameState()
        val o = run(s, target, wrong = 3)
        assertFalse(Progress.isUnlocked(o.state, target))
        assertTrue(o.state.memory.isEmpty())
        assertEquals(GameState.MAX_HEARTS, o.state.heartsNow(now))
        assertEquals(0, o.state.streak)
    }

    @Test fun selectedCanBeLocked() {
        val s = GameState(selectedStage = "treble")
        assertEquals("treble", Progress.selected(s).id)
        assertEquals("clefs", Progress.current(s).id)
        assertTrue(Progress.canTestOut(s, Curriculum.stage("treble")))
        assertFalse(Progress.canTestOut(s, Curriculum.stage("clefs")))
    }

    @Test fun practiceCanFocusOnOneClef() {
        val mem = Curriculum.notesUpTo("bass").associate { it.id to NoteMemory(box = 2) }
        val s = GameState(memory = mem, practiceNotes = PracticeNotes.clef(Clef.BASS))
        for (kind in listOf(LessonKind.REVIEW, LessonKind.SPEED)) {
            val plan = Planner.plan(s, kind, null, now, Random(4))
            assertTrue(plan.questions.all { it.clef == Clef.BASS })
        }
        val both = Planner.plan(s.copy(practiceNotes = null), LessonKind.REVIEW, null, now, Random(4))
        assertTrue(both.questions.any { it.clef == Clef.TREBLE })
        assertEquals(s, Codec.decode(Codec.encode(s)))
    }

    @Test fun practiceUsesChosenNotes() {
        val mem = Curriculum.notesUpTo("bass").associate { it.id to NoteMemory(box = 2) }
        val pick = setOf("T:G4", "B:F3", "T:C5")
        val s = GameState(memory = mem, practiceNotes = pick)
        for (kind in listOf(LessonKind.REVIEW, LessonKind.SPEED)) {
            val plan = Planner.plan(s, kind, null, now, Random(7))
            assertTrue(plan.questions.isNotEmpty())
            assertTrue(plan.questions.all { it.id in pick })
        }
        assertEquals("3 notes", PracticeNotes.summary(s))
        assertEquals(s, Codec.decode(Codec.encode(s)))
        // Only notes not met yet: fall back to everything met, never an empty round.
        val unmet = s.copy(practiceNotes = setOf("T:C6"))
        assertTrue(Planner.plan(unmet, LessonKind.REVIEW, null, now, Random(7)).questions.isNotEmpty())
    }

    @Test fun practicePresetsAndToggling() {
        assertEquals(null, PracticeNotes.of(PracticeNotes.Preset.ALL))
        val off = PracticeNotes.toggle(null, NoteCard.treble("G4"))!!
        assertFalse("T:G4" in off)
        assertEquals(Curriculum.allNotes.size - 1, off.size)
        assertEquals(null, PracticeNotes.toggle(off, NoteCard.treble("G4")))
        assertEquals(PracticeNotes.Preset.TREBLE, PracticeNotes.presetOf(PracticeNotes.clef(Clef.TREBLE)))
        assertTrue(PracticeNotes.of(PracticeNotes.Preset.LEDGER)!!.map { NoteCard.parse(it) }.all { it.ledgerLines.isNotEmpty() })
        assertTrue("T:C4" in PracticeNotes.of(PracticeNotes.Preset.LANDMARKS)!!)
        // Old saves stored only a clef.
        assertEquals(PracticeNotes.clef(Clef.BASS), Codec.decode("practiceClef=B\n").practiceNotes)
    }

    @Test fun outOfHeartsCanBeResumed() {
        val s0 = GameState()
        val plan = Planner.plan(s0, LessonKind.LESSON, null, now, Random(1))
        val session = LessonSession(plan, 5)
        repeat(3) { session.answer(session.current!!.pitch.midi, 1000) }
        while (!session.outOfHearts) session.answer(0, 1000)
        val left = session.remaining
        var s = Scoring.finish(s0, session, now, today).state
        assertEquals(left, s.resume!!.questions)
        assertEquals(session.done, s.resume?.done)
        assertEquals(s, Codec.decode(Codec.encode(s)))
        // A practice round doesn't clear it.
        s = Scoring.finish(s, LessonSession(Planner.plan(s, LessonKind.REVIEW, null, now), 5).also { r ->
            while (!r.finished) r.answer(r.current!!.pitch.midi, 1000)
        }, now, today).state
        val resumed = Planner.resumePlan(s)!!
        assertEquals(left, resumed.questions)
        assertTrue(resumed.intro.isEmpty())
        val r = LessonSession(resumed, s.heartsNow(now))
        while (!r.finished) r.answer(r.current!!.pitch.midi, 1000)
        val o = Scoring.finish(s, r, now, today)
        assertEquals(null, o.state.resume)
        assertEquals(2, o.state.lessonsDone) // the practice round and the finished lesson
        assertEquals(1, o.state.streak)
    }
}
