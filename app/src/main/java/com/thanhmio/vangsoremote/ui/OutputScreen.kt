package com.thanhmio.vangsoremote.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.DspViewModel

@Composable
fun OutputScreen(vm: DspViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Preset ${state.modelName} - M${state.activeMode}")
                        putExtra(Intent.EXTRA_TEXT, state.toPresetJson())
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Gửi Preset qua Zalo"))
                },
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Gửi Preset", fontSize = 13.sp)
            }

            OutlinedButton(
                onClick = { showImportDialog = true },
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Nạp Preset", fontSize = 13.sp)
            }
        }

        importMsg?.let { Text(it, fontSize = 12.sp, color = AccentGreen) }

        state.outputs.forEachIndexed { idx, out ->
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(out.name, fontWeight = FontWeight.Bold, color = AccentBlue)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Text("Độ trễ loa (Delay)", fontSize = 12.sp, color = TextMuted)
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

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Nạp Preset JSON") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    placeholder = { Text("Dán nội dung Preset JSON vào đây...") },
                    modifier = Modifier.fillMaxWidth().height(160.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    val ok = vm.importPresetJson(importText)
                    importMsg = if (ok) "Đã nạp Preset thành công!" else "JSON không hợp lệ."
                    showImportDialog = false
                }) { Text("Nạp ngay") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Hủy") }
            }
        )
    }
}
