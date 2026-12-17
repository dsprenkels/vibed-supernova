package nl.as8.vibed.supernova.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.as8.vibed.supernova.core.Letter
import nl.as8.vibed.supernova.core.Pitch

/** Colours for keys after an answer. */
object KeyMark {
    val right = Nova.teal
    val wrong = Nova.red
    /** A right key you didn't play (part of a chord). */
    val missed = Nova.teal.copy(alpha = 0.4f)
    val hint = Nova.gold
}

private class KeyLayout(val low: Pitch, val count: Int, val keyW: Float, val height: Float, val blackKeys: Boolean = true) {
    val blackW = keyW * 0.56f
    val blackH = height * 0.56f
    fun white(i: Int) = Pitch(low.diatonic + i)
    /** Black key to the right of white key i (C, D, F, G, A have one), as a MIDI number. */
    fun blackRightOf(i: Int): Int? {
        if (i >= count - 1) return null
        val l = white(i).letter
        return if (l == Letter.E || l == Letter.B) null else white(i).midi + 1
    }
    fun blackRect(i: Int) = Rect(Offset((i + 1) * keyW - blackW / 2, 0f), Size(blackW, blackH))
    fun hit(o: Offset): Int? {
        // With only white-key answers, a tap on a black key counts for the white key under
        // the finger, so a slightly-off tap isn't a mistake.
        // With black keys in play, their touch area is wider than they look (but never
        // wider than the gap to the next black key), so a thin key is easy to hit.
        if (blackKeys && o.y < blackH * 1.08f) {
            for (i in 0 until count) {
                val b = blackRightOf(i) ?: continue
                val c = (i + 1) * keyW
                if (o.x > c - keyW * 0.42f && o.x < c + keyW * 0.42f) return b
            }
        }
        val i = (o.x / keyW).toInt()
        return if (i in 0 until count) white(i).midi else null
    }
}

/**
 * An on-screen piano from [low] to [high] (both white keys), always fitting the width it
 * gets: it never scrolls. Tapping a key calls [onKey] with its MIDI number.
 */
@Composable
fun Piano(
    low: Pitch,
    high: Pitch,
    modifier: Modifier = Modifier,
    labels: Boolean = false,
    marks: Map<Int, Color> = emptyMap(),
    enabled: Boolean = true,
    /** Tappable black keys. Off while every answer is a white key. */
    blackKeys: Boolean = false,
    /** Names to write on black keys, such as "F♯", by MIDI number. */
    blackNames: Map<Int, String> = emptyMap(),
    onKey: (Int) -> Unit = {},
) {
    val count = high.diatonic - low.diatonic + 1
    val measurer = rememberTextMeasurer()
    var pressed by remember { mutableStateOf<Int?>(null) }
    Canvas(
        modifier
            .fillMaxHeight()
            .pointerInput(low, high, enabled, blackKeys) {
                val layout = KeyLayout(low, count, size.width.toFloat() / count, size.height.toFloat(), blackKeys)
                // The key under the finger lights up and follows it when you slide; the key
                // where you lift your finger is the one that counts.
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (!enabled) return@awaitEachGesture
                    pressed = layout.hit(down.position)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val key = layout.hit(change.position)
                            pressed = null
                            key?.let(onKey)
                            break
                        }
                        pressed = layout.hit(change.position)
                        change.consume()
                    }
                    pressed = null
                }
            },
    ) {
        val layout = KeyLayout(low, count, size.width / count, size.height)
        drawKeys(layout, labels, marks, pressed, measurer, blackNames)
    }
}

