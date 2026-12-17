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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.as8.vibed.supernova.core.Curriculum
import nl.as8.vibed.supernova.core.GameState
import nl.as8.vibed.supernova.core.NoteCard
import nl.as8.vibed.supernova.core.Progress
import nl.as8.vibed.supernova.core.Stage

/** What each star means: every note at ●● is Learned, ●●●● Solid, ●●●●● Mastered. */
val STAR_NAMES = listOf("Learned", "Solid", "Mastered")

/** Five dots in groups of 2, 2 and 1, so they line up with the three stars. */
@Composable
fun Dots(dots: Int, modifier: Modifier = Modifier, refresh: Boolean = false, size: Dp = 7.dp, light: Boolean = false) {
    val on = when {
        refresh -> Nova.orange
        dots >= 5 -> Nova.gold
        else -> Nova.teal
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        for (k in 0 until 5) {
            if (k == 2 || k == 4) Spacer(Modifier.width(size * 0.9f))
            else if (k > 0) Spacer(Modifier.width(size * 0.35f))
            // An empty dot is only a ring, so it can't be mistaken for an earned one.
            if (k < dots) Box(Modifier.size(size).clip(CircleShape).background(on))
            else Box(Modifier.size(size).border(1.5.dp, if (light) Nova.inkSoft else Nova.textDim.copy(alpha = 0.6f), CircleShape))
        }
    }
}

/**
 * Everything about one stage: what each star needs, how far every note is, weakest first,
 * and a way to practise just this stage.
 */
@Composable
fun StageScreen(stage: Stage, s: GameState, onBack: () -> Unit, onPractise: () -> Unit) {
    val cards = Progress.weakest(s, stage)
    val stars = Progress.stars(s, stage)
    val next = Progress.nextStar(s, stage)
    val many = cards.size > 18
    SpaceBackground(seed = 3) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                    GameIcon(Icon.CLOSE, size = 22.dp)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    SectionTitle("Stage ${Curriculum.indexOf(stage.id) + 1}")
                    Text(stage.title, color = Nova.text, fontWeight = FontWeight.Black, fontSize = 24.sp)
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in 1..3) {
                        val need = Progress.STAR_DOTS[k - 1]
                        val there = cards.count { s.mem(it).box >= need }
                        StarTile(
                            k, earned = k <= stars, next = k == next.star, need = need, there = there, total = cards.size,
                            lessons = if (k == 1 && next.lessonsNeeded > 0) next.lessonsDone else null, modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Right the first time and quick (under 4 s, later 3 s and 2 s): +1 dot, once per lesson. " +
                        "A mistake: back one star level (●●●● to ●●). Stars you earn stay." + if (next.lessonsNeeded > 0) " A mix stage also needs 2 lessons." else "",
                    color = Nova.textDim, fontSize = 14.sp, lineHeight = 19.sp,
                )
                Spacer(Modifier.height(14.dp))
                SectionTitle(if (stars >= 3) "All mastered" else "Weakest first")
                Spacer(Modifier.height(8.dp))
                for (row in cards.chunked(if (many) 4 else 3)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (card in row) ProgressTile(card, s, stage, small = many, modifier = Modifier.weight(1f))
                        repeat((if (many) 4 else 3) - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                val met = cards.any { s.introduced(it) }
                ChunkyButton(
                    "Practice this stage", onPractise, Modifier.fillMaxWidth(), color = Nova.violet, lip = Nova.violetDark,
                    icon = Icon.HEART, enabled = met,
                )
            }
        }
    }
}

@Composable
private fun StarTile(k: Int, earned: Boolean, next: Boolean, need: Int, there: Int, total: Int, lessons: Int?, modifier: Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).background(if (next) Nova.panelHi else Nova.panelLo)
            .border(2.dp, if (next) Nova.gold else Color.Transparent, shape)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row { repeat(k) { GameIcon(Icon.STAR, size = 18.dp, tint = if (earned) Nova.gold else Nova.outline) } }
        Spacer(Modifier.height(4.dp))
        Text(STAR_NAMES[k - 1], color = Nova.text, fontWeight = FontWeight.Black, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        Dots(need, size = 6.dp)
        Spacer(Modifier.height(4.dp))
        Text(
            if (earned) "Earned" else "$there of $total" + if (lessons != null) "\n$lessons of 2 lessons" else "",
            color = if (earned) Nova.gold else Nova.textDim, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center,
        )
    }
}

/** One card on its mini staff, with its dots; orange when it slipped below the stars you have. */
@Composable
private fun ProgressTile(card: NoteCard, s: GameState, stage: Stage, small: Boolean, modifier: Modifier) {
    val met = s.introduced(card)
    val refresh = Progress.needsRefresh(s, stage, card)
    val dots = Progress.dots(s, card)
    val shape = RoundedCornerShape(14.dp)
    val bg = if (met) Nova.paper else lerp(Nova.paper, Nova.panel, 0.55f)
    Column(
        modifier.clip(shape).background(bg)
            .border(3.dp, if (refresh) Nova.orange else Color.Transparent, shape)
            .padding(top = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.alpha(if (met) 1f else 0.45f)) {
            Canvas(Modifier.width(if (small) 60.dp else 76.dp).height(if (small) 70.dp else 88.dp)) { drawMiniStaff(card, Nova.ink, bg) }
        }
        Text(
            tileLabel(card), color = Nova.ink, fontWeight = FontWeight.Black,
            fontSize = if (small || card.key != null) 11.sp else 14.sp, maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        if (!met) {
            Text("New", color = Nova.ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        } else {
            Dots(dots, refresh = refresh, size = if (small) 6.dp else 8.dp, light = true)
            if (refresh && !small) {
                Text("slipped back", color = Nova.orangeDark, fontWeight = FontWeight.Black, fontSize = 11.sp)
            }
        }
    }
}

/** On the map panel: the next star, a bar towards it, and the weakest notes. Tap for the stage screen. */
@Composable
fun NextStarCard(stage: Stage, s: GameState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val next = Progress.nextStar(s, stage)
    val needed = Progress.stillNeeded(s, stage)
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Nova.panelLo)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (next.star > 3) {
                Text("All three stars: mastered", color = Nova.gold, fontWeight = FontWeight.Black, fontSize = 15.sp, modifier = Modifier.weight(1f))
            } else {
                Text("Next: ", color = Nova.textDim, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                repeat(next.star) { GameIcon(Icon.STAR, size = 15.dp, tint = Nova.gold) }
                Text(" ${STAR_NAMES[next.star - 1]}", color = Nova.text, fontWeight = FontWeight.Black, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(
                    "${next.ready} of ${next.total} notes" + if (next.lessonsNeeded > 0) " · ${next.lessonsDone}/2 lessons" else "",
                    color = Nova.textDim, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        GameProgress(next.fraction.toFloat(), Modifier.fillMaxWidth(), height = 10.dp,
            brush = Brush.horizontalGradient(listOf(Nova.gold, Nova.orange)))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (needed.isNotEmpty()) {
                // Which notes stand between you and the next star; slipped ones say so.
                val slipped = needed.count { Progress.needsRefresh(s, stage, it) }
                Text("Still needed: ", color = Nova.textDim, fontSize = 13.sp)
                Text(
                    needed.take(3).joinToString(" · ") { tileLabel(it) } + (if (needed.size > 3) " +${needed.size - 3}" else "") +
                        if (slipped > 0) " ($slipped slipped)" else "",
                    color = Nova.text, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Text("All notes ›", color = Nova.violet, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
    }
}
