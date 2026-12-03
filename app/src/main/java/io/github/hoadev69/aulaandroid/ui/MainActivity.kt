package io.github.hoadev69.aulaandroid.ui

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import io.github.hoadev69.aulaandroid.backup.ConfigBackupManager
import io.github.hoadev69.aulaandroid.protocol.AutoClockSyncCoordinator
import io.github.hoadev69.aulaandroid.protocol.DeviceDriver
import io.github.hoadev69.aulaandroid.protocol.DeviceFeature
import io.github.hoadev69.aulaandroid.protocol.DeviceStateSyncCoordinator
import io.github.hoadev69.aulaandroid.protocol.DeviceInfoResult
import io.github.hoadev69.aulaandroid.protocol.DeviceKind
import io.github.hoadev69.aulaandroid.protocol.DeviceRegistry
import io.github.hoadev69.aulaandroid.protocol.DriverPresetAction
import io.github.hoadev69.aulaandroid.protocol.KbLightingConfig
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.LiveApplyEngine
import io.github.hoadev69.aulaandroid.protocol.LiveApplyStatus
import io.github.hoadev69.aulaandroid.protocol.OnboardConfigSnapshot
import io.github.hoadev69.aulaandroid.protocol.TransferMode
import io.github.hoadev69.aulaandroid.protocol.s75pro.S75ProDriver
import io.github.hoadev69.aulaandroid.protocol.s75pro.S75ProProfile
import io.github.hoadev69.aulaandroid.protocol.toActiveSession
import io.github.hoadev69.aulaandroid.ui.components.AppHeader
import io.github.hoadev69.aulaandroid.ui.components.HomeScreen
import io.github.hoadev69.aulaandroid.ui.components.KeyboardShell
import io.github.hoadev69.aulaandroid.ui.components.MouseShell
import io.github.hoadev69.aulaandroid.ui.components.PageHeader
import io.github.hoadev69.aulaandroid.ui.components.PrimaryActionButton
import io.github.hoadev69.aulaandroid.ui.components.SecondaryActionButton
import io.github.hoadev69.aulaandroid.ui.components.SegmentedControl
import io.github.hoadev69.aulaandroid.ui.components.SettingRow
import io.github.hoadev69.aulaandroid.ui.components.SettingsCard
import io.github.hoadev69.aulaandroid.ui.components.Sidebar
import io.github.hoadev69.aulaandroid.ui.components.StudioSelect
import io.github.hoadev69.aulaandroid.ui.i18n.AppLanguage
import io.github.hoadev69.aulaandroid.ui.i18n.AppLanguageStore
import io.github.hoadev69.aulaandroid.ui.i18n.I18n
import io.github.hoadev69.aulaandroid.ui.i18n.LocalAppStrings
import io.github.hoadev69.aulaandroid.ui.i18n.stringsForLanguage
import io.github.hoadev69.aulaandroid.ui.model.AppDestination
import io.github.hoadev69.aulaandroid.ui.model.DefaultProfiles
import io.github.hoadev69.aulaandroid.ui.model.KeyboardTab
import io.github.hoadev69.aulaandroid.ui.model.LightingEffectDraft
import io.github.hoadev69.aulaandroid.ui.model.MouseTab
import io.github.hoadev69.aulaandroid.ui.model.PaintTool
import io.github.hoadev69.aulaandroid.ui.theme.AulaStudioTheme
import io.github.hoadev69.aulaandroid.ui.theme.StudioColors
import io.github.hoadev69.aulaandroid.usb.ConsoleLogEntry
import io.github.hoadev69.aulaandroid.usb.LogLevel
import io.github.hoadev69.aulaandroid.usb.UsbConnectionState
import io.github.hoadev69.aulaandroid.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var usbHostManager: UsbHostManager
    private lateinit var backupManager: ConfigBackupManager
    private lateinit var activityScope: CoroutineScope
    private lateinit var liveApplyEngine: LiveApplyEngine
    private lateinit var autoClockSync: AutoClockSyncCoordinator
    private lateinit var deviceStateSync: DeviceStateSyncCoordinator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        usbHostManager = UsbHostManager(applicationContext)
        backupManager = ConfigBackupManager(applicationContext)
        activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        liveApplyEngine = LiveApplyEngine(activityScope, usbHostManager, allowConnectedCandidate = true)
        autoClockSync = AutoClockSyncCoordinator(activityScope, usbHostManager)
        deviceStateSync = DeviceStateSyncCoordinator(activityScope, usbHostManager, liveApplyEngine, allowConnectedCandidate = true)
        activityScope.launch {
            usbHostManager.connectionState.collect { state ->
                val session = state.toActiveSession()
                liveApplyEngine.onSessionChanged(session)
                autoClockSync.onSessionChanged(session)
                deviceStateSync.onSessionChanged(session)
            }
        }
        usbHostManager.registerReceivers()

        handleUsbIntent(intent)

        setContent {
            AulaStudioTheme {
                AulaDeviceStudioAppShell(
                    usbHostManager = usbHostManager,
                    backupManager = backupManager,
                    liveApplyEngine = liveApplyEngine,
                    deviceStateSync = deviceStateSync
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
        deviceStateSync.dispose()
        autoClockSync.dispose()
        liveApplyEngine.cancelAll()
        activityScope.cancel()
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
            usbHostManager.scanAndConnect() // auto-connect already-plugged supported devices
        }
    }
}

