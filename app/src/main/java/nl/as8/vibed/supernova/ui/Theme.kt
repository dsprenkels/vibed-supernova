package nl.as8.vibed.supernova.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.random.Random

/** The Supernova palette: deep space with bright star colours. */
object Nova {
    val space = Color(0xFF1B1340)
    val spaceDeep = Color(0xFF0E0A24)
    val panel = Color(0xFF2A1F5C)
    val panelHi = Color(0xFF3A2C78)
    val panelLo = Color(0xFF1F1747)
    val outline = Color(0xFF4B3C8F)
    val text = Color(0xFFF5F0FF)
    val textDim = Color(0xFFB4A8E0)

    val orange = Color(0xFFFF8A3D)
    val orangeDark = Color(0xFFD9621A)
    val pink = Color(0xFFFF4F9A)
    val pinkDark = Color(0xFFC72B70)
    val gold = Color(0xFFFFC93C)
    val goldDark = Color(0xFFD99A0B)
    val teal = Color(0xFF2ED3A3)
    val tealDark = Color(0xFF169C76)
    val red = Color(0xFFFF5A6E)
    val redDark = Color(0xFFC9344A)
    val violet = Color(0xFF8B6CFF)
    val violetDark = Color(0xFF5E43D6)
    val sky = Color(0xFF4FC3FF)

    val paper = Color(0xFFFFF8EE)
    val ink = Color(0xFF1E1A2E)
    val inkSoft = Color(0xFF8A8299)

    val novaBrush = Brush.linearGradient(listOf(pink, orange))
}

private val typography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Bold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp),
    )
}

@Composable
fun SupernovaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Nova.orange,
            onPrimary = Color.White,
            secondary = Nova.pink,
            background = Nova.space,
            surface = Nova.panel,
            onSurface = Nova.text,
            onBackground = Nova.text,
            surfaceContainerHigh = Nova.panel,
        ),
        typography = typography,
        content = content,
    )
}

val Bold = TextStyle(fontWeight = FontWeight.Bold)

/** Deep-space background with a fixed sprinkle of stars. */
@Composable
fun SpaceBackground(modifier: Modifier = Modifier, seed: Int = 7, content: @Composable BoxScope.() -> Unit) {
    val stars = remember(seed) {
        val r = Random(seed)
        List(90) { Triple(Offset(r.nextFloat(), r.nextFloat()), r.nextFloat() * 1.6f + 0.4f, r.nextFloat() * 0.6f + 0.2f) }
    }
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Nova.space, Color(0xFF140E33), Nova.spaceDeep)))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            for ((p, r, a) in stars) {
                drawCircle(Color.White.copy(alpha = a), radius = r * density, center = Offset(p.x * size.width, p.y * size.height))
            }
            // A soft nebula glow in one corner.
            drawCircle(
                Brush.radialGradient(listOf(Nova.pink.copy(alpha = 0.18f), Color.Transparent), center = Offset(size.width * 0.9f, size.height * 0.12f), radius = size.width * 0.7f),
                radius = size.width * 0.7f, center = Offset(size.width * 0.9f, size.height * 0.12f),
            )
            drawCircle(
                Brush.radialGradient(listOf(Nova.violet.copy(alpha = 0.16f), Color.Transparent), center = Offset(size.width * 0.05f, size.height * 0.75f), radius = size.width * 0.8f),
                radius = size.width * 0.8f, center = Offset(size.width * 0.05f, size.height * 0.75f),
            )
        }
        content()
    }
}
