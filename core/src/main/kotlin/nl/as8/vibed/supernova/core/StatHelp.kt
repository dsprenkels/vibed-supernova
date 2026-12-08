package nl.as8.vibed.supernova.core

/** The counters in the top bar of the home screen. */
enum class Stat { LEVEL, STREAK, XP, HEARTS }

/** What a top-bar counter means, with your own numbers filled in. Shown when you tap it. */
data class StatHelp(val title: String, val body: String)

object StatHelps {
    fun of(stat: Stat, s: GameState, now: Long, today: Long): StatHelp = when (stat) {
        Stat.LEVEL -> {
            val next = Levels.threshold(s.level + 1) - s.xp
            StatHelp(
                "Level ${s.level}",
                "Your level grows with your XP. $next more XP to reach level ${s.level + 1}.",
            )
        }
        Stat.STREAK -> {
            val n = s.streakOn(today)
            val todayLine = if (s.practisedOn(today)) "Today already counts. See you tomorrow!"
            else if (n > 0) "Not done yet today: practise before midnight to keep it."
            else "Finish something today to start a new streak."
            StatHelp(
                if (n == 1) "1-day streak" else "$n-day streak",
                "Days in a row you practised: a finished lesson or practice round, or a speed round with " +
                    "$SPEED_MIN_FOR_STREAK right answers. $todayLine Best so far: ${s.bestStreak} " +
                    (if (s.bestStreak == 1) "day." else "days."),
            )
        }
        Stat.XP -> StatHelp(
            "${s.xp} XP",
            "Experience points. +1 for each right answer, +1 more if it took under 2.5 seconds, " +
                "+10 for finishing a lesson and +5 more if it had no mistakes. " +
                "Today: ${s.dailyXpOn(today)} of your ${s.dailyGoal} XP daily goal.",
        )
        Stat.HEARTS -> {
            val h = s.heartsNow(now)
            val refill = s.nextHeartAt(now)?.let { at ->
                val min = ((at - now + MINUTE - 1) / MINUTE).coerceAtLeast(1)
                " Next one in $min min."
            } ?: ""
            StatHelp(
                "$h of ${GameState.MAX_HEARTS} hearts",
                "Every mistake in a lesson costs a heart. With none left, the lesson waits for you. " +
                    "A heart comes back every ${GameState.HEART_REFILL_MS / MINUTE} minutes, " +
                    "and a finished practice round wins one.$refill",
            )
        }
    }
}
