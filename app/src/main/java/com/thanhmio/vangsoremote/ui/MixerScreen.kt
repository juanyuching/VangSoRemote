package com.thanhmio.vangsoremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.DspViewModel
import kotlin.math.roundToInt

@Composable
fun MixerScreen(vm: DspViewModel) {
    val state by vm.state.collectAsState()
    var showSaveDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${state.modelName} — Mode M${state.activeMode}", fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showSaveDialog = true }) {
                        Text("Lưu M${state.activeMode}", color = AccentAmber)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..state.modeCount).forEach { m ->
                        val active = state.activeMode == m
                        Button(
                            onClick = { vm.recallMode(m) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) AccentBlue else SurfaceDark
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("M$m", color = if (active) BgDark else TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Kéo núm hoặc chạm trên/dưới núm để tăng/giảm từng nấc",
                    fontSize = 11.sp,
                    color = TextMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    VerticalFaderColumn(
                        label = "NHẠC",
                        value = state.musicVol,
                        maxVal = state.maxVolume,
                        muted = state.musicMute,
                        accent = AccentBlue,
                        onValueChange = { vm.setMusicVol(it) },
                        onToggleMute = { vm.toggleMusicMute() }
                    )
                    VerticalFaderColumn(
                        label = "MICRO",
                        value = state.micVol,
                        maxVal = state.maxVolume,
                        muted = state.micMute,
                        accent = AccentGreen,
                        onValueChange = { vm.setMicVol(it) },
                        onToggleMute = { vm.toggleMicMute() }
                    )
                    VerticalFaderColumn(
                        label = "VANG",
                        value = state.effectVol,
                        maxVal = state.maxVolume,
                        muted = state.effectMute,
                        accent = AccentAmber,
                        onValueChange = { vm.setEffectVol(it) },
                        onToggleMute = { vm.toggleEffectMute() }
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Chống hú Micro (Feedback)", fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..state.feedbackMaxLevel).forEach { lvl ->
                        val active = state.feedbackLevel == lvl
                        Button(
                            onClick = { vm.setFeedbackLevel(lvl) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) AccentRed else SurfaceDark
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(if (lvl == 0) "Tắt" else "F$lvl", fontSize = 12.sp, color = TextPrimary)
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Lưu cấu hình vào M${state.activeMode}?") },
            text = { Text("Ghi đè toàn bộ thông số đang chạy vào Mode M${state.activeMode} trên vang số.") },
            confirmButton = {
                Button(onClick = {
                    vm.saveMode(state.activeMode)
                    showSaveDialog = false
                }) { Text("Lưu ngay") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun VerticalFaderColumn(
    label: String,
    value: Int,
    maxVal: Int,
    muted: Boolean,
    accent: Color,
    onValueChange: (Int) -> Unit,
    onToggleMute: () -> Unit
) {
    val currentVal by rememberUpdatedState(value)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.width(92.dp)
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextMuted)
        Text(
            text = if (muted) "MUTE" else "$value",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = if (muted) AccentRed else accent
        )

        Canvas(
            modifier = Modifier
                .width(56.dp)
                .height(220.dp)
                .pointerInput(maxVal) {
                    detectTapGestures { offset ->
                        val thumbY = size.height * (1f - currentVal.toFloat() / maxVal)
                        if (offset.y < thumbY - 12f) onValueChange(currentVal + 1)
                        else if (offset.y > thumbY + 12f) onValueChange(currentVal - 1)
                    }
                }
                .pointerInput(maxVal) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val frac = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                        onValueChange((frac * maxVal).roundToInt())
                    }
                }
        ) {
            val trackW = 10f
            val cx = size.width / 2f
            val frac = (value.toFloat() / maxVal).coerceIn(0f, 1f)
            val thumbY = size.height * (1f - frac)

            drawRoundRect(
                color = SurfaceDark,
                topLeft = Offset(cx - trackW / 2f, 0f),
                size = Size(trackW, size.height),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = if (muted) AccentRed.copy(alpha = 0.4f) else accent,
                topLeft = Offset(cx - trackW / 2f, thumbY),
                size = Size(trackW, size.height - thumbY),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = Color(0xFFE2E8F0),
                topLeft = Offset(cx - 22f, (thumbY - 14f).coerceIn(0f, size.height - 28f)),
                size = Size(44f, 28f),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }

        FilledTonalButton(
            onClick = onToggleMute,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = if (muted) AccentRed else SurfaceDark
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(if (muted) "Bật" else "Mute", fontSize = 11.sp)
        }
    }
}
