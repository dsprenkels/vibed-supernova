package nl.as8.vibed.supernova.core

import kotlin.random.Random

enum class LessonKind {
    /** A lesson on one stage of the map. Mistakes cost hearts. */
    LESSON,
    /** Practice your weakest and due notes. Costs no hearts and earns one back. */
    REVIEW,
    /** As many notes as you can in 60 seconds. */
    SPEED,
    /**
     * Skip ahead: a short test on everything before a locked stage. Pass it (at most
     * about one mistake in eight, see [Planner.testOutMistakes]) and that stage opens. Costs no hearts.
     */
    TEST_OUT,
}

data class LessonPlan(
    val kind: LessonKind,
    val stageId: String?,
    /** Notes shown for the first time, each with an intro card before the questions. */
    val intro: List<NoteCard>,
    val questions: List<NoteCard>,
    /** Questions already answered before this plan, when it continues an interrupted lesson. */
    val doneBefore: Int = 0,
)

object Planner {
    const val LESSON_SIZE = 20
    const val REVIEW_SIZE = 15
    const val SPEED_SIZE = 300
    /** Times each new note is asked in its first lesson, spread over the lesson. */
    const val NEW_NOTE_REPEATS = 3
    const val TEST_OUT_SIZE = 16

    /** Mistakes allowed in a test-out of [questions] notes (about 1 in 8); one more ends it. */
    fun testOutMistakes(questions: Int) = questions / 8

    /**
     * How many new notes to add. This keeps first-try accuracy near 80–90%:
     * add more when it is easy, none while you are still struggling.
     */
    fun newNoteCount(s: GameState, active: List<NoteCard>): Int {
        // The very first lesson starts with three notes, so it isn't a two-note guessing game.
        if (s.memory.isEmpty()) return 3
        if (active.isEmpty()) return 2
        val acc = s.recentAccuracy
        val stillNew = active.any { s.mem(it).box == 0 }
        return when {
            acc >= 0.9 && !stillNew -> 2
            acc >= 0.9 -> 1
            acc >= 0.8 && !stillNew -> 1
            else -> 0
        }
    }

    /** Higher = more practice needed: low box, slow answers, overdue. */
    fun need(s: GameState, card: NoteCard, now: Long): Double {
        val m = s.mem(card)
        var w = 1.0 / (1 + m.box)
        if (m.avgMs > NoteMemory.fluentMs(m.box)) w += 0.3
        if (m.dueAt <= now) w += 0.4
        return w
    }

    /** The rest of the lesson that ran out of hearts, or null. */
    fun resumePlan(s: GameState): LessonPlan? = s.resume?.let {
        LessonPlan(LessonKind.LESSON, it.stageId, emptyList(), it.questions, doneBefore = it.done)
    }

    fun plan(s: GameState, kind: LessonKind, stage: Stage?, now: Long, rnd: Random = Random.Default): LessonPlan =
        when (kind) {
            LessonKind.LESSON -> planStage(s, stage ?: Progress.current(s), now, rnd)
            LessonKind.REVIEW -> if (stage != null) planStageReview(s, stage, now, rnd) else planReview(s, now, rnd)
            LessonKind.SPEED -> planSpeed(s, now, rnd)
            LessonKind.TEST_OUT -> planTestOut(s, requireNotNull(stage), rnd)
        }

    /** The notes a test-out for [target] covers: everything taught before it. */
    fun testOutNotes(target: Stage): List<NoteCard> =
        Curriculum.stages.take(Curriculum.indexOf(target.id)).flatMap { it.newNotes }

    /**
     * Up to [TEST_OUT_SIZE] different notes from before [target], notes you haven't
     * learned yet first, spread over the stages so each one is checked.
     */
    private fun planTestOut(s: GameState, target: Stage, rnd: Random): LessonPlan {
        val pool = testOutNotes(target)
        val unknown = pool.filter { !s.mem(it).learned }.shuffled(rnd)
        val known = pool.filter { s.mem(it).learned }.shuffled(rnd)
        // Round-robin over stages so a long test still touches every stage.
        val byStage = Curriculum.stages.map { st -> unknown.filter { it in st.newNotes } }.filter { it.isNotEmpty() }
        val spread = mutableListOf<NoteCard>()
        var k = 0
        while (spread.size < unknown.size) { for (l in byStage) if (k < l.size) spread += l[k]; k++ }
        val picked = (spread + known).take(TEST_OUT_SIZE)
        return LessonPlan(LessonKind.TEST_OUT, target.id, emptyList(), arrange(picked, emptyList(), rnd))
    }

