package com.thanhmio.vangsoremote.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thanhmio.vangsoremote.DspViewModel

@Composable
fun PresetScreen(vm: DspViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current

    var saveDialogMode by remember { mutableStateOf<Int?>(null) }
    var saveDialogName by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val ok = vm.importPresetJson(text)
                statusNotice = if (ok) "Đã nạp file Preset lên vang thành công!" else "File không đúng định dạng Preset JSON."
            } catch (e: Exception) {
                statusNotice = "Lỗi đọc file: ${e.message}"
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Left Column: Mode 1..10 stored on DSP (Real names decoded from DSP!)
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1.25f).fillMaxHeight()
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mode trên vang", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Mode lưu trực tiếp trên vang số. Bấm Gọi để chuyển chế độ hoặc Lưu để ghi đè.", fontSize = 11.sp, color = TextMuted)

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items((1..state.modeCount).toList()) { m ->
                        val isActive = state.activeMode == m
                        val modeName = state.modeNames[m] ?: "Mode $m"
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) Color(0xFF1E3A5F) else SurfaceDark
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier.size(28.dp).clip(CircleShape)
                                            .background(if (isActive) AccentBlue else CardDark),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("$m", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isActive) BgDark else TextPrimary)
                                    }
                                    Text(
                                        modeName,
                                        fontSize = 14.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isActive) AccentAmber else TextPrimary,
                                        maxLines = 1
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { vm.recallMode(m); statusNotice = "Đã gọi Mode $m: $modeName" }) {
                                        Text("Gọi", color = AccentBlue, fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = {
                                        saveDialogMode = m
                                        saveDialogName = modeName
                                    }) {
                                        Text("Lưu", color = AccentAmber, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right Column: Preset on Phone (Save/Share via Zalo + Open File to Load onto DSP)
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(0.85f).fillMaxHeight()
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Preset trên điện thoại", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text(
                    "Lưu toàn bộ thông số đang chạy thành file JSON để sao lưu hoặc gửi qua Zalo. Mở file có sẵn để nạp lại lên vang.",
                    fontSize = 12.sp,
                    color = TextMuted
                )

                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Preset_${state.modelName}_M${state.activeMode}.json")
                            putExtra(Intent.EXTRA_TEXT, state.toPresetJson())
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Lưu / Gửi Preset qua Zalo"))
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Save, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Lưu thông số đang chạy", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { openFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.FolderOpen, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Mở file Preset nạp lên vang")
                }

                statusNotice?.let {
                    Text(it, fontSize = 12.sp, color = AccentGreen, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    saveDialogMode?.let { modeNum ->
        AlertDialog(
            onDismissRequest = { saveDialogMode = null },
            title = { Text("Lưu vào Mode $modeNum trên vang") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nhập tên Mode (tối đa 20 ký tự không dấu):", fontSize = 12.sp, color = TextMuted)
                    OutlinedTextField(
                        value = saveDialogName,
                        onValueChange = { if (it.length <= 20) saveDialogName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.saveMode(modeNum, saveDialogName)
                    statusNotice = "Đã gửi lệnh lưu Mode $modeNum ($saveDialogName) xuống vang!"
                    saveDialogMode = null
                }) { Text("Lưu ngay") }
            },
            dismissButton = {
                TextButton(onClick = { saveDialogMode = null }) { Text("Hủy") }
            }
        )
    }
}
