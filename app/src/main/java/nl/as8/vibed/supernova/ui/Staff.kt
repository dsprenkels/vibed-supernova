package nl.as8.vibed.supernova.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.as8.vibed.supernova.core.Clef
import nl.as8.vibed.supernova.core.MajorKey
import nl.as8.vibed.supernova.core.NoteCard
import nl.as8.vibed.supernova.core.Pitch

/** How the shown note looks. */
enum class NoteLook { PLAIN, RIGHT, WRONG }

/**
 * The grand staff on a sheet of paper: brace, treble and bass staff, clefs, and one whole
 * note with its ledger lines. Room is left for three ledger lines above and below each staff.
 *
 * @param ghost where the key you pressed would be written, drawn faintly next to the note
 * @param scaffold show small landmark letters next to the staff lines (fades out once learned)
 */
@Composable
fun GrandStaff(
    card: NoteCard?,
    modifier: Modifier = Modifier,
    look: NoteLook = NoteLook.PLAIN,
    ghost: NoteCard? = null,
    scaffold: Boolean = false,
    noteLabel: String? = null,
) {
    val measurer = rememberTextMeasurer()
    Box(
        modifier
            .shadow(10.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(Nova.paper),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val g = StaffGeometry(size.width, size.height)
            drawStaff(g)
            if (scaffold) {
                for ((clef, pos, label) in LANDMARK_TAGS) {
                    val y = g.y(clef, pos)
                    val style = TextStyle(color = Nova.violet, fontSize = (g.sp * 0.62f / density).sp, fontWeight = FontWeight.Black)
                    val layout = measurer.measure(label, style)
                    val x = g.right - layout.size.width - g.sp * 0.9f
                    drawRoundRect(Color.White, Offset(x - g.sp * 0.18f, y - layout.size.height / 2f), Size(layout.size.width + g.sp * 0.36f, layout.size.height.toFloat()), androidx.compose.ui.geometry.CornerRadius(g.sp * 0.3f))
                    drawText(layout, topLeft = Offset(x, y - layout.size.height / 2f))
                }
            }
            card?.key?.let { key ->
                // Notes show the signature on both staves, as in real music. "Which key?" shows
                // it on its own staff only, so the treble and bass versions really differ.
                for (clef in Clef.entries) if (!card.askKey || clef == card.clef) {
                    drawKeySignature(key, clef, g.clefX + g.sp * 3.5f, g.sp, Nova.ink) { g.y(clef, it) }
                }
                if (card.askKey && noteLabel != null) {
                    val style = TextStyle(color = if (look == NoteLook.RIGHT) Nova.tealDark else Nova.pinkDark, fontSize = (g.sp * 1.3f / density).sp, fontWeight = FontWeight.Black)
                    val layout = measurer.measure(noteLabel, style)
                    drawText(layout, topLeft = Offset(g.noteX - layout.size.width / 2f + g.sp, g.y(card.clef, 4) - layout.size.height / 2f))
                }
            }
            // The key you pressed; a plain note next to a sharp or flat gets a ♮ so the difference shows.
            if (ghost != null) {
                val nat = card != null && card.sounding.accidental != 0 && ghost.pitch.accidental == 0
                drawNote(g, ghost, g.noteX + g.sp * (if (nat) 3.8f else 2.8f), Nova.red.copy(alpha = 0.45f), nat)
            }
            // A "which key?" card shows only the signature.
            if (card != null && !card.askKey) {
                val color = when (look) {
                    NoteLook.PLAIN -> Nova.ink
                    NoteLook.RIGHT -> Nova.tealDark
                    NoteLook.WRONG -> Nova.ink
                }
                if (look == NoteLook.RIGHT) {
                    val mid = card.written.let { (it.first().diatonic + it.last().diatonic) / 2 }
                    val span = card.written.let { it.last().diatonic - it.first().diatonic }
                    drawCircle(Nova.teal.copy(alpha = 0.22f), g.sp * (1.6f + span * 0.25f), Offset(g.noteX, g.y(card.clef, card.clef.position(Pitch(mid)))))
                }
                drawNote(g, card, g.noteX, color)
                if (noteLabel != null) {
                    val style = TextStyle(color = if (look == NoteLook.RIGHT) Nova.tealDark else Nova.pinkDark, fontSize = (g.sp * 0.95f / density).sp, fontWeight = FontWeight.Black)
                    val layout = measurer.measure(noteLabel, style)
                    val y = if (card.chord != null) g.y(card.clef, card.clef.position(card.written.last())) - g.sp * 1.6f else g.y(card.clef, card.position)
                    drawText(layout, topLeft = Offset(g.noteX - g.sp * (leftExtent(card) + 0.3f) - layout.size.width, y - layout.size.height / 2f))
                }
            }
        }
    }
}

