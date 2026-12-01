package com.aula.devicestudio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.aula.devicestudio.ui.i18n.I18n
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Keyboard Tab 6 — General Configuration, Lock Functions & Onboard Backup Manager (Section 8),
 * fully localized via I18n.S.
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
    val s = I18n.S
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
            SettingsCard(
                title = s.cfgBehaviorTitle,
                subtitle = s.cfgBehaviorSubtitle,
                modifier = modifier
            ) {
                StudioToggle(
                    label = s.cfgWinLockLabel,
                    description = s.cfgWinLockDesc,
                    checked = (kbSettings["winLock"] ?: 0) != 0,
                    onCheckedChange = { updateSetting("winLock", if (it) 1 else 0) }
                )
                StudioToggle(
                    label = s.cfgAltF4Label,
                    description = s.cfgAltF4Desc,
                    checked = (kbSettings["altF4"] ?: 0) != 0,
                    onCheckedChange = { updateSetting("altF4", if (it) 1 else 0) }
                )
                StudioToggle(
                    label = s.cfgAltTabLabel,
                    description = s.cfgAltTabDesc,
                    checked = (kbSettings["altTab"] ?: 0) != 0,
                    onCheckedChange = { updateSetting("altTab", if (it) 1 else 0) }
                )

                HorizontalDivider(color = StudioColors.Border)

                SettingRow(
                    label = s.cfgFnModeLabel,
                    description = s.cfgFnModeDesc
                ) {
                    SegmentedControl(
                        options = listOf(0 to s.cfgFnMomentary, 1 to s.cfgFnToggle),
                        selected = kbSettings["fnSwitch"] ?: 0,
                        onSelect = { updateSetting("fnSwitch", it) }
                    )
                }

                StudioSelect(
                    label = s.cfgSleepLabel,
                    options = listOf(
                        0 to s.cfgSleepNever,
                        1 to s.cfgSleep1m,
                        2 to s.cfgSleep5m,
                        3 to s.cfgSleep30m
                    ),
                    selected = kbSettings["sleep"] ?: 0,
                    onSelect = { updateSetting("sleep", it) }
                )

                StudioSelect(
                    label = s.cfgDebounceLabel,
                    options = listOf(
                        1 to s.cfgResp1,
                        2 to s.cfgResp2,
                        3 to s.cfgResp3,
                        4 to s.cfgResp4,
                        5 to s.cfgResp5
                    ),
                    selected = kbSettings["response"] ?: 1,
                    onSelect = { updateSetting("response", it) }
                )

                PrimaryActionButton(
                    text = s.cfgApplyBtn,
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

            SettingsCard(
                title = s.cfgHostIntegrationTitle,
                headerRight = { UnintegratedBadge(s.cfgHostUnintegratedBadge) }
            ) {
                StudioToggle(
                    label = s.cfgBlackoutLabel,
                    description = s.cfgBlackoutDesc,
                    checked = displayBlackoutPreview,
                    onCheckedChange = { displayBlackoutPreview = it },
                    enabled = false
                )
            }
        },
        rightContent = {
            SettingsCard(
                title = s.cfgSnapshotsTitle,
                subtitle = s.cfgSnapshotsSubtitle(savedBackups.size)
            ) {
                PrimaryActionButton(
                    text = s.cfgDumpSaveBtn,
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
                        text = s.cfgSnapshotsEmpty,
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                } else {
                    StudioSelect(
                        label = s.cfgSelectedBackupLabel,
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
                        text = s.cfgImportFileBtn,
                        icon = Icons.Default.FolderOpen,
                        enabled = !isBusy,
                        onClick = onOpenBackupFile,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryActionButton(
                        text = s.cfgExportSelectedBtn,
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
                        text = s.cfgFlashSelectedBtn,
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
                        text = s.cfgFactoryResetBtn,
                        icon = Icons.Default.Restore,
                        danger = true,
                        enabled = isOnline && !isBusy,
                        onClick = onRestoreDefaultsRequested,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            SettingsCard(
                title = s.cfgClockSyncTitle,
                subtitle = s.cfgClockSyncSubtitle
            ) {
                SecondaryActionButton(
                    text = s.cfgSyncNowBtn,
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