    private fun planStage(s: GameState, stage: Stage, now: Long, rnd: Random): LessonPlan {
        val before = Curriculum.stages.take(Curriculum.indexOf(stage.id)).flatMap { it.newNotes }.filter { s.introduced(it) }
        if (stage.newNotes.isEmpty()) {
            // A mix stage: everything so far, interleaved, weakest most often.
            val all = Curriculum.mixPool(stage)
            val pool = all.filter { s.introduced(it) }.ifEmpty { all }
            return LessonPlan(LessonKind.LESSON, stage.id, emptyList(), arrange(weighted(s, pool, LESSON_SIZE, now, rnd), emptyList(), rnd))
        }
        val active = stage.newNotes.filter { s.introduced(it) }
        val pending = stage.newNotes.filter { !s.introduced(it) }
        val fresh = pending.take(newNoteCount(s, active))
        val focus = active + fresh
        val repeatSlots = fresh.size * NEW_NOTE_REPEATS
        val rest = LESSON_SIZE - repeatSlots
        // Interleave earlier notes: due ones first, about a third of the lesson. A sharp or
        // flat brings its plain note along (F with F♯), so you must look at the sign.
        val review = if (before.isEmpty()) emptyList() else {
            val n = rest / 3
            val partners = focus.mapNotNull { Curriculum.partnerOf(it) }.distinct().filter { it in before }.shuffled(rnd).take(n)
            val due = before.filter { s.mem(it).dueAt <= now && it !in partners }.shuffled(rnd)
            (partners + (due + weighted(s, before, n, now, rnd)).take(n - partners.size))
        }
        val fill = if (active.isEmpty()) {
            // Very first lesson of a stage: only the new notes, plus a light review.
            weighted(s, fresh, rest - review.size, now, rnd)
        } else weighted(s, focus, rest - review.size, now, rnd)
        val repeats = fresh.flatMap { c -> List(NEW_NOTE_REPEATS) { c } }
        return LessonPlan(LessonKind.LESSON, stage.id, fresh, arrange(fill + review, repeats, rnd))
    }

    /** [cards] among the chosen practice notes, or all of them if that leaves none. */
    private fun inClef(s: GameState, cards: List<NoteCard>): List<NoteCard> = PracticeNotes.filter(s, cards)

    private fun planReview(s: GameState, now: Long, rnd: Random): LessonPlan {
        val pool = inClef(s, s.introducedCards.ifEmpty { Curriculum.stages.first().newNotes })
        val due = pool.filter { s.mem(it).dueAt <= now }.sortedByDescending { need(s, it, now) }
        val picked = (due.take(REVIEW_SIZE / 2) + weighted(s, pool, REVIEW_SIZE, now, rnd)).take(REVIEW_SIZE)
        return LessonPlan(LessonKind.REVIEW, null, emptyList(), arrange(picked, emptyList(), rnd))
    }

    /** Practice for one stage: its notes you've met, the weakest most often. */
    private fun planStageReview(s: GameState, stage: Stage, now: Long, rnd: Random): LessonPlan {
        val pool = Progress.cardsOf(stage).filter { s.introduced(it) }.ifEmpty { return planReview(s, now, rnd) }
        val weak = Progress.weakest(s, stage).filter { it in pool }.take(3)
        val picked = (weak + weighted(s, pool, REVIEW_SIZE, now, rnd)).take(REVIEW_SIZE)
        return LessonPlan(LessonKind.REVIEW, stage.id, emptyList(), arrange(picked, emptyList(), rnd))
    }

    private fun planSpeed(s: GameState, now: Long, rnd: Random): LessonPlan {
        val met = inClef(s, s.introducedCards)
        val pool = met.filter { s.mem(it).box >= 1 }.ifEmpty { met }.ifEmpty { Curriculum.stages.first().newNotes }
        return LessonPlan(LessonKind.SPEED, null, emptyList(), arrange(weighted(s, pool, SPEED_SIZE, now, rnd), emptyList(), rnd))
    }

