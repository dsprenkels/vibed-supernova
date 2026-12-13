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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.as8.vibed.supernova.core.Clef
import nl.as8.vibed.supernova.core.Curriculum
import nl.as8.vibed.supernova.core.GameState
import nl.as8.vibed.supernova.core.Landmarks
import nl.as8.vibed.supernova.core.NoteCard
import nl.as8.vibed.supernova.core.PracticeNotes

/**
 * Choose exactly which notes Practice and Speed rounds use: quick presets on top, then
 * every note of the app on its own little staff, to switch on or off.
 */
@Composable
fun NotePickerScreen(s: GameState, onBack: () -> Unit, onChange: (Set<String>?) -> Unit) {
    val preset = PracticeNotes.presetOf(s.practiceNotes)
    val usable = PracticeNotes.usable(s).size
    val met = s.introducedCards.size
    SpaceBackground(seed = 13) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                    GameIcon(Icon.CLOSE, size = 22.dp)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Practice", color = Nova.text, fontWeight = FontWeight.Black, fontSize = 24.sp)
                    Text(
                        if (usable == 0) "You haven't met these yet. Until then, practice uses all $met cards you've met." 
                        else "Practising $usable of the $met cards you've met",
                        color = Nova.textDim, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    )
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                val presets = PracticeNotes.Preset.entries
                for (row in presets.chunked(3)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (p in row) {
                            // A preset with no notes you've met yet looks faded: it would change nothing today.
                            val ready = PracticeNotes.of(p)?.let { ids -> s.introducedCards.any { it.id in ids } } ?: true
                            PresetChip(p.label, p == preset, Modifier.weight(1f).alpha(if (ready) 1f else 0.45f)) { onChange(PracticeNotes.of(p)) }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                // Plain notes by clef, then every key in the order of the map.
                // With the key-signature preset on, the keys come first so you see what you picked.
                val plain = Clef.entries.map { clef ->
                    (if (clef == Clef.TREBLE) "Treble clef" else "Bass clef") to
                        Curriculum.allNotes.filter { it.clef == clef && it.key == null }.sortedBy { it.pitch }
                }
                val staged = Curriculum.stages.filter { st -> st.newNotes.any { it.key != null } }.map { it.title to it.newNotes }
                val (chords, keys) = staged.partition { (_, n) -> n.any { it.chord != null } }
                val sections = when (preset) {
                    PracticeNotes.Preset.KEYS -> keys + chords + plain
                    PracticeNotes.Preset.CHORDS -> chords + keys + plain
                    else -> plain + keys + chords
                }
                for ((title, notes) in sections) {
                    SectionTitle(title, Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp))
                    for (row in notes.chunked(4)) {
                        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (card in row) NoteTile(card, PracticeNotes.isOn(s, card), s.introduced(card), Modifier.weight(1f)) {
                                onChange(PracticeNotes.toggle(s.practiceNotes, card))
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Text(
                    "Faded notes are ones you haven't met yet. If they're on, they join once a lesson introduces them.",
                    color = Nova.textDim, fontSize = 13.sp, modifier = Modifier.padding(4.dp, 6.dp, 4.dp, 12.dp),
                )
            }
            Box(Modifier.padding(16.dp)) { ChunkyButton("Done", onBack, Modifier.fillMaxWidth(), icon = Icon.CHECK) }
        }
    }
}

@Composable
private fun PresetChip(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (on) Nova.violet else Nova.panelLo)
            .clickable(onClick = onClick).padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (on) Color.White else Nova.textDim, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
}

/** One note on a small staff of its own clef; violet frame and check when it is on. */
@Composable
private fun NoteTile(card: NoteCard, on: Boolean, met: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    // Solid colours, so the hole in the whole note matches the tile.
    val bg = if (on) Nova.paper else lerp(Nova.paper, Nova.panel, 0.55f)
    Column(
        modifier.clip(shape)
            .background(bg)
            .border(3.dp, if (on) Nova.violet else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(top = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.alpha(if (met) 1f else 0.4f)) {
            Canvas(Modifier.width(76.dp).height(92.dp)) { drawMiniStaff(card, if (on) Nova.ink else lerp(Nova.ink, bg, 0.3f), bg) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (on) {
                GameIcon(Icon.CHECK, size = 14.dp, tint = Nova.violet)
                Spacer(Modifier.width(3.dp))
            }
            val star = if (card.key == null && Landmarks.of(card) != null) "★" else ""
            Text(tileLabel(card) + star, color = if (on) Nova.violetDark else Nova.textDim, fontWeight = FontWeight.Black,
                fontSize = if (card.key != null) 12.sp else 15.sp, maxLines = 1)
        }
    }
}

/** The short name under a tile: "F♯4", "G major", "G7 · play", "G7 · name", "V7 in C". */
internal fun tileLabel(card: NoteCard): String {
    val c = card.chord
    return when {
        c != null -> when (card.ask) {
            nl.as8.vibed.supernova.core.ChordAsk.PLAY -> "${c.name} · play"
            nl.as8.vibed.supernova.core.ChordAsk.NAME -> "${c.name} · name"
            nl.as8.vibed.supernova.core.ChordAsk.NUMERAL -> "${c.degree.romanIn(c.key)} in ${c.key.short}${if (c.key.minor) " min" else ""}"
        }
        card.key != null && !card.askKey -> card.sounding.label
        else -> card.label
    }
}

/** A five-line staff with its clef and one whole note, fitted to positions -7..15 (three ledger lines each way). */
internal fun DrawScope.drawMiniStaff(card: NoteCard, color: Color, paper: Color) {
    val sp = minOf(size.height / 12.5f, size.width / 8f)
    val bottomY = size.height / 2f + 2 * sp // position 4, the middle of -7..15, sits in the centre
    val y = { pos: Int -> bottomY - pos * sp / 2f }
    val line = maxOf(1f, sp * 0.11f)
    val left = sp * 0.3f
    val right = size.width - sp * 0.3f
    for (pos in 0..8 step 2) drawLine(color, Offset(left, y(pos)), Offset(right, y(pos)), line)
    val s = sp / Glyphs.STAFF_SPACE
    val clef = if (card.clef == Clef.TREBLE) Glyphs.treble else Glyphs.bass
    withTransform({ translate(left + sp * 0.2f, y(0)); scale(s, s, pivot = Offset.Zero) }) { drawPath(clef, color) }
    card.key?.let { drawKeySignature(it, card.clef, left + sp * 3.1f, sp, color, y) }
    if (card.askKey) return
    val x = left + (right - left) * (if (card.key != null && Math.abs(card.key!!.count) > 1) 0.76f else 0.68f)
    if (card.chord != null) drawChord(card, x - sp * 0.6f, sp, color, paper, y)
    else drawWholeNote(card, x, y(card.position), sp, color, paper, yOf = y)
}
