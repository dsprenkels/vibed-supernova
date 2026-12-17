package nl.as8.vibed.supernova.core

const val MINUTE = 60_000L
const val HOUR = 60 * MINUTE
const val DAY = 24 * HOUR

/**
 * What the app remembers about one note card (spaced repetition, Leitner style).
 * [box] goes up by one for each lesson in which the first answer was right and quick,
 * and drops back one star level after a mistake (see [afterMistake]). Higher boxes come back less often.
 */
data class NoteMemory(
    val box: Int = 0,
    val dueAt: Long = 0,
    val seen: Int = 0,
    val correct: Int = 0,
    /** Moving average of the time to a right answer, in ms. 0 = no data yet. */
    val avgMs: Int = 0,
    /** Number of the last lesson that changed [box], so it moves at most once per lesson. */
    val lastLesson: Int = -1,
) {
    val learned: Boolean get() = box >= LEARNED_BOX
    companion object {
        const val MAX_BOX = 6
        /** From this box on a note counts as learned: right and quick in two separate lessons. */
        const val LEARNED_BOX = 2

        /**
         * A mistake drops a note one star level, not to the start (Amber's choice): from
         * ●●●●● to ●●●●, from ●●●● or ●●● to ●●, from ●● to ●. A sixth box drops to five.
         */
        fun afterMistake(box: Int): Int = when {
            box >= 6 -> 5
            box >= 5 -> 4
            box >= 3 -> 2
            else -> minOf(box, 1)
        }
        /** Days until the next review after reaching a box. */
        val INTERVAL_DAYS = intArrayOf(0, 0, 1, 3, 7, 16, 35)
        /** A right answer only counts as fluent (and moves the box up) under this time. */
        fun fluentMs(box: Int) = when {
            box <= 1 -> 4000
            box <= 3 -> 3000
            else -> 2000
        }
    }
}

enum class LetterLabels { OFF, AUTO, ON }

/** The daily reminder. See [Reminders] for the rules. */
data class ReminderState(
    val enabled: Boolean = false,
    val hour: Int = 19,
    val minute: Int = 0,
    /** Reminders sent since you last opened the app or practised. */
    val ignoredInARow: Int = 0,
    /** Switched off by the app after [Reminders.MAX_IGNORED] ignored reminders. */
    val pausedForIgnoring: Boolean = false,
)

/** The rest of a lesson that ran out of hearts: its stage, the questions still to come, and how many were done. */
data class ResumeLesson(val stageId: String, val questions: List<NoteCard>, val done: Int)

