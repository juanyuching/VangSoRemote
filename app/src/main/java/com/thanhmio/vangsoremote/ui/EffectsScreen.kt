package com.thanhmio.vangsoremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.DspViewModel
import kotlin.math.exp
import kotlin.math.pow

@Composable
fun EffectsScreen(vm: DspViewModel) {
    val state by vm.state.collectAsState()
    var tab by remember { mutableStateOf(0) } // 0 = Echo, 1 = Reverb

    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Echo (Tiếng vọng)") })
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Reverb (Vang phòng)") })
        }

        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Left: Vertical Faders Strip
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1.35f).fillMaxHeight()
            ) {
                Row(
                    Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (tab == 0) {
                        val e = state.echo
                        StudioVerticalFader("Tổng", "${state.effectVol}", state.effectVol, 0, state.maxVolume, AccentAmber, 165.dp) { vm.setEffectVol(it) }
                        StudioVerticalFader("Mức", "${e.level}", e.level, 0, 100, AccentBlue, 165.dp) { v -> vm.updateEcho { it.copy(level = v) } }
                        StudioVerticalFader("Tiếng", "${e.direct}", e.direct, 0, 100, AccentGreen, 165.dp) { v -> vm.updateEcho { it.copy(direct = v) } }
                        StudioVerticalFader("Pre-delay", "${e.preDelayMs}ms", e.preDelayMs, 0, 100, AccentBlue, 165.dp) { v -> vm.updateEcho { it.copy(preDelayMs = v) } }
                        StudioVerticalFader("Delay", "${e.delayMs}ms", e.delayMs, 50, 500, AccentAmber, 165.dp) { v -> vm.updateEcho { it.copy(delayMs = v) } }
                        StudioVerticalFader("Repeat", "${e.repeatPct}%", e.repeatPct, 0, 90, AccentAmber, 165.dp) { v -> vm.updateEcho { it.copy(repeatPct = v) } }
                        StudioVerticalFader("Cắt trầm", "${e.hpfHz}Hz", e.hpfHz, 20, 400, AccentBlue, 165.dp) { v -> vm.updateEcho { it.copy(hpfHz = v) } }
                    } else {
                        val r = state.reverb
                        StudioVerticalFader("Tổng", "${state.effectVol}", state.effectVol, 0, state.maxVolume, AccentAmber, 165.dp) { vm.setEffectVol(it) }
                        StudioVerticalFader("Mức", "${r.level}", r.level, 0, 100, AccentAmber, 165.dp) { v -> vm.updateReverb { it.copy(level = v) } }
                        StudioVerticalFader("Tiếng", "${r.direct}", r.direct, 0, 100, AccentGreen, 165.dp) { v -> vm.updateReverb { it.copy(direct = v) } }
                        StudioVerticalFader("Pre-delay", "${r.preDelayMs}ms", r.preDelayMs, 0, 100, AccentBlue, 165.dp) { v -> vm.updateReverb { it.copy(preDelayMs = v) } }
                        StudioVerticalFader("Thời gian", String.format("%.2fs", r.timeMs / 1000f), r.timeMs / 50, 10, 100, AccentAmber, 165.dp) { v -> vm.updateReverb { it.copy(timeMs = v * 50) } }
                        StudioVerticalFader("Cắt trầm", "${r.hpfHz}Hz", r.hpfHz, 20, 400, AccentBlue, 165.dp) { v -> vm.updateReverb { it.copy(hpfHz = v) } }
                    }
                }
            }

            // Right: Live Visualization Card
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(0.85f).fillMaxHeight()
            ) {
                Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tab == 0) {
                        val e = state.echo
                        Text("Tiếng vọng (Echo)", fontWeight = FontWeight.Bold, color = AccentAmber)
                        Canvas(Modifier.fillMaxWidth().weight(1f)) {
                            val decay = (e.repeatPct / 100f).coerceIn(0.15f, 0.90f)
                            val totalMs = 2000f
                            // Direct dry impulse
                            drawRect(TextMuted, Offset(8f, size.height * 0.7f), Size(8f, size.height * 0.3f))
                            var tMs = e.preDelayMs.toFloat() + e.delayMs.toFloat()
                            var i = 0
                            while (tMs < totalMs && i < 12) {
                                val amp = decay.pow(i) * (e.level / 100f).coerceIn(0.1f, 1f)
                                val x = (tMs / totalMs) * (size.width - 16f) + 8f
                                val barH = size.height * amp * 0.9f
                                drawRect(AccentAmber, Offset(x, size.height - barH), Size(8f, barH))
                                tMs += e.delayMs.toFloat().coerceAtLeast(40f)
                                i++
                            }
                        }
                        Text(
                            "Lặp đầu sau ${e.preDelayMs + e.delayMs} ms, mỗi lần cách ${e.delayMs} ms (${e.repeatPct}%).",
                            fontSize = 11.sp, color = TextMuted
                        )
                    } else {
                        val r = state.reverb
                        Text("Reverb tắt dần", fontWeight = FontWeight.Bold, color = AccentAmber)
                        Canvas(Modifier.fillMaxWidth().weight(1f)) {
                            val totalMs = 5000f
                            val startX = (r.preDelayMs / totalMs) * size.width
                            val endX = ((r.preDelayMs + r.timeMs) / totalMs).coerceIn(0.1f, 1f) * size.width
                            val path = Path()
                            val fillPath = Path()
                            val peakH = size.height * (r.level / 100f).coerceIn(0.15f, 1f) * 0.85f
                            path.moveTo(startX, size.height - peakH)
                            fillPath.moveTo(startX, size.height)
                            fillPath.lineTo(startX, size.height - peakH)
                            val steps = 40
                            for (s in 1..steps) {
                                val frac = s / steps.toFloat()
                                val x = startX + frac * (endX - startX)
                                val y = size.height - peakH * exp(-4.5f * frac)
                                path.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                            fillPath.lineTo(endX, size.height)
                            fillPath.close()
                            drawPath(fillPath, AccentAmber.copy(alpha = 0.25f))
                            drawPath(path, AccentAmber, style = Stroke(width = 3f))
                        }
                        Text(
                            "Bắt đầu sau ${r.preDelayMs} ms, tắt hẳn sau ${String.format("%.2f", r.timeMs / 1000f)} giây.",
                            fontSize = 11.sp, color = TextMuted
                        )
                    }
                }
            }
        }
    }
}