/**
 * Staff positions (0 = bottom line) of a key signature's signs, in writing order. The bass
 * clef uses the same pattern one line (two positions) lower.
 */
fun signaturePositions(key: MajorKey, clef: Clef): List<Int> {
    val treble = if (key.count >= 0) listOf(8, 5, 9, 6, 3, 7, 4) else listOf(4, 7, 3, 6, 2, 5, 1)
    return treble.take(Math.abs(key.count)).map { if (clef == Clef.TREBLE) it else it - 2 }
}

/** The key signature of [key] on one staff, starting at [x]. Returns where it ends. */
fun DrawScope.drawKeySignature(key: MajorKey, clef: Clef, x: Float, sp: Float, color: Color, yOf: (Int) -> Float): Float {
    val (glyph, w) = if (key.count > 0) Glyphs.sharp to Glyphs.SHARP_W else Glyphs.flat to Glyphs.FLAT_W
    val s = sp / Glyphs.STAFF_SPACE
    var at = x
    for (pos in signaturePositions(key, clef)) {
        withTransform({ translate(at, yOf(pos)); scale(s, s, pivot = Offset.Zero) }) { drawPath(glyph, color) }
        at += w * s + sp * 0.15f
    }
    return at
}

private val LANDMARK_TAGS = listOf(
    Triple(Clef.TREBLE, 2, "G"),
    Triple(Clef.TREBLE, 5, "C"),
    Triple(Clef.BASS, 6, "F"),
    Triple(Clef.BASS, 3, "C"),
)

/** Sizes, in pixels. One staff space = [sp]; y grows downwards. */
class StaffGeometry(val width: Float, val height: Float) {
    /** Spaces: 4 headroom, 4 treble, 5 between, 4 bass, 4 footroom. */
    val sp = minOf(height / 22.2f, width / 13f)
    val top = (height - sp * 21f) / 2f
    val trebleTopY = top + 4 * sp
    val trebleBottomY = trebleTopY + 4 * sp
    val bassTopY = trebleBottomY + 5 * sp
    val bassBottomY = bassTopY + 4 * sp
    val left = sp * 0.9f
    val staffLeft = left + sp * 1.9f
    val right = width - sp * 0.8f
    val clefX = staffLeft + sp * 0.5f
    val noteX = staffLeft + (right - staffLeft) * 0.58f

    fun y(clef: Clef, position: Int): Float =
        (if (clef == Clef.TREBLE) trebleBottomY else bassBottomY) - position * sp / 2f
}

