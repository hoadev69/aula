package com.aula.devicestudio.ui.components

import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.backup.ConfigBackupManager
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.OnboardConfigSnapshot
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Bảng quản lý cài đặt onboard và sao lưu / khôi phục file backup.
 */
@Composable
fun SettingsBackupPanel(
    backupManager: ConfigBackupManager,
    usbHostManager: UsbHostManager,
    scope: CoroutineScope,
    activeDriver: DeviceDriver? = null,
    linkRole: LinkRole = LinkRole.USB,
    isBusy: Boolean = false,
    onSetBusy: ((Boolean) -> Unit)? = null,
    onOpenBackupFile: (() -> Unit)? = null,
    onExportBackupFile: ((File) -> Unit)? = null,
    onRestoreDefaultsRequested: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var savedBackups by remember { mutableStateOf(backupManager.listBackupFiles()) }
    var selectedBackupFile by remember { mutableStateOf(savedBackups.firstOrNull()) }
    var backupMenuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StudioColors.Panel),
        border = BorderStroke(1.dp, StudioColors.Border),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = StudioColors.Primary)
                    Text(
                        text = "Cài đặt & Sao lưu (Backup)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioColors.TextPrimary
                    )
                }
                Surface(
                    color = StudioColors.PanelVariant,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, StudioColors.Border)
                ) {
                    Text(
                        text = "${savedBackups.size} files",
                        fontSize = 11.sp,
                        color = StudioColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = StudioColors.Border, thickness = 1.dp)

            // 1. SAO LƯU NHANH CẤU HÌNH HIỆN TẠI
            Text(text = "Sao lưu cấu hình Onboard từ thiết bị:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
            Button(
                onClick = {
                    val driver = activeDriver ?: return@Button
                    onSetBusy?.invoke(true)
                    scope.launch {
                        try {
                            val saved = withContext(Dispatchers.IO) {
                                val snap = driver.dumpOnboardConfig(usbHostManager, linkRole)
                                backupManager.saveSnapshot(snap)
                            }
                            savedBackups = backupManager.listBackupFiles()
                            selectedBackupFile = saved.jsonFile
                            usbHostManager.log(LogLevel.INFO, "Đã sao lưu cấu hình: ${saved.jsonFile.name} (${saved.totalRawBytes} B raw)")
                        } catch (e: Exception) {
                            usbHostManager.log(LogLevel.ERROR, "Lỗi sao lưu cấu hình: ${e.message}")
                        } finally {
                            onSetBusy?.invoke(false)
                        }
                    }
                },
                enabled = !isBusy && activeDriver != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Đọc & Tạo file Backup mới")
            }

            // 2. CHỌN FILE BACKUP ĐỂ GHI HOẶC XUẤT
            Text(text = "Quản lý file Backup đã lưu (${savedBackups.size} file):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = {
                            savedBackups = backupManager.listBackupFiles()
                            backupMenuExpanded = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = selectedBackupFile?.name ?: "Chưa có file backup",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 12.sp
                        )
                    }
                    DropdownMenu(
                        expanded = backupMenuExpanded,
                        onDismissRequest = { backupMenuExpanded = false }
                    ) {
                        if (savedBackups.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Chưa có file backup nào") },
                                onClick = { backupMenuExpanded = false }
                            )
                        } else {
                            savedBackups.forEach { file ->
                                DropdownMenuItem(
                                    text = { Text("${file.name} (${file.length()} B)") },
                                    onClick = {
                                        selectedBackupFile = file
                                        backupMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                IconButton(onClick = { onOpenBackupFile?.invoke() }) {
                    Icon(Icons.Default.FolderOpen, contentDescription = "Mở file từ bộ nhớ máy")
                }

                IconButton(
                    onClick = {
                        val file = selectedBackupFile
                        if (file != null) {
                            onExportBackupFile?.invoke(file)
                        }
                    }
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = "Xuất file ra bộ nhớ")
                }
            }

            // 3. CÁC NÚT GHI BACKUP VÀ KHÔI PHỤC MẶC ĐỊNH
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val file = selectedBackupFile
                        val driver = activeDriver
                        if (file == null || driver == null) return@Button
                        onSetBusy?.invoke(true)
                        scope.launch {
                            try {
                                val snap = withContext(Dispatchers.IO) { backupManager.loadFromFile(file) }
                                val ok = withContext(Dispatchers.IO) { driver.writeConfig(usbHostManager, linkRole, snap) }
                                usbHostManager.log(
                                    if (ok) LogLevel.INFO else LogLevel.WARN,
                                    if (ok) "Đã ghi cấu hình từ file ${file.name} thành công." else "Ghi cấu hình chưa hoàn tất."
                                )
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Lỗi ghi backup: ${e.message}")
                            } finally {
                                onSetBusy?.invoke(false)
                            }
                        }
                    },
                    enabled = !isBusy && selectedBackupFile != null && activeDriver != null,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = Color(0xFF0F172A))
                ) {
                    Text("Ghi Backup", fontSize = 12.sp)
                }

                Button(
                    onClick = { onRestoreDefaultsRequested?.invoke() },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B), contentColor = Color(0xFF0F172A))
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Khôi phục mặc định", fontSize = 12.sp)
                }
            }
        }
    }
}
