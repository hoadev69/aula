package com.aula.devicestudio.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aula.devicestudio.backup.ConfigBackupManager
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Settings & Backup panel.
 * Shows a simple dropdown of existing backup files and buttons to import/export or restore defaults.
 */
@Composable
fun SettingsBackupPanel(
    backupManager: ConfigBackupManager,
    usbHostManager: UsbHostManager,
    scope: CoroutineScope,
    modifier: Modifier = Modifier,
) {
    // State for dropdown menu
    val backups = remember { mutableStateOf(backupManager.listBackupFiles()) }
    val expanded = remember { mutableStateOf(false) }
    val selected = remember { mutableStateOf(backups.value.firstOrNull()) }

    Column(modifier = modifier.padding(12.dp)) {
        Text(text = "Cài đặt & Backup", fontSize = androidx.compose.ui.unit.sp(18))
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Button(onClick = { expanded.value = true }) {
                Text(text = selected.value?.name ?: "Chưa chọn backup")
            }
            DropdownMenu(expanded = expanded.value, onDismissRequest = { expanded.value = false }) {
                backups.value.forEach { file ->
                    DropdownMenuItem(onClick = { selected.value = file; expanded.value = false }) {
                        Text(text = file.name)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row {
            Button(onClick = {
                // Import selected backup
                selected.value?.let { snap ->
                    scope.launch(Dispatchers.IO) {
                        usbHostManager.log(LogLevel.INFO, "Import backup ${snap.name}")
                        // Actual writing of config would be done elsewhere via driver.
                    }
                }
            }) {
                Text(text = "Import")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(onClick = {
                // Export selected backup
                // Implementation would invoke export launcher from MainActivity; placeholder.
            }) {
                Text(text = "Export")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(onClick = {
                // Restore defaults – placeholder action
                scope.launch(Dispatchers.IO) {
                    usbHostManager.log(LogLevel.WARN, "Restore defaults requested")
                }
            }) {
                Text(text = "Khôi phục mặc định")
            }
        }
    }
}