private fun DrawScope.drawKeys(k: KeyLayout, labels: Boolean, marks: Map<Int, Color>, pressed: Int?, measurer: TextMeasurer, blackNames: Map<Int, String>) {
    val gap = maxOf(1.5f, k.keyW * 0.05f)
    val r = k.keyW * 0.16f
    val lip = minOf(k.height * 0.05f, 10.dp.toPx())
    // Felt strip above the keys.
    drawRect(Nova.pinkDark, Offset.Zero, Size(size.width, 3.dp.toPx()))
    for (i in 0 until k.count) {
        val p = k.white(i)
        val x = i * k.keyW + gap / 2
        val w = k.keyW - gap
        val mark = marks[p.midi]
        val down = pressed == p.midi
        val face = mark ?: if (down) Color(0xFFE6E0F5) else Color.White
        val sink = if (down) lip * 0.6f else 0f
        val bottom = Path().apply {
            addRoundRect(RoundRect(Rect(Offset(x, 0f), Size(w, k.height)), CornerRadius.Zero, CornerRadius.Zero, CornerRadius(r), CornerRadius(r)))
        }
        drawPath(bottom, if (mark != null) mark.darken() else Color(0xFFC9C0DD))
        val top = Path().apply {
            addRoundRect(RoundRect(Rect(Offset(x, 0f), Size(w, k.height - lip + sink)), CornerRadius.Zero, CornerRadius.Zero, CornerRadius(r), CornerRadius(r)))
        }
        drawPath(top, face)
        if (labels || p.letter == Letter.C) {
            val labelColor = if (mark != null) Color.White else Nova.inkSoft
            val baseY = k.height - lip + sink - k.keyW * 0.2f
            // C keys always show their octave, so you know where you are on a long keyboard.
            if (labels || p.letter == Letter.C) {
                val text = if (p.letter == Letter.C) "C${p.octave}" else p.letter.name
                val fs = if (p.letter == Letter.C) k.keyW * 0.36f else k.keyW * 0.46f
                val layout = measurer.measure(text, TextStyle(color = if (p.letter == Letter.C && mark == null) Nova.violet else labelColor, fontSize = (fs / density).sp, fontWeight = FontWeight.Black))
                drawText(layout, topLeft = Offset(x + (w - layout.size.width) / 2, baseY - layout.size.height))
            }
            if (p.midi == 60) {
                // Middle C always has a small orange dot, like a sticker on a real piano.
                val dotY = baseY - k.keyW * 0.75f
                drawCircle(Nova.orange, k.keyW * 0.11f, Offset(x + w / 2, dotY))
            }
        }
    }
    for (i in 0 until k.count) {
        val midi = k.blackRightOf(i) ?: continue
        val rect = k.blackRect(i)
        val mark = marks[midi]
        val down = pressed == midi
        val br = CornerRadius(k.blackW * 0.18f)
        val body = Path().apply {
            addRoundRect(RoundRect(rect, CornerRadius.Zero, CornerRadius.Zero, br, br))
        }
        drawPath(body, mark?.darken() ?: Color(0xFF0D0A16))
        val inset = k.blackW * 0.12f
        val faceRect = Rect(Offset(rect.left + inset, 0f), Size(rect.width - 2 * inset, rect.height - inset * (if (down) 1.2f else 2.2f)))
        val face = Path().apply { addRoundRect(RoundRect(faceRect, CornerRadius.Zero, CornerRadius.Zero, br, br)) }
        drawPath(face, if (mark != null) Brush.verticalGradient(listOf(mark, mark.darken())) else Brush.verticalGradient(listOf(Color(0xFF3A3450), Color(0xFF1C1828))))
        drawPath(face, Color.White.copy(alpha = 0.08f), style = Stroke(1f))
        blackNames[midi]?.let { name ->
            val layout = measurer.measure(name, TextStyle(color = Color.White, fontSize = (k.blackW * 0.5f / density).sp, fontWeight = FontWeight.Black))
            drawText(layout, topLeft = Offset(rect.left + (rect.width - layout.size.width) / 2, faceRect.bottom - layout.size.height - k.blackW * 0.15f))
        }
    }
}

private fun Color.darken(f: Float = 0.75f) = Color(red * f, green * f, blue * f, alpha)

/**
 * The piano for a lesson, with a thin map of the whole keyboard above it. The window
 * slides sideways (briefly) only when it changes, which happens when the clef changes.
 */
@Composable
fun LessonKeyboard(
    low: Pitch,
    high: Pitch,
    modifier: Modifier = Modifier,
    labels: Boolean = false,
    marks: Map<Int, Color> = emptyMap(),
    enabled: Boolean = true,
    blackKeys: Boolean = false,
    blackNames: Map<Int, String> = emptyMap(),
    onKey: (Int) -> Unit = {},
) {
    androidx.compose.foundation.layout.Column(modifier) {
        KeyboardMap(low, high, Modifier.fillMaxWidth().height(16.dp).padding(horizontal = 10.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
        androidx.compose.animation.AnimatedContent(
            targetState = low.diatonic to high.diatonic,
            transitionSpec = {
                val dir = if (targetState.first > initialState.first) 1 else -1
                (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(280)) { it * dir } togetherWith
                    androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(280)) { -it * dir })
            },
            modifier = Modifier.fillMaxWidth().weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)),
            label = "keyboard",
        ) { (lo, hi) ->
            Piano(
                Pitch(lo), Pitch(hi), Modifier.fillMaxWidth().fillMaxHeight(),
                labels = labels, marks = marks, enabled = enabled, blackKeys = blackKeys, blackNames = blackNames, onKey = onKey,
            )
        }
    }
}

/** The whole range the app uses (C1 to C7) as a thin strip, with the visible keys highlighted. */
@Composable
fun KeyboardMap(low: Pitch, high: Pitch, modifier: Modifier = Modifier) {
    val first = Pitch.parse("C1").diatonic
    val last = Pitch.parse("C7").diatonic
    val lo by androidx.compose.animation.core.animateFloatAsState(low.diatonic.toFloat(), androidx.compose.animation.core.tween(280), label = "mapLo")
    val hi by androidx.compose.animation.core.animateFloatAsState(high.diatonic.toFloat(), androidx.compose.animation.core.tween(280), label = "mapHi")
    Canvas(modifier) {
        val n = last - first + 1
        val w = size.width / n
        val r = CornerRadius(3.dp.toPx())
        drawRoundRect(Color.White.copy(alpha = 0.16f), Offset.Zero, size, r)
        for (i in 1 until n) {
            val x = i * w
            drawLine(Nova.space.copy(alpha = 0.7f), Offset(x, 0f), Offset(x, size.height), 1f)
            val l = Pitch(first + i - 1).letter
            if (l != Letter.E && l != Letter.B) {
                drawRect(Nova.space.copy(alpha = 0.55f), Offset(x - w * 0.3f, 0f), Size(w * 0.6f, size.height * 0.55f))
            }
        }
        // Visible window
        val x0 = (lo - first) * w
        val x1 = (hi - first + 1) * w
        drawRoundRect(Nova.gold.copy(alpha = 0.35f), Offset(x0, 0f), Size(x1 - x0, size.height), r)
        drawRoundRect(Nova.gold, Offset(x0, 0f), Size(x1 - x0, size.height), r, style = Stroke(2.dp.toPx()))
        // Middle C
        val mc = (Pitch.parse("C4").diatonic - first + 0.5f) * w
        drawCircle(Nova.orange, 2.5.dp.toPx(), Offset(mc, size.height * 0.78f))
    }
}
