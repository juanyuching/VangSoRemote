package com.thanhmio.vangsoremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

val BgDark = Color(0xFF0C0E12)
val SurfaceDark = Color(0xFF141820)
val CardDark = Color(0xFF1B202B)
val AccentBlue = Color(0xFF38BDF8)
val AccentAmber = Color(0xFFF59E0B)
val AccentGreen = Color(0xFF22C55E)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF1F5F9)
val TextMuted = Color(0xFF94A3B8)

private val StudioColorScheme = darkColorScheme(
    primary = AccentBlue,
    secondary = AccentAmber,
    background = BgDark,
    surface = SurfaceDark,
    surfaceVariant = CardDark,
    onPrimary = Color.Black,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    error = AccentRed
)

@Composable
fun VangSoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = StudioColorScheme, content = content)
}

@Composable
fun StudioVerticalFader(
    label: String,
    valueText: String,
    value: Int,
    minVal: Int = 0,
    maxVal: Int = 100,
    accent: Color = AccentBlue,
    faderHeight: Dp = 170.dp,
    width: Dp = 74.dp,
    onValueChange: (Int) -> Unit
) {
    val curVal by rememberUpdatedState(value)
    val span = (maxVal - minVal).coerceAtLeast(1)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.width(width)
    ) {
        Text(valueText, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1)

        Canvas(
            modifier = Modifier
                .width(46.dp)
                .height(faderHeight)
                .pointerInput(minVal, maxVal) {
                    detectTapGestures { offset ->
                        val frac = ((curVal - minVal).toFloat() / span).coerceIn(0f, 1f)
                        val thumbY = size.height * (1f - frac)
                        if (offset.y < thumbY - 12f) onValueChange((curVal + 1).coerceIn(minVal, maxVal))
                        else if (offset.y > thumbY + 12f) onValueChange((curVal - 1).coerceIn(minVal, maxVal))
                    }
                }
                .pointerInput(minVal, maxVal) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val frac = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                        onValueChange((minVal + frac * span).roundToInt().coerceIn(minVal, maxVal))
                    }
                }
        ) {
            val cx = size.width / 2f
            val trackW = 8f
            val frac = ((value - minVal).toFloat() / span).coerceIn(0f, 1f)
            val thumbY = size.height * (1f - frac)

            // Tick marks
            for (t in 0..4) {
                val ty = size.height * (t / 4f)
                drawLine(Color(0xFF475569), Offset(cx - 18f, ty), Offset(cx - 10f, ty), 1.5f)
                drawLine(Color(0xFF475569), Offset(cx + 10f, ty), Offset(cx + 18f, ty), 1.5f)
            }
            // Rail
            drawRoundRect(
                color = SurfaceDark,
                topLeft = Offset(cx - trackW / 2f, 0f),
                size = Size(trackW, size.height),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Active fill
            drawRoundRect(
                color = accent,
                topLeft = Offset(cx - trackW / 2f, thumbY),
                size = Size(trackW, size.height - thumbY),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Thumb cap
            val capY = (thumbY - 11f).coerceIn(0f, size.height - 22f)
            drawRoundRect(
                color = Color(0xFFE2E8F0),
                topLeft = Offset(cx - 19f, capY),
                size = Size(38f, 22f),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawLine(BgDark, Offset(cx - 11f, capY + 11f), Offset(cx + 11f, capY + 11f), 2f)
        }

        Text(label, fontSize = 11.sp, color = TextMuted, maxLines = 1)
    }
}
