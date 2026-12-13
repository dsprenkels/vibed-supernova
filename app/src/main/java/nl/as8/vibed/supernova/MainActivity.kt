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
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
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
import nl.as8.vibed.supernova.ui.NotePickerScreen
import nl.as8.vibed.supernova.ui.ReEnableReminderDialog
import nl.as8.vibed.supernova.ui.ResultInfo
import nl.as8.vibed.supernova.ui.ResultScreen
import nl.as8.vibed.supernova.ui.SettingsScreen
import nl.as8.vibed.supernova.ui.StageScreen
import nl.as8.vibed.supernova.ui.SupernovaTheme
import java.time.LocalDate

sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data object Notes : Screen
    data class StageInfo(val stageId: String) : Screen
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
        setContent { SupernovaTheme { App() } }
    }

    override fun onDestroy() {
        sound.release()
        super.onDestroy()
    }

    private fun now() = System.currentTimeMillis()
    /** Read by the home screen so it redraws when time passes. */
    private var clock by mutableLongStateOf(System.currentTimeMillis())
    private fun today() = LocalDate.now().toEpochDay()

    @Composable
    private fun App() {
        var state by remember { mutableStateOf(store.load()) }
        var screen by remember { mutableStateOf<Screen>(Screen.Home) }
        // The reminder runs in the background and changes its own fields, so a save from
        // the screen keeps those as stored unless the screen itself changed the reminder.
        fun save(s: GameState) {
            val merged = if (s.reminder == state.reminder) s.copy(reminder = store.load().reminder) else s
            state = merged
            store.save(merged)
        }

        // Each time the app comes to the front: count it as reacting to the reminder,
        // pick up changes made in the background, and plan the next reminder.
        val owner = LocalLifecycleOwner.current
        DisposableEffect(owner) {
            val obs = LifecycleEventObserver { _, e ->
                if (e == Lifecycle.Event.ON_RESUME) {
                    val fresh = store.update { it.copy(reminder = Reminders.onAppOpened(it.reminder)) }
                    state = state.copy(reminder = fresh.reminder)
                    ReminderWorker.schedule(this@MainActivity)
                    clock = now()
                }
            }
            owner.lifecycle.addObserver(obs)
            onDispose { owner.lifecycle.removeObserver(obs) }
        }
        // Hearts refill and days change while the map is open: refresh every 20 seconds.
        LaunchedEffect(Unit) { while (true) { delay(20_000); clock = now() } }

        val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                // Without permission nothing can be shown, so don't pretend reminders are on.
                save(state.copy(reminder = Reminders.keepOff(state.reminder)))
                ReminderWorker.schedule(this)
                Toast.makeText(this, "Notifications are off for Supernova. Allow them in Android settings to get reminders.", Toast.LENGTH_LONG).show()
            }
        }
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
                    dotUp = o.dotUp,
                    newStars = o.newStars.map { (st, n) -> st.title to n },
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
                    state, clock.let { now() }, today(),
                    onSelect = { save(state.copy(selectedStage = it.id)) },
                    onStart = { st -> Planner.resumePlan(state)?.takeIf { it.stageId == st.id }?.let { resume(it) } ?: start(LessonKind.LESSON, st) },
                    onReview = { start(LessonKind.REVIEW) },
                    onSpeed = { start(LessonKind.SPEED) },
                    onTestOut = { start(LessonKind.TEST_OUT, it) },
                    onPracticeNotes = { screen = Screen.Notes },
                    onSettings = { screen = Screen.Settings },
                    onDetails = { screen = Screen.StageInfo(it.id) },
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
            is Screen.StageInfo -> {
                BackHandler { screen = Screen.Home }
                val st = nl.as8.vibed.supernova.core.Curriculum.stage(sc.stageId)
                StageScreen(
                    st, state, onBack = { screen = Screen.Home },
                    onStart = { Planner.resumePlan(state)?.takeIf { it.stageId == st.id }?.let { resume(it) } ?: start(LessonKind.LESSON, st) },
                    onPractise = { start(LessonKind.REVIEW, st) },
                )
            }
            Screen.Notes -> {
                BackHandler { screen = Screen.Home }
                NotePickerScreen(state, onBack = { screen = Screen.Home }, onChange = { save(state.copy(practiceNotes = it)) })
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