/**
 * Desktop / Samsung DeX First AppShell with reactive bilingual (VI / EN) localization.
 */
@Composable
private fun AulaDeviceStudioAppShell(
    usbHostManager: UsbHostManager,
    backupManager: ConfigBackupManager,
    liveApplyEngine: LiveApplyEngine,
    deviceStateSync: DeviceStateSyncCoordinator
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    // Persisted application-level language state (no Activity restart, no state reset)
    var appLanguage by remember { mutableStateOf(AppLanguageStore.load(context)) }
    val strings = remember(appLanguage) { stringsForLanguage(appLanguage) }

    val connectionState by usbHostManager.connectionState.collectAsState()
    val discoveredDevices by usbHostManager.discoveredDevices.collectAsState()
    val logs by usbHostManager.logs.collectAsState()
    val syncSnapshot by deviceStateSync.snapshot.collectAsState()

    val registeredDrivers = remember { DeviceRegistry.allDrivers() }
    val connectedState = connectionState as? UsbConnectionState.Connected

    var destination by remember { mutableStateOf(AppDestination.HOME) }
    var selectedDriver by remember {
        mutableStateOf(
            connectedState?.device?.matchedDriver ?: registeredDrivers.first()
        )
    }
    var sidebarCollapsed by remember { mutableStateOf(false) }

    // Dedicated per-kind navigation states (preserved across language switches)
    var selectedMouseTab by remember { mutableStateOf(MouseTab.OVERVIEW) }
    var selectedKeyboardTab by remember { mutableStateOf(KeyboardTab.OVERVIEW) }

    LaunchedEffect(connectedState?.device?.matchedDriver?.profile?.id) {
        val matched = connectedState?.device?.matchedDriver
        if (matched != null) {
            selectedDriver = matched
        }
    }

    var deviceInfoMap by remember { mutableStateOf<Map<String, DeviceInfoResult>>(emptyMap()) }
    var perKeyDirty by remember { mutableStateOf(false) }
    var activeHardwareLightingMode by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(connectedState?.device?.device?.deviceId) {
        perKeyDirty = false
        activeHardwareLightingMode = null
    }
    LaunchedEffect(syncSnapshot.deviceInfo) {
        syncSnapshot.deviceInfo?.let { info ->
            deviceInfoMap = deviceInfoMap + (info.modelId to info)
        }
    }

    val profiles = remember(strings) {
        listOf(
            0 to strings.profileNameFmt(1),
            1 to strings.profileNameFmt(2),
            2 to strings.profileNameFmt(3)
        )
    }
    var activeProfileIndex by remember { mutableStateOf(0) }

    // Keyboard workspace state
    var perKeyColors by remember { mutableStateOf<Map<Int, Triple<Int, Int, Int>>>(emptyMap()) }
    var lightingDraft by remember { mutableStateOf(LightingEffectDraft()) }
    val engineStates by liveApplyEngine.featureStates.collectAsState()
    val kbLightingSync = engineStates[selectedDriver.profile.id to DeviceFeature.KB_LIGHTING]
    val kbPerKeySync = engineStates[selectedDriver.profile.id to DeviceFeature.KB_PER_KEY_RGB]
    LaunchedEffect(kbLightingSync?.status, kbLightingSync?.selectedValue) {
        if (kbLightingSync?.status == LiveApplyStatus.SENT_UNCONFIRMED ||
            kbLightingSync?.status == LiveApplyStatus.APPLIED
        ) {
            (kbLightingSync.selectedValue as? KbLightingConfig)?.let {
                activeHardwareLightingMode = it.mode
            }
        }
    }
    LaunchedEffect(kbPerKeySync?.status, kbPerKeySync?.selectedValue) {
        if (kbPerKeySync?.status == LiveApplyStatus.SENT_UNCONFIRMED ||
            kbPerKeySync?.status == LiveApplyStatus.APPLIED
        ) {
            perKeyDirty = false
            activeHardwareLightingMode = S75ProProfile.USER_LIGHT_MODE
        }
    }
    LaunchedEffect(syncSnapshot.featureValues) {
        @Suppress("UNCHECKED_CAST")
        val syncedRgb = syncSnapshot.featureValues[DeviceFeature.KB_PER_KEY_RGB] as? Map<Int, Triple<Int, Int, Int>>
        if (syncedRgb != null && !perKeyDirty) {
            perKeyColors = syncedRgb
        }
    }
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
                    Toast.makeText(context, strings.toastLoadErrorFmt(err.message ?: ""), Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(context, strings.toastExportedFileFmt(src.name), Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    usbHostManager.log(LogLevel.ERROR, "Export failed: ${err.message}")
                }
            }
        }
    }

    val triggerExportLatest: () -> Unit = {
        val latest = runCatching { backupManager.listBackupFiles().firstOrNull() }.getOrNull()
        if (latest == null) {
            Toast.makeText(context, strings.toastNoSavedBackup, Toast.LENGTH_SHORT).show()
        } else {
            pendingExportFile = latest
            exportBackupLauncher.launch(latest.name)
        }
    }

    val triggerExportDescriptorsJson: (String) -> Unit = { json ->
        runCatching {
            val outFile = File(context.cacheDir, "aula_usb_descriptors.json")
            outFile.writeText(json)
            pendingExportFile = outFile
            exportBackupLauncher.launch(outFile.name)
        }.onFailure { err ->
            usbHostManager.log(LogLevel.ERROR, "Descriptor JSON export failed: ${err.message}")
            Toast.makeText(context, "Copied descriptor JSON to clipboard", Toast.LENGTH_SHORT).show()
        }
    }

    val triggerReadInfo: (DeviceDriver) -> Unit = { drv ->
        if (connectedState == null) {
            Toast.makeText(context, strings.toastConnectUsbFirst, Toast.LENGTH_SHORT).show()
        } else if ((connectedState.device.matchedDriver ?: connectedState.device.candidateDriver)?.profile?.id == drv.profile.id) {
            deviceStateSync.refresh(connectionState.toActiveSession())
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
            Toast.makeText(context, strings.toastConnectUsbFirst, Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(context, strings.toastSavedFileFmt(saved.jsonFile.name), Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    usbHostManager.log(LogLevel.ERROR, "Backup error: ${e.message}")
                    Toast.makeText(context, strings.toastErrorFmt(e.message ?: ""), Toast.LENGTH_SHORT).show()
                } finally {
                    isBusy = false
                }
            }
        }
    }

    val showNotice: (String) -> Unit = { msg ->
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        val s = I18n.S

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = StudioColors.Background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Desktop App Header
                AppHeader(
                    onRescanUsb = { usbHostManager.scanAndConnect(userInitiated = true) },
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
                            val targetDeviceId = io.github.hoadev69.aulaandroid.usb.selectSidebarTargetDeviceId(
                                activeDriverId = connectedState?.device?.matchedDriver?.profile?.id,
                                clickedDriverId = drv.profile.id,
                                candidates = discoveredDevices.map {
                                    io.github.hoadev69.aulaandroid.usb.UsbCandidate(
                                        deviceId = it.device.deviceId,
                                        driverId = it.matchedDriver?.profile?.id,
                                        linkRole = it.linkRole,
                                    )
                                },
                            )
                            val targetUsb = targetDeviceId?.let { id ->
                                discoveredDevices.firstOrNull { it.device.deviceId == id }
                            }
                            if (targetUsb != null && connectedState?.device?.device?.deviceId != targetUsb.device.deviceId) {
                                usbHostManager.connectToDevice(targetUsb.device)
                            }
                        },
                        onRescanUsb = { usbHostManager.scanAndConnect(userInitiated = true) }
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
                                onRescanUsb = { usbHostManager.scanAndConnect(userInitiated = true) },
                                onConnectSpecificUsb = { dev -> usbHostManager.connectToDevice(dev) },
                                onDisconnectUsb = { usbHostManager.disconnect() },
                                onInspectCandidateUsb = { cand ->
                                    selectedDriver = cand
                                    selectedMouseTab = MouseTab.DEVICE
                                    destination = AppDestination.DEVICE
                                }
                            )

                            AppDestination.DEVICE -> {
                                if (selectedDriver.profile.kind == DeviceKind.MOUSE) {
                                    MouseShell(
                                        driver = selectedDriver,
                                        connectionState = connectionState,
                                        liveApplyEngine = liveApplyEngine,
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
                                        isBusy = isBusy,
                                        discoveredDevices = discoveredDevices,
                                        onExportDescriptorsJson = triggerExportDescriptorsJson,
                                        onConnectUsbDevice = { dev -> usbHostManager.connectToDevice(dev) },
                                        syncFeatureValues = syncSnapshot.featureValues
                                    )
                                } else {
                                    KeyboardShell(
                                        driver = selectedDriver,
                                        scope = scope,
                                        usbHostManager = usbHostManager,
                                        liveApplyEngine = liveApplyEngine,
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
                                                showNotice(s.toastConnectKeyboardFirst)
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
                                                        showNotice(s.toastAppliedKeyboard)
                                                        perKeyDirty = false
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
                                        lightingDraft = lightingDraft,
                                        onUpdateLightingDraft = { lightingDraft = it },
                                        activeHardwareLightingMode = activeHardwareLightingMode,
                                        onUpdatePerKeyColors = {
                                            perKeyDirty = true
                                            perKeyColors = it
                                        },
                                        selectedKeys = selectedKeys,
                                        selectedKeycode = selectedKeycode,
                                        onSelectAllKeys = {
                                            selectedKeys = S75ProProfile.LAYOUT.map { it.code }.toSet()
                                        },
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
                                                PaintTool.BRUSH -> {
                                                    perKeyDirty = true
                                                    perKeyColors = perKeyColors + (code to primaryColor)
                                                }
                                                PaintTool.FILL_ALL -> {
                                                    perKeyDirty = true
                                                    val all = S75ProProfile.LAYOUT.map { it.code }
                                                    perKeyColors = all.associateWith { primaryColor }
                                                }
                                                PaintTool.ERASER -> {
                                                    perKeyDirty = true
                                                    perKeyColors = perKeyColors - code
                                                }
                                                PaintTool.SELECT -> {
                                                    selectedKeycode = code
                                                    selectedKeys = setOf(code)
                                                }
                                            }
                                        },
                                        onKeyRightClick = { code ->
                                            selectedKeycode = code
                                            if (perKeyColors.containsKey(code)) {
                                                perKeyDirty = true
                                                perKeyColors = perKeyColors - code
                                            }
                                        },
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
                                        onSetBusy = { isBusy = it },
                                        discoveredDevices = discoveredDevices,
                                        onExportDescriptorsJson = triggerExportDescriptorsJson
                                    )
                                }
                            }

                            AppDestination.APP_SETTINGS -> AppSettingsWorkspace(
                                appLanguage = appLanguage,
                                onSelectLanguage = { newLang ->
                                    appLanguage = newLang
                                    AppLanguageStore.save(context, newLang)
                                },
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
                title = { Text(s.dlgFlashTitle, color = StudioColors.TextPrimary) },
                text = {
                    val roleLabel = if (activeLinkRole == LinkRole.USB) s.statusUsbWired else s.statusWireless24G
                    Text(
                        s.dlgFlashBodyFmt(
                            snap.modelId,
                            snap.rawBlocks.keys.joinToString(),
                            selectedDriver.profile.name,
                            roleLabel
                        ),
                        color = StudioColors.TextSecondary
                    )
                },
                confirmButton = {
                    PrimaryActionButton(
                        text = s.dlgFlashConfirm,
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
                        Text(s.commonCancel, color = StudioColors.TextSecondary)
                    }
                }
            )
        }

        // Restore Defaults / Factory Reset Dialog
        if (showRestoreDefaultDialog) {
            AlertDialog(
                onDismissRequest = { showRestoreDefaultDialog = false },
                containerColor = StudioColors.Panel,
                title = { Text(s.dlgRestoreTitle, color = StudioColors.TextPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            s.dlgRestoreBodyFmt(selectedDriver.profile.name),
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
                                s.dlgFullFactoryCheck,
                                fontSize = 13.sp,
                                color = StudioColors.TextPrimary
                            )
                        }
                    }
                },
                confirmButton = {
                    PrimaryActionButton(
                        text = s.dlgRestoreConfirm,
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
                        Text(s.commonCancel, color = StudioColors.TextSecondary)
                    }
                }
            )
        }

        // Raw Hex & Packet Debugger Modal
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
                    Toast.makeText(context, s.toastCopiedLogsFmt(logs.size), Toast.LENGTH_SHORT).show()
                },
                onClearLogs = { usbHostManager.clearLogs() },
                onDismiss = { showHexConsoleDialog = false }
            )
        }
    }
}

