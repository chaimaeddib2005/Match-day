package com.matchday.ui
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Football palette: pitch greens, chalk, floodlight yellow, card red. */
object Pitch {
    val Deep = Color(0xFF0B3D2E)
    val Turf = Color(0xFF1F7A4D)
    val Chalk = Color(0xFFF5F6F0)
    val Yellow = Color(0xFFF2C230)
    val Red = Color(0xFFD64541)
    val Ink = Color(0xFF14201A)
    val Muted = Color(0xFF5D6B63)
    val Mint = Color(0xFFD5EBDD)
    val Line = Color(0x40FFFFFF)
    val Gold = Color(0xFFD4A017)
}

private val scheme = lightColorScheme(
    primary = Pitch.Turf, onPrimary = Color.White,
    primaryContainer = Pitch.Mint, onPrimaryContainer = Pitch.Deep,
    secondary = Pitch.Deep, onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEFB0), onSecondaryContainer = Pitch.Ink,
    background = Pitch.Chalk, onBackground = Pitch.Ink,
    surface = Pitch.Chalk, onSurface = Pitch.Ink,
    surfaceVariant = Color(0xFFE4EADF), onSurfaceVariant = Pitch.Muted,
    surfaceContainerHighest = Color.White,
    error = Pitch.Red, outline = Color(0xFFB8C4BB),
)

private val base = Typography()
private val typography = base.copy(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Black),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Bold),
)

@Composable fun MatchdayTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}

/** A pitch seen from above: mowing stripes, halfway line, centre circle and both penalty boxes. */
@Composable fun PitchBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.background(Brush.verticalGradient(listOf(Pitch.Deep, Pitch.Turf)))) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width; val h = size.height
            val pad = 10.dp.toPx(); val stroke = Stroke(width = 2.dp.toPx())
            val bands = 10
            for (i in 0 until bands step 2) drawRect(Color(0x10FFFFFF), Offset(i * w / bands, 0f), Size(w / bands, h))
            drawRect(Pitch.Line, Offset(pad, pad), Size(w - 2 * pad, h - 2 * pad), style = stroke)
            drawLine(Pitch.Line, Offset(w / 2, pad), Offset(w / 2, h - pad), strokeWidth = stroke.width)
            drawCircle(Pitch.Line, radius = h * 0.26f, center = Offset(w / 2, h / 2), style = stroke)
            val bw = w * 0.15f; val bh = h * 0.52f
            drawRect(Pitch.Line, Offset(pad, (h - bh) / 2), Size(bw, bh), style = stroke)
            drawRect(Pitch.Line, Offset(w - pad - bw, (h - bh) / 2), Size(bw, bh), style = stroke)
        }
        content()
    }
}
