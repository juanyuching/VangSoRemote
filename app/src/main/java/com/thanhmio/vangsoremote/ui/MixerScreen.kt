package com.thanhmio.vangsoremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.DspViewModel

@Composable
fun MixerScreen(vm: DspViewModel) {
    val state by vm.state.collectAsState()

    Row(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Left: 3 Main Vertical Faders (Nhạc / Micro / Vang)
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
            Column(
                Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Âm lượng tổng (chạm trên/dưới núm để chỉnh từng nấc)", fontSize = 11.sp, color = TextMuted)
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioVerticalFader(
                            label = "Nhạc",
                            valueText = if (state.musicMute) "MUTE" else "${state.musicVol}",
                            value = state.musicVol,
                            maxVal = state.maxVolume,
                            accent = if (state.musicMute) AccentRed else AccentBlue,
                            faderHeight = 185.dp,
                            onValueChange = { vm.setMusicVol(it) }
                        )
                        FilledTonalButton(
                            onClick = { vm.toggleMusicMute() },
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = if (state.musicMute) AccentRed else SurfaceDark),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                        ) { Text(if (state.musicMute) "Bật" else "Mute", fontSize = 11.sp) }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioVerticalFader(
                            label = "Micro",
                            valueText = if (state.micMute) "MUTE" else "${state.micVol}",
                            value = state.micVol,
                            maxVal = state.maxVolume,
                            accent = if (state.micMute) AccentRed else AccentGreen,
                            faderHeight = 185.dp,
                            onValueChange = { vm.setMicVol(it) }
                        )
                        FilledTonalButton(
                            onClick = { vm.toggleMicMute() },
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = if (state.micMute) AccentRed else SurfaceDark),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                        ) { Text(if (state.micMute) "Bật" else "Mute", fontSize = 11.sp) }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioVerticalFader(
                            label = "Vang",
                            valueText = if (state.effectMute) "MUTE" else "${state.effectVol}",
                            value = state.effectVol,
                            maxVal = state.maxVolume,
                            accent = if (state.effectMute) AccentRed else AccentAmber,
                            faderHeight = 185.dp,
                            onValueChange = { vm.setEffectVol(it) }
                        )
                        FilledTonalButton(
                            onClick = { vm.toggleEffectMute() },
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = if (state.effectMute) AccentRed else SurfaceDark),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                        ) { Text(if (state.effectMute) "Bật" else "Mute", fontSize = 11.sp) }
                    }
                }
            }
        }

        // Right: Quick Mode Switcher showing real Mode Names from DSP
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Gọi nhanh Mode trên vang", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                Text("Đang chạy: ${state.currentModeLabel()}", fontSize = 13.sp, color = AccentAmber)

                (1..state.modeCount).chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { m ->
                            val active = state.activeMode == m
                            val name = state.modeNames[m] ?: "Mode $m"
                            Button(
                                onClick = { vm.recallMode(m) },
                                modifier = Modifier.weight(1f).height(44.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) AccentBlue else SurfaceDark
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text(
                                    "$m. $name",
                                    color = if (active) BgDark else TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
