package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameTest {
    private val now = 1_800_000_000_000L
    private val today = now / DAY

    /** Plays a whole lesson, answering every question with [answerFor]. */
    private fun play(s: GameState, kind: LessonKind = LessonKind.LESSON, ms: Long = 1500, seed: Int = 1,
                     at: Long = now, answerFor: (NoteCard) -> Int = { it.pitch.midi }): LessonOutcome {
        val plan = Planner.plan(s, kind, null, at, Random(seed))
        val session = LessonSession(plan, s.heartsNow(at))
        var guard = 0
        while (!session.finished && guard++ < 500) {
            val c = session.current!!
            session.answer(answerFor(c), ms)
        }
        return Scoring.finish(s, session, at, at / DAY)
    }

    @Test fun firstLessonIntroducesThreeLandmarks() {
        val plan = Planner.plan(GameState(), LessonKind.LESSON, null, now, Random(1))
        assertEquals(listOf(NoteCard.treble("G4"), NoteCard.bass("F3"), NoteCard.treble("C4")), plan.intro)
        assertEquals(Planner.LESSON_SIZE, plan.questions.size)
        assertTrue(plan.questions.all { it in plan.intro })
        // Not a fixed pattern: the order differs between lessons.
        val other = Planner.plan(GameState(), LessonKind.LESSON, null, now, Random(2))
        assertTrue(plan.questions != other.questions)
    }

    @Test fun perfectLessonGivesXpStreakAndBoxes() {
        val o = play(GameState())
        assertEquals(20 * 2 + 10 + 5, o.xp)
        assertEquals(1, o.state.streak)
        assertTrue(o.streakExtended)
        assertTrue(o.goalReached)
        assertEquals(1, o.state.mem(NoteCard.treble("G4")).box) // once per lesson
        assertEquals(GameState.MAX_HEARTS, o.state.heartsNow(now))
    }

    @Test fun boxesMoveOncePerLessonAndUnlockTheNextStage() {
        var s = GameState()
        repeat(8) { i -> s = play(s, seed = i, at = now + i * HOUR).state }
        val first = Curriculum.stages[0]
        assertTrue(Progress.isComplete(s, first))
        assertTrue(Progress.isUnlocked(s, Curriculum.stages[1]))
        assertTrue(Curriculum.indexOf(Progress.frontier(s).id) >= 1)
    }

    @Test fun slowAnswersDoNotPromote() {
        val o = play(GameState(), ms = 6000)
        assertEquals(0, o.state.mem(NoteCard.treble("G4")).box)
        assertEquals(1, o.state.streak)
    }

    @Test fun mistakesCostHeartsAndComeBack() {
        val g4 = NoteCard.treble("G4")
        val plan = Planner.plan(GameState(), LessonKind.LESSON, null, now, Random(3))
        val session = LessonSession(plan, 5)
        while (session.current != g4) session.answer(session.current!!.pitch.midi, 1000)
        val before = session.total
        session.answer(0, 1000)
        assertEquals(4, session.hearts)
        assertEquals(before + 2, session.total) // asked again twice
        assertEquals(g4, session.answers.last().card)
        val retryAt = (1..4).map { session.current.also { c -> session.answer(c!!.pitch.midi, 1000) } }
        assertTrue(g4 in retryAt)
    }

    @Test fun outOfHeartsEndsTheLesson() {
        val o = play(GameState(), answerFor = { 0 })
        assertEquals(0, o.state.heartsNow(now))
        assertEquals(0, o.state.streak)
        assertEquals(0, o.state.lessonsDone)
        // Hearts come back over time.
        assertEquals(1, o.state.heartsNow(now + GameState.HEART_REFILL_MS))
        assertEquals(5, o.state.heartsNow(now + 10 * GameState.HEART_REFILL_MS))
    }

    @Test fun reviewEarnsAHeart() {
        var s = play(GameState()).state.withHearts(2, now)
        s = play(s, kind = LessonKind.REVIEW).state
        assertEquals(3, s.heartsNow(now))
    }

    @Test fun newNotesSlowDownWhenAccuracyDrops() {
        val active = listOf(NoteCard.treble("G4"))
        val learned = GameState(memory = mapOf("T:G4" to NoteMemory(box = 2)))
        assertEquals(2, Planner.newNoteCount(learned.copy(recent = List(20) { true }), active))
        assertEquals(1, Planner.newNoteCount(learned.copy(recent = List(17) { true } + List(3) { false }), active))
        assertEquals(0, Planner.newNoteCount(learned.copy(recent = List(14) { true } + List(6) { false }), active))
    }

    @Test fun laterLessonsInterleaveEarlierNotes() {
        var s = GameState()
        repeat(12) { i -> s = play(s, seed = i, at = now + i * HOUR).state }
        val stage = Progress.frontier(s)
        assertTrue(Curriculum.indexOf(stage.id) >= 1)
        val plan = Planner.plan(s, LessonKind.LESSON, stage, now + 3 * DAY, Random(5))
        val earlier = Curriculum.stages.take(Curriculum.indexOf(stage.id)).flatMap { it.newNotes }.toSet()
        assertTrue(plan.questions.any { it in earlier })
        assertTrue(plan.questions.any { it in stage.newNotes })
    }

    @Test fun streakCountsDays() {
        var s = play(GameState()).state
        s = play(s, at = now + DAY).state
        assertEquals(2, s.streak)
        s = play(s, at = now + DAY + HOUR).state
        assertEquals(2, s.streak)
        assertEquals(0, s.streakOn(today + 3))
        s = play(s, at = now + 4 * DAY).state
        assertEquals(1, s.streak)
        assertEquals(2, s.bestStreak)
    }

    @Test fun speedRoundKeepsBest() {
        val s = play(GameState()).state
        val plan = Planner.plan(s, LessonKind.SPEED, null, now, Random(1))
        val session = LessonSession(plan, 0)
        repeat(12) { session.answer(session.current!!.pitch.midi, 800) }
        session.answer(0, 800)
        assertFalse(session.finished) // speed rounds don't end on mistakes
        val o = Scoring.finish(s, session, now, today)
        assertEquals(12, o.state.speedBest)
        assertTrue(o.newBest)
        assertEquals(s.mem(NoteCard.treble("G4")).box, o.state.mem(NoteCard.treble("G4")).box)
    }

    @Test fun levels() {
        assertEquals(1, Levels.levelFor(0))
        assertEquals(2, Levels.levelFor(50))
        assertEquals(2, Levels.levelFor(149))
        assertEquals(3, Levels.levelFor(150))
    }

    @Test fun scaffoldsFade() {
        val s = GameState(memory = mapOf("T:G4" to NoteMemory(box = 2), "T:A4" to NoteMemory(box = 1)))
        assertFalse(s.scaffoldFor(NoteCard.treble("G4")))
        assertTrue(s.scaffoldFor(NoteCard.treble("A4")))
        assertTrue(s.copy(letterLabels = LetterLabels.ON).scaffoldFor(NoteCard.treble("G4")))
        assertFalse(s.copy(letterLabels = LetterLabels.OFF).scaffoldFor(NoteCard.treble("A4")))
    }

    @Test fun codecRoundTrip() {
        var s = play(GameState()).state
        s = s.copy(letterLabels = LetterLabels.ON, keySound = false, selectedStage = "cs",
            reminder = ReminderState(enabled = true, hour = 8, minute = 30, ignoredInARow = 2))
        assertEquals(s, Codec.decode(Codec.encode(s)))
        assertEquals(GameState(), Codec.decode(null))
        assertEquals(GameState(xp = 7), Codec.decode("xp=7\nnote=broken\nwhat=ever\n"))
    }

    @Test fun unlockingIsPermanent() {
        var s = GameState()
        repeat(8) { i -> s = play(s, seed = i, at = now + i * HOUR).state }
        assertTrue(Progress.isUnlocked(s, Curriculum.stages[1]))
        // A later mistake on a stage-1 note doesn't lock stage 2 again.
        val g4 = NoteCard.treble("G4")
        s = s.copy(memory = s.memory + (g4.id to s.mem(g4).copy(box = 1)))
        assertTrue(Progress.isUnlocked(s, Curriculum.stages[1]))
        assertEquals(s, Codec.decode(Codec.encode(s)))
    }

    @Test fun shortSpeedRoundDoesNotCountForStreak() {
        val s = play(GameState()).state.copy(streak = 0, lastPracticeDay = -1)
        val session = LessonSession(Planner.plan(s, LessonKind.SPEED, null, now, Random(1)), 5)
        session.answer(session.current!!.pitch.midi, 500)
        assertEquals(0, Scoring.finish(s, session, now, today).state.streak)
    }

    @Test fun heartsNeverNegative() {
        val s = GameState(hearts = 0, heartsAt = now)
        assertEquals(0, s.heartsNow(now - HOUR))
    }

    @Test fun newSharpComesWithItsPlainNote() {
        // Everything up to the sharps stage learned; the sharps lesson must ask F4 next to F♯4.
        val mem = Curriculum.notesUpTo("blackmix").filter { it.pitch.accidental == 0 }.associate { it.id to NoteMemory(box = 3) }
        val s = GameState(memory = mem, unlockedUpTo = Curriculum.indexOf("sharps"))
        val plan = Planner.plan(s, LessonKind.LESSON, Curriculum.stage("sharps"), 0L, kotlin.random.Random(3))
        for (c in plan.intro) assertTrue("${c.id} without its plain note", NoteCard(c.clef, c.pitch.natural) in plan.questions)
        val mix = Curriculum.mixPool(Curriculum.stage(Curriculum.BLACK_MIX))
        assertTrue(mix.any { it.pitch.accidental != 0 } && mix.any { it == NoteCard.treble("F4") })
    }
}
