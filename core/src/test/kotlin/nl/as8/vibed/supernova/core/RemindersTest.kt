package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    private val on = ReminderState(enabled = true)

    @Test fun stopsAfterThreeIgnoredReminders() {
        var r = on
        repeat(3) {
            val d = Reminders.onReminderTime(r, practisedToday = false)
            assertTrue(d.send)
            r = d.state
        }
        val fourth = Reminders.onReminderTime(r, practisedToday = false)
        assertFalse(fourth.send)
        assertFalse(fourth.state.enabled)
        assertTrue(Reminders.shouldAskToReEnable(fourth.state))
        // Nothing more is sent.
        assertFalse(Reminders.onReminderTime(fourth.state, false).send)
        // Opening the app asks; saying yes turns them back on.
        val again = Reminders.reEnable(Reminders.onAppOpened(fourth.state))
        assertTrue(again.enabled)
        assertFalse(Reminders.shouldAskToReEnable(again))
        assertTrue(Reminders.onReminderTime(again, false).send)
        assertFalse(Reminders.shouldAskToReEnable(Reminders.keepOff(fourth.state)))
    }

    @Test fun openingTheAppOrPractisingCountsAsReacting() {
        var r = on
        repeat(10) {
            val d = Reminders.onReminderTime(r, practisedToday = false)
            assertTrue(d.send)
            r = Reminders.onAppOpened(d.state)
        }
        r = Reminders.onReminderTime(Reminders.onReminderTime(r, false).state, false).state
        assertEquals(2, r.ignoredInARow)
        assertEquals(0, Reminders.onPractised(r).ignoredInARow)
    }

    @Test fun noReminderAfterPractising() {
        assertFalse(Reminders.onReminderTime(on, practisedToday = true).send)
    }

    @Test fun nextTime() {
        val r = on.copy(hour = 19, minute = 0)
        assertEquals(60, Reminders.minutesUntil(r, 18 * 60))
        assertEquals(24 * 60, Reminders.minutesUntil(r, 19 * 60))
        assertEquals(23 * 60, Reminders.minutesUntil(r, 20 * 60))
    }
}