    /**
     * [n] picks from [pool], weighted by [need]. Every card comes up at least once while
     * there is room, and no card takes more than half the picks, so a lesson stays mixed.
     */
    fun weighted(s: GameState, pool: List<NoteCard>, n: Int, now: Long, rnd: Random): List<NoteCard> {
        if (pool.isEmpty() || n <= 0) return emptyList()
        val out = pool.shuffled(rnd).take(n).toMutableList()
        val cap = if (pool.size == 1) n else maxOf(1, (n + 1) / 2)
        val count = out.groupingBy { it }.eachCount().toMutableMap()
        while (out.size < n) {
            val open = pool.filter { (count[it] ?: 0) < cap }.ifEmpty { pool }
            val weights = open.map { need(s, it, now) }
            var r = rnd.nextDouble() * weights.sum()
            var i = 0
            while (i < open.size - 1 && r >= weights[i]) { r -= weights[i]; i++ }
            out += open[i]
            count[open[i]] = (count[open[i]] ?: 0) + 1
        }
        return out
    }

    /**
     * Mixes [fill] and the [repeats] of new notes in random order, never asking the same
     * card twice in a row when that can be avoided.
     */
    fun arrange(fill: List<NoteCard>, repeats: List<NoteCard>, rnd: Random): List<NoteCard> {
        val left = (fill + repeats).groupingBy { it }.eachCount().toMutableMap()
        // With very few different notes, strict "never the same twice" turns into a predictable
        // pattern (A B A B ...). Then allow a repeat now and then.
        val repeatChance = if (left.size <= 3) 0.3 else 0.0
        val out = ArrayList<NoteCard>(fill.size + repeats.size)
        var remaining = fill.size + repeats.size
        while (remaining > 0) {
            val last = out.lastOrNull()
            // A card that fills more than half of what is left must go now, or it ends up doubled.
            val allowRepeat = rnd.nextDouble() < repeatChance
            val forced = if (allowRepeat) null else left.entries.firstOrNull { it.value * 2 > remaining && it.key != last }?.key
            val options = left.filter { it.value > 0 && (allowRepeat || it.key != last) }.ifEmpty { left.filter { it.value > 0 } }
            val pick = forced ?: run {
                var r = rnd.nextInt(options.values.sum())
                options.entries.first { e -> (r < e.value).also { r -= e.value } }.key
            }
            out += pick
            left[pick] = left.getValue(pick) - 1
            remaining--
        }
        return out
    }
}

/** One answer given in a lesson. */
/**
 * One answer given in a lesson. [given] holds every key pressed (several for a chord);
 * [givenMidi] is the last one. A Roman-numeral answer is a negative code ([Degree.answerCode]).
 */
data class Answer(val card: NoteCard, val givenMidi: Int, val ms: Long, val firstTry: Boolean, val given: List<Int> = listOf(givenMidi)) {
    val correct: Boolean get() = card.acceptsAll(given)
}

/**
 * A running lesson. Ask [current], call [answer]. A wrong answer brings the note back
 * a few questions later, so you get it right before the lesson ends.
 */
class LessonSession(val plan: LessonPlan, startHearts: Int) {
    private val queue = ArrayDeque(plan.questions)
    private val missed = mutableSetOf<NoteCard>()
    private val asked = mutableSetOf<NoteCard>()
    val answers = mutableListOf<Answer>()
    var hearts = startHearts
        private set

    val current: NoteCard? get() = if (outOfHearts || failed) null else queue.firstOrNull()
    val outOfHearts: Boolean get() = plan.kind == LessonKind.LESSON && hearts <= 0
    /** A test-out with too many mistakes. */
    val allowedMistakes: Int get() = Planner.testOutMistakes(plan.questions.size)
    val failed: Boolean get() = plan.kind == LessonKind.TEST_OUT && mistakes > allowedMistakes
    val passed: Boolean get() = plan.kind == LessonKind.TEST_OUT && finished && !failed
    /** Mistakes you can still make in a test-out. */
    val mistakesLeft: Int get() = (allowedMistakes + 1 - mistakes).coerceAtLeast(0)
    val finished: Boolean get() = current == null
    val total: Int get() = answers.size + queue.size
    /** The questions not asked yet (including the current one). */
    val remaining: List<NoteCard> get() = queue.toList()
    val done: Int get() = answers.size
    val mistakes: Int get() = answers.count { !it.correct }
    val combo: Int get() = answers.takeLastWhile { it.correct }.size

    fun answer(midi: Int, ms: Long): Answer = answerAll(listOf(midi), ms)

