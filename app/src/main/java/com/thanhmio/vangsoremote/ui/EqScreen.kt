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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(230.dp)
        ) {
            Box(Modifier.fillMaxSize().padding(8.dp)) {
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

                    listOf(50f, 100f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f).forEach { f ->
                        val x = BiquadMath.freqToX(f, w)
                        drawLine(Color(0xFF2B3442), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    }
                    listOf(-12f, -6f, 0f, 6f, 12f).forEach { g ->
                        val y = BiquadMath.gainToY(g, h)
                        drawLine(
                            color = if (g == 0f) Color(0xFF475569) else Color(0xFF2B3442),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = if (g == 0f) 2f else 1f
                        )
                    }

                    val path = Path()
                    val steps = 120
                    for (i in 0..steps) {
                        val x = w * i / steps
                        val freq = BiquadMath.xToFreq(x, w).toDouble()
                        val db = BiquadMath.totalResponseDb(freq, channelEq).toFloat()
                        val y = BiquadMath.gainToY(db, h)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = if (channelEq.bypass) TextMuted else AccentBlue,
                        style = Stroke(width = 3.5f)
                    )

                    channelEq.bands.forEach { b ->
                        val cx = BiquadMath.freqToX(b.freqHz, w)
                        val cy = BiquadMath.gainToY(b.gainDb, h)
                        val isSelected = b.index == selectedBandIndex
                        drawCircle(
                            color = if (isSelected) AccentAmber else AccentBlue,
                            radius = if (isSelected) 13f else 8f,
                            center = Offset(cx, cy)
                        )
                    }
                }

                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("20Hz", "100", "500", "1k", "4k", "16k").forEach {
                        Text(it, fontSize = 10.sp, color = TextMuted)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            channelEq.bands.forEach { b ->
                val sel = b.index == selectedBandIndex
                FilledTonalButton(
                    onClick = { selectedBandIndex = b.index },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (sel) AccentAmber else CardDark
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("B${b.index}", color = if (sel) BgDark else TextPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Band ${activeBand.index}: ${activeBand.freqHz.toInt()} Hz", fontWeight = FontWeight.Bold, color = AccentAmber)
                    Text(String.format("%+.1f dB  |  Q %.1f", activeBand.gainDb, activeBand.q), color = AccentBlue)
                }

                Text("Tần số (Freq): ${activeBand.freqHz.toInt()} Hz", fontSize = 12.sp, color = TextMuted)
                Slider(
                    value = activeBand.freqHz,
                    onValueChange = { vm.updateEqBand(selectedChannel, activeBand.copy(freqHz = it.roundToInt().toFloat())) },
                    valueRange = 20f..20000f
                )

                Text(String.format("Độ lợi (Gain): %+.1f dB", activeBand.gainDb), fontSize = 12.sp, color = TextMuted)
                Slider(
                    value = activeBand.gainDb,
                    onValueChange = {
                        val snapped = (it * 10f).roundToInt() / 10f
                        vm.updateEqBand(selectedChannel, activeBand.copy(gainDb = snapped))
                    },
                    valueRange = -15f..15f
                )

                Text(String.format("Độ rộng (Q): %.1f", activeBand.q), fontSize = 12.sp, color = TextMuted)
                Slider(
                    value = activeBand.q,
                    onValueChange = {
                        val snapped = (it * 10f).roundToInt() / 10f
                        vm.updateEqBand(selectedChannel, activeBand.copy(q = snapped))
                    },
                    valueRange = 0.4f..15.0f
                )

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = channelEq.hpfEnabled,
                            onCheckedChange = { vm.updateChannelFilter(selectedChannel, hpfEnabled = it) }
                        )
                        Text("HPF ${channelEq.hpfHz.toInt()}Hz", fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { vm.updateChannelFilter(selectedChannel, bypass = !channelEq.bypass) }) {
                            Text(if (channelEq.bypass) "Bypass ON" else "Bypass", fontSize = 12.sp)
                        }
                        TextButton(onClick = { vm.resetChannelEq(selectedChannel) }) {
                            Text("Reset", color = AccentRed, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
