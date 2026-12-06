package com.thanhmio.vangsoremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.ui.*

enum class MainTab(val title: String) {
    CONNECT("Kết nối"),
    MIXER("Mixer"),
    EQ("EQ"),
    EFFECTS("Vang"),
    OUTPUT("Loa ra")
}

class MainActivity : ComponentActivity() {
    private val vm: DspViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VangSoTheme {
                var currentTab by remember { mutableStateOf(MainTab.CONNECT) }

                Scaffold(
                    containerColor = BgDark,
                    bottomBar = {
                        NavigationBar(containerColor = SurfaceDark) {
                            MainTab.entries.forEach { tab ->
                                val icon = when (tab) {
                                    MainTab.CONNECT -> Icons.Default.Link
                                    MainTab.MIXER -> Icons.Default.Tune
                                    MainTab.EQ -> Icons.Default.Equalizer
                                    MainTab.EFFECTS -> Icons.Default.Waves
                                    MainTab.OUTPUT -> Icons.Default.Speaker
                                }
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(icon, contentDescription = tab.title) },
                                    label = { Text(tab.title, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        when (currentTab) {
                            MainTab.CONNECT -> ConnectScreen(vm) { currentTab = MainTab.MIXER }
                            MainTab.MIXER -> MixerScreen(vm)
                            MainTab.EQ -> EqScreen(vm)
                            MainTab.EFFECTS -> EffectsScreen(vm)
                            MainTab.OUTPUT -> OutputScreen(vm)
                        }
                    }
                }
            }
        }
    }
}
