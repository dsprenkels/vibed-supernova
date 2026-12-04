package nl.as8.vibed.supernova.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.as8.vibed.supernova.core.Clef
import nl.as8.vibed.supernova.core.Curriculum
import nl.as8.vibed.supernova.core.GameState
import nl.as8.vibed.supernova.core.Levels
import nl.as8.vibed.supernova.core.Planner
import nl.as8.vibed.supernova.core.Progress
import nl.as8.vibed.supernova.core.Stage
import nl.as8.vibed.supernova.core.StageKind

private val ROW_H = 132.dp
private val NODE = 74.dp
private val WAVE = floatArrayOf(-0.15f, 0.45f, 0.85f, 0.45f, -0.15f, -0.75f, -0.95f, -0.75f)
private fun waveX(i: Int) = WAVE[i % WAVE.size]

@Composable
fun HomeScreen(
    s: GameState,
    now: Long,
    today: Long,
    onSelect: (Stage) -> Unit,
    onStart: (Stage) -> Unit,
    onReview: () -> Unit,
    onSpeed: () -> Unit,
    onSettings: () -> Unit,
    onTestOut: (Stage) -> Unit = {},
    onPracticeClef: (Clef?) -> Unit = {},
) {
    // The stage in the panel: may be a locked one you tapped to skip ahead to.
    val current = Progress.selected(s)
    val frontier = Progress.frontier(s)
    val hearts = s.heartsNow(now)
    SpaceBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopStats(s, now, today, onSettings)
            val list = rememberLazyListState()
            LaunchedEffect(Unit) {
                list.scrollToItem(maxOf(0, Curriculum.indexOf(current.id) - 1))
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
                item { Spacer(Modifier.height(12.dp)) }
                itemsIndexed(Curriculum.stages) { i, stage ->
                    MapRow(
                        i, stage, s,
                        selected = stage.id == current.id,
                        isFrontier = stage.id == frontier.id,
                        onClick = { if (stage.kind == StageKind.NOTES) onSelect(stage) },
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
            if (Progress.canTestOut(s, current)) {
                TestOutPanel(current, onTestOut = { onTestOut(current) }, onBack = { onSelect(Progress.current(s)) })
            } else {
                StagePanel(current, s, hearts, now, onStart = { onStart(current) }, onReview = onReview, onSpeed = onSpeed, onPracticeClef = onPracticeClef)
            }
        }
    }
}

@Composable
private fun TopStats(s: GameState, now: Long, today: Long, onSettings: () -> Unit) {
    val streak = s.streakOn(today)
    val level = s.level
    val into = s.xp - Levels.threshold(level)
    val span = Levels.threshold(level + 1) - Levels.threshold(level)
    Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Nova.violet, Nova.pink))),
                contentAlignment = Alignment.Center,
            ) { Text("$level", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp) }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.width(78.dp)) {
                Text("LEVEL $level", color = Nova.text, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(3.dp))
                GameProgress(into.toFloat() / span, Modifier.fillMaxWidth(), height = 8.dp,
                    brush = Brush.horizontalGradient(listOf(Nova.violet, Nova.pink)))
            }
            Grow()
            StatPill(Icon.FLAME, "$streak", Nova.orange, dim = !s.practisedOn(today))
            StatPill(Icon.BOLT, "${s.xp}", Nova.gold)
            StatPill(Icon.HEART, "${s.heartsNow(now)}", Nova.red)
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onSettings), contentAlignment = Alignment.Center) {
                GameIcon(Icon.GEAR, size = 24.dp)
            }
        }
        Spacer(Modifier.height(12.dp))
        // Daily goal
        val daily = s.dailyXpOn(today)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Nova.panel.copy(alpha = 0.85f))
                .border(2.dp, Nova.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GameIcon(if (daily >= s.dailyGoal) Icon.TROPHY else Icon.TARGET, size = 26.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row {
                    Text("Daily goal", color = Nova.text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    Grow()
                    Text("${minOf(daily, s.dailyGoal)} / ${s.dailyGoal} XP", color = Nova.gold, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
                Spacer(Modifier.height(6.dp))
                GameProgress(daily.toFloat() / s.dailyGoal, Modifier.fillMaxWidth(), height = 12.dp)
            }
        }
    }
}

@Composable
private fun MapRow(i: Int, stage: Stage, s: GameState, selected: Boolean, isFrontier: Boolean, onClick: () -> Unit) {
    val unlocked = Progress.isUnlocked(s, stage)
    val stars = Progress.stars(s, stage)
    val soon = stage.kind == StageKind.COMING_SOON
    val amp = 88.dp
    Box(Modifier.fillMaxWidth().height(ROW_H)) {
        // Dotted trail to the next stop.
        if (i < Curriculum.stages.size - 1) {
            val next = Curriculum.stages[i + 1]
            val lit = Progress.isUnlocked(s, next)
            Canvas(Modifier.fillMaxSize()) {
                val a = Offset(size.width / 2 + waveX(i) * amp.toPx(), NODE.toPx() + 40.dp.toPx())
                val b = Offset(size.width / 2 + waveX(i + 1) * amp.toPx(), ROW_H.toPx() + 6.dp.toPx())
                drawLine(
                    if (lit) Nova.gold.copy(alpha = 0.8f) else Nova.outline, a, b, 6.dp.toPx(),
                    cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 14.dp.toPx())),
                )
            }
        }
        val x = waveX(i) * amp.value
        Column(
            Modifier.align(Alignment.TopCenter).offset(x = x.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(6.dp))
            StageNode(i, stage, unlocked, stars, selected, isFrontier, soon, onClick)
            Spacer(Modifier.height(4.dp))
            if (!soon) StarRow(stars, unlocked)
        }
        // Label on the side with more room.
        val labelLeft = waveX(i) > 0f
        Column(
            Modifier
                .align(if (labelLeft) Alignment.TopStart else Alignment.TopEnd)
                .padding(top = 22.dp, start = 18.dp, end = 18.dp)
                .width(132.dp),
            horizontalAlignment = if (labelLeft) Alignment.End else Alignment.Start,
        ) {
            Text(
                stage.title, color = if (unlocked) Nova.text else Nova.textDim.copy(alpha = 0.7f),
                fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 17.sp,
                textAlign = if (labelLeft) TextAlign.End else TextAlign.Start,
            )
            Text(
                stage.subtitle, color = Nova.textDim.copy(alpha = if (unlocked) 1f else 0.6f), fontSize = 12.sp, lineHeight = 14.sp,
                textAlign = if (labelLeft) TextAlign.End else TextAlign.Start,
            )
        }
    }
}

