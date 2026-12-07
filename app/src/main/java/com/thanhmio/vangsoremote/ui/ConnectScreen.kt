package com.thanhmio.vangsoremote.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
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

    var searchQuery by remember { mutableStateOf("") }
    var ip by remember(state.modelId) { mutableStateOf(state.defaultWifiIp) }
    var portText by remember(state.modelId) { mutableStateOf(state.defaultWifiPort.toString()) }

    var prevConnected by remember { mutableStateOf(status is ConnectionStatus.Connected) }
    LaunchedEffect(status) {
        val nowConnected = status is ConnectionStatus.Connected
        if (nowConnected && !prevConnected) onConnectedNavigate()
        prevConnected = nowConnected
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Vang Số Remote", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
        Text(
            "Đang chọn: ${state.modelName} | USB: ${state.baudRate} 8N1 | Wi-Fi: ${state.defaultWifiIp}:${state.defaultWifiPort}",
            fontSize = 12.sp,
            color = AccentAmber
        )

        // Status Card + Disconnect / Ping
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Trạng thái kết nối", fontSize = 11.sp, color = TextMuted)
                    when (val s = status) {
                        is ConnectionStatus.Disconnected -> Text("Chưa kết nối", color = TextPrimary)
                        is ConnectionStatus.Connecting -> Text(s.detail, color = AccentAmber)
                        is ConnectionStatus.Connected -> Text("Đã nối: ${s.detail}", color = AccentGreen, fontWeight = FontWeight.Bold)
                        is ConnectionStatus.Error -> Text(s.message, color = AccentRed)
                    }
                }
                if (status is ConnectionStatus.Connected) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { vm.sendManualPing() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("Ping", fontSize = 12.sp) }
                        FilledTonalButton(
                            onClick = { vm.disconnect() },
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = AccentRed),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ngắt", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Model picker (X5 & dB PRO2)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Tìm hãng hoặc mã vang (X5, dB PRO2...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val q = searchQuery.trim().lowercase()
                vm.brandCatalog.forEach { group ->
                    val filtered = group.models.filter {
                        q.isEmpty() || it.name.lowercase().contains(q) || group.brand.lowercase().contains(q)
                    }
                    if (filtered.isNotEmpty()) {
                        Text(group.brand, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filtered.forEach { m ->
                                FilterChip(
                                    selected = state.modelId == m.id,
                                    onClick = { vm.selectCatalogModel(m) },
                                    label = { Text(m.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // USB OTG Button showing exact BaudRate of selected model
        Button(
            onClick = { vm.connectUsb() },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Usb, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Kết nối USB-OTG (${state.baudRate} 8N1)", fontWeight = FontWeight.SemiBold)
        }

        // Wi-Fi Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Nối Wi-Fi của vang / Cầu ESP32", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ip,
                        onValueChange = { ip = it },
                        label = { Text("IP Vang") },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = { vm.connectWifi(ip.trim(), portText.toIntOrNull() ?: state.defaultWifiPort) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentAmber),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Wifi, contentDescription = null, tint = BgDark)
                    Spacer(Modifier.width(8.dp))
                    Text("Nối vang qua Wi-Fi", color = BgDark, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Offline Demo
        OutlinedButton(
            onClick = { vm.connectDemo() },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Chế độ Demo (Chạy thử không cần vang)")
        }

        // Live TX/RX Hex Monitor for testing X5 & dB PRO2
        if (hexLog.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Log gói tin TX/RX trực tiếp:", fontSize = 11.sp, color = AccentBlue, fontWeight = FontWeight.Bold)
                    hexLog.forEach { line ->
                        Text(line, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = TextPrimary)
                    }
                }
            }
        }
    }
}
