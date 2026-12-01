package com.aula.devicestudio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.backup.ConfigBackupManager
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.s75pro.S75ProDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Keyboard Tab 6 — General Configuration, Lock Functions & Onboard Backup Manager (Section 8).
 * Preserves real S75ProDriver.applySettings, syncTime, and ConfigBackupManager snapshot operations.
 */
@Composable
fun SettingsBackupPanel(
    backupManager: ConfigBackupManager,
    usbHostManager: UsbHostManager,
    scope: CoroutineScope,
    activeDriver: DeviceDriver,
    isOnline: Boolean,
    linkRole: LinkRole,
    isBusy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onOpenBackupFile: () -> Unit,
    onExportBackupFile: (File) -> Unit,
    onRestoreDefaultsRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    var kbSettings by remember { mutableStateOf(S75ProProfile.DEFAULT_SETTINGS) }
    var displayBlackoutPreview by remember { mutableStateOf(false) }

    var savedBackups by remember {
        mutableStateOf(runCatching { backupManager.listBackupFiles() }.getOrElse { emptyList() })
    }
    var selectedBackupFile by remember(savedBackups) { mutableStateOf(savedBackups.firstOrNull()) }

    fun updateSetting(key: String, value: Int) {
        kbSettings = kbSettings + (key to value)
    }

    ContentGrid(
        leftWeight = 1.1f,
        rightWeight = 1f,
        leftContent = {
            // 1. General Keyboard Configuration & Lock Functions (real S75ProDriver.applySettings)
            SettingsCard(
                title = "Keyboard Behavior & Lock Functions",
                subtitle = "Onboard gaming locks, Fn behavior, sleep & key response",
                modifier = modifier
            ) {
                StudioToggle(
                    label = "Lock Windows Key",
                    description = "Prevent accidental Start/Meta triggers during fullscreen sessions",
                    checked = (kbSettings["winLock"] ?: 0) != 0,
                    onCheckedChange = { updateSetting("winLock", if (it) 1 else 0) }
                )
                StudioToggle(
                    label = "Disable Alt + F4",
                    description = "Block accidental window close shortcut",
                    checked = (kbSettings["altF4"] ?: 0) != 0,
                    onCheckedChange = { updateSetting("altF4", if (it) 1 else 0) }
                )
                StudioToggle(
                    label = "Disable Alt + Tab",
                    description = "Block accidental task switching",
                    checked = (kbSettings["altTab"] ?: 0) != 0,
                    onCheckedChange = { updateSetting("altTab", if (it) 1 else 0) }
                )

                HorizontalDivider(color = StudioColors.Border)

                SettingRow(
                    label = "Fn Layer Mode",
                    description = "Hold vs toggle latch behavior for Fn key"
                ) {
                    SegmentedControl(
                        options = listOf(0 to "Momentary", 1 to "Toggle"),
                        selected = kbSettings["fnSwitch"] ?: 0,
                        onSelect = { updateSetting("fnSwitch", it) }
                    )
                }

                StudioSelect(
                    label = "Wireless Sleep Timeout",
                    options = listOf(
                        0 to "Never Sleep",
                        1 to "1 Minute",
                        2 to "5 Minutes",
                        3 to "30 Minutes"
                    ),
                    selected = kbSettings["sleep"] ?: 0,
                    onSelect = { updateSetting("sleep", it) }
                )

                StudioSelect(
                    label = "Switch Debounce / Response",
                    options = listOf(
                        1 to "Level 1 (Fastest)",
                        2 to "Level 2",
                        3 to "Level 3 (Balanced)",
                        4 to "Level 4",
                        5 to "Level 5 (Conservative)"
                    ),
                    selected = kbSettings["response"] ?: 1,
                    onSelect = { updateSetting("response", it) }
                )

                PrimaryActionButton(
                    text = "Apply Configuration to Keyboard",
                    icon = Icons.Default.Save,
                    enabled = isOnline && !isBusy,
                    onClick = {
                        val s75 = activeDriver as? S75ProDriver ?: return@PrimaryActionButton
                        onSetBusy(true)
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    s75.applySettings(usbHostManager, linkRole, kbSettings)
                                    usbHostManager.log(LogLevel.INFO, "Applied keyboard onboard settings: $kbSettings")
                                }
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Settings write error: ${e.message}")
                            } finally {
                                onSetBusy(false)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 2. Special Host-Sync Settings (Marked honestly as UI Foundation)
            SettingsCard(
                title = "Host & Display Integration",
                headerRight = { UnintegratedBadge("UI Shell · Chưa nối Android ScreenState") }
            ) {
                StudioToggle(
                    label = "Blackout LEDs When Monitor Sleeps",
                    description = "Turn off RGB & TFT automatically when external DeX display powers down",
                    checked = displayBlackoutPreview,
                    onCheckedChange = { displayBlackoutPreview = it },
                    enabled = false
                )
            }
        },
        rightContent = {
            // 3. Onboard Snapshot & Backup File Management (Real ConfigBackupManager)
            SettingsCard(
                title = "Onboard Configuration Snapshots",
                subtitle = "${savedBackups.size} saved backup file(s) in app storage"
            ) {
                PrimaryActionButton(
                    text = "Dump & Save New Onboard Snapshot",
                    icon = Icons.Default.Save,
                    enabled = isOnline && !isBusy,
                    onClick = {
                        onSetBusy(true)
                        scope.launch {
                            try {
                                val saved = withContext(Dispatchers.IO) {
                                    val snap = activeDriver.dumpOnboardConfig(usbHostManager, linkRole)
                                    backupManager.saveSnapshot(snap)
                                }
                                savedBackups = runCatching { backupManager.listBackupFiles() }.getOrElse { emptyList() }
                                selectedBackupFile = saved.jsonFile
                                usbHostManager.log(
                                    LogLevel.INFO,
                                    "Saved onboard backup: ${saved.jsonFile.name} (${saved.totalRawBytes}B)"
                                )
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Backup error: ${e.message}")
                            } finally {
                                onSetBusy(false)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = StudioColors.Border)

                if (savedBackups.isEmpty()) {
                    Text(
                        text = "No snapshots saved yet. Create an onboard backup before flashing custom changes.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                } else {
                    StudioSelect(
                        label = "Selected Backup",
                        options = savedBackups.map { f -> f to "${f.name} (${f.length()} B)" },
                        selected = selectedBackupFile ?: savedBackups.first(),
                        onSelect = { selectedBackupFile = it },
                        minWidth = 200.dp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SecondaryActionButton(
                        text = "Import File…",
                        icon = Icons.Default.FolderOpen,
                        enabled = !isBusy,
                        onClick = onOpenBackupFile,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryActionButton(
                        text = "Export Selected…",
                        icon = Icons.Default.Download,
                        enabled = !isBusy && selectedBackupFile != null,
                        onClick = { selectedBackupFile?.let(onExportBackupFile) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryActionButton(
                        text = "Flash Selected Backup",
                        icon = Icons.Default.Upload,
                        enabled = isOnline && !isBusy && selectedBackupFile != null,
                        onClick = {
                            val file = selectedBackupFile ?: return@SecondaryActionButton
                            onSetBusy(true)
                            scope.launch {
                                try {
                                    val snap = withContext(Dispatchers.IO) { backupManager.loadFromFile(file) }
                                    val ok = withContext(Dispatchers.IO) {
                                        activeDriver.writeConfig(usbHostManager, linkRole, snap)
                                    }
                                    usbHostManager.log(
                                        if (ok) LogLevel.INFO else LogLevel.WARN,
                                        if (ok) "Restored snapshot ${file.name}" else "Snapshot write returned false"
                                    )
                                } catch (e: Exception) {
                                    usbHostManager.log(LogLevel.ERROR, "Restore error: ${e.message}")
                                } finally {
                                    onSetBusy(false)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    SecondaryActionButton(
                        text = "Factory Reset…",
                        icon = Icons.Default.Restore,
                        danger = true,
                        enabled = isOnline && !isBusy,
                        onClick = onRestoreDefaultsRequested,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Quick RTC Clock Sync Card
            SettingsCard(
                title = "System Clock Sync",
                subtitle = "Synchronize onboard keyboard clock with Android / DeX system time"
            ) {
                SecondaryActionButton(
                    text = "Sync System Time Now",
                    icon = Icons.Default.AccessTime,
                    enabled = isOnline && !isBusy,
                    onClick = {
                        val s75 = activeDriver as? S75ProDriver ?: return@SecondaryActionButton
                        onSetBusy(true)
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    s75.syncTime(usbHostManager, linkRole, slot = 1)
                                    usbHostManager.log(LogLevel.INFO, "Synced system clock to keyboard")
                                }
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Clock sync error: ${e.message}")
                            } finally {
                                onSetBusy(false)
                            }
                        }
                    }
                )
            }
        }
    )
}
