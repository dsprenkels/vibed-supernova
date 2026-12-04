package nl.as8.vibed.supernova

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import nl.as8.vibed.supernova.core.GameState
import nl.as8.vibed.supernova.core.LessonKind
import nl.as8.vibed.supernova.core.LessonPlan
import nl.as8.vibed.supernova.core.LessonSession
import nl.as8.vibed.supernova.core.Planner
import nl.as8.vibed.supernova.core.Reminders
import nl.as8.vibed.supernova.core.Scoring
import nl.as8.vibed.supernova.core.Stage
import nl.as8.vibed.supernova.ui.HomeScreen
import nl.as8.vibed.supernova.ui.LessonScreen
import nl.as8.vibed.supernova.ui.ReEnableReminderDialog
import nl.as8.vibed.supernova.ui.ResultInfo
import nl.as8.vibed.supernova.ui.ResultScreen
import nl.as8.vibed.supernova.ui.SettingsScreen
import nl.as8.vibed.supernova.ui.SupernovaTheme
import java.time.LocalDate

sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data class Lesson(val plan: LessonPlan, val hearts: Int) : Screen
    data class Result(val info: ResultInfo) : Screen
}

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    private val sound = KeySound()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = Store(this)
        // Opening the app counts as reacting to the reminder.
        store.update { it.copy(reminder = Reminders.onAppOpened(it.reminder)) }
        ReminderWorker.schedule(this)
        setContent { SupernovaTheme { App() } }
    }

    override fun onDestroy() {
        sound.release()
        super.onDestroy()
    }

    private fun now() = System.currentTimeMillis()
    private fun today() = LocalDate.now().toEpochDay()

    @Composable
    private fun App() {
        var state by remember { mutableStateOf(store.load()) }
        var screen by remember { mutableStateOf<Screen>(Screen.Home) }
        fun save(s: GameState) { state = s; store.save(s) }

        val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        fun setReminder(on: Boolean) {
            if (on && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            save(state.copy(reminder = if (on) Reminders.reEnable(state.reminder) else Reminders.keepOff(state.reminder)))
            ReminderWorker.schedule(this)
        }

        fun start(kind: LessonKind, stage: Stage? = null) {
            val plan = Planner.plan(state, kind, stage, now())
            screen = Screen.Lesson(plan, state.heartsNow(now()))
        }

        fun resume(plan: LessonPlan) { screen = Screen.Lesson(plan, state.heartsNow(now())) }

        fun finish(session: LessonSession) {
            if (session.answers.isEmpty()) { screen = Screen.Home; return }
            val o = Scoring.finish(state, session, now(), today())
            save(o.state)
            val ended = session.finished || session.plan.kind == LessonKind.SPEED || session.failed
            if (!ended) { screen = Screen.Home; return }
            val right = session.answers.filter { it.correct }
            screen = Screen.Result(
                ResultInfo(
                    kind = session.plan.kind,
                    outOfHearts = session.outOfHearts,
                    xp = o.xp,
                    accuracy = (session.firstTryAccuracy * 100).toInt(),
                    avgSeconds = if (right.isEmpty()) 0.0 else right.map { it.ms }.average() / 1000.0,
                    streak = o.state.streak,
                    streakExtended = o.streakExtended,
                    goalReached = o.goalReached,
                    levelUp = o.levelUp,
                    level = o.state.level,
                    learned = o.newlyLearned,
                    speedScore = right.size,
                    speedBest = o.state.speedBest,
                    newBest = o.newBest,
                    stageCompleted = if (o.stageCompleted) session.plan.stageId?.let { nl.as8.vibed.supernova.core.Curriculum.stage(it).title } else null,
                    missed = session.answers.filter { !it.correct }.map { it.card }.distinct(),
                    testPassed = session.passed,
                    canResume = o.state.resume != null && o.state.heartsNow(now()) > 0 && session.plan.kind == LessonKind.REVIEW,
                    testStage = session.plan.stageId?.let { nl.as8.vibed.supernova.core.Curriculum.stage(it).title },
                )
            )
        }

        when (val sc = screen) {
            Screen.Home -> {
                HomeScreen(
                    state, now(), today(),
                    onSelect = { save(state.copy(selectedStage = it.id)) },
                    onStart = { st -> Planner.resumePlan(state)?.takeIf { it.stageId == st.id }?.let { resume(it) } ?: start(LessonKind.LESSON, st) },
                    onReview = { start(LessonKind.REVIEW) },
                    onSpeed = { start(LessonKind.SPEED) },
                    onTestOut = { start(LessonKind.TEST_OUT, it) },
                    onPracticeClef = { save(state.copy(practiceClef = it)) },
                    onSettings = { screen = Screen.Settings },
                )
                if (Reminders.shouldAskToReEnable(state.reminder)) {
                    ReEnableReminderDialog(onYes = { setReminder(true) }, onNo = { setReminder(false) })
                }
            }
            Screen.Settings -> {
                BackHandler { screen = Screen.Home }
                SettingsScreen(
                    state,
                    onBack = { screen = Screen.Home },
                    onLabels = { save(state.copy(letterLabels = it)) },
                    onSound = { save(state.copy(keySound = it)) },
                    onGoal = { save(state.copy(dailyGoal = it)) },
                    onReminder = { setReminder(it) },
                    onReminderTime = {
                        TimePickerDialog(this, { _, h, m ->
                            save(state.copy(reminder = state.reminder.copy(hour = h, minute = m)))
                            ReminderWorker.schedule(this)
                        }, state.reminder.hour, state.reminder.minute, true).show()
                    },
                )
            }
            is Screen.Lesson -> LessonScreen(
                sc.plan, state, sc.hearts, clock = ::now,
                onKeySound = { if (state.keySound) sound.play(it) },
                onDone = { finish(it) },
            )
            is Screen.Result -> {
                BackHandler { screen = Screen.Home }
                ResultScreen(
                    sc.info, onContinue = { screen = Screen.Home }, onPractice = { start(LessonKind.REVIEW) },
                    onResume = { Planner.resumePlan(state)?.let { resume(it) } ?: run { screen = Screen.Home } },
                )
            }
        }
    }
}
