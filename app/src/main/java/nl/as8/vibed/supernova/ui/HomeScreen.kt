package nl.as8.vibed.supernova.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import nl.as8.vibed.supernova.core.Stat
import nl.as8.vibed.supernova.core.StatHelp
import nl.as8.vibed.supernova.core.StatHelps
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
import nl.as8.vibed.supernova.core.PracticeNotes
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
    onPracticeNotes: () -> Unit = {},
    /** Opens the stage screen: every note with its dots. */
    onDetails: (Stage) -> Unit = {},
    /** A top-bar explanation open from the start (for screenshots). */
    showStat: Stat? = null,
) {
    // The stage in the panel: may be a locked one you tapped to skip ahead to.
    val current = Progress.selected(s)
    val frontier = Progress.frontier(s)
    val hearts = s.heartsNow(now)
    SpaceBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopStats(s, now, today, onSettings, showStat)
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
                        // Tap a stage to pick it; tap it again for all its notes.
                        onClick = {
                            if (stage.kind == StageKind.NOTES) {
                                if (stage.id == current.id && Progress.isUnlocked(s, stage)) onDetails(stage) else onSelect(stage)
                            }
                        },
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
            if (Progress.canTestOut(s, current)) {
                TestOutPanel(current, onTestOut = { onTestOut(current) }, onBack = { onSelect(Progress.current(s)) })
            } else {
                StagePanel(current, s, hearts, now, onStart = { onStart(current) }, onReview = onReview, onSpeed = onSpeed, onPracticeNotes = onPracticeNotes, onDetails = { onDetails(current) })
            }
        }
    }
}

@Composable
private fun TopStats(s: GameState, now: Long, today: Long, onSettings: () -> Unit, showStat: Stat?) {
    val streak = s.streakOn(today)
    val level = s.level
    val into = s.xp - Levels.threshold(level)
    val span = Levels.threshold(level + 1) - Levels.threshold(level)
    // Tap a counter to see what it means; tap again or anywhere else to close.
    var open by remember { mutableStateOf(showStat) }
    fun tap(stat: Stat) { open = if (open == stat) null else stat }
    fun Modifier.statButton(stat: Stat) = clip(RoundedCornerShape(14.dp))
        .background(if (open == stat) Nova.panelHi else Color.Transparent)
        .clickable { tap(stat) }
    Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.statButton(Stat.LEVEL).padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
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
            }
            Grow()
            StatPill(Icon.FLAME, "$streak", Nova.orange, Modifier.statButton(Stat.STREAK).padding(vertical = 8.dp), dim = !s.practisedOn(today))
            StatPill(Icon.BOLT, "${s.xp}", Nova.gold, Modifier.statButton(Stat.XP).padding(vertical = 8.dp))
            StatPill(Icon.HEART, "${s.heartsNow(now)}", Nova.red, Modifier.statButton(Stat.HEARTS).padding(vertical = 8.dp))
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onSettings), contentAlignment = Alignment.Center) {
                GameIcon(Icon.GEAR, size = 24.dp)
            }
        }
        open?.let { stat ->
            StatPopup(StatHelps.of(stat, s, now, today), when (stat) {
                Stat.LEVEL -> Icon.STAR; Stat.STREAK -> Icon.FLAME; Stat.XP -> Icon.BOLT; Stat.HEARTS -> Icon.HEART
            }, onClose = { open = null })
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
                // A soft glow, not a ring: a ring reads as progress.
                drawCircle(Brush.radialGradient(listOf(Nova.pink.copy(alpha = 0.6f), Color.Transparent)), radius = size.minDimension / 2 + 8.dp.toPx())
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
                    else -> Text("${i + 1}", color = if (stars >= 1) Nova.spaceDeep else Color.White, fontWeight = FontWeight.Black, fontSize = 28.sp)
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
        for (k in 1..3) GameIcon(Icon.STAR, size = 18.dp, tint = if (k <= stars) Nova.gold else Nova.outline.copy(alpha = if (unlocked) 1f else 0.5f))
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
private fun StagePanel(stage: Stage, s: GameState, hearts: Int, now: Long, onStart: () -> Unit, onReview: () -> Unit, onSpeed: () -> Unit, onPracticeNotes: () -> Unit, onDetails: () -> Unit) {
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
            Progress.stars(s, stage).takeIf { it > 0 }?.let { StarRow(it, true) }
        }
        Spacer(Modifier.height(8.dp))
        NextStarCard(stage, s, onDetails)
        Spacer(Modifier.height(12.dp))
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
            NotesButton(PracticeNotes.summary(s), onPracticeNotes)
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChunkyButton("Practice", onReview, Modifier.weight(1f), color = Nova.violet, lip = Nova.violetDark, height = 46.dp, icon = Icon.HEART, enabled = started)
            ChunkyButton("Speed", onSpeed, Modifier.weight(1f), color = Nova.teal, lip = Nova.tealDark, textColor = Nova.spaceDeep, height = 46.dp, icon = Icon.BOLT, enabled = started)
        }
    }
}

/** Which notes Practice and Speed use; opens the note picker. */
@Composable
private fun NotesButton(summary: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("PRACTISE", color = Nova.textDim, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = 1.sp)
        Spacer(Modifier.width(10.dp))
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Nova.panelLo)
                .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GameIcon(Icon.NOTE, size = 16.dp, tint = Nova.violet)
            Spacer(Modifier.width(8.dp))
            Text(summary, color = Nova.text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("Choose ›", color = Nova.violet, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
    }
}

/** A card just below the top bar that explains one counter. */
@Composable
private fun StatPopup(help: StatHelp, icon: Icon, onClose: () -> Unit) {
    val y = with(LocalDensity.current) { 52.dp.roundToPx() }
    Popup(
        alignment = Alignment.TopCenter, offset = IntOffset(0, y),
        onDismissRequest = onClose, properties = PopupProperties(focusable = true),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp).fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp)).background(Nova.panelHi)
                .border(2.dp, Nova.violet, RoundedCornerShape(20.dp))
                .clickable(onClick = onClose)
                .padding(16.dp),
        ) {
            GameIcon(icon, size = 34.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(help.title, color = Nova.text, fontWeight = FontWeight.Black, fontSize = 19.sp)
                Spacer(Modifier.height(4.dp))
                Text(help.body, color = Nova.text.copy(alpha = 0.85f), fontSize = 15.sp, lineHeight = 21.sp)
            }
        }
    }
}
