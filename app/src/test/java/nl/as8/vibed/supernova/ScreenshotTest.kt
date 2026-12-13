package nl.as8.vibed.supernova

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import nl.as8.vibed.supernova.core.Answer
import nl.as8.vibed.supernova.core.Curriculum
import nl.as8.vibed.supernova.core.DAY
import nl.as8.vibed.supernova.core.GameState
import nl.as8.vibed.supernova.core.LessonKind
import nl.as8.vibed.supernova.core.NoteCard
import nl.as8.vibed.supernova.core.NoteMemory
import nl.as8.vibed.supernova.core.ReminderState
import nl.as8.vibed.supernova.ui.IntroView
import nl.as8.vibed.supernova.ui.KeyMark
import nl.as8.vibed.supernova.ui.LessonView
import nl.as8.vibed.supernova.ui.ReEnableReminderDialog
import nl.as8.vibed.supernova.ui.ResultInfo
import nl.as8.vibed.supernova.ui.ResultScreen
import nl.as8.vibed.supernova.ui.StageScreen
import nl.as8.vibed.supernova.ui.SettingsScreen
import nl.as8.vibed.supernova.ui.SupernovaTheme
import nl.as8.vibed.supernova.ui.HomeScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every screen to build/outputs/roborazzi/ so the look can be reviewed without a
 * phone. Run: ./gradlew recordRoborazziDebug. GitHub publishes them as the "screenshots"
 * pre-release, and as a build artifact on every branch.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_796_385_600_000L
    private val today = now / DAY

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent { SupernovaTheme { content() } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    /** Someone a few days in: three stages done, half way through the fourth. */
    private val progressed: GameState = run {
        val mem = mutableMapOf<String, NoteMemory>()
        for (st in Curriculum.stages.take(3)) for (c in st.newNotes) mem[c.id] = NoteMemory(box = 3, seen = 8, correct = 7, avgMs = 1800)
        for (c in Curriculum.stages[3].newNotes.take(4)) mem[c.id] = NoteMemory(box = 1, seen = 3, correct = 2, avgMs = 3200)
        mem[Curriculum.stages[0].newNotes[0].id] = NoteMemory(box = 5)
        GameState(
            memory = mem, xp = 340, dailyXp = 22, dailyXpDay = today, streak = 5, bestStreak = 9,
            lastPracticeDay = today, hearts = 3, heartsAt = now, lessonsDone = 14, speedBest = 31,
            selectedStage = Curriculum.stages[3].id,
        )
    }

    private fun lesson(name: String, card: NoteCard, answer: Answer?, kind: LessonKind = LessonKind.LESSON, scaffold: Boolean = true, blackKeys: Boolean = false) {
        val range = nl.as8.vibed.supernova.core.KeyboardWindows(Curriculum.notesUpTo("bass") + card).forCard(card)
            .let { nl.as8.vibed.supernova.core.Pitch(it.first) to nl.as8.vibed.supernova.core.Pitch(it.last) }
        val marks = nl.as8.vibed.supernova.ui.answerMarks(answer, range)
        shoot(name) {
            LessonView(
                kind = kind, progress = 0.35f, hearts = 4, combo = 4, score = 17, secondsLeft = 38,
                card = card, answer = answer, praise = "Stellar!", scaffold = scaffold, labels = scaffold,
                range = range, marks = marks, onKey = {}, onContinue = {}, onClose = {}, blackKeys = blackKeys,
                blackNames = if (answer != null && !answer.correct) nl.as8.vibed.supernova.ui.blackName(card) else emptyMap(),
            )
        }
    }

    @Test fun homeNew() = shoot("01-home-new") {
        HomeScreen(GameState(), now, today, {}, {}, {}, {}, {})
    }

    @Test fun homeProgress() = shoot("02-home-progress") {
        HomeScreen(progressed, now, today, {}, {}, {}, {}, {})
    }

    @Test fun homeOutOfHearts() = shoot("03-home-no-hearts") {
        HomeScreen(progressed.copy(hearts = 0, heartsAt = now - 7 * 60_000), now, today, {}, {}, {}, {}, {})
    }

    @Test fun intro() = shoot("04-intro-treble-g") {
        val card = NoteCard.treble("G4")
        IntroView(card, 0, 3, nl.as8.vibed.supernova.core.KeyboardWindows(Curriculum.stages[0].newNotes).forCard(card)
            .let { nl.as8.vibed.supernova.core.Pitch(it.first) to nl.as8.vibed.supernova.core.Pitch(it.last) }, {}) {}
    }

    @Test fun question() = lesson("05-lesson-question", NoteCard.treble("A4"), null)

    @Test fun right() = lesson("06-lesson-right", NoteCard.treble("A4"), Answer(NoteCard.treble("A4"), 69, 1400, true))

    @Test fun wrong() = lesson("07-lesson-wrong", NoteCard.bass("E3"), Answer(NoteCard.bass("E3"), 55, 3100, true))

    @Test fun ledgerHigh() = lesson("08-lesson-ledger-high", NoteCard.treble("F6"), null, scaffold = false)

    @Test fun ledgerLow() = lesson("09-lesson-ledger-low", NoteCard.bass("G1"), null, scaffold = false)

    @Test fun between() = lesson("10-lesson-between", NoteCard.treble("E3"), null, scaffold = false)

    @Test fun speed() = lesson("11-speed-round", NoteCard.bass("C3"), null, kind = LessonKind.SPEED, scaffold = false)

    private val result = ResultInfo(
        kind = LessonKind.LESSON, outOfHearts = false, xp = 47, accuracy = 90, avgSeconds = 1.8, streak = 6,
        streakExtended = true, goalReached = true, levelUp = false, level = 4,
        learned = listOf(NoteCard.bass("E3"), NoteCard.bass("G3")), speedScore = 0, speedBest = 31, newBest = false,
        stageCompleted = null, missed = listOf(NoteCard.bass("D3")),
    )

    /** Like the learner's own map: Treble staff done (one note slipped), Bass staff on its way. */
    private val amber: GameState = run {
        val mem = mutableMapOf<String, NoteMemory>()
        for (st in Curriculum.stages.take(2)) for (c in st.newNotes) mem[c.id] = NoteMemory(box = 4, avgMs = 1500)
        val treble = Curriculum.stage("treble").newNotes
        val boxes = listOf(4, 3, 4, 2, 4, 5, 3, 1)
        treble.forEachIndexed { k, c -> mem[c.id] = NoteMemory(box = boxes[k], avgMs = 1900) }
        val bass = Curriculum.stage("bass").newNotes
        listOf(3, 2, 2, 1, 2, 2).forEachIndexed { k, b -> mem[bass[k].id] = NoteMemory(box = b, avgMs = 2600) }
        GameState(
            memory = mem, xp = 2462, dailyXp = 30, dailyXpDay = today, streak = 2, lastPracticeDay = today, hearts = 4, heartsAt = now,
            lessonsDone = 30, selectedStage = "bass", unlockedUpTo = 3,
            bestStars = mapOf("clefs" to 2, "cs" to 2, "treble" to 1),
        )
    }

    @Test fun homeNextStar() = shoot("56-home-next-star") { HomeScreen(amber, now, today, {}, {}, {}, {}, {}) }

    @Test fun stageTreble() = shoot("57-stage-treble") { StageScreen(Curriculum.stage("treble"), amber, {}, {}, {}) }

    @Test fun stageBass() = shoot("58-stage-bass") { StageScreen(Curriculum.stage("bass"), amber, {}, {}, {}) }

    @Test fun stageMix() = shoot("59-stage-mix") {
        StageScreen(Curriculum.stage("mix1"), amber.copy(stageLessons = mapOf("mix1" to 1)), {}, {}, {})
    }

    @Test fun resultDots() = shoot("60-result-dots") {
        val t = Curriculum.stage("treble").newNotes
        ResultScreen(result.copy(learned = listOf(t[3]), dotUp = listOf(t[1], t[6]), newStars = listOf("Treble staff" to 2)), {}, {}, animate = false)
    }

    @Test fun resultDone() = shoot("12-result") { ResultScreen(result, {}, {}) }

    @Test fun resultHearts() = shoot("13-result-no-hearts") {
        ResultScreen(result.copy(outOfHearts = true, streakExtended = false, goalReached = false, learned = emptyList(), accuracy = 60), {}, {})
    }

    @Test fun resultSpeed() = shoot("14-result-speed") {
        ResultScreen(result.copy(kind = LessonKind.SPEED, speedScore = 34, speedBest = 34, newBest = true, xp = 34, streakExtended = false, goalReached = false, learned = emptyList(), missed = emptyList()), {}, {})
    }

    @Test fun settings() = shoot("15-settings") {
        SettingsScreen(progressed.copy(reminder = ReminderState(enabled = true, hour = 19, minute = 30)), {}, {}, {}, {}, {}, {})
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test fun reminderDialog() {
        compose.setContent {
            SupernovaTheme {
                HomeScreen(progressed, now, today, {}, {}, {}, {}, {})
                ReEnableReminderDialog({}, {})
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/16-reminder-dialog.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test fun explainHearts() {
        compose.setContent {
            SupernovaTheme {
                HomeScreen(progressed, now, today, {}, {}, {}, {}, {}, showStat = nl.as8.vibed.supernova.core.Stat.HEARTS)
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/26-home-explain-hearts.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test fun explainStreak() {
        compose.setContent {
            SupernovaTheme {
                HomeScreen(progressed, now, today, {}, {}, {}, {}, {}, showStat = nl.as8.vibed.supernova.core.Stat.STREAK)
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/27-home-explain-streak.png")
    }

    @Test fun skipAhead() = shoot("17-home-skip-ahead") {
        HomeScreen(progressed.copy(selectedStage = "middle"), now, today, {}, {}, {}, {}, {})
    }

    @Test fun resumeLesson() = shoot("18-home-continue-lesson") {
        val st = Curriculum.stages[3]
        HomeScreen(progressed.copy(practiceNotes = setOf("T:G4", "B:F3", "T:C4", "B:C4", "T:A4"),
            resume = nl.as8.vibed.supernova.core.ResumeLesson(st.id, st.newNotes.take(7), 13)), now, today, {}, {}, {}, {}, {})
    }

    @Test fun notePicker() = shoot("24-practice-notes") {
        nl.as8.vibed.supernova.ui.NotePickerScreen(progressed.copy(practiceNotes = setOf("T:G4", "B:F3", "T:C4", "B:C4", "T:A4", "T:C6")), {}, {})
    }

    @Test fun notePickerPreset() = shoot("25-practice-notes-ledger") {
        nl.as8.vibed.supernova.ui.NotePickerScreen(progressed.copy(practiceNotes = nl.as8.vibed.supernova.core.PracticeNotes.of(
            nl.as8.vibed.supernova.core.PracticeNotes.Preset.LEDGER)), {}, {})
    }

    @Test fun introSharp() = shoot("28-intro-sharp") {
        val card = NoteCard.treble("F#4")
        IntroView(card, 0, 2, nl.as8.vibed.supernova.core.KeyboardWindows(Curriculum.stage("sharps").newNotes).forCard(card)
            .let { nl.as8.vibed.supernova.core.Pitch(it.first) to nl.as8.vibed.supernova.core.Pitch(it.last) }, {}, blackKeys = true) {}
    }

    @Test fun flatQuestion() = lesson("29-lesson-flat", NoteCard.bass("Bb2"), null, blackKeys = true)

    @Test fun sharpWrong() = lesson("30-lesson-sharp-wrong", NoteCard.treble("C#5"), Answer(NoteCard.treble("C#5"), 72, 2600, true), blackKeys = true)

    @Test fun flatWrongOther() = lesson("33-lesson-flat-wrong", NoteCard.treble("Eb5"), Answer(NoteCard.treble("Eb5"), 76, 2600, true), blackKeys = true)

    @Test fun homeSharps() = shoot("31-home-sharps") {
        val naturals = Curriculum.notesUpTo("finale").associate { it.id to nl.as8.vibed.supernova.core.NoteMemory(box = 3) }
        val mixes = Curriculum.stages.filter { it.newNotes.isEmpty() }.associate { it.id to 2 }
        HomeScreen(progressed.copy(memory = naturals, stageLessons = mixes, unlockedUpTo = Curriculum.indexOf("sharps"), selectedStage = "sharps"),
            now, today, {}, {}, {}, {}, {})
    }

    @Test fun notePickerAccidentals() = shoot("32-practice-notes-sharps-flats") {
        nl.as8.vibed.supernova.ui.NotePickerScreen(progressed.copy(practiceNotes = nl.as8.vibed.supernova.core.PracticeNotes.of(
            nl.as8.vibed.supernova.core.PracticeNotes.Preset.ACCIDENTALS)), {}, {})
    }

    private fun introShot(name: String, card: NoteCard) = shoot(name) {
        IntroView(card, 0, 3, nl.as8.vibed.supernova.core.KeyboardWindows(listOf(card)).forCard(card)
            .let { nl.as8.vibed.supernova.core.Pitch(it.first) to nl.as8.vibed.supernova.core.Pitch(it.last) }, {}, blackKeys = true) {}
    }

    private val keyD = nl.as8.vibed.supernova.core.MajorKey.D

    @Test fun introKeyName() = introShot("34-intro-key-d", NoteCard.keyName(nl.as8.vibed.supernova.core.Clef.TREBLE, keyD))

    @Test fun introKeyNote() = introShot("35-intro-in-key", NoteCard(nl.as8.vibed.supernova.core.Clef.TREBLE, nl.as8.vibed.supernova.core.Pitch.parse("C5"), keyD))

    @Test fun keyNameQuestion() = lesson("36-lesson-which-key", NoteCard.keyName(nl.as8.vibed.supernova.core.Clef.BASS, nl.as8.vibed.supernova.core.MajorKey.BB), null, blackKeys = true)

    @Test fun keyNoteWrong() = lesson("37-lesson-key-note-wrong", NoteCard(nl.as8.vibed.supernova.core.Clef.BASS, nl.as8.vibed.supernova.core.Pitch.parse("F3"), nl.as8.vibed.supernova.core.MajorKey.G),
        Answer(NoteCard(nl.as8.vibed.supernova.core.Clef.BASS, nl.as8.vibed.supernova.core.Pitch.parse("F3"), nl.as8.vibed.supernova.core.MajorKey.G), 53, 2600, true), blackKeys = true)

    @Test fun keyNameRight() = lesson("38-lesson-which-key-right", NoteCard.keyName(nl.as8.vibed.supernova.core.Clef.TREBLE, keyD),
        Answer(NoteCard.keyName(nl.as8.vibed.supernova.core.Clef.TREBLE, keyD), 74, 1900, true), blackKeys = true)

    @Test fun homeKeys() = shoot("39-home-key-of-g") {
        val before = Curriculum.notesUpTo("keyG").filter { it.key == null }.associate { it.id to nl.as8.vibed.supernova.core.NoteMemory(box = 3) }
        val mixes = Curriculum.stages.filter { it.newNotes.isEmpty() }.associate { it.id to 2 }
        HomeScreen(progressed.copy(memory = before, stageLessons = mixes, unlockedUpTo = Curriculum.indexOf("keyG"), selectedStage = "keyG"),
            now, today, {}, {}, {}, {}, {})
    }

    @Test fun notePickerKeys() = shoot("40-practice-notes-keys") {
        nl.as8.vibed.supernova.ui.NotePickerScreen(progressed.copy(practiceNotes = nl.as8.vibed.supernova.core.PracticeNotes.of(
            nl.as8.vibed.supernova.core.PracticeNotes.Preset.KEYS),
            memory = progressed.memory + Curriculum.stage("keyG").newNotes.associate { it.id to nl.as8.vibed.supernova.core.NoteMemory(box = 1) }), {}, {})
    }

    private fun chordCard(stage: String, i: Int) = Curriculum.stage(stage).newNotes[i]

    @Test fun introChord() = introShot("41-intro-chord-g7", chordCard("chordsC", 1))

    @Test fun chordPlayQuestion() = lesson("42-lesson-play-chord", chordCard("chordsG", 1), null, blackKeys = true)

    @Test fun chordPlayWrong() = chordCard("chordsG", 1).let { c ->
        lesson("43-lesson-play-chord-wrong", c, Answer(c, 41, 4200, true, listOf(50, 41)), blackKeys = true)
    }

    @Test fun introNameQuestion() = introShot("49-intro-name-question", chordCard("chordsC", 4))

    @Test fun introNumeralQuestion() = introShot("50-intro-numeral-question", chordCard("chordsC", 6))

    private val keyDm = nl.as8.vibed.supernova.core.MajorKey.DM

    @Test fun introMinorKey() = introShot("51-intro-key-d-minor", NoteCard.keyName(nl.as8.vibed.supernova.core.Clef.TREBLE, keyDm))

    @Test fun minorKeyWrong() = NoteCard.keyName(nl.as8.vibed.supernova.core.Clef.TREBLE, keyDm).let { c ->
        lesson("52-lesson-which-minor-key-wrong", c, Answer(c, 65, 2600, true), blackKeys = true)
    }

    @Test fun introRaisedSeventh() = introShot("53-intro-c-sharp-in-d-minor", Curriculum.stage("keyminor").newNotes[1])

    @Test fun introMinorV7() = introShot("54-intro-chord-a7", chordCard("chordsDm", 1))

    @Test fun minorNumeral() = lesson("55-lesson-numeral-minor", chordCard("chordsAm", 8), null, blackKeys = true)

    @Test fun chordNumeral() = lesson("44-lesson-numeral", chordCard("chordsF", 8), null, blackKeys = true)

    @Test fun chordNumeralWrong() = chordCard("chordsF", 8).let { c ->
        lesson("45-lesson-numeral-wrong", c, Answer(c, nl.as8.vibed.supernova.core.Degree.V7.answerCode, 3000, true), blackKeys = true)
    }

    @Test fun chordNameRight() = chordCard("inversions", 4).let { c ->
        lesson("46-lesson-name-inversion-right", c, Answer(c, 60, 2100, true), blackKeys = true)
    }

    @Test fun homeChords() = shoot("47-home-chords-in-c") {
        val before = Curriculum.notesUpTo("blackmix").associate { it.id to nl.as8.vibed.supernova.core.NoteMemory(box = 3) }
        val mixes = Curriculum.stages.filter { it.newNotes.isEmpty() }.associate { it.id to 2 }
        HomeScreen(progressed.copy(memory = before, stageLessons = mixes, unlockedUpTo = Curriculum.indexOf("chordsC"), selectedStage = "chordsC"),
            now, today, {}, {}, {}, {}, {})
    }

    @Test fun notePickerChords() = shoot("48-practice-notes-chords") {
        nl.as8.vibed.supernova.ui.NotePickerScreen(progressed.copy(practiceNotes = nl.as8.vibed.supernova.core.PracticeNotes.of(
            nl.as8.vibed.supernova.core.PracticeNotes.Preset.CHORDS),
            memory = progressed.memory + Curriculum.stage("chordsC").newNotes.associate { it.id to nl.as8.vibed.supernova.core.NoteMemory(box = 1) }), {}, {})
    }

    @Test fun skipAheadPassed() = shoot("19-result-skip-passed") {
        ResultScreen(result.copy(kind = LessonKind.TEST_OUT, testPassed = true, testStage = "Around middle C", xp = 52,
            streakExtended = false, goalReached = false, learned = emptyList(), accuracy = 94), {}, {})
    }

    @Test fun skipAheadFailed() = shoot("20-result-skip-failed") {
        ResultScreen(result.copy(kind = LessonKind.TEST_OUT, testPassed = false, testStage = "Around middle C", xp = 9,
            streakExtended = false, goalReached = false, learned = emptyList(), accuracy = 70), {}, {})
    }

    @Test fun practiceThenResume() = shoot("21-result-back-to-lesson") {
        ResultScreen(result.copy(kind = LessonKind.REVIEW, canResume = true, streakExtended = false, goalReached = false, learned = emptyList()), {}, {})
    }

    /** The celebration caught mid-flight, about 0.9 s in. */
    @Test fun celebrationMidway() {
        compose.mainClock.autoAdvance = false
        compose.setContent { SupernovaTheme { ResultScreen(result, {}, {}) } }
        compose.mainClock.advanceTimeBy(900)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/22-result-celebration-0.9s.png")
        compose.mainClock.advanceTimeBy(500)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/23-result-celebration-1.4s.png")
    }
}