    /** Answers with several keys at once: all the notes of a chord, in the order pressed. */
    fun answerAll(midis: List<Int>, ms: Long): Answer {
        val card = queue.removeFirst()
        val first = asked.add(card)
        val a = Answer(card, midis.last(), ms, first, midis)
        answers += a
        if (!a.correct) {
            missed += card
            if (plan.kind == LessonKind.LESSON) hearts--
            if (plan.kind == LessonKind.LESSON || plan.kind == LessonKind.REVIEW) {
                // Bring it back soon, then once more a bit later.
                queue.add(minOf(RETRY_GAP, queue.size), card)
                queue.add(minOf(RETRY_GAP * 3, queue.size), card)
            }
        }
        return a
    }

    fun xpEarned(): Int {
        var xp = 0
        for (a in answers) if (a.correct) {
            xp += 1
            if (plan.kind != LessonKind.SPEED && a.ms <= 2500) xp += 1
        }
        if (plan.kind != LessonKind.SPEED && finished && !outOfHearts && !failed) {
            xp += when (plan.kind) { LessonKind.LESSON -> 10; LessonKind.TEST_OUT -> 20; else -> 5 }
            if (missed.isEmpty() && plan.doneBefore == 0) xp += 5
        }
        return xp
    }

    val firstTryAccuracy: Double
        get() {
            val f = answers.filter { it.firstTry }
            return if (f.isEmpty()) 0.0 else f.count { it.correct }.toDouble() / f.size
        }

    companion object { const val RETRY_GAP = 3 }
}

data class LessonOutcome(
    val state: GameState,
    val xp: Int,
    val streakExtended: Boolean,
    val goalReached: Boolean,
    val levelUp: Boolean,
    val newlyLearned: List<NoteCard>,
    val newBest: Boolean,
    val stageCompleted: Boolean,
    /** Cards that earned a dot in this lesson (besides those newly learned). */
    val dotUp: List<NoteCard> = emptyList(),
    /** Stages that earned a star in this lesson, with their new star count. */
    val newStars: List<Pair<Stage, Int>> = emptyList(),
)

/** Correct answers a speed round needs before it counts for the streak. */
const val SPEED_MIN_FOR_STREAK = 10

object Scoring {
    /**
     * After a passed test-out every note before [target] counts as learned, and mix stages
     * count as played, so [target] opens. Notes you missed in the test are due right away,
     * so they come up again soon.
     */
    private fun passTestOut(s: GameState, target: Stage, session: LessonSession, now: Long): GameState {
        val missed = session.answers.filter { !it.correct }.map { it.card }.toSet()
        val mem = s.memory.toMutableMap()
        for (card in Planner.testOutNotes(target)) {
            val m = mem[card.id] ?: NoteMemory()
            val box = maxOf(m.box, NoteMemory.LEARNED_BOX)
            val due = if (card in missed) now else maxOf(m.dueAt, now + NoteMemory.INTERVAL_DAYS[box] * DAY)
            mem[card.id] = m.copy(box = box, dueAt = due)
        }
        val before = Curriculum.stages.take(Curriculum.indexOf(target.id))
        val lessons = s.stageLessons.toMutableMap()
        for (st in before) if (st.newNotes.isEmpty()) lessons[st.id] = maxOf(lessons[st.id] ?: 0, 2)
        return s.copy(memory = mem, stageLessons = lessons, selectedStage = target.id)
    }