@Composable
private fun StageNode(i: Int, stage: Stage, unlocked: Boolean, stars: Int, selected: Boolean, isFrontier: Boolean, soon: Boolean, onClick: () -> Unit) {
    val (face, lip) = when {
        soon -> Nova.panelLo to Nova.panelLo
        !unlocked -> Nova.panelHi to Nova.panelLo
        stars >= 1 -> Nova.gold to Nova.goldDark
        else -> Nova.orange to Nova.orangeDark
    }
    Box(Modifier.size(NODE + 18.dp), contentAlignment = Alignment.Center) {
        if (selected) {
            // Glow ring around the stage you are on.
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Brush.radialGradient(listOf(Nova.pink.copy(alpha = 0.55f), Color.Transparent)), radius = size.minDimension / 2 + 6.dp.toPx())
                drawCircle(Color.White.copy(alpha = 0.9f), radius = NODE.toPx() / 2 + 6.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
            }
        }
        Box(
            Modifier.size(NODE).clickable(enabled = !soon, onClick = onClick),
        ) {
            Box(Modifier.size(NODE).offset(y = 5.dp).clip(CircleShape).background(lip))
            Box(
                Modifier.size(NODE).clip(CircleShape)
                    .background(if (selected && unlocked && stars == 0) Brush.linearGradient(listOf(Nova.pink, Nova.orange)) else Brush.linearGradient(listOf(face, face)))
                    .then(if (soon) Modifier.border(2.dp, Nova.outline, CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    soon -> Text("SOON", color = Nova.textDim, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.sp)
                    !unlocked -> GameIcon(Icon.LOCK, size = 30.dp, tint = Nova.textDim.copy(alpha = 0.7f))
                    stars >= 1 -> GameIcon(Icon.STAR, size = 38.dp, tint = Color.White)
                    else -> Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 28.sp)
                }
            }
        }
        if (selected && isFrontier && stars == 0 && unlocked) {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = (-16).dp)
                    .clip(RoundedCornerShape(10.dp)).background(Color.White).padding(horizontal = 10.dp, vertical = 3.dp),
            ) { Text("START", color = Nova.pinkDark, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.sp) }
        }
    }
}