private fun DrawScope.drawStaff(g: StaffGeometry) {
    val line = maxOf(1.2f, g.sp * 0.1f)
    for (clef in Clef.entries) for (pos in 0..8 step 2) {
        val y = g.y(clef, pos)
        drawLine(Nova.ink, Offset(g.staffLeft, y), Offset(g.right, y), line)
    }
    // Barlines joining the two staves, left and right.
    drawLine(Nova.ink, Offset(g.staffLeft, g.trebleTopY), Offset(g.staffLeft, g.bassBottomY), line * 1.4f)
    drawLine(Nova.ink, Offset(g.right, g.trebleTopY), Offset(g.right, g.bassBottomY), line)
    // Brace: the glyph is one em (4 spaces) tall; stretch it over both staves.
    val braceH = g.bassBottomY - g.trebleTopY
    val sy = braceH / 1000f
    withTransform({
        translate(g.left - g.sp * 0.1f, g.bassBottomY)
        scale(sy * 0.55f, sy, pivot = Offset.Zero)
    }) { drawPath(Glyphs.brace, Nova.ink) }
    // Clefs: glyph baseline on the bottom line of their staff.
    val s = g.sp / Glyphs.STAFF_SPACE
    withTransform({ translate(g.clefX, g.trebleBottomY); scale(s, s, pivot = Offset.Zero) }) { drawPath(Glyphs.treble, Nova.ink) }
    withTransform({ translate(g.clefX, g.bassBottomY); scale(s, s, pivot = Offset.Zero) }) { drawPath(Glyphs.bass, Nova.ink) }
}

private fun DrawScope.drawNote(g: StaffGeometry, card: NoteCard, x: Float, color: Color, naturalSign: Boolean = false) {
    if (card.chord != null) drawChord(card, x, g.sp, color, Nova.paper) { pos -> g.y(card.clef, pos) }
    else drawWholeNote(card, x, g.y(card.clef, card.position), g.sp, color, Nova.paper, naturalSign) { pos -> g.y(card.clef, pos) }
}

/**
 * A chord: whole notes stacked on one stem position. Two notes a step apart (a 2nd) can't
 * sit on top of each other, so the upper one moves to the right, as in printed music.
 */
fun DrawScope.drawChord(card: NoteCard, x: Float, sp: Float, color: Color, paper: Color, yOf: (Int) -> Float) {
    var prevPos: Int? = null
    var prevShifted = false
    for (p in card.chord!!.notes) {
        val pos = card.clef.position(p)
        val shift = prevPos != null && pos - prevPos == 1 && !prevShifted
        val note = NoteCard(card.clef, p)
        drawWholeNote(note, x + if (shift) sp * 1.7f else 0f, yOf(pos), sp, color, paper, yOf = yOf)
        prevPos = pos
        prevShifted = shift
    }
}

/** How far left of the note centre the written note (with its sharp or flat) reaches, in staff spaces. */
fun leftExtent(card: NoteCard): Float = if (card.pitch.accidental != 0) 2.6f else 1.6f

/**
 * A whole note at ([x], [y]) with its ledger lines and, for a sharp or flat, the sign in
 * front of it. [yOf] gives the height of a staff position; [paper] fills the hole.
 */
fun DrawScope.drawWholeNote(card: NoteCard, x: Float, y: Float, sp: Float, color: Color, paper: Color, naturalSign: Boolean = false, yOf: (Int) -> Float) {
    val line = maxOf(1.2f, sp * 0.1f)
    for (lp in card.ledgerLines) {
        val ly = yOf(lp)
        drawLine(color, Offset(x - sp * 1.35f, ly), Offset(x + sp * 1.35f, ly), line * 1.3f)
    }
    if (card.pitch.accidental != 0 || naturalSign) {
        val (glyph, w) = when {
            card.pitch.accidental > 0 -> Glyphs.sharp to Glyphs.SHARP_W
            card.pitch.accidental < 0 -> Glyphs.flat to Glyphs.FLAT_W
            else -> Glyphs.natural to Glyphs.NATURAL_W
        }
        val s = sp / Glyphs.STAFF_SPACE
        // Just left of the note, clear of the ledger lines' ends.
        withTransform({ translate(x - sp * 1.05f - w * s - sp * 0.25f, y); scale(s, s, pivot = Offset.Zero) }) { drawPath(glyph, color) }
    }
    // A whole note: a wide oval with a slanted hole.
    val w = sp * 1.75f
    val h = sp * 1.08f
    drawOval(color, Offset(x - w / 2, y - h / 2), Size(w, h))
    rotate(-35f, pivot = Offset(x, y)) {
        drawOval(paper, Offset(x - sp * 0.42f, y - sp * 0.27f), Size(sp * 0.84f, sp * 0.54f))
    }
}