    /** Records the answers of a finished (or abandoned) lesson into the state. */
    fun finish(s0: GameState, session: LessonSession, now: Long, today: Long): LessonOutcome {
        val lessonNo = s0.sessionNo + 1
        val lessonsDone = s0.lessonsDone + 1
        val stage = session.plan.stageId?.let { Curriculum.stage(it) }
        val completedBefore = stage?.let { Progress.isComplete(s0, it) } ?: false
        val mem = s0.memory.toMutableMap()
        val wasLearned = session.answers.map { it.card }.distinct().filter { s0.mem(it).learned }.toSet()
        for (card in session.plan.intro) mem.putIfAbsent(card.id, NoteMemory())
        for (a in session.answers) {
            // A test-out only adds notes you haven't met yet when you pass it (passTestOut).
            if (session.plan.kind == LessonKind.TEST_OUT && a.card.id !in s0.memory) continue
            val m = mem[a.card.id] ?: NoteMemory()
            var n = m.copy(seen = m.seen + 1)
            if (a.correct) {
                n = n.copy(
                    correct = n.correct + 1,
                    avgMs = if (m.avgMs == 0) a.ms.toInt() else ((m.avgMs * 2 + a.ms) / 3).toInt(),
                )
            }
            // Speed rounds record times but don't move boxes: a slip under time pressure is not forgetting.
            if (session.plan.kind == LessonKind.TEST_OUT) {
                // Handled as a whole by passTestOut; a failed test changes nothing.
            } else if (session.plan.kind != LessonKind.SPEED) {
                if (!a.correct) {
                    n = n.copy(box = NoteMemory.afterMistake(n.box), dueAt = now, lastLesson = lessonNo)
                } else if (a.firstTry && n.lastLesson != lessonNo && a.ms <= NoteMemory.fluentMs(m.box)) {
                    val box = minOf(n.box + 1, NoteMemory.MAX_BOX)
                    n = n.copy(box = box, dueAt = now + NoteMemory.INTERVAL_DAYS[box] * DAY, lastLesson = lessonNo)
                }
            }
            mem[a.card.id] = n
        }
        val xp = session.xpEarned()
        val completed = session.finished && !session.outOfHearts && !session.failed
        val firstTries = session.answers.filter { it.firstTry && session.plan.kind != LessonKind.SPEED }.map { it.correct }
        var s = s0.copy(
            memory = mem,
            xp = s0.xp + xp,
            dailyXp = s0.dailyXpOn(today) + xp,
            dailyXpDay = today,
            recent = (s0.recent + firstTries).takeLast(GameState.RECENT_WINDOW),
        )
        var streakExtended = false
        // A speed round counts as practice for the streak once it has some real answers in it.
        val speedCounts = session.plan.kind == LessonKind.SPEED && session.answers.count { it.correct } >= SPEED_MIN_FOR_STREAK
        if (completed || speedCounts) {
            val streak = when (s0.lastPracticeDay) {
                today -> s0.streak
                today - 1 -> s0.streak + 1
                else -> 1
            }
            streakExtended = s0.lastPracticeDay != today
            s = s.copy(
                streak = streak,
                bestStreak = maxOf(s0.bestStreak, streak),
                lastPracticeDay = today,
                lessonsDone = lessonsDone,
                stageLessons = if (stage != null && session.plan.kind != LessonKind.REVIEW) s0.stageLessons + (stage.id to (s0.stageLessons[stage.id] ?: 0) + 1) else s0.stageLessons,
                reminder = Reminders.onPractised(s0.reminder),
            )
        }
        val heartsNow = s0.heartsNow(now)
        s = when (session.plan.kind) {
            LessonKind.LESSON -> s.withHearts(heartsNow - session.mistakes, now)
            LessonKind.REVIEW -> if (completed) s.withHearts(heartsNow + 1, now) else s
            LessonKind.SPEED, LessonKind.TEST_OUT -> s
        }
        if (session.passed && stage != null) s = passTestOut(s, stage, session, now)
        if (session.plan.kind == LessonKind.LESSON && stage != null) {
            s = when {
                // Keep the rest of the lesson for when a heart is back.
                session.outOfHearts -> s.copy(resume = ResumeLesson(stage.id, session.remaining, session.plan.doneBefore + session.done))
                completed -> s.copy(resume = null)
                // Left a resumed lesson halfway: keep only what is still to come.
                session.plan.doneBefore > 0 -> s.copy(resume = ResumeLesson(stage.id, session.remaining, session.plan.doneBefore + session.done))
                // Left a new lesson halfway on purpose: keep any earlier unfinished lesson as it was.
                else -> s
            }
        }
        s = Progress.withUnlocks(Progress.withBestStars(s.copy(sessionNo = lessonNo)))
        val speedScore = if (session.plan.kind == LessonKind.SPEED) session.answers.count { it.correct } else 0
        val newBest = session.plan.kind == LessonKind.SPEED && speedScore > s0.speedBest
        if (newBest) s = s.copy(speedBest = speedScore)
        val learnedNow = session.answers.map { it.card }.distinct().filter { it !in wasLearned && s.mem(it).learned }
        return LessonOutcome(
            state = s,
            xp = xp,
            streakExtended = streakExtended,
            goalReached = s0.dailyXpOn(today) < s0.dailyGoal && s.dailyXp >= s0.dailyGoal,
            levelUp = s.level > s0.level,
            newlyLearned = learnedNow,
            newBest = newBest,
            stageCompleted = stage != null && session.plan.kind == LessonKind.LESSON && !completedBefore && Progress.isComplete(s, stage),
            dotUp = session.answers.map { it.card }.distinct().filter { it !in learnedNow && s.mem(it).box > s0.mem(it).box },
            newStars = Curriculum.stages.mapNotNull { st ->
                val n = Progress.stars(s, st)
                if (n > Progress.stars(s0, st)) st to n else null
            },
        )
    }
}
