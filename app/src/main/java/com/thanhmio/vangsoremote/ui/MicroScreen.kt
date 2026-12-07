package com.thanhmio.vangsoremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.DspViewModel
import kotlin.math.roundToInt

@Composable
fun MicroScreen(vm: DspViewModel) {
    val state by vm.state.collectAsState()
    val mic = state.micProc

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Feedback + HPF Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Chống hú (FBE)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (0..state.feedbackMaxLevel).forEach { lvl ->
                            FilterChip(
                                selected = mic.feedbackLevel == lvl,
                                onClick = { vm.updateMicProc { it.copy(feedbackLevel = lvl) } },
                                label = { Text(if (lvl == 0) "Tắt" else "Mức $lvl", fontSize = 12.sp) }
                            )
                        }
                    }
                }

                StepSliderRow(
                    label = "Lọc cắt trầm micro (HPF)",
                    valueText = "${mic.hpfHz} Hz",
                    value = mic.hpfHz.toFloat(),
                    range = 20f..300f,
                    onStep = { d -> vm.updateMicProc { it.copy(hpfHz = (it.hpfHz + d).coerceIn(20, 300)) } },
                    onValueChange = { v -> vm.updateMicProc { it.copy(hpfHz = v.roundToInt()) } }
                )
            }
        }

        // Compressor Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Nén tín hiệu (Compressor)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AccentAmber)

                StepSliderRow(
                    label = "Ngưỡng nén (Threshold)",
                    valueText = "${mic.compThresholdDbu} dBu",
                    value = mic.compThresholdDbu.toFloat(),
                    range = -30f..10f,
                    onStep = { d -> vm.updateMicProc { it.copy(compThresholdDbu = (it.compThresholdDbu + d).coerceIn(-30, 10)) } },
                    onValueChange = { v -> vm.updateMicProc { it.copy(compThresholdDbu = v.roundToInt()) } }
                )

                StepSliderRow(
                    label = "Tỷ lệ nén (Ratio)",
                    valueText = String.format("%.1f : 1", mic.compRatio),
                    value = mic.compRatio,
                    range = 1.0f..10.0f,
                    onStep = { d -> vm.updateMicProc { it.copy(compRatio = (it.compRatio + d * 0.5f).coerceIn(1f, 10f)) } },
                    onValueChange = { v -> vm.updateMicProc { it.copy(compRatio = (v * 2f).roundToInt() / 2f) } }
                )
            }
        }
    }
}

@Composable
private fun StepSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onStep: (Int) -> Unit,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, color = TextMuted)
            Text(valueText, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onStep(-1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) { Text("-") }
            Slider(value = value, onValueChange = onValueChange, valueRange = range, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { onStep(1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) { Text("+") }
        }
    }
}
