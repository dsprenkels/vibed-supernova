package nl.as8.vibed.supernova.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Length of the whole celebration, in seconds. It plays once, then everything stands still. */
const val CELEBRATION_SECONDS = 3.2f

/**
 * Seconds since the results screen opened, from 0 to [CELEBRATION_SECONDS]. Every part of
 * the celebration (burst, confetti, counting XP, tiles popping in) reads this one clock.
 */
@Composable
fun rememberCelebrationClock(play: Boolean): State<Float> {
    val t = remember { Animatable(if (play) 0f else CELEBRATION_SECONDS) }
    LaunchedEffect(play) {
        if (play) t.animateTo(CELEBRATION_SECONDS, tween((CELEBRATION_SECONDS * 1000).toInt(), easing = LinearEasing))
    }
    return t.asState()
}

/** 0 → 1 between [start] and [start] + [duration] seconds, with an ease-out. */
fun phase(t: Float, start: Float, duration: Float): Float {
    val x = ((t - start) / duration).coerceIn(0f, 1f)
    return 1f - (1f - x).pow(3)
}

/** Like [phase], but overshoots a little before settling, for things that "pop". */
fun pop(t: Float, start: Float, duration: Float = 0.45f): Float {
    val x = ((t - start) / duration).coerceIn(0f, 1f)
    val c1 = 1.9f
    val c3 = c1 + 1f
    return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2)
}

private data class Bit(val angle: Double, val speed: Float, val size: Float, val spin: Float, val color: Color, val delay: Float, val round: Boolean)

private val CONFETTI_COLORS = listOf(Nova.gold, Nova.orange, Nova.pink, Nova.teal, Nova.sky, Nova.violet, Color.White)

/**
 * The supernova: a flash, two shock rings and a burst of star confetti that flies out from
 * [origin] (a fraction of the screen), falls under gravity and fades away.
 */
@Composable
fun SupernovaBurst(clock: State<Float>, origin: Offset, modifier: Modifier = Modifier) {
    val bits = remember {
        val r = Random(42)
        List(90) {
            Bit(
                angle = r.nextDouble() * 2 * PI,
                speed = 0.35f + r.nextFloat() * 0.75f,
                size = 4f + r.nextFloat() * 6f,
                spin = (r.nextFloat() - 0.5f) * 900f,
                color = CONFETTI_COLORS[r.nextInt(CONFETTI_COLORS.size)],
                delay = if (it < 60) 0.05f else 0.45f + r.nextFloat() * 0.25f, // a second, smaller wave
                round = r.nextInt(3) == 0,
            )
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = clock.value // read while drawing, so only the canvas redraws each frame
        val c = Offset(size.width * origin.x, size.height * origin.y)
        val unit = size.width
        // Flash
        val flash = 1f - phase(t, 0f, 0.5f)
        if (flash > 0f) drawCircle(Color.White.copy(alpha = 0.55f * flash), unit * 0.18f * (1.5f - flash), c)
        // Shock rings
        for ((k, start) in listOf(0.02f, 0.22f).withIndex()) {
            val p = phase(t, start, 0.9f)
            if (p in 0.001f..0.999f) {
                drawCircle(
                    (if (k == 0) Nova.gold else Nova.pink).copy(alpha = 0.7f * (1f - p)),
                    radius = unit * (0.1f + 0.75f * p), center = c, style = Stroke(width = (10f - 8f * p) * density),
                )
            }
        }
        // Confetti
        for (b in bits) {
            val life = t - b.delay
            if (life <= 0f) continue
            val fade = 1f - phase(life, 1.7f, 0.8f)
            if (fade <= 0f) continue
            val drag = (1f - exp(-2.2f * life)) / 2.2f // distance with air drag
            val dist = b.speed * unit * 0.9f * drag
            val fall = 0.11f * unit * life * life // gravity
            val p = Offset(c.x + (cos(b.angle) * dist).toFloat(), c.y + (sin(b.angle) * dist).toFloat() + fall)
            val s = b.size * density
            if (b.round) {
                drawCircle(b.color.copy(alpha = fade), s * 0.5f, p)
            } else {
                rotate(b.spin * life, p) {
                    drawRect(b.color.copy(alpha = fade), Offset(p.x - s / 2, p.y - s / 4), Size(s, s / 2))
                }
            }
        }
    }
}
