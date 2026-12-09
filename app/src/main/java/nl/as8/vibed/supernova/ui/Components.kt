package nl.as8.vibed.supernova.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A chunky game button with a darker "lip" underneath that it sinks into when pressed. */
@Composable
fun ChunkyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Nova.orange,
    lip: Color = Nova.orangeDark,
    textColor: Color = Color.White,
    enabled: Boolean = true,
    height: Dp = 54.dp,
    icon: Icon? = null,
    caps: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth = 5.dp
    val sink = if (pressed && enabled) depth - 1.dp else 0.dp
    val face = if (enabled) color else Nova.panelHi
    val under = if (enabled) lip else Nova.panelLo
    Box(
        modifier
            .height(height + depth)
            .clickable(source, indication = null, enabled = enabled, onClick = onClick),
    ) {
        Box(
            Modifier.fillMaxWidth().height(height).offset(y = depth)
                .clip(RoundedCornerShape(16.dp)).background(under)
        )
        Row(
            Modifier.fillMaxWidth().height(height).offset(y = sink)
                .clip(RoundedCornerShape(16.dp)).background(face),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                GameIcon(icon, size = 20.dp, tint = if (enabled) textColor else Nova.textDim)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                if (caps) text.uppercase() else text, color = if (enabled) textColor else Nova.textDim,
                fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, letterSpacing = 1.2.sp,
            )
        }
    }
}

/** A rounded panel in the space theme. */
@Composable
fun Panel(modifier: Modifier = Modifier, color: Color = Nova.panel, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .border(2.dp, Nova.outline.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        content = content,
    )
}

/** Icon + number, like the streak and hearts counters at the top. */
@Composable
fun StatPill(icon: Icon, value: String, color: Color, modifier: Modifier = Modifier, dim: Boolean = false) {
    Row(modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        GameIcon(icon, size = 26.dp, tint = if (dim) Nova.outline else null)
        Spacer(Modifier.width(5.dp))
        Text(value, color = if (dim) Nova.textDim else color, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
    }
}

/** A rounded progress bar with a shine on top. */
@Composable
fun GameProgress(
    fraction: Float,
    modifier: Modifier = Modifier,
    brush: Brush = Brush.horizontalGradient(listOf(Nova.gold, Nova.orange)),
    height: Dp = 16.dp,
    track: Color = Nova.panelLo,
) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(400), label = "progress")
    Box(modifier.height(height).clip(RoundedCornerShape(height / 2)).background(track)) {
        if (f > 0f) {
            Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(height / 2)).background(brush)) {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = height / 2).height(height / 4).offset(y = height / 5)
                        .clip(RoundedCornerShape(height / 8)).background(Color.White.copy(alpha = 0.35f))
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, color = Nova.textDim, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = 1.5.sp)
}

/** A big stat tile on the results screen. */
@Composable
fun StatTile(label: String, value: String, icon: Icon, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).border(2.5.dp, color, RoundedCornerShape(18.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            label.uppercase(), Modifier.fillMaxWidth().background(color).padding(vertical = 5.dp),
            color = Nova.spaceDeep, fontWeight = FontWeight.Black, fontSize = 11.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center,
        )
        Row(Modifier.padding(vertical = 12.dp, horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GameIcon(icon, size = 22.dp)
            Spacer(Modifier.width(6.dp))
            Text(value, color = color, fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
    }
}

@Composable
fun RowScope.Grow() = Spacer(Modifier.weight(1f))
