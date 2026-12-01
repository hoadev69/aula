package com.aula.devicestudio.ui

import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.IntentCompat
import com.aula.devicestudio.backup.ConfigBackupManager
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceInfoResult
import com.aula.devicestudio.protocol.DeviceKind
import com.aula.devicestudio.protocol.DeviceRegistry
import com.aula.devicestudio.protocol.DriverPresetAction
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.OnboardConfigSnapshot
import com.aula.devicestudio.protocol.TransferMode
import com.aula.devicestudio.protocol.s75pro.S75ProDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.components.AppHeader
import com.aula.devicestudio.ui.components.HomeScreen
import com.aula.devicestudio.ui.components.KeyboardShell
import com.aula.devicestudio.ui.components.MouseShell
import com.aula.devicestudio.ui.components.PageHeader
import com.aula.devicestudio.ui.components.PrimaryActionButton
import com.aula.devicestudio.ui.components.SecondaryActionButton
import com.aula.devicestudio.ui.components.SegmentedControl
import com.aula.devicestudio.ui.components.SettingRow
import com.aula.devicestudio.ui.components.SettingsCard
import com.aula.devicestudio.ui.components.Sidebar
import com.aula.devicestudio.ui.components.StudioSelect
import com.aula.devicestudio.ui.model.AppDestination
import com.aula.devicestudio.ui.model.DefaultProfiles
import com.aula.devicestudio.ui.model.KeyboardTab
import com.aula.devicestudio.ui.model.MouseTab
import com.aula.devicestudio.ui.model.PaintTool
import com.aula.devicestudio.ui.theme.AulaStudioTheme
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.ConsoleLogEntry
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbConnectionState
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var usbHostManager: UsbHostManager
    private lateinit var backupManager: ConfigBackupManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        usbHostManager = UsbHostManager(applicationContext)
        backupManager = ConfigBackupManager(applicationContext)
        usbHostManager.registerReceivers()

        handleUsbIntent(intent)

        setContent {
            AulaStudioTheme {
                AulaDeviceStudioAppShell(
                    usbHostManager = usbHostManager,
                    backupManager = backupManager
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUsbIntent(intent)
    }

    override fun onDestroy() {
        usbHostManager.unregisterReceivers()
        usbHostManager.disconnect()
        super.onDestroy()
    }

    private fun handleUsbIntent(intent: Intent?) {
        if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            val device = IntentCompat.getParcelableExtra(
                intent,
                UsbManager.EXTRA_DEVICE,
                UsbDevice::class.java
            )
            usbHostManager.scanAndConnect(device)
        } else {
            usbHostManager.refreshDeviceList()
        }
    }
}

/**
 * Desktop / Samsung DeX First AppShell (Section 5):
 * - Top AppHeader
 * - Fixed Left Sidebar (Home + Devices)
 * - Independently Scrollable Main Content (Home / Mouse 6-Tab Shell / Keyboard 7-Tab Shell / App Settings)
 */