data class GameState(
    val memory: Map<String, NoteMemory> = emptyMap(),
    val xp: Int = 0,
    val dailyXp: Int = 0,
    val dailyXpDay: Long = -1,
    val dailyGoal: Int = 30,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val lastPracticeDay: Long = -1,
    val hearts: Int = MAX_HEARTS,
    val heartsAt: Long = 0,
    val lessonsDone: Int = 0,
    val stageLessons: Map<String, Int> = emptyMap(),
    val speedBest: Int = 0,
    /** First-try results of the most recent answers, newest last, for adapting the pace. */
    val recent: List<Boolean> = emptyList(),
    val letterLabels: LetterLabels = LetterLabels.AUTO,
    val keySound: Boolean = true,
    val reminder: ReminderState = ReminderState(),
    val selectedStage: String? = null,
    /**
     * Notes (card ids) that Practice and Speed use; null = all notes. May hold notes you
     * haven't met yet: those join once you meet them. See [PracticeNotes].
     */
    val practiceNotes: Set<String>? = null,
    /** A lesson that stopped because you ran out of hearts, to pick up where you left off. */
    val resume: ResumeLesson? = null,
    /** Highest stage index ever unlocked. Unlocking is permanent: a later mistake doesn't lock a stage again. */
    val unlockedUpTo: Int = 0,
    /** Counts every recorded lesson, finished or not, so each one can move a note's box once. */
    val sessionNo: Int = 0,
    /** Most stars ever earned per stage. Stars are kept: a slipped note asks for a refresh instead. */
    val bestStars: Map<String, Int> = emptyMap(),
) {
    fun mem(card: NoteCard) = memory[card.id] ?: NoteMemory()
    fun introduced(card: NoteCard) = memory.containsKey(card.id)
    val introducedCards: List<NoteCard> get() = memory.keys.map { NoteCard.parse(it) }

    /** Share of first tries that were right, over the last answers (1.0 when there is too little data). */
    val recentAccuracy: Double
        get() = if (recent.size < 8) 1.0 else recent.count { it }.toDouble() / recent.size

    fun heartsNow(now: Long): Int =
        if (hearts >= MAX_HEARTS) MAX_HEARTS
        // Clamp: a clock set backwards must not take hearts away.
        else minOf(MAX_HEARTS, maxOf(0, hearts) + (maxOf(0L, now - heartsAt) / HEART_REFILL_MS).toInt())

    /** When the next heart comes back, or null when full. */
    fun nextHeartAt(now: Long): Long? {
        val h = heartsNow(now)
        if (h >= MAX_HEARTS) return null
        val refilled = (now - heartsAt) / HEART_REFILL_MS
        return heartsAt + (refilled + 1) * HEART_REFILL_MS
    }

    fun withHearts(n: Int, now: Long): GameState {
        val current = heartsNow(now)
        val target = n.coerceIn(0, MAX_HEARTS)
        // Keep the time already counted towards the next heart.
        val at = if (current >= MAX_HEARTS) now else heartsAt + ((now - heartsAt) / HEART_REFILL_MS) * HEART_REFILL_MS
        return copy(hearts = target, heartsAt = at)
    }

    fun streakOn(today: Long): Int = if (lastPracticeDay >= today - 1) streak else 0
    fun dailyXpOn(today: Long): Int = if (dailyXpDay == today) dailyXp else 0
    fun practisedOn(today: Long) = lastPracticeDay == today

    val level: Int get() = Levels.levelFor(xp)

    /**
     * Scaffolds (letters on the keys, landmark labels next to the staff) are shown while
     * a note is new and fade away once it is learned, unless you turn them on or off.
     */
    fun scaffoldFor(card: NoteCard?): Boolean = when (letterLabels) {
        LetterLabels.ON -> true
        LetterLabels.OFF -> false
        LetterLabels.AUTO -> card == null || mem(card).box < NoteMemory.LEARNED_BOX
    }

    companion object {
        const val MAX_HEARTS = 5
        const val HEART_REFILL_MS = 30 * MINUTE
        const val RECENT_WINDOW = 40
    }
}

object Levels {
    /** Total XP needed to reach [level]: 0, 50, 150, 300, 500, … */
    fun threshold(level: Int) = 25 * level * (level - 1)
    fun levelFor(xp: Int): Int {
        var l = 1
        while (threshold(l + 1) <= xp) l++
        return l
    }
}

/** Where you are on the map. */
object Progress {
    fun stageIndexUnlocked(s: GameState, index: Int): Boolean {
        val stage = Curriculum.stages[index]
        if (stage.kind != StageKind.NOTES) return false
        // "Coming soon" stages don't block the way: the previous playable stage counts.
        val prev = Curriculum.stages.take(index).lastOrNull { it.kind == StageKind.NOTES }
        return prev == null || index <= s.unlockedUpTo || isComplete(s, prev)
    }

    /** Records every stage that is open now, so it stays open. */
    fun withUnlocks(s: GameState): GameState {
        var hi = s.unlockedUpTo
        for (i in Curriculum.stages.indices) if (i > hi && stageIndexUnlocked(s, i)) hi = i
        return if (hi == s.unlockedUpTo) s else s.copy(unlockedUpTo = hi)
    }

    fun isUnlocked(s: GameState, stage: Stage) = stageIndexUnlocked(s, Curriculum.indexOf(stage.id))

    fun isComplete(s: GameState, stage: Stage): Boolean = stars(s, stage) >= 1

    /** Dots a note needs for each star: ●● = ★, ●●●● = ★★, ●●●●● = ★★★. */
    val STAR_DOTS = intArrayOf(2, 4, 5)

    /** The stars shown: the most ever earned, so a slip never takes one away. */
    fun stars(s: GameState, stage: Stage): Int = maxOf(s.bestStars[stage.id] ?: 0, liveStars(s, stage))

    /** The cards a stage's stars count: its new notes, or for a mix stage everything it mixes. */
    fun cardsOf(stage: Stage): List<NoteCard> = stage.newNotes.ifEmpty { Curriculum.mixPool(stage) }

    /** Remembers newly earned stars (see [GameState.bestStars]). */
    fun withBestStars(s: GameState): GameState {
        val best = s.bestStars.toMutableMap()
        for (st in Curriculum.stages) {
            val live = liveStars(s, st)
            if (live > (best[st.id] ?: 0)) best[st.id] = live
        }
        return if (best == s.bestStars) s else s.copy(bestStars = best)
    }

