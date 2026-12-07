package com.thanhmio.vangsoremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.DspViewModel
import com.thanhmio.vangsoremote.dsp.BiquadMath
import com.thanhmio.vangsoremote.dsp.EqChannel
import com.thanhmio.vangsoremote.dsp.EqFilterType
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun EqScreen(vm: DspViewModel) {
    val state by vm.state.collectAsState()
    val availableChannels = state.eqMap.keys.toList()
    if (availableChannels.isEmpty()) return

    var selectedChannel by remember(state.modelId) {
        mutableStateOf(if (EqChannel.MIC in availableChannels) EqChannel.MIC else availableChannels.first())
    }
    var selectedBandIndex by remember(state.modelId, selectedChannel) { mutableStateOf(1) }

    val channelEq = state.eqMap[selectedChannel] ?: return
    val activeBand = channelEq.bands.firstOrNull { it.index == selectedBandIndex } ?: channelEq.bands.first()

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Channel tabs
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            availableChannels.forEach { ch ->
                val count = state.eqMap[ch]?.bands?.size ?: 0
                FilterChip(
                    selected = ch == selectedChannel,
                    onClick = { selectedChannel = ch },
                    label = { Text("${ch.label} ($count)", fontSize = 12.sp) }
                )
            }
        }

        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Left: Wide Parametric EQ Graph
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.35f).fillMaxHeight()
            ) {
                Box(Modifier.fillMaxSize().padding(10.dp)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(selectedChannel, channelEq) {
                                detectTapGestures { pos ->
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    val nearest = channelEq.bands.minByOrNull { b ->
                                        val bx = BiquadMath.freqToX(b.freqHz, w)
                                        val by = BiquadMath.gainToY(b.gainDb, h)
                                        hypot((pos.x - bx).toDouble(), (pos.y - by).toDouble())
                                    }
                                    if (nearest != null) selectedBandIndex = nearest.index
                                }
                            }
                            .pointerInput(selectedChannel, selectedBandIndex) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    val newFreq = BiquadMath.xToFreq(change.position.x, w).roundToInt().toFloat()
                                    val newGain = (BiquadMath.yToGain(change.position.y, h) * 10f).roundToInt() / 10f
                                    val cur = vm.state.value.eqMap[selectedChannel]?.bands
                                        ?.firstOrNull { it.index == selectedBandIndex } ?: return@detectDragGestures
                                    vm.updateEqBand(selectedChannel, cur.copy(freqHz = newFreq, gainDb = newGain))
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        listOf(50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f).forEach { f ->
                            val x = BiquadMath.freqToX(f, w)
                            drawLine(Color(0xFF26303E), Offset(x, 0f), Offset(x, h), 1f)
                        }
                        listOf(-18f, -12f, -6f, 0f, 6f, 12f).forEach { g ->
                            val y = BiquadMath.gainToY(g, h)
                            drawLine(
                                if (g == 0f) Color(0xFF475569) else Color(0xFF26303E),
                                Offset(0f, y), Offset(w, y), if (g == 0f) 2f else 1f
                            )
                        }

                        val path = Path()
                        val steps = 140
                        for (i in 0..steps) {
                            val x = w * i / steps
                            val freq = BiquadMath.xToFreq(x, w).toDouble()
                            val db = BiquadMath.totalResponseDb(freq, channelEq).toFloat()
                            val y = BiquadMath.gainToY(db, h)
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, if (channelEq.bypass) TextMuted else AccentBlue, style = Stroke(3.5f))

                        channelEq.bands.forEach { b ->
                            val cx = BiquadMath.freqToX(b.freqHz, w)
                            val cy = BiquadMath.gainToY(b.gainDb, h)
                            val sel = b.index == selectedBandIndex
                            drawCircle(if (sel) AccentAmber else Color(0xFFE2E8F0), if (sel) 13f else 8f, Offset(cx, cy))
                        }
                    }

                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("20", "50", "100", "200", "500", "1k", "2k", "5k", "10k", "20k").forEach {
                            Text(it, fontSize = 10.sp, color = TextMuted)
                        }
                    }
                }
            }

            // Right: Band Selector + Type + Precision Sliders
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.95f).fillMaxHeight()
            ) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        channelEq.bands.forEach { b ->
                            val sel = b.index == selectedBandIndex
                            FilledTonalButton(
                                onClick = { selectedBandIndex = b.index },
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = if (sel) AccentAmber else SurfaceDark),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) { Text("${b.index}", color = if (sel) BgDark else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Băng ${activeBand.index}", fontWeight = FontWeight.Bold, color = AccentAmber)
                        Text(String.format("%d Hz | %+.1f dB | Q %.1f", activeBand.freqHz.toInt(), activeBand.gainDb, activeBand.q), fontSize = 12.sp, color = AccentBlue)
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        EqFilterType.entries.forEach { ft ->
                            FilterChip(
                                selected = activeBand.filterType == ft,
                                onClick = { vm.updateEqBand(selectedChannel, activeBand.copy(filterType = ft)) },
                                label = { Text(ft.label, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Tần số: ${activeBand.freqHz.toInt()} Hz", fontSize = 11.sp, color = TextMuted)
                    Slider(
                        value = activeBand.freqHz,
                        onValueChange = { vm.updateEqBand(selectedChannel, activeBand.copy(freqHz = it.roundToInt().toFloat())) },
                        valueRange = 20f..20000f
                    )

                    Text(String.format("Gain: %+.1f dB", activeBand.gainDb), fontSize = 11.sp, color = TextMuted)
                    Slider(
                        value = activeBand.gainDb,
                        onValueChange = { vm.updateEqBand(selectedChannel, activeBand.copy(gainDb = (it * 10f).roundToInt() / 10f)) },
                        valueRange = -20f..15f
                    )

                    Text(String.format("Q: %.1f", activeBand.q), fontSize = 11.sp, color = TextMuted)
                    Slider(
                        value = activeBand.q,
                        onValueChange = { vm.updateEqBand(selectedChannel, activeBand.copy(q = (it * 10f).roundToInt() / 10f)) },
                        valueRange = 0.4f..15f
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OutlinedButton(onClick = { vm.updateChannelFilter(selectedChannel, bypass = !channelEq.bypass) }) {
                            Text(if (channelEq.bypass) "Bypass ON" else "Bypass", fontSize = 11.sp)
                        }
                        TextButton(onClick = { vm.resetChannelEq(selectedChannel) }) {
                            Text("Reset phẳng", color = AccentRed, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
