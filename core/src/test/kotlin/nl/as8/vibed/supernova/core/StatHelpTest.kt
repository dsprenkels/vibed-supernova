package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatHelpTest {
    private val now = 1_796_385_600_000L
    private val today = now / DAY

    @Test fun numbersAreFilledIn() {
        val s = GameState(xp = 340, streak = 5, bestStreak = 9, lastPracticeDay = today - 1, hearts = 3, heartsAt = now - 18 * MINUTE,
            dailyXp = 22, dailyXpDay = today)
        val level = StatHelps.of(Stat.LEVEL, s, now, today)
        assertEquals("Level ${s.level}", level.title)
        assertTrue(level.body.contains("${Levels.threshold(s.level + 1) - 340} more XP"))
        val streak = StatHelps.of(Stat.STREAK, s, now, today)
        assertEquals("5-day streak", streak.title)
        assertTrue(streak.body.contains("Not done yet today"))
        assertTrue(streak.body.contains("9 days"))
        assertTrue(StatHelps.of(Stat.XP, s, now, today).body.contains("Today: 22 of your 30 XP"))
        val hearts = StatHelps.of(Stat.HEARTS, s, now, today)
        assertEquals("3 of 5 hearts", hearts.title)
        assertTrue(hearts.body.endsWith("Next one in 12 min."))
        assertTrue(!StatHelps.of(Stat.HEARTS, GameState(), now, today).body.contains("Next one"))
    }
}
