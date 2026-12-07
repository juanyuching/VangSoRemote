package com.thanhmio.vangsoremote.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.DspViewModel
import com.thanhmio.vangsoremote.transport.ConnectionStatus

@Composable
fun ConnectScreen(vm: DspViewModel, onConnectedNavigate: () -> Unit) {
    val status by vm.connectionStatus.collectAsState()
    val state by vm.state.collectAsState()
    val hexLog by vm.hexLog.collectAsState()
    val syncProgress by vm.syncProgress.collectAsState()

    var ip by remember(state.modelId) { mutableStateOf(state.defaultWifiIp) }
    var portText by remember(state.modelId) { mutableStateOf(state.defaultWifiPort.toString()) }
    var useWifi by remember { mutableStateOf(false) }

    var prevConnected by remember { mutableStateOf(status is ConnectionStatus.Connected) }
    LaunchedEffect(status, syncProgress) {
        val nowConnected = status is ConnectionStatus.Connected
        if (nowConnected && !prevConnected && syncProgress == null) {
            onConnectedNavigate()
        }
        prevConnected = nowConnected
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Left column: Model Picker + USB/WiFi toggle + Connect Button
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1.1f).fillMaxHeight()
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Nối vang số", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)

                vm.brandCatalog.forEach { group ->
                    Text(group.brand, fontSize = 11.sp, color = TextMuted, fontWeight = FontWeight.SemiBold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        group.models.forEach { m ->
                            FilterChip(
                                selected = state.modelId == m.id,
                                onClick = { vm.selectCatalogModel(m) },
                                label = { Text(m.name, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                // Transport Switch (Cáp USB / WiFi)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useWifi,
                        onClick = { useWifi = false },
                        leadingIcon = { Icon(Icons.Default.Usb, null, Modifier.size(16.dp)) },
                        label = { Text("Cáp USB (${state.baudRate})") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = useWifi,
                        onClick = { useWifi = true },
                        leadingIcon = { Icon(Icons.Default.Wifi, null, Modifier.size(16.dp)) },
                        label = { Text("Wi-Fi TCP") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (useWifi) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ip, onValueChange = { ip = it },
                            label = { Text("IP Vang") }, singleLine = true, modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = portText, onValueChange = { portText = it },
                            label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(1f)
                        )
                    }
                }

                Button(
                    onClick = {
                        if (useWifi) vm.connectWifi(ip.trim(), portText.toIntOrNull() ?: state.defaultWifiPort)
                        else vm.connectUsb()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (useWifi) "Nối vang qua Wi-Fi" else "Nối vang qua USB-OTG", fontWeight = FontWeight.Bold)
                }

                if (syncProgress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Đang tải thông số ${syncProgress}%...", fontSize = 12.sp, color = AccentAmber)
                        LinearProgressIndicator(
                            progress = { (syncProgress ?: 0) / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedButton(
                    onClick = { vm.connectDemo(); onConnectedNavigate() },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chế độ Demo (Offline)", fontSize = 12.sp)
                }
            }
        }

        // Right column: Status + Live TX/RX Log
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(0.9f).fillMaxHeight()
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Trạng thái", fontSize = 11.sp, color = TextMuted)
                        when (val s = status) {
                            is ConnectionStatus.Disconnected -> Text("Chưa kết nối", color = TextPrimary)
                            is ConnectionStatus.Connecting -> Text(s.detail, color = AccentAmber)
                            is ConnectionStatus.Connected -> Text(s.detail, color = AccentGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            is ConnectionStatus.Error -> Text(s.message, color = AccentRed, fontSize = 12.sp)
                        }
                    }
                    if (status is ConnectionStatus.Connected) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { vm.reloadAllFromDevice() }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                                Text("Đọc lại", fontSize = 11.sp)
                            }
                            FilledTonalButton(
                                onClick = { vm.disconnect() },
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = AccentRed),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) { Text("Ngắt", fontSize = 11.sp) }
                        }
                    }
                }

                Text("Log giao tiếp TX/RX trực tiếp:", fontSize = 11.sp, color = AccentBlue, fontWeight = FontWeight.Bold)
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f)
                ) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (hexLog.isEmpty()) {
                            Text("Chưa có gói tin. Cắm cáp USB-OTG rồi bấm Nối vang.", fontSize = 11.sp, color = TextMuted)
                        } else {
                            hexLog.forEach { line ->
                                Text(line, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