@Composable
private fun AulaDeviceStudioAppShell(
    usbHostManager: UsbHostManager,
    backupManager: ConfigBackupManager
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val connectionState by usbHostManager.connectionState.collectAsState()
    val discoveredDevices by usbHostManager.discoveredDevices.collectAsState()
    val logs by usbHostManager.logs.collectAsState()

    val registeredDrivers = remember { DeviceRegistry.allDrivers() }
    val connectedState = connectionState as? UsbConnectionState.Connected

    var destination by remember { mutableStateOf(AppDestination.HOME) }
    var selectedDriver by remember {
        mutableStateOf(
            connectedState?.device?.matchedDriver ?: registeredDrivers.first()
        )
    }
    var sidebarCollapsed by remember { mutableStateOf(false) }

    // Dedicated per-kind navigation states
    var selectedMouseTab by remember { mutableStateOf(MouseTab.OVERVIEW) }
    var selectedKeyboardTab by remember { mutableStateOf(KeyboardTab.OVERVIEW) }

    // Automatically select newly matched driver if user plugs a device in while on Home
    LaunchedEffect(connectedState?.device?.matchedDriver?.profile?.id) {
        val matched = connectedState?.device?.matchedDriver
        if (matched != null) {
            selectedDriver = matched
        }
    }

    // Real device info cache populated by driver.readDeviceInfo()
    var deviceInfoMap by remember { mutableStateOf<Map<String, DeviceInfoResult>>(emptyMap()) }

    val profiles = remember {
        listOf(0 to "Profile 1", 1 to "Profile 2", 2 to "Profile 3")
    }
    var activeProfileIndex by remember { mutableStateOf(0) }

    // Keyboard workspace state
    var perKeyColors by remember { mutableStateOf<Map<Int, Triple<Int, Int, Int>>>(emptyMap()) }
    var selectedKeys by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedKeycode by remember { mutableStateOf<Int?>(null) }
    var activeLayer by remember { mutableStateOf("Base") }
    var paintTool by remember { mutableStateOf(PaintTool.SELECT) }
    var primaryColor by remember { mutableStateOf(Triple(255, 90, 31)) }
    var keymapBase by remember { mutableStateOf<Map<Int, S75ProProfile.KeyAction>>(emptyMap()) }
    var keymapFn by remember { mutableStateOf<Map<Int, S75ProProfile.KeyAction>>(emptyMap()) }
    var macros by remember { mutableStateOf(DefaultProfiles.INITIAL.firstOrNull()?.macros ?: emptyList()) }

    var pendingWriteSnapshot by remember { mutableStateOf<OnboardConfigSnapshot?>(null) }
    var pendingExportFile by remember { mutableStateOf<File?>(null) }
    var showRestoreDefaultDialog by remember { mutableStateOf(false) }
    var fullFactoryReset by remember { mutableStateOf(false) }
    var showHexConsoleDialog by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    val activeLinkRole: LinkRole = connectedState?.device?.linkRole ?: LinkRole.USB
    val isSelectedOnline = connectedState?.device?.matchedDriver?.profile?.id == selectedDriver.profile.id

    // SAF Backup Import & Export Launchers (connected to real ConfigBackupManager)
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val name = resolveDisplayName(context, uri) ?: "backup.json"
                        backupManager.loadFromUri(uri, name)
                    }
                }
                res.onSuccess { snap ->
                    pendingWriteSnapshot = snap
                    usbHostManager.log(
                        LogLevel.INFO,
                        "Loaded backup snapshot model=${snap.modelId}, blocks=${snap.rawBlocks.keys}"
                    )
                }.onFailure { err ->
                    usbHostManager.log(LogLevel.ERROR, "Backup load failed: ${err.message}")
                    Toast.makeText(context, "Load error: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { targetUri: Uri? ->
        val src = pendingExportFile
            ?: runCatching { backupManager.listBackupFiles().firstOrNull() }.getOrNull()
        if (targetUri != null && src != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching { backupManager.exportFileToUri(src, targetUri) }
                }
                res.onSuccess {
                    usbHostManager.log(LogLevel.INFO, "Exported backup '${src.name}' successfully.")
                    Toast.makeText(context, "Exported ${src.name}", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    usbHostManager.log(LogLevel.ERROR, "Export failed: ${err.message}")
                }
            }
        }
    }

    val triggerExportLatest: () -> Unit = {
        val latest = runCatching { backupManager.listBackupFiles().firstOrNull() }.getOrNull()
        if (latest == null) {
            Toast.makeText(context, "No saved onboard backup yet — create a backup first.", Toast.LENGTH_SHORT).show()
        } else {
            pendingExportFile = latest
            exportBackupLauncher.launch(latest.name)
        }
    }

    val triggerReadInfo: (DeviceDriver) -> Unit = { drv ->
        if (connectedState == null) {
            Toast.makeText(context, "Connect USB OTG device first.", Toast.LENGTH_SHORT).show()
        } else {
            isBusy = true
            scope.launch {
                try {
                    val info = withContext(Dispatchers.IO) {
                        drv.readDeviceInfo(usbHostManager, activeLinkRole)
                    }
                    deviceInfoMap = deviceInfoMap + (drv.profile.id to info)
                    val summary = buildString {
                        append("Info ${info.modelId} (${info.linkRole.label}): ")
                        info.batteryPercent?.let { append("Battery=$it% ") }
                        info.firmware?.let { append("FW=$it ") }
                        info.notes.forEach { append("\n• $it") }
                    }
                    usbHostManager.log(LogLevel.INFO, summary)
                } catch (e: Exception) {
                    usbHostManager.log(LogLevel.ERROR, "Read info error: ${e.message}")
                } finally {
                    isBusy = false
                }
            }
        }
    }

    val triggerQuickBackup: (DeviceDriver) -> Unit = { drv ->
        if (connectedState == null) {
            Toast.makeText(context, "Connect USB OTG device first.", Toast.LENGTH_SHORT).show()
        } else {
            isBusy = true
            scope.launch {
                try {
                    val saved = withContext(Dispatchers.IO) {
                        val snap = drv.dumpOnboardConfig(usbHostManager, activeLinkRole)
                        backupManager.saveSnapshot(snap)
                    }
                    usbHostManager.log(
                        LogLevel.INFO,
                        "Saved onboard snapshot ${saved.jsonFile.name} (${saved.totalRawBytes}B)"
                    )
                    Toast.makeText(context, "Saved ${saved.jsonFile.name}", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    usbHostManager.log(LogLevel.ERROR, "Backup error: ${e.message}")
                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                } finally {
                    isBusy = false
                }
            }
        }
    }

    val showNotice: (String) -> Unit = { msg ->
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = StudioColors.Background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Desktop App Header
            AppHeader(
                onRescanUsb = { usbHostManager.scanAndConnect() },
                onOpenHexConsole = { showHexConsoleDialog = true },
                onOpenSettings = {
                    destination = if (destination == AppDestination.APP_SETTINGS) {
                        AppDestination.HOME
                    } else {
                        AppDestination.APP_SETTINGS
                    }
                },
                isSettingsActive = destination == AppDestination.APP_SETTINGS,
                logCount = logs.size,
                isBusy = isBusy
            )

            // 2. Main Desktop Shell: Fixed Left Sidebar + Independent Main Content
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Sidebar(
                    destination = destination,
                    selectedDriverId = selectedDriver.profile.id,
                    drivers = registeredDrivers,
                    connectionState = connectionState,
                    discoveredDevices = discoveredDevices,
                    deviceInfoMap = deviceInfoMap,
                    collapsed = sidebarCollapsed,
                    onToggleCollapse = { sidebarCollapsed = !sidebarCollapsed },
                    onSelectHome = { destination = AppDestination.HOME },
                    onSelectDevice = { drv ->
                        selectedDriver = drv
                        destination = AppDestination.DEVICE
                        // If a matching physical USB device is plugged in but unclaimed, claim it
                        val matchingUsb = discoveredDevices.firstOrNull {
                            it.matchedDriver?.profile?.id == drv.profile.id
                        }
                        if (matchingUsb != null && connectedState?.device?.device?.deviceId != matchingUsb.device.deviceId) {
                            usbHostManager.connectToDevice(matchingUsb.device)
                        }
                    },
                    onRescanUsb = { usbHostManager.scanAndConnect() }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(StudioColors.Background)
                ) {
                    when (destination) {
                        AppDestination.HOME -> HomeScreen(
                            drivers = registeredDrivers,
                            connectionState = connectionState,
                            discoveredDevices = discoveredDevices,
                            deviceInfoMap = deviceInfoMap,
                            activeProfileIndex = activeProfileIndex,
                            profiles = profiles,
                            onSelectProfile = { activeProfileIndex = it },
                            onConfigureDevice = { drv ->
                                selectedDriver = drv
                                destination = AppDestination.DEVICE
                            },
                            onRescanUsb = { usbHostManager.scanAndConnect() },
                            onConnectSpecificUsb = { dev -> usbHostManager.connectToDevice(dev) },
                            onDisconnectUsb = { usbHostManager.disconnect() }
                        )

                        AppDestination.DEVICE -> {
                            if (selectedDriver.profile.kind == DeviceKind.MOUSE) {
                                MouseShell(
                                    driver = selectedDriver,
                                    connectionState = connectionState,
                                    deviceInfo = deviceInfoMap[selectedDriver.profile.id],
                                    selectedTab = selectedMouseTab,
                                    onSelectTab = { selectedMouseTab = it },
                                    activeProfileIndex = activeProfileIndex,
                                    profiles = profiles,
                                    onSelectProfile = { activeProfileIndex = it },
                                    onImportJson = {
                                        openBackupLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                                    },
                                    onExportJson = triggerExportLatest,
                                    onReadDeviceInfo = { triggerReadInfo(selectedDriver) },
                                    onDumpSnapshot = { triggerQuickBackup(selectedDriver) },
                                    onSelectUsbInterface = { idx -> usbHostManager.selectInterface(idx) },
                                    onOpenHexConsole = { showHexConsoleDialog = true },
                                    onPlaceholderNotice = showNotice,
                                    macros = macros,
                                    onUpdateMacros = { macros = it },
                                    isBusy = isBusy
                                )
                            } else {
                                KeyboardShell(
                                    driver = selectedDriver,
                                    scope = scope,
                                    usbHostManager = usbHostManager,
                                    backupManager = backupManager,
                                    connectionState = connectionState,
                                    deviceInfo = deviceInfoMap[selectedDriver.profile.id],
                                    selectedTab = selectedKeyboardTab,
                                    onSelectTab = { selectedKeyboardTab = it },
                                    activeProfileIndex = activeProfileIndex,
                                    profiles = profiles,
                                    onSelectProfile = { activeProfileIndex = it },
                                    onImportJson = {
                                        openBackupLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                                    },
                                    onExportJson = triggerExportLatest,
                                    onExportBackupFile = { file ->
                                        pendingExportFile = file
                                        exportBackupLauncher.launch(file.name)
                                    },
                                    onQuickBackup = { triggerQuickBackup(selectedDriver) },
                                    onApplyToDevice = {
                                        if (!isSelectedOnline) {
                                            showNotice("Connect keyboard via USB OTG first.")
                                        } else {
                                            isBusy = true
                                            scope.launch {
                                                try {
                                                    withContext(Dispatchers.IO) {
                                                        val s75 = selectedDriver as? S75ProDriver
                                                        if (s75 != null) {
                                                            if (perKeyColors.isNotEmpty()) {
                                                                s75.applyPerKeyColors(usbHostManager, activeLinkRole, perKeyColors)
                                                            }
                                                            if (keymapBase.isNotEmpty()) {
                                                                s75.applyKeymap(usbHostManager, activeLinkRole, isFnLayer = false, actions = keymapBase)
                                                            }
                                                            if (keymapFn.isNotEmpty()) {
                                                                s75.applyKeymap(usbHostManager, activeLinkRole, isFnLayer = true, actions = keymapFn)
                                                            }
                                                            usbHostManager.log(
                                                                LogLevel.INFO,
                                                                "Applied Profile ${activeProfileIndex + 1} changes to keyboard."
                                                            )
                                                        }
                                                    }
                                                    showNotice("Applied changes to keyboard")
                                                } catch (e: Exception) {
                                                    usbHostManager.log(LogLevel.ERROR, "Apply error: ${e.message}")
                                                } finally {
                                                    isBusy = false
                                                }
                                            }
                                        }
                                    },
                                    onReadDeviceInfo = { triggerReadInfo(selectedDriver) },
                                    onRestoreDefaultsRequested = { showRestoreDefaultDialog = true },
                                    onSelectUsbInterface = { idx -> usbHostManager.selectInterface(idx) },
                                    onOpenHexConsole = { showHexConsoleDialog = true },
                                    onPlaceholderNotice = showNotice,
                                    perKeyColors = perKeyColors,
                                    onUpdatePerKeyColors = { perKeyColors = it },
                                    selectedKeys = selectedKeys,
                                    selectedKeycode = selectedKeycode,
                                    onKeyClick = { code, isMulti ->
                                        selectedKeycode = code
                                        selectedKeys = if (isMulti) {
                                            if (selectedKeys.contains(code)) selectedKeys - code else selectedKeys + code
                                        } else {
                                            setOf(code)
                                        }
                                    },
                                    onKeyPaint = { code ->
                                        when (paintTool) {
                                            PaintTool.BRUSH -> perKeyColors = perKeyColors + (code to primaryColor)
                                            PaintTool.FILL_ALL -> {
                                                val all = S75ProProfile.LAYOUT.map { it.code }
                                                perKeyColors = all.associateWith { primaryColor }
                                            }
                                            PaintTool.ERASER -> perKeyColors = perKeyColors - code
                                            PaintTool.SELECT -> {
                                                selectedKeycode = code
                                                selectedKeys = setOf(code)
                                            }
                                        }
                                    },
                                    onKeyRightClick = { code -> selectedKeycode = code },
                                    activeLayer = activeLayer,
                                    onSelectLayer = { activeLayer = it },
                                    paintTool = paintTool,
                                    onSelectPaintTool = { paintTool = it },
                                    primaryColor = primaryColor,
                                    onSelectPrimaryColor = { primaryColor = it },
                                    keymapBase = keymapBase,
                                    keymapFn = keymapFn,
                                    onAssignKeyAction = { code, action ->
                                        if (activeLayer == "Fn") {
                                            keymapFn = keymapFn + (code to action)
                                        } else {
                                            keymapBase = keymapBase + (code to action)
                                        }
                                    },
                                    onResetCurrentLayer = {
                                        if (activeLayer == "Fn") keymapFn = emptyMap() else keymapBase = emptyMap()
                                    },
                                    macros = macros,
                                    onUpdateMacros = { macros = it },
                                    isBusy = isBusy,
                                    onSetBusy = { isBusy = it }
                                )
                            }
                        }

                        AppDestination.APP_SETTINGS -> AppSettingsWorkspace(
                            drivers = registeredDrivers,
                            logCount = logs.size,
                            onOpenHexConsole = { showHexConsoleDialog = true },
                            onClearLogs = { usbHostManager.clearLogs() }
                        )
                    }
                }
            }
        }
    }

    // Snapshot Flash Confirmation Dialog
    pendingWriteSnapshot?.let { snap ->
        AlertDialog(
            onDismissRequest = { pendingWriteSnapshot = null },
            containerColor = StudioColors.Panel,
            title = { Text("Confirm Onboard Snapshot Flash", color = StudioColors.TextPrimary) },
            text = {
                Text(
                    "Write configuration snapshot '${snap.modelId}' (${snap.rawBlocks.keys.joinToString()}) " +
                        "to ${selectedDriver.profile.name} (${activeLinkRole.label})?",
                    color = StudioColors.TextSecondary
                )
            },
            confirmButton = {
                PrimaryActionButton(
                    text = "Flash Now",
                    onClick = {
                        val toWrite = snap
                        pendingWriteSnapshot = null
                        isBusy = true
                        scope.launch {
                            try {
                                val ok = withContext(Dispatchers.IO) {
                                    selectedDriver.writeConfig(usbHostManager, activeLinkRole, toWrite)
                                }
                                usbHostManager.log(
                                    if (ok) LogLevel.INFO else LogLevel.WARN,
                                    if (ok) "Snapshot flash completed." else "Snapshot flash did not complete."
                                )
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Snapshot flash error: ${e.message}")
                            } finally {
                                isBusy = false
                            }
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingWriteSnapshot = null }) {
                    Text("Cancel", color = StudioColors.TextSecondary)
                }
            }
        )
    }

    // Restore Defaults / Factory Reset Dialog
    if (showRestoreDefaultDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDefaultDialog = false },
            containerColor = StudioColors.Panel,
            title = { Text("Restore Device Defaults", color = StudioColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Reset onboard keymap, lighting effects, and device settings on ${selectedDriver.profile.name}?",
                        color = StudioColors.TextSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { fullFactoryReset = !fullFactoryReset }
                    ) {
                        Checkbox(
                            checked = fullFactoryReset,
                            onCheckedChange = { fullFactoryReset = it }
                        )
                        Text(
                            "Full Factory Reset (also clear Per-Key RGB & Side Bar)",
                            fontSize = 13.sp,
                            color = StudioColors.TextPrimary
                        )
                    }
                }
            },
            confirmButton = {
                PrimaryActionButton(
                    text = "Restore",
                    onClick = {
                        val factory = fullFactoryReset
                        showRestoreDefaultDialog = false
                        isBusy = true
                        scope.launch {
                            try {
                                val ok = withContext(Dispatchers.IO) {
                                    selectedDriver.restoreDefaults(usbHostManager, activeLinkRole, factory)
                                }
                                usbHostManager.log(
                                    if (ok) LogLevel.INFO else LogLevel.WARN,
                                    if (ok) "Restored defaults (factory=$factory)." else "Restore defaults unavailable."
                                )
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Restore error: ${e.message}")
                            } finally {
                                isBusy = false
                            }
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDefaultDialog = false }) {
                    Text("Cancel", color = StudioColors.TextSecondary)
                }
            }
        )
    }

    // Raw Hex & Packet Debugger Modal (preserves 100% of Dev HID Console & Packet Decoder)
    if (showHexConsoleDialog) {
        HexConsoleModal(
            activeDriver = selectedDriver,
            usbHostManager = usbHostManager,
            isConnected = connectedState != null,
            isBusy = isBusy,
            onSetBusy = { isBusy = it },
            logs = logs,
            onCopyLogs = {
                clipboard.setText(AnnotatedString(usbHostManager.formatLogsForClipboard()))
                Toast.makeText(context, "Copied ${logs.size} log lines", Toast.LENGTH_SHORT).show()
            },
            onClearLogs = { usbHostManager.clearLogs() },
            onDismiss = { showHexConsoleDialog = false }
        )
    }
}

