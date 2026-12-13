package nl.as8.vibed.supernova.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.as8.vibed.supernova.core.LessonKind
import nl.as8.vibed.supernova.core.NoteCard
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What the results screen shows. */
data class ResultInfo(
    val kind: LessonKind,
    val outOfHearts: Boolean,
    val xp: Int,
    val accuracy: Int,
    val avgSeconds: Double,
    val streak: Int,
    val streakExtended: Boolean,
    val goalReached: Boolean,
    val levelUp: Boolean,
    val level: Int,
    val learned: List<NoteCard>,
    val speedScore: Int,
    val speedBest: Int,
    val newBest: Boolean,
    val stageCompleted: String?,
    /** Notes you missed this time, to look at once more. */
    val missed: List<NoteCard>,
    /** For a skip-ahead test: whether it was passed, and the stage it was for. */
    val testPassed: Boolean = false,
    val testStage: String? = null,
    /** An interrupted lesson is waiting and you have a heart for it. */
    val canResume: Boolean = false,
    /** Notes that earned a dot (besides the newly learned ones). */
    val dotUp: List<NoteCard> = emptyList(),
    /** Stages that earned a star: title and new star count. */
    val newStars: List<Pair<String, Int>> = emptyList(),
)

private val ResultInfo.failed get() = outOfHearts || (kind == LessonKind.TEST_OUT && !testPassed)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultScreen(r: ResultInfo, onContinue: () -> Unit, onPractice: () -> Unit, animate: Boolean = true, onResume: () -> Unit = {}) {
    val clock = rememberCelebrationClock(play = animate && !r.failed)
    val t = clock.value
    // Things appear one after another: burst, title, tiles, banners.
    fun appear(start: Float) = Modifier.graphicsLayer {
        val p = phase(clock.value, start, 0.45f)
        alpha = p
        translationY = (1f - p) * 24.dp.toPx()
    }
    SpaceBackground(seed = 3) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(24.dp))
                Burst(
                    if (r.failed) Icon.HEART else if (r.kind == LessonKind.SPEED || r.kind == LessonKind.TEST_OUT) Icon.BOLT else Icon.STAR,
                    scale = if (r.failed) 1f else pop(t, 0.05f, 0.6f),
                    spin = if (r.failed) 0f else phase(t, 0f, CELEBRATION_SECONDS) * 60f,
                )
                Spacer(Modifier.height(8.dp))
                val title = when {
                    r.outOfHearts -> "Out of hearts"
                    r.kind == LessonKind.TEST_OUT && r.testPassed -> "Skipped ahead!"
                    r.kind == LessonKind.TEST_OUT -> "Not quite yet"
                    r.stageCompleted != null -> "Stage complete!"
                    r.kind == LessonKind.SPEED && r.newBest -> "New record!"
                    r.kind == LessonKind.SPEED -> "Time's up!"
                    r.accuracy == 100 -> "Perfect lesson!"
                    else -> "Lesson complete!"
                }
                Text(
                    title, appear(0.35f).graphicsLayer {
                        val k = if (r.failed) 1f else pop(clock.value, 0.35f, 0.5f)
                        scaleX = k; scaleY = k
                    },
                    color = if (r.failed) Nova.red else Nova.gold,
                    fontWeight = FontWeight.Black, fontSize = 32.sp, textAlign = TextAlign.Center,
                )
                val sub = when {
                    r.outOfHearts -> "Your lesson is saved. Practice earns a heart back (one also refills every 30 minutes), then you continue where you stopped."
                    r.kind == LessonKind.TEST_OUT && r.testPassed -> "${r.testStage} is open. Everything before it counts as learned."
                    r.kind == LessonKind.TEST_OUT -> "Too many mistakes for this one. Try again any time, or keep going step by step."
                    r.stageCompleted == "Supernova" -> "You can read every note on the grand staff. Keep it fresh with practice and speed rounds."
                    r.stageCompleted != null -> "You unlocked the next stop after ${r.stageCompleted}."
                    r.kind == LessonKind.SPEED -> "${r.speedScore} notes in $SPEED_SECONDS seconds. Best: ${r.speedBest}."
                    r.levelUp -> "Level up! You're now level ${r.level}."
                    else -> null
                }
                if (sub != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(sub, appear(0.5f), color = Nova.text, fontSize = 16.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // XP counts up while the tiles pop in.
                    val xpShown = (r.xp * phase(t, 0.7f, 1.2f)).toInt()
                    StatTile("Total XP", "+$xpShown", Icon.BOLT, Nova.gold, Modifier.weight(1f).then(popIn(clock, 0.6f)))
                    if (r.kind == LessonKind.SPEED) {
                        StatTile("Notes", "${(r.speedScore * phase(t, 0.8f, 1.0f)).toInt()}", Icon.STAR, Nova.teal, Modifier.weight(1f).then(popIn(clock, 0.75f)))
                    } else {
                        StatTile("Accuracy", "${(r.accuracy * phase(t, 0.8f, 1.0f)).toInt()}%", Icon.TARGET, Nova.teal, Modifier.weight(1f).then(popIn(clock, 0.75f)))
                    }
                    StatTile("Speed", "%.1fs".format(r.avgSeconds), Icon.CLOCK, Nova.violet, Modifier.weight(1f).then(popIn(clock, 0.9f)))
                }
                if (r.streakExtended) {
                    Spacer(Modifier.height(14.dp))
                    Banner(Icon.FLAME, "${r.streak}-day streak!", if (r.streak == 1) "A new streak starts today." else "Come back tomorrow to keep it going.", Nova.orange, appear(1.3f))
                }
                if (r.goalReached) {
                    Spacer(Modifier.height(10.dp))
                    Banner(Icon.TROPHY, "Daily goal reached", "That's your practice for today.", Nova.gold, appear(1.5f))
                }
                for ((title, n) in r.newStars) {
                    Spacer(Modifier.height(10.dp))
                    Banner(Icon.STAR, "${"★".repeat(n)} ${STAR_NAMES[n - 1]}: $title", "Every note there has ${listOf("two", "four", "five")[n - 1]} dots. This star stays.", Nova.gold, appear(1.6f))
                }
                if (r.learned.isNotEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Column(appear(1.7f), horizontalAlignment = Alignment.CenterHorizontally) {
                        SectionTitle("Newly learned")
                        Spacer(Modifier.height(8.dp))
                        NoteChips(r.learned, Nova.teal)
                    }
                }
                if (r.dotUp.isNotEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Column(appear(1.75f), horizontalAlignment = Alignment.CenterHorizontally) {
                        SectionTitle("One dot closer")
                        Spacer(Modifier.height(8.dp))
                        NoteChips(r.dotUp, Nova.violet)
                    }
                }
                if (r.missed.isNotEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Column(appear(1.8f), horizontalAlignment = Alignment.CenterHorizontally) {
                        SectionTitle("Look again at")
                        Spacer(Modifier.height(8.dp))
                        NoteChips(r.missed, Nova.red)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            if (r.canResume && !r.outOfHearts) {
                ChunkyButton("Back to your lesson", onResume, Modifier.fillMaxWidth(), icon = Icon.PLAY)
                Spacer(Modifier.height(10.dp))
                ChunkyButton("Back to the map", onContinue, Modifier.fillMaxWidth(), color = Nova.panelHi, lip = Nova.panelLo, height = 46.dp)
            } else if (r.kind == LessonKind.TEST_OUT) {
                ChunkyButton("Continue", onContinue, Modifier.fillMaxWidth())
            } else if (r.outOfHearts) {
                ChunkyButton("Practice for a heart", onPractice, Modifier.fillMaxWidth(), color = Nova.violet, lip = Nova.violetDark, icon = Icon.HEART)
                Spacer(Modifier.height(10.dp))
                ChunkyButton("Back to the map", onContinue, Modifier.fillMaxWidth(), color = Nova.panelHi, lip = Nova.panelLo)
            } else {
                ChunkyButton("Continue", onContinue, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(16.dp))
        }
        if (!r.failed && animate) SupernovaBurst(clock, origin = Offset(0.5f, 0.16f))
    }
}

private fun popIn(clock: State<Float>, start: Float) = Modifier.graphicsLayer {
    val k = pop(clock.value, start, 0.45f)
    scaleX = k; scaleY = k
    alpha = phase(clock.value, start, 0.2f)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteChips(cards: List<NoteCard>, color: Color) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (c in cards) {
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.18f)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameIcon(Icon.NOTE, size = 16.dp, tint = color)
                Spacer(Modifier.width(6.dp))
                Text(c.label, color = color, fontWeight = FontWeight.Black, fontSize = 15.sp)
                Text(" ${c.clef.label}", color = Nova.textDim, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Banner(icon: Icon, title: String, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(color.copy(alpha = 0.16f)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameIcon(icon, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = color, fontWeight = FontWeight.Black, fontSize = 18.sp)
            Text(text, color = Nova.text, fontSize = 14.sp)
        }
    }
}

/** A big icon with rays behind it. */
@Composable
private fun Burst(icon: Icon, scale: Float = 1f, spin: Float = 0f) {
    Box(Modifier.size(150.dp).graphicsLayer { scaleX = scale; scaleY = scale }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin }) {
            val c = Offset(size.width / 2, size.height / 2)
            drawCircle(Brush.radialGradient(listOf(Nova.orange.copy(alpha = 0.5f), Color.Transparent), center = c, radius = size.width / 2), size.width / 2, c)
            for (k in 0 until 12) {
                rotate(k * 30f, c) {
                    val len = if (k % 2 == 0) size.width * 0.48f else size.width * 0.36f
                    drawLine(Nova.gold.copy(alpha = 0.55f), Offset(c.x, c.y - size.width * 0.22f), Offset(c.x, c.y - len), 5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                }
            }
            for (k in 0 until 7) {
                val a = k * 2 * PI / 7 + 0.4
                val r = size.width * 0.44f
                drawCircle(Nova.pink, 4.dp.toPx(), Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat()))
            }
        }
        GameIcon(icon, size = 84.dp)
    }
}
