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
import nl.as8.vibed.supernova.core.NoteCard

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
                    val x = g.right - layout.size.width - g.sp * 0.25f
                    drawRoundRect(Color.White, Offset(x - g.sp * 0.18f, y - layout.size.height / 2f), Size(layout.size.width + g.sp * 0.36f, layout.size.height.toFloat()), androidx.compose.ui.geometry.CornerRadius(g.sp * 0.3f))
                    drawText(layout, topLeft = Offset(x, y - layout.size.height / 2f))
                }
            }
            if (ghost != null) drawNote(g, ghost, g.noteX + g.sp * 2.8f, Nova.red.copy(alpha = 0.45f))
            if (card != null) {
                val color = when (look) {
                    NoteLook.PLAIN -> Nova.ink
                    NoteLook.RIGHT -> Nova.tealDark
                    NoteLook.WRONG -> Nova.ink
                }
                if (look == NoteLook.RIGHT) {
                    drawCircle(Nova.teal.copy(alpha = 0.22f), g.sp * 1.6f, Offset(g.noteX, g.y(card.clef, card.position)))
                }
                drawNote(g, card, g.noteX, color)
                if (noteLabel != null) {
                    val style = TextStyle(color = if (look == NoteLook.RIGHT) Nova.tealDark else Nova.pinkDark, fontSize = (g.sp * 0.95f / density).sp, fontWeight = FontWeight.Black)
                    val layout = measurer.measure(noteLabel, style)
                    val y = g.y(card.clef, card.position)
                    drawText(layout, topLeft = Offset(g.noteX - g.sp * 1.1f - layout.size.width, y - layout.size.height / 2f))
                }
            }
        }
    }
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
    val sp = minOf(height / 21.5f, width / 13f)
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

private fun DrawScope.drawNote(g: StaffGeometry, card: NoteCard, x: Float, color: Color) {
    val y = g.y(card.clef, card.position)
    val line = maxOf(1.2f, g.sp * 0.1f)
    for (lp in card.ledgerLines) {
        val ly = g.y(card.clef, lp)
        drawLine(color, Offset(x - g.sp * 1.35f, ly), Offset(x + g.sp * 1.35f, ly), line * 1.3f)
    }
    // A whole note: a wide oval with a slanted hole.
    val w = g.sp * 1.75f
    val h = g.sp * 1.08f
    drawOval(color, Offset(x - w / 2, y - h / 2), Size(w, h))
    rotate(-35f, pivot = Offset(x, y)) {
        drawOval(Nova.paper, Offset(x - g.sp * 0.42f, y - g.sp * 0.27f), Size(g.sp * 0.84f, g.sp * 0.54f))
    }
}