    /** Dots shown for a note: 0 to 5 (a 6th box shows as a full row). */
    fun dots(s: GameState, card: NoteCard): Int = minOf(s.mem(card).box, 5)

    /** A note that once had more dots than its stage's stars need, and slipped below. */
    fun needsRefresh(s: GameState, stage: Stage, card: NoteCard): Boolean {
        val st = stars(s, stage)
        return st >= 1 && s.introduced(card) && s.mem(card).box < STAR_DOTS[st - 1]
    }

    /** The next star and how close it is. [star] is 1 to 3, or 4 when all three are earned. */
    data class NextStar(val star: Int, val ready: Int, val total: Int, val fraction: Double, val lessonsDone: Int, val lessonsNeeded: Int)

    fun nextStar(s: GameState, stage: Stage): NextStar {
        val cards = cardsOf(stage)
        val star = stars(s, stage) + 1
        val lessons = minOf(s.stageLessons[stage.id] ?: 0, 2)
        val needLessons = if (stage.newNotes.isEmpty() && star == 1) 2 else 0
        if (star > 3 || cards.isEmpty()) return NextStar(4, cards.size, cards.size, 1.0, lessons, needLessons)
        val t = STAR_DOTS[star - 1]
        val ready = cards.count { s.mem(it).box >= t }
        // Every dot counts, so each good lesson moves the bar, not only a note crossing the line.
        var frac = cards.sumOf { minOf(s.mem(it).box, t) }.toDouble() / (t * cards.size)
        if (needLessons > 0) frac = (frac + lessons / 2.0) / 2
        return NextStar(star, ready, cards.size, frac, lessons, needLessons)
    }

    /** A stage's cards, weakest first: fewest dots, then slowest. Notes you haven't met come last. */
    fun weakest(s: GameState, stage: Stage): List<NoteCard> =
        cardsOf(stage).sortedWith(compareBy({ !s.introduced(it) }, { s.mem(it).box }, { -s.mem(it).avgMs }))

    /** The cards that still need dots for the next star, weakest first. */
    fun stillNeeded(s: GameState, stage: Stage): List<NoteCard> {
        val star = stars(s, stage) + 1
        if (star > 3) return emptyList()
        return weakest(s, stage).filter { s.mem(it).box < STAR_DOTS[star - 1] }
    }

    /** Stars from the notes as they are now: the weakest note decides. Mix stages also need two lessons. */
    fun liveStars(s: GameState, stage: Stage): Int {
        if (stage.kind != StageKind.NOTES) return 0
        val notes = stage.newNotes.ifEmpty { Curriculum.mixPool(stage) }
        if (notes.isEmpty()) return 0
        if (stage.newNotes.isEmpty() && (s.stageLessons[stage.id] ?: 0) < 2) return 0
        val minBox = notes.minOf { s.mem(it).box }
        return STAR_DOTS.count { minBox >= it }
    }

    /** 0.0 to 1.0, towards the first star. */
    fun fraction(s: GameState, stage: Stage): Double {
        val notes = stage.newNotes.ifEmpty { Curriculum.mixPool(stage) }
        if (notes.isEmpty()) return 0.0
        val noteFrac = notes.sumOf { minOf(s.mem(it).box, NoteMemory.LEARNED_BOX) }.toDouble() /
            (notes.size * NoteMemory.LEARNED_BOX)
        if (stage.newNotes.isNotEmpty()) return noteFrac
        val lessons = minOf(s.stageLessons[stage.id] ?: 0, 2) / 2.0
        return (noteFrac + lessons) / 2
    }

    /** The furthest unlocked stage: where "Start" takes you by default. */
    fun frontier(s: GameState): Stage {
        val playable = Curriculum.stages.withIndex().filter { stageIndexUnlocked(s, it.index) }
        return playable.lastOrNull { !isComplete(s, it.value) }?.value ?: playable.last().value
    }

    /** The stage shown in the panel on the map: the one you tapped, even if it is still locked. */
    fun selected(s: GameState): Stage =
        s.selectedStage?.let { id -> Curriculum.stages.firstOrNull { it.id == id } }
            ?.takeIf { it.kind == StageKind.NOTES } ?: current(s)

    /** A locked stage you can test out to: any later lesson stage. */
    fun canTestOut(s: GameState, stage: Stage) = stage.kind == StageKind.NOTES && !isUnlocked(s, stage)

    fun current(s: GameState): Stage =
        s.selectedStage?.let { id -> Curriculum.stages.firstOrNull { it.id == id } }
            ?.takeIf { isUnlocked(s, it) } ?: frontier(s)
}