@Composable
private fun StarRow(stars: Int, unlocked: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (k in 1..3) GameIcon(Icon.STAR, size = 16.dp, tint = if (k <= stars) Nova.gold else Nova.outline.copy(alpha = if (unlocked) 1f else 0.5f))
    }
}

/** Shown when you tap a locked stage: skip ahead by passing a short test. */
@Composable
private fun TestOutPanel(stage: Stage, onTestOut: () -> Unit, onBack: () -> Unit) {
    val skipped = Planner.testOutNotes(stage).size
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Nova.panel)
            .border(2.dp, Nova.outline.copy(alpha = 0.7f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionTitle("Stage ${Curriculum.indexOf(stage.id) + 1} · locked")
                Text(stage.title, color = Nova.text, style = TextStyle(fontWeight = FontWeight.Black, fontSize = 22.sp))
            }
            GameIcon(Icon.LOCK, size = 28.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Already know the $skipped notes before this? Pass a ${minOf(Planner.TEST_OUT_SIZE, skipped)}-note test " +
                "with at most ${Planner.testOutMistakes(minOf(Planner.TEST_OUT_SIZE, skipped))} mistakes to jump here. No hearts needed.",
            color = Nova.textDim, fontSize = 14.sp, lineHeight = 19.sp,
        )
        Spacer(Modifier.height(14.dp))
        ChunkyButton("Skip ahead", onTestOut, Modifier.fillMaxWidth(), color = Nova.gold, lip = Nova.goldDark, textColor = Nova.spaceDeep, icon = Icon.BOLT)
        Spacer(Modifier.height(10.dp))
        ChunkyButton("Back to my stage", onBack, Modifier.fillMaxWidth(), color = Nova.panelHi, lip = Nova.panelLo, height = 46.dp)
    }
}

@Composable
private fun StagePanel(stage: Stage, s: GameState, hearts: Int, now: Long, onStart: () -> Unit, onReview: () -> Unit, onSpeed: () -> Unit, onPracticeClef: (Clef?) -> Unit) {
    val frac = Progress.fraction(s, stage)
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Nova.panel)
            .border(2.dp, Nova.outline.copy(alpha = 0.7f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionTitle("Stage ${Curriculum.indexOf(stage.id) + 1}")
                Text(stage.title, color = Nova.text, style = TextStyle(fontWeight = FontWeight.Black, fontSize = 22.sp))
            }
            StarRow(Progress.stars(s, stage), true)
        }
        Spacer(Modifier.height(8.dp))
        GameProgress(frac.toFloat(), Modifier.fillMaxWidth(), height = 12.dp,
            brush = Brush.horizontalGradient(listOf(Nova.pink, Nova.orange)))
        Spacer(Modifier.height(14.dp))
        val resume = s.resume?.takeIf { it.stageId == stage.id }
        if (hearts > 0) {
            ChunkyButton(
                if (resume != null) "Continue lesson · ${resume.questions.size} left" else "Start lesson",
                onStart, Modifier.fillMaxWidth(), icon = Icon.PLAY,
            )
        } else {
            val mins = ((s.nextHeartAt(now) ?: now) - now + 59_999) / 60_000
            ChunkyButton("Out of hearts · $mins min", {}, Modifier.fillMaxWidth(), enabled = false, icon = Icon.HEART)
        }
        Spacer(Modifier.height(10.dp))
        // Practice and speed rounds use notes you have met, so they open after the first lesson.
        val started = s.memory.isNotEmpty()
        if (started) {
            ClefPicker(s.practiceClef, onPracticeClef)
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChunkyButton("Practice", onReview, Modifier.weight(1f), color = Nova.violet, lip = Nova.violetDark, height = 46.dp, icon = Icon.HEART, enabled = started)
            ChunkyButton("Speed", onSpeed, Modifier.weight(1f), color = Nova.teal, lip = Nova.tealDark, textColor = Nova.spaceDeep, height = 46.dp, icon = Icon.BOLT, enabled = started)
        }
    }
}

/** Which clef Practice and Speed use. */
@Composable
private fun ClefPicker(value: Clef?, onPick: (Clef?) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("PRACTISE", color = Nova.textDim, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = 1.sp)
        Spacer(Modifier.width(10.dp))
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Nova.panelLo).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for ((v, label) in listOf(null to "Both", Clef.TREBLE to "Treble", Clef.BASS to "Bass")) {
                val on = v == value
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                        .background(if (on) Nova.violet else Color.Transparent)
                        .clickable { onPick(v) }.padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = if (on) Color.White else Nova.textDim, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
            }
        }
    }
}
