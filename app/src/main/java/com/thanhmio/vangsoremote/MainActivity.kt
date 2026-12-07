package com.thanhmio.vangsoremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.transport.ConnectionStatus
import com.thanhmio.vangsoremote.ui.*

enum class MainTab(val title: String) {
    CONNECT("Nối"),
    MIXER("Tổng"),
    MICRO("Micro"),
    EFFECTS("Hiệu ứng"),
    EQ("EQ"),
    OUTPUT("Đường ra"),
    PRESET("Preset")
}

class MainActivity : ComponentActivity() {
    private val vm: DspViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VangSoTheme {
                var currentTab by remember { mutableStateOf(MainTab.CONNECT) }
                val state by vm.state.collectAsState()
                val conn by vm.connectionStatus.collectAsState()

                Row(Modifier.fillMaxSize().background(BgDark)) {
                    // Left NavigationRail (Pro Landscape Console)
                    NavigationRail(
                        containerColor = SurfaceDark,
                        modifier = Modifier.width(74.dp)
                    ) {
                        MainTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                MainTab.CONNECT -> Icons.Default.Link
                                MainTab.MIXER -> Icons.Default.Home
                                MainTab.MICRO -> Icons.Default.Mic
                                MainTab.EFFECTS -> Icons.Default.GraphicEq
                                MainTab.EQ -> Icons.Default.Tune
                                MainTab.OUTPUT -> Icons.Default.Speaker
                                MainTab.PRESET -> Icons.Default.List
                            }
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = tab.title, modifier = Modifier.size(20.dp)) },
                                label = { Text(tab.title, fontSize = 10.sp, maxLines = 1) }
                            )
                        }
                    }

                    // Main Content Area with Top Header Bar
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceDark)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(state.modelName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                Text(state.currentModeLabel(), fontSize = 13.sp, color = AccentAmber)
                            }
                            val statusText = when (val c = conn) {
                                is ConnectionStatus.Connected -> "● Đã nối"
                                is ConnectionStatus.Connecting -> "● Đang nối..."
                                is ConnectionStatus.Error -> "● Lỗi"
                                else -> "○ Chưa nối"
                            }
                            val statusColor = when (conn) {
                                is ConnectionStatus.Connected -> AccentGreen
                                is ConnectionStatus.Connecting -> AccentAmber
                                is ConnectionStatus.Error -> AccentRed
                                else -> TextMuted
                            }
                            Text(statusText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = statusColor)
                        }

                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when (currentTab) {
                                MainTab.CONNECT -> ConnectScreen(vm) { currentTab = MainTab.MIXER }
                                MainTab.MIXER -> MixerScreen(vm)
                                MainTab.MICRO -> MicroScreen(vm)
                                MainTab.EFFECTS -> EffectsScreen(vm)
                                MainTab.EQ -> EqScreen(vm)
                                MainTab.OUTPUT -> OutputScreen(vm)
                                MainTab.PRESET -> PresetScreen(vm)
                            }
                        }
                    }
                }
            }
        }
    }
}
