package nl.as8.vibed.supernova.core

/**
 * The daily reminder. It is only sent on days you haven't practised yet. After
 * [MAX_IGNORED] reminders in a row that you didn't react to (by opening the app or
 * practising), the app stops sending them and asks to turn them back on the next
 * time you open it.
 */
object Reminders {
    const val MAX_IGNORED = 3

    data class Decision(val state: ReminderState, val send: Boolean)

    /** Called at reminder time. */
    fun onReminderTime(r: ReminderState, practisedToday: Boolean): Decision = when {
        !r.enabled -> Decision(r, false)
        practisedToday -> Decision(r.copy(ignoredInARow = 0), false)
        r.ignoredInARow >= MAX_IGNORED -> Decision(r.copy(enabled = false, pausedForIgnoring = true, ignoredInARow = 0), false)
        else -> Decision(r.copy(ignoredInARow = r.ignoredInARow + 1), true)
    }

    fun onAppOpened(r: ReminderState): ReminderState = r.copy(ignoredInARow = 0)
    fun onPractised(r: ReminderState): ReminderState = r.copy(ignoredInARow = 0)

    /** Should the app ask to turn reminders back on? */
    fun shouldAskToReEnable(r: ReminderState) = r.pausedForIgnoring && !r.enabled

    fun reEnable(r: ReminderState) = r.copy(enabled = true, pausedForIgnoring = false, ignoredInARow = 0)
    fun keepOff(r: ReminderState) = r.copy(enabled = false, pausedForIgnoring = false, ignoredInARow = 0)

    /** Milliseconds from [nowMinuteOfDay] (minutes since midnight) until the next reminder time. */
    fun minutesUntil(r: ReminderState, nowMinuteOfDay: Int): Int {
        val target = r.hour * 60 + r.minute
        val d = target - nowMinuteOfDay
        return if (d > 0) d else d + 24 * 60
    }
}
