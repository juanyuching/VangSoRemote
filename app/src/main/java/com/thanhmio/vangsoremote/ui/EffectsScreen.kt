package com.thanhmio.vangsoremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.DspViewModel
import kotlin.math.pow

@Composable
fun EffectsScreen(vm: DspViewModel) {
    val state by vm.state.collectAsState()
    val echo = state.echo
    val rev = state.reverb

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Echo (Tiếng vọng)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AccentBlue)

                Canvas(Modifier.fillMaxWidth().height(64.dp)) {
                    val decay = (echo.repeatPct / 100f).coerceIn(0.1f, 0.92f)
                    val spacing = (echo.delayMs / 500f).coerceIn(0.12f, 1f) * (size.width / 7f)
                    for (i in 0 until 8) {
                        val amp = decay.pow(i)
                        val barH = size.height * amp
                        val x = 16f + i * spacing
                        if (x < size.width - 12f) {
                            drawRect(
                                color = AccentBlue.copy(alpha = (0.3f + 0.7f * amp).coerceIn(0.2f, 1f)),
                                topLeft = Offset(x, size.height - barH),
                                size = Size(10f, barH)
                            )
                        }
                    }
                }

                ParamSlider("Mức Echo (Level)", echo.level, 0..100, "%") { v -> vm.updateEcho { it.copy(level = v) } }
                ParamSlider("Độ trễ (Delay)", echo.delayMs, 50..500, " ms") { v -> vm.updateEcho { it.copy(delayMs = v) } }
                ParamSlider("Số lần lặp (Repeat)", echo.repeatPct, 0..90, "%") { v -> vm.updateEcho { it.copy(repeatPct = v) } }
                ParamSlider("Pre-Delay", echo.preDelayMs, 0..100, " ms") { v -> vm.updateEcho { it.copy(preDelayMs = v) } }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Reverb (Vang phòng)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AccentAmber)
                ParamSlider("Mức Reverb (Level)", rev.level, 0..100, "%") { v -> vm.updateReverb { it.copy(level = v) } }
                ParamSlider("Thời gian vang (Time)", rev.timeMs, 500..5000, " ms") { v -> vm.updateReverb { it.copy(timeMs = v) } }
                ParamSlider("Pre-Delay", rev.preDelayMs, 0..100, " ms") { v -> vm.updateReverb { it.copy(preDelayMs = v) } }
            }
        }
    }
}

@Composable
private fun ParamSlider(label: String, value: Int, range: IntRange, unit: String, onChange: (Int) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, color = TextMuted)
            Text("$value$unit", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat()
        )
    }
}