@Composable
private fun AppSettingsWorkspace(
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    drivers: List<DeviceDriver>,
    logCount: Int,
    onOpenHexConsole: () -> Unit,
    onClearLogs: () -> Unit
) {
    val s = I18n.S

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        PageHeader(
            title = s.settingsPageTitle,
            subtitle = s.settingsPageSubtitle,
            category = s.settingsCategory
        )

        // Language Selector Card (Section 2 specification)
        SettingsCard(title = s.settingsLanguageCardTitle) {
            SettingRow(
                label = s.settingsLanguageLabel,
                description = s.settingsLanguageDesc
            ) {
                StudioSelect(
                    options = AppLanguage.entries.map { lang -> lang to lang.selectorLabel },
                    selected = appLanguage,
                    onSelect = onSelectLanguage,
                    minWidth = 190.dp
                )
            }
        }

        SettingsCard(title = s.settingsInterfaceTitle) {
            SettingRow(label = s.settingsThemeLabel, description = s.settingsThemeDesc) {
                Text(s.settingsThemeValue, fontSize = 13.sp, color = StudioColors.TextPrimary)
            }
            SettingRow(label = s.settingsAccentLabel, description = s.settingsAccentDesc) {
                Text(s.settingsAccentValue, fontSize = 13.sp, color = StudioColors.PrimaryLight)
            }
            SettingRow(label = s.settingsWindowModeLabel, description = s.settingsWindowModeDesc) {
                Text(s.settingsWindowModeValue, fontSize = 13.sp, color = StudioColors.TextSecondary)
            }
        }

        SettingsCard(title = s.settingsDriversTitle(drivers.size)) {
            drivers.forEach { drv ->
                val p = drv.profile
                val kindLabel = if (p.kind == DeviceKind.MOUSE) s.deviceKindMouse else s.deviceKindKeyboard
                SettingRow(
                    label = "${p.brand} ${p.name}",
                    description = s.settingsDriverDescFmt(kindLabel, p.protocolName)
                ) {
                    Text(
                        text = if (p.verified) s.statusVerified else s.statusStubFoundation,
                        fontSize = 12.sp,
                        color = if (p.verified) StudioColors.AccentGreen else StudioColors.AccentAmber
                    )
                }
            }
        }

        SettingsCard(title = s.settingsDiagnosticsTitle(logCount)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryActionButton(text = s.devOpenHexConsoleBtn, onClick = onOpenHexConsole)
                SecondaryActionButton(text = s.settingsClearLogsBtn, enabled = logCount > 0, onClick = onClearLogs)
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
    val s = I18n.S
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
                            text = s.hexModalTitle,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StudioColors.TextPrimary
                        )
                        Text(
                            text = s.hexModalSubtitleFmt(
                                activeDriver.profile.brand,
                                activeDriver.profile.name,
                                activeDriver.profile.protocolName
                            ),
                            fontSize = 12.sp,
                            color = StudioColors.TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = s.commonClose, tint = StudioColors.TextSecondary)
                    }
                }

                HorizontalDivider(color = StudioColors.Border)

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
                            options = presets.map { it to s.trDynamic(it.title) },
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
                        label = { Text(s.hexReportIdLabel) },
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
                        label = { Text(s.hexPayloadLabel) },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryActionButton(
                        text = s.hexSendTxBtn,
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.hexLiveStreamHeader(logs.size),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = StudioColors.TextMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryActionButton(
                            text = s.commonCopy,
                            icon = Icons.Default.ContentCopy,
                            enabled = logs.isNotEmpty(),
                            onClick = onCopyLogs
                        )
                        SecondaryActionButton(
                            text = s.commonClear,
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
                            text = s.hexEmptyLogs,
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