@Composable
private fun AppSettingsWorkspace(
    drivers: List<DeviceDriver>,
    logCount: Int,
    onOpenHexConsole: () -> Unit,
    onClearLogs: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        PageHeader(
            title = "Application Settings",
            subtitle = "Desktop / Samsung DeX environment & registered protocol modules",
            category = "Preferences"
        )

        SettingsCard(title = "Interface & Display") {
            SettingRow(label = "Theme", description = "Dark desktop peripheral theme") {
                Text("Dark (#0B0D12)", fontSize = 13.sp, color = StudioColors.TextPrimary)
            }
            SettingRow(label = "Brand Accent", description = "Active navigation, focus & primary actions") {
                Text("AULA Ember (#FF5A1F)", fontSize = 13.sp, color = StudioColors.PrimaryLight)
            }
            SettingRow(label = "Window Mode", description = "Optimized for Samsung DeX & external monitors") {
                Text("Desktop Multi-Pane", fontSize = 13.sp, color = StudioColors.TextSecondary)
            }
        }

        SettingsCard(title = "Registered Protocol Drivers (${drivers.size})") {
            drivers.forEach { drv ->
                val p = drv.profile
                SettingRow(
                    label = "${p.brand} ${p.name}",
                    description = "${p.kind.label} · Protocol ${p.protocolName}"
                ) {
                    Text(
                        text = if (p.verified) "Verified" else "Stub Foundation",
                        fontSize = 12.sp,
                        color = if (p.verified) StudioColors.AccentGreen else StudioColors.AccentAmber
                    )
                }
            }
        }

        SettingsCard(title = "Diagnostics & Packet Logs ($logCount entries)") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryActionButton(text = "Open Raw Hex Console", onClick = onOpenHexConsole)
                SecondaryActionButton(text = "Clear Logs", enabled = logCount > 0, onClick = onClearLogs)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HexConsoleModal(
    activeDriver: DeviceDriver,
    usbHostManager: UsbHostManager,
    isConnected: Boolean,
    isBusy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    logs: List<ConsoleLogEntry>,
    onCopyLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val presets = remember(activeDriver.profile.id) { activeDriver.getPresetActions() }
    var selectedPreset by remember(activeDriver.profile.id) {
        mutableStateOf<DriverPresetAction?>(presets.firstOrNull())
    }
    var transferMode by remember(activeDriver.profile.id) {
        mutableStateOf(presets.firstOrNull()?.transferMode ?: TransferMode.FEATURE_REPORT)
    }
    var reportIdHex by remember(activeDriver.profile.id) {
        mutableStateOf("%02X".format(presets.firstOrNull()?.reportId ?: 0))
    }
    var rawHexInput by remember(activeDriver.profile.id) {
        mutableStateOf(presets.firstOrNull()?.sampleHex ?: "")
    }

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) listState.animateScrollToItem(logs.lastIndex)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f),
            color = StudioColors.Panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, StudioColors.BorderLight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Raw Hex Debugger & Packet Console",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StudioColors.TextPrimary
                        )
                        Text(
                            text = "Active Decoder: ${activeDriver.profile.brand} ${activeDriver.profile.name} (${activeDriver.profile.protocolName})",
                            fontSize = 12.sp,
                            color = StudioColors.TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = StudioColors.TextSecondary)
                    }
                }

                HorizontalDivider(color = StudioColors.Border)

                // Raw TX Builder Row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SegmentedControl(
                        options = TransferMode.entries.map { it to it.label },
                        selected = transferMode,
                        onSelect = { transferMode = it }
                    )

                    if (presets.isNotEmpty()) {
                        StudioSelect(
                            options = presets.map { it to it.title },
                            selected = selectedPreset ?: presets.first(),
                            onSelect = { preset ->
                                selectedPreset = preset
                                transferMode = preset.transferMode
                                reportIdHex = "%02X".format(preset.reportId)
                                rawHexInput = preset.sampleHex
                            },
                            minWidth = 220.dp
                        )
                    }

                    OutlinedTextField(
                        value = reportIdHex,
                        onValueChange = { if (it.length <= 4) reportIdHex = it.uppercase() },
                        label = { Text("rId (hex)") },
                        singleLine = true,
                        modifier = Modifier.width(110.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = rawHexInput,
                        onValueChange = { rawHexInput = it },
                        label = { Text("Raw Hex Payload") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryActionButton(
                        text = "Send TX",
                        icon = Icons.Default.Send,
                        enabled = isConnected && !isBusy,
                        onClick = {
                            val packet = runCatching {
                                val raw = UsbHostManager.parseHexString(rawHexInput)
                                val targetSize = if (transferMode == TransferMode.FEATURE_REPORT && raw.size < 64) 64 else raw.size
                                if (raw.size == targetSize) raw else raw.copyOf(targetSize)
                            }.getOrElse { err ->
                                usbHostManager.log(LogLevel.ERROR, "Invalid Hex: ${err.message}")
                                Toast.makeText(context, err.message, Toast.LENGTH_SHORT).show()
                                return@PrimaryActionButton
                            }
                            val rId = reportIdHex.trim().removePrefix("0x").removePrefix("0X").toIntOrNull(16)?.and(0xFF) ?: 0
                            onSetBusy(true)
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        val txDecoded = activeDriver.parsePacket(packet, isRx = false)
                                        usbHostManager.log(LogLevel.INFO, "Decode TX: ${txDecoded.summary} ${txDecoded.fields}")
                                        val rx = usbHostManager.sendAndReceive(transferMode, rId, packet)
                                        if (rx != null) {
                                            val rxDecoded = activeDriver.parsePacket(rx, isRx = true)
                                            usbHostManager.log(LogLevel.INFO, "Decode RX: ${rxDecoded.summary} ${rxDecoded.fields}")
                                        }
                                    }
                                } catch (e: Exception) {
                                    usbHostManager.log(LogLevel.ERROR, "TX error: ${e.message}")
                                } finally {
                                    onSetBusy(false)
                                }
                            }
                        }
                    )
                }

                // Live Log Toolbar + Output Area
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE PACKET STREAM (${logs.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = StudioColors.TextMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryActionButton(
                            text = "Copy",
                            icon = Icons.Default.ContentCopy,
                            enabled = logs.isNotEmpty(),
                            onClick = onCopyLogs
                        )
                        SecondaryActionButton(
                            text = "Clear",
                            icon = Icons.Default.Clear,
                            enabled = logs.isNotEmpty(),
                            onClick = onClearLogs
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(StudioColors.ConsoleBg, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    if (logs.isEmpty()) {
                        Text(
                            text = "No TX/RX packets recorded yet.",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = StudioColors.TextMuted
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(logs) { entry ->
                                val color = when (entry.level) {
                                    LogLevel.TX -> StudioColors.PrimaryLight
                                    LogLevel.RX -> StudioColors.AccentGreen
                                    LogLevel.WARN -> StudioColors.AccentAmber
                                    LogLevel.ERROR -> StudioColors.AccentRed
                                    LogLevel.INFO -> StudioColors.TextSecondary
                                }
                                Text(
                                    text = "[${entry.timestamp}] [${entry.level.name}] ${entry.message}",
                                    color = color,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun resolveDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return uri.lastPathSegment
}
