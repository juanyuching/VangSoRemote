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

@Composable
fun OutputScreen(vm: DspViewModel) {
    val state by vm.state.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        state.outputs.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEachIndexed { colIdx, out ->
                    val idx = rowIdx * 2 + colIdx
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardDark),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(out.name, fontWeight = FontWeight.Bold, color = AccentBlue)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = out.invertPhase,
                                        onClick = { vm.updateOutput(idx) { it.copy(invertPhase = !it.invertPhase) } },
                                        label = { Text(if (out.invertPhase) "180°" else "0°", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = out.muted,
                                        onClick = { vm.updateOutput(idx) { it.copy(muted = !it.muted) } },
                                        label = { Text(if (out.muted) "MUTE" else "ON", fontSize = 11.sp) }
                                    )
                                }
                            }
                            val meters = out.delayMs * 0.343f
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Delay", fontSize = 12.sp, color = TextMuted)
                                Text(String.format("%.1f ms (%.2f m)", out.delayMs, meters), fontSize = 12.sp)
                            }
                            Slider(
                                value = out.delayMs,
                                onValueChange = { v -> vm.updateOutput(idx) { it.copy(delayMs = v) } },
                                valueRange = 0f..50f
                            )
                        }
                    }
                }
            }
        }
    }
}
