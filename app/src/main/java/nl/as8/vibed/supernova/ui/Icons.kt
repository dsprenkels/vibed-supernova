package nl.as8.vibed.supernova.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Small game icons, drawn by hand so they look the same on every phone (no emoji font needed). */
enum class Icon { HEART, FLAME, BOLT, STAR, LOCK, CLOSE, GEAR, CLOCK, CHECK, TARGET, NOTE, PLAY, TROPHY, BELL }

@Composable
fun GameIcon(icon: Icon, modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color? = null) {
    Canvas(modifier.size(size)) {
        // Everything is drawn on a 24 x 24 grid.
        scale(this.size.width / 24f, this.size.height / 24f, pivot = Offset.Zero) { drawIcon(icon, tint) }
    }
}

private fun star(cx: Float, cy: Float, r: Float, inner: Float, points: Int = 5): Path = Path().apply {
    for (i in 0 until points * 2) {
        val rr = if (i % 2 == 0) r else inner
        val a = -PI / 2 + i * PI / points
        val x = cx + (rr * cos(a)).toFloat()
        val y = cy + (rr * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun DrawScope.drawIcon(icon: Icon, tint: Color?) {
    when (icon) {
        Icon.HEART -> {
            val p = Path().apply {
                moveTo(12f, 21f)
                cubicTo(4f, 15.5f, 1.5f, 11.5f, 2.2f, 7.6f)
                cubicTo(2.9f, 3.8f, 8.6f, 2.4f, 12f, 6.6f)
                cubicTo(15.4f, 2.4f, 21.1f, 3.8f, 21.8f, 7.6f)
                cubicTo(22.5f, 11.5f, 20f, 15.5f, 12f, 21f)
                close()
            }
            drawPath(p, tint ?: Nova.red)
            if (tint == null) drawOval(Color.White.copy(alpha = 0.55f), Offset(5.2f, 6.4f), Size(3.4f, 2.4f))
        }
        Icon.FLAME -> {
            val outer = Path().apply {
                moveTo(12f, 22f)
                cubicTo(6.5f, 22f, 4f, 18.2f, 4.4f, 14.4f)
                cubicTo(4.8f, 10.6f, 8f, 9f, 8.6f, 5.4f)
                cubicTo(11.4f, 7f, 12.2f, 9.6f, 11.8f, 11.4f)
                cubicTo(13.6f, 10.2f, 14.4f, 7.2f, 13.8f, 2f)
                cubicTo(18.4f, 5f, 20f, 9.8f, 19.6f, 14.2f)
                cubicTo(19.3f, 18.6f, 16.6f, 22f, 12f, 22f)
                close()
            }
            drawPath(outer, tint ?: Nova.orange)
            if (tint == null) {
                val inner = Path().apply {
                    moveTo(12f, 21f)
                    cubicTo(9.4f, 21f, 8.2f, 19.2f, 8.6f, 17f)
                    cubicTo(9f, 15f, 10.8f, 14.4f, 11.2f, 12.6f)
                    cubicTo(13.6f, 13.8f, 15.8f, 16f, 15.4f, 18.2f)
                    cubicTo(15.1f, 19.9f, 13.8f, 21f, 12f, 21f)
                    close()
                }
                drawPath(inner, Nova.gold)
            }
        }
        Icon.BOLT -> {
            val p = Path().apply {
                moveTo(13.5f, 1.5f); lineTo(4.5f, 13.5f); lineTo(11f, 13.5f); lineTo(9.5f, 22.5f)
                lineTo(19.5f, 9.5f); lineTo(12.6f, 9.5f); close()
            }
            drawPath(p, tint ?: Nova.gold)
        }
        Icon.STAR -> drawPath(star(12f, 12.8f, 11f, 4.8f), tint ?: Nova.gold)
        Icon.LOCK -> {
            val c = tint ?: Nova.textDim
            drawArc(c, 180f, 180f, false, Offset(7f, 3.5f), Size(10f, 11f), style = Stroke(2.6f))
            drawLine(c, Offset(7f, 9f), Offset(7f, 11f), 2.6f)
            drawLine(c, Offset(17f, 9f), Offset(17f, 11f), 2.6f)
            drawRoundRect(c, Offset(4.5f, 10.5f), Size(15f, 11f), androidx.compose.ui.geometry.CornerRadius(2.5f))
        }
        Icon.CLOSE -> {
            val c = tint ?: Nova.textDim
            drawLine(c, Offset(5f, 5f), Offset(19f, 19f), 3f, StrokeCap.Round)
            drawLine(c, Offset(19f, 5f), Offset(5f, 19f), 3f, StrokeCap.Round)
        }
        Icon.GEAR -> {
            val c = tint ?: Nova.textDim
            for (i in 0 until 8) {
                val a = i * PI / 4
                drawLine(c, Offset(12f + 6f * cos(a).toFloat(), 12f + 6f * sin(a).toFloat()), Offset(12f + 10f * cos(a).toFloat(), 12f + 10f * sin(a).toFloat()), 3.6f, StrokeCap.Round)
            }
            drawCircle(c, 7f, Offset(12f, 12f))
            drawCircle(Nova.panel, 3f, Offset(12f, 12f))
        }
        Icon.CLOCK -> {
            val c = tint ?: Nova.violet
            drawCircle(c, 10f, Offset(12f, 12f))
            drawLine(Color.White, Offset(12f, 12f), Offset(12f, 6f), 2.4f, StrokeCap.Round)
            drawLine(Color.White, Offset(12f, 12f), Offset(16f, 14f), 2.4f, StrokeCap.Round)
        }
        Icon.CHECK -> {
            val p = Path().apply { moveTo(4f, 12.5f); lineTo(9.5f, 18f); lineTo(20f, 6.5f) }
            drawPath(p, tint ?: Nova.teal, style = Stroke(3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Icon.TARGET -> {
            val c = tint ?: Nova.teal
            drawCircle(c, 10f, Offset(12f, 12f))
            drawCircle(Color.White, 6.6f, Offset(12f, 12f))
            drawCircle(c, 3.6f, Offset(12f, 12f))
        }
        Icon.NOTE -> {
            val c = tint ?: Nova.text
            drawLine(c, Offset(15.5f, 3f), Offset(15.5f, 17f), 2.4f, StrokeCap.Round)
            drawLine(c, Offset(15.5f, 3f), Offset(20f, 6f), 2.4f, StrokeCap.Round)
            drawOval(c, Offset(7f, 14f), Size(9.5f, 7f))
        }
        Icon.PLAY -> {
            val p = Path().apply { moveTo(7f, 4f); lineTo(20f, 12f); lineTo(7f, 20f); close() }
            drawPath(p, tint ?: Color.White, style = Stroke(1.5f, join = StrokeJoin.Round))
            drawPath(p, tint ?: Color.White)
        }
        Icon.TROPHY -> {
            val c = tint ?: Nova.gold
            val cup = Path().apply {
                moveTo(6f, 3f); lineTo(18f, 3f); lineTo(18f, 8f)
                cubicTo(18f, 12f, 15f, 14.5f, 12f, 14.5f); cubicTo(9f, 14.5f, 6f, 12f, 6f, 8f); close()
            }
            drawPath(cup, c)
            drawArc(c, 90f, 180f, false, Offset(2.5f, 4.5f), Size(6f, 6f), style = Stroke(2f))
            drawArc(c, 270f, 180f, false, Offset(15.5f, 4.5f), Size(6f, 6f), style = Stroke(2f))
            drawRect(c, Offset(10.8f, 14f), Size(2.4f, 4f))
            drawRoundRect(c, Offset(7f, 18f), Size(10f, 3f), androidx.compose.ui.geometry.CornerRadius(1f))
        }
        Icon.BELL -> {
            val c = tint ?: Nova.gold
            val p = Path().apply {
                moveTo(12f, 3f); cubicTo(7.5f, 3f, 6f, 6.5f, 6f, 10f); lineTo(6f, 15f); lineTo(4f, 18f)
                lineTo(20f, 18f); lineTo(18f, 15f); lineTo(18f, 10f); cubicTo(18f, 6.5f, 16.5f, 3f, 12f, 3f); close()
            }
            drawPath(p, c)
            drawCircle(c, 2.2f, Offset(12f, 20f))
        }
    }
}
