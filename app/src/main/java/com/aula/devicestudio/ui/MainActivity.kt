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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aula.devicestudio.ui.model.StudioTab
import com.aula.devicestudio.ui.components.LightingPanel
import com.aula.devicestudio.ui.components.KeysMacroPanel
import com.aula.devicestudio.ui.components.ScreenPanel
import com.aula.devicestudio.ui.components.SettingsBackupPanel
import com.aula.devicestudio.ui.components.Sidebar
import com.aula.devicestudio.ui.components.TopActionBar
import androidx.compose.runtime.rememberCoroutineScope
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.model.DefaultProfiles
import com.aula.devicestudio.ui.model.PaintTool
import com.aula.devicestudio.ui.components.KeyboardView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import com.aula.devicestudio.backup.ConfigBackupManager
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceRegistry
import com.aula.devicestudio.protocol.DriverPresetAction
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.OnboardConfigSnapshot
import com.aula.devicestudio.protocol.TransferMode
import com.aula.devicestudio.usb.ConsoleLogEntry
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbConnectionState
import com.aula.devicestudio.usb.UsbDeviceSummary
import com.aula.devicestudio.usb.UsbHostManager
import com.aula.devicestudio.usb.UsbInterfaceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val StudioColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF082F49),
    secondary = Color(0xFFA78BFA),
    background = Color(0xFF090E1A),
    surface = Color(0xFF111827),
    surfaceVariant = Color(0xFF1E293B),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = Color(0xFFF87171)
)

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
            MaterialTheme(colorScheme = StudioColorScheme) {
                AulaDeviceStudioScreen(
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AulaDeviceStudioScreen(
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
    var selectedDriverOverride by remember { mutableStateOf<DeviceDriver?>(null) }

    val connectedState = connectionState as? UsbConnectionState.Connected
    val activeDriver: DeviceDriver = remember(connectedState, selectedDriverOverride) {
        selectedDriverOverride
            ?: connectedState?.device?.matchedDriver
            ?: registeredDrivers.first()
    }
    val activeLinkRole: LinkRole = connectedState?.device?.linkRole ?: LinkRole.USB
    val isConnected = connectedState != null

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
    var presetMenuExpanded by remember { mutableStateOf(false) }

    var savedBackups by remember {
        mutableStateOf(runCatching { backupManager.listBackupFiles() }.getOrElse { emptyList() })
    }
    var selectedBackupFile by remember { mutableStateOf(savedBackups.firstOrNull()) }
    var backupMenuExpanded by remember { mutableStateOf(false) }

    var pendingWriteSnapshot by remember { mutableStateOf<OnboardConfigSnapshot?>(null) }
    var showRestoreDefaultDialog by remember { mutableStateOf(false) }
    var fullFactoryReset by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf(StudioTab.OVERVIEW) }
    var sidebarCollapsed by remember { mutableStateOf(false) }
    var activeProfileIndex by remember { mutableStateOf(0) }
    var perKeyColors by remember { mutableStateOf<Map<Int, Triple<Int, Int, Int>>>(emptyMap()) }
    var selectedKeys by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedKeycode by remember { mutableStateOf<Int?>(null) }
    var activeLayer by remember { mutableStateOf("Base") }
    var paintTool by remember { mutableStateOf(PaintTool.SELECT) }
    var primaryColor by remember { mutableStateOf(Triple(0, 229, 255)) }
    var keymapBase by remember { mutableStateOf<Map<Int, S75ProProfile.KeyAction>>(emptyMap()) }
    var keymapFn by remember { mutableStateOf<Map<Int, S75ProProfile.KeyAction>>(emptyMap()) }
    val macros by remember { mutableStateOf(DefaultProfiles.INITIAL.firstOrNull()?.macros ?: emptyList()) }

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
                        "Đã nạp backup model=${snap.modelId}, blocks=${snap.rawBlocks.keys}"
                    )
                }.onFailure { err ->
                    usbHostManager.log(LogLevel.ERROR, "Đọc file backup lỗi: ${err.message}")
                    Toast.makeText(context, "Lỗi: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { targetUri: Uri? ->
        val src = selectedBackupFile
        if (targetUri != null && src != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching { backupManager.exportFileToUri(src, targetUri) }
                }
                res.onSuccess {
                    usbHostManager.log(LogLevel.INFO, "Đã export backup '${src.name}' thành công.")
                    Toast.makeText(context, "Đã export ${src.name}", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    usbHostManager.log(LogLevel.ERROR, "Export lỗi: ${err.message}")
                }
            }
        }
    }

    val parseReportId: () -> Int = {
        reportIdHex.trim().removePrefix("0x").removePrefix("0X").toIntOrNull(16)?.and(0xFF) ?: 0
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AULA Device Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Active Driver: ${activeDriver.profile.brand} ${activeDriver.profile.name} (${activeDriver.profile.protocolName})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    IconButton(onClick = { usbHostManager.scanAndConnect() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Quét lại USB")
                    }
                }
            )
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(12.dp)
        ) {
            // Sidebar navigation
            Sidebar(
                currentTab = currentTab,
                onTabSelected = { currentTab = it },
                collapsed = sidebarCollapsed,
                onToggleCollapse = { sidebarCollapsed = !sidebarCollapsed },
                activeDriver = activeDriver,
                connectionState = connectionState,
                discoveredDevices = discoveredDevices,
                onScanAndConnect = { usbHostManager.scanAndConnect() },
                onDisconnect = { usbHostManager.disconnect() }
            )
            // Main content area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 8.dp)
            ) {
                // Top Action Bar (DeX Top Bar)
                TopActionBar(
                    activeProfileIndex = activeProfileIndex,
                    onSelectProfile = { activeProfileIndex = it },
                    onQuickBackup = {
                        if (!isConnected) {
                            Toast.makeText(context, "Chưa kết nối thiết bị USB", Toast.LENGTH_SHORT).show()
                            return@TopActionBar
                        }
                        isBusy = true
                        scope.launch {
                            try {
                                val saved = withContext(Dispatchers.IO) {
                                    val snap = activeDriver.dumpOnboardConfig(usbHostManager, activeLinkRole)
                                    backupManager.saveSnapshot(snap)
                                }
                                savedBackups = backupManager.listBackupFiles()
                                selectedBackupFile = saved.jsonFile
                                usbHostManager.log(LogLevel.INFO, "Đã sao lưu nhanh: ${saved.jsonFile.name}")
                                Toast.makeText(context, "Đã lưu ${saved.jsonFile.name}", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Lỗi sao lưu nhanh: ${e.message}")
                                Toast.makeText(context, "Lỗi: ${e.message}", Toast.LENGTH_SHORT).show()
                            } finally {
                                isBusy = false
                            }
                        }
                    },
                    onRestoreDefaults = { showRestoreDefaultDialog = true },
                    onApplyToDevice = {
                        if (!isConnected) {
                            Toast.makeText(context, "Chưa kết nối thiết bị USB", Toast.LENGTH_SHORT).show()
                            return@TopActionBar
                        }
                        isBusy = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    val s75 = activeDriver as? com.aula.devicestudio.protocol.s75pro.S75ProDriver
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
                                        usbHostManager.log(LogLevel.INFO, "Đã áp dụng toàn bộ cấu hình Profile ${activeProfileIndex + 1} xuống bàn phím.")
                                    }
                                }
                                Toast.makeText(context, "Đã áp dụng vào bàn phím", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Lỗi áp dụng: ${e.message}")
                            } finally {
                                isBusy = false
                            }
                        }
                    },
                    onToggleHexConsole = {
                        currentTab = if (currentTab == StudioTab.HEX_CONSOLE) StudioTab.OVERVIEW else StudioTab.HEX_CONSOLE
                    },
                    isConsoleOpen = currentTab == StudioTab.HEX_CONSOLE,
                    consoleLogCount = logs.size,
                    isBusy = isBusy,
                    isConnected = isConnected
                )

                Spacer(Modifier.height(10.dp))

                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val isWide = maxWidth >= 840.dp
                    when (currentTab) {
                        StudioTab.OVERVIEW -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                KeyboardView(
                                    perKeyColors = perKeyColors,
                                    selectedKeys = selectedKeys,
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
                                                val all = com.aula.devicestudio.protocol.s75pro.S75ProProfile.LAYOUT.map { it.code }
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
                                    paintTool = paintTool,
                                    onSelectPaintTool = { paintTool = it },
                                    primaryColor = primaryColor
                                )

                                // Device Status and Quick Actions Card
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Thông tin thiết bị (${activeDriver.profile.name})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Button(
                                                onClick = {
                                                    isBusy = true
                                                    scope.launch {
                                                        try {
                                                            val info = withContext(Dispatchers.IO) {
                                                                activeDriver.readDeviceInfo(usbHostManager, activeLinkRole)
                                                            }
                                                            val summary = buildString {
                                                                append("Thông tin ${info.modelId} (${info.linkRole.label}): ")
                                                                info.batteryPercent?.let { append("Pin=$it% ") }
                                                                info.firmware?.let { append("FW=$it ") }
                                                                info.notes.forEach { append("\n• $it") }
                                                            }
                                                            usbHostManager.log(LogLevel.INFO, summary)
                                                        } catch (e: Exception) {
                                                            usbHostManager.log(LogLevel.ERROR, "Lỗi đọc thông tin: ${e.message}")
                                                        } finally {
                                                            isBusy = false
                                                        }
                                                    }
                                                },
                                                enabled = isConnected && !isBusy
                                            ) {
                                                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Đọc thông tin", fontSize = 12.sp)
                                            }
                                        }

                                        Text(
                                            text = "Giao thức: ${activeDriver.profile.protocolName} • Kết nối: ${activeLinkRole.label} • VID/PID: ${activeDriver.profile.usbIds.firstOrNull()?.vidHex ?: "0x0C45"}:${activeDriver.profile.usbIds.firstOrNull()?.pidHex ?: "0x800A"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                RegisteredDevicesCard(
                                    drivers = registeredDrivers,
                                    activeDriver = activeDriver,
                                    onSelectDriver = { driver: DeviceDriver ->
                                        selectedDriverOverride = driver
                                        usbHostManager.log(
                                            LogLevel.INFO,
                                            "Đã chọn driver thủ công: ${driver.profile.brand} ${driver.profile.name} (${driver.profile.protocolName})"
                                        )
                                    }
                                )
                            }
                        }

                        StudioTab.LIGHTING -> {
                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        KeyboardView(
                                            perKeyColors = perKeyColors,
                                            selectedKeys = selectedKeys,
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
                                                        val all = com.aula.devicestudio.protocol.s75pro.S75ProProfile.LAYOUT.map { it.code }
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
                                            paintTool = paintTool,
                                            onSelectPaintTool = { paintTool = it },
                                            primaryColor = primaryColor
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        LightingPanel(
                                            driver = activeDriver,
                                            scope = scope,
                                            usbHostManager = usbHostManager,
                                            linkRole = activeLinkRole,
                                            perKeyColors = perKeyColors,
                                            onUpdatePerKeyColors = { perKeyColors = it },
                                            primaryColor = primaryColor,
                                            onSelectPrimaryColor = { primaryColor = it },
                                            paintTool = paintTool,
                                            onSelectPaintTool = { paintTool = it },
                                            isBusy = isBusy,
                                            onSetBusy = { isBusy = it }
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    KeyboardView(
                                        perKeyColors = perKeyColors,
                                        selectedKeys = selectedKeys,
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
                                                    val all = com.aula.devicestudio.protocol.s75pro.S75ProProfile.LAYOUT.map { it.code }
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
                                        paintTool = paintTool,
                                        onSelectPaintTool = { paintTool = it },
                                        primaryColor = primaryColor
                                    )
                                    LightingPanel(
                                        driver = activeDriver,
                                        scope = scope,
                                        usbHostManager = usbHostManager,
                                        linkRole = activeLinkRole,
                                        perKeyColors = perKeyColors,
                                        onUpdatePerKeyColors = { perKeyColors = it },
                                        primaryColor = primaryColor,
                                        onSelectPrimaryColor = { primaryColor = it },
                                        paintTool = paintTool,
                                        onSelectPaintTool = { paintTool = it },
                                        isBusy = isBusy,
                                        onSetBusy = { isBusy = it }
                                    )
                                }
                            }
                        }

                        StudioTab.KEYS_MACRO -> {
                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        KeyboardView(
                                            perKeyColors = perKeyColors,
                                            selectedKeys = selectedKeys,
                                            onKeyClick = { code, isMulti ->
                                                selectedKeycode = code
                                                selectedKeys = if (isMulti) {
                                                    if (selectedKeys.contains(code)) selectedKeys - code else selectedKeys + code
                                                } else {
                                                    setOf(code)
                                                }
                                            },
                                            onKeyPaint = { code ->
                                                selectedKeycode = code
                                                selectedKeys = setOf(code)
                                            },
                                            onKeyRightClick = { code -> selectedKeycode = code },
                                            activeLayer = activeLayer,
                                            paintTool = paintTool,
                                            onSelectPaintTool = { paintTool = it },
                                            primaryColor = primaryColor
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        KeysMacroPanel(
                                            driver = activeDriver,
                                            scope = scope,
                                            usbHostManager = usbHostManager,
                                            linkRole = activeLinkRole,
                                            selectedKeycode = selectedKeycode,
                                            activeLayer = activeLayer,
                                            onSelectLayer = { activeLayer = it },
                                            keymapActions = if (activeLayer == "Fn") keymapFn else keymapBase,
                                            onAssignKeyAction = { code, action ->
                                                if (activeLayer == "Fn") {
                                                    keymapFn = keymapFn + (code to action)
                                                } else {
                                                    keymapBase = keymapBase + (code to action)
                                                }
                                            },
                                            macros = macros,
                                            isBusy = isBusy,
                                            onSetBusy = { isBusy = it }
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    KeyboardView(
                                        perKeyColors = perKeyColors,
                                        selectedKeys = selectedKeys,
                                        onKeyClick = { code, isMulti ->
                                            selectedKeycode = code
                                            selectedKeys = if (isMulti) {
                                                if (selectedKeys.contains(code)) selectedKeys - code else selectedKeys + code
                                            } else {
                                                setOf(code)
                                            }
                                        },
                                        onKeyPaint = { code ->
                                            selectedKeycode = code
                                            selectedKeys = setOf(code)
                                        },
                                        onKeyRightClick = { code -> selectedKeycode = code },
                                        activeLayer = activeLayer,
                                        paintTool = paintTool,
                                        onSelectPaintTool = { paintTool = it },
                                        primaryColor = primaryColor
                                    )
                                    KeysMacroPanel(
                                        driver = activeDriver,
                                        scope = scope,
                                        usbHostManager = usbHostManager,
                                        linkRole = activeLinkRole,
                                        selectedKeycode = selectedKeycode,
                                        activeLayer = activeLayer,
                                        onSelectLayer = { activeLayer = it },
                                        keymapActions = if (activeLayer == "Fn") keymapFn else keymapBase,
                                        onAssignKeyAction = { code, action ->
                                            if (activeLayer == "Fn") {
                                                keymapFn = keymapFn + (code to action)
                                            } else {
                                                keymapBase = keymapBase + (code to action)
                                            }
                                        },
                                        macros = macros,
                                        isBusy = isBusy,
                                        onSetBusy = { isBusy = it }
                                    )
                                }
                            }
                        }

                        StudioTab.SCREEN -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ScreenPanel(
                                    driver = activeDriver,
                                    scope = scope,
                                    usbHostManager = usbHostManager,
                                    linkRole = activeLinkRole,
                                    isBusy = isBusy,
                                    onSetBusy = { isBusy = it }
                                )
                            }
                        }

                        StudioTab.SETTINGS_BACKUP -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SettingsBackupPanel(
                                    backupManager = backupManager,
                                    usbHostManager = usbHostManager,
                                    scope = scope,
                                    activeDriver = activeDriver,
                                    linkRole = activeLinkRole,
                                    isBusy = isBusy,
                                    onSetBusy = { isBusy = it },
                                    onOpenBackupFile = {
                                        openBackupLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                                    },
                                    onExportBackupFile = { file ->
                                        exportBackupLauncher.launch(file.name)
                                    },
                                    onRestoreDefaultsRequested = {
                                        showRestoreDefaultDialog = true
                                    }
                                )
                            }
                        }

                        StudioTab.HEX_CONSOLE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Raw Hex Test & Packet Debugger card
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Raw Hex Test & Packet Debugger",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            TransferMode.entries.forEach { mode ->
                                                FilterChip(
                                                    selected = transferMode == mode,
                                                    onClick = { transferMode = mode },
                                                    label = { Text(mode.label, fontSize = 12.sp) }
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(modifier = Modifier.weight(2f)) {
                                                OutlinedButton(
                                                    onClick = { presetMenuExpanded = true },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "Preset: ${selectedPreset?.title ?: "Tùy chỉnh"}",
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                                DropdownMenu(
                                                    expanded = presetMenuExpanded,
                                                    onDismissRequest = { presetMenuExpanded = false }
                                                ) {
                                                    presets.forEach { preset ->
                                                        DropdownMenuItem(
                                                            text = {
                                                                Column {
                                                                    Text(preset.title, fontWeight = FontWeight.Medium)
                                                                    Text(
                                                                        preset.description,
                                                                        style = MaterialTheme.typography.bodySmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            },
                                                            onClick = {
                                                                selectedPreset = preset
                                                                transferMode = preset.transferMode
                                                                reportIdHex = "%02X".format(preset.reportId)
                                                                rawHexInput = preset.sampleHex
                                                                presetMenuExpanded = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = reportIdHex,
                                                onValueChange = { if (it.length <= 4) reportIdHex = it.uppercase() },
                                                label = { Text("rId") },
                                                prefix = { Text("0x") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        OutlinedTextField(
                                            value = rawHexInput,
                                            onValueChange = { rawHexInput = it },
                                            label = { Text("Raw Hex TX") },
                                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                            minLines = 3,
                                            maxLines = 5,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Button(
                                            onClick = {
                                                val packet = runCatching {
                                                    val raw = UsbHostManager.parseHexString(rawHexInput)
                                                    val targetSize = if (transferMode == TransferMode.FEATURE_REPORT && raw.size < 64) 64 else raw.size
                                                    if (raw.size == targetSize) raw else raw.copyOf(targetSize)
                                                }.getOrElse { err ->
                                                    usbHostManager.log(LogLevel.ERROR, "Lỗi Hex: ${err.message}")
                                                    Toast.makeText(context, err.message, Toast.LENGTH_SHORT).show()
                                                    return@Button
                                                }
                                                val rId = parseReportId()
                                                isBusy = true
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
                                                        usbHostManager.log(LogLevel.ERROR, "Lỗi gửi test: ${e.message}")
                                                    } finally {
                                                        isBusy = false
                                                    }
                                                }
                                            },
                                            enabled = isConnected && !isBusy,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Gửi Raw Hex Test")
                                        }
                                    }
                                }

                                HexConsoleCard(
                                    logs = logs,
                                    onCopyLog = {
                                        clipboard.setText(AnnotatedString(usbHostManager.formatLogsForClipboard()))
                                        Toast.makeText(context, "Đã copy ${logs.size} dòng log", Toast.LENGTH_SHORT).show()
                                    },
                                    onClearLog = { usbHostManager.clearLogs() }
                                )
                            }
                        }
                    }
                }
            }
    }

    pendingWriteSnapshot?.let { snap ->
        AlertDialog(
            onDismissRequest = { pendingWriteSnapshot = null },
            title = { Text("Xác nhận ghi cấu hình") },
            text = {
                Text(
                    "Ghi cấu hình từ snapshot '${snap.modelId}' (${snap.rawBlocks.keys.joinToString()}) " +
                        "xuống thiết bị qua driver ${activeDriver.profile.name} (${activeLinkRole.label})?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toWrite = snap
                        pendingWriteSnapshot = null
                        isBusy = true
                        scope.launch {
                            try {
                                val ok = withContext(Dispatchers.IO) {
                                    activeDriver.writeConfig(usbHostManager, activeLinkRole, toWrite)
                                }
                                usbHostManager.log(
                                    if (ok) LogLevel.INFO else LogLevel.WARN,
                                    if (ok) "Ghi cấu hình từ backup hoàn tất." else "Ghi cấu hình chưa thực hiện được."
                                )
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Lỗi ghi cấu hình: ${e.message}")
                            } finally {
                                isBusy = false
                            }
                        }
                    }
                ) { Text("Ghi ngay") }
            },
            dismissButton = {
                TextButton(onClick = { pendingWriteSnapshot = null }) { Text("Hủy") }
            }
        )
    }

    if (showRestoreDefaultDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDefaultDialog = false },
            title = { Text("Khôi phục mặc định") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Đưa Keymap, Macro, Settings và hiệu ứng LED của ${activeDriver.profile.name} về mặc định?"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { fullFactoryReset = !fullFactoryReset }
                    ) {
                        Checkbox(
                            checked = fullFactoryReset,
                            onCheckedChange = { fullFactoryReset = it }
                        )
                        Text("Factory Reset đầy đủ (xóa cả Per-Key RGB & Side Bar)", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val factory = fullFactoryReset
                        showRestoreDefaultDialog = false
                        isBusy = true
                        scope.launch {
                            try {
                                val ok = withContext(Dispatchers.IO) {
                                    activeDriver.restoreDefaults(usbHostManager, activeLinkRole, factory)
                                }
                                usbHostManager.log(
                                    if (ok) LogLevel.INFO else LogLevel.WARN,
                                    if (ok) "Đã khôi phục cấu hình mặc định (factory=$factory)." else "Khôi phục mặc định không khả dụng."
                                )
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Lỗi khôi phục: ${e.message}")
                            } finally {
                                isBusy = false
                            }
                        }
                    }
                ) { Text("Khôi phục") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDefaultDialog = false }) { Text("Hủy") }
            }
        )
    }
}
}

@Composable
fun UsbDeviceAndInterfaceCard(
    connectionState: UsbConnectionState,
    discoveredDevices: List<UsbDeviceSummary>,
    onScanAndConnect: () -> Unit,
    onConnectSpecificDevice: (UsbDevice) -> Unit,
    onSelectInterface: (Int) -> Unit,
    onDisconnect: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Usb, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Thiết bị USB OTG (${discoveredDevices.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                val (badgeText, badgeColor) = when (connectionState) {
                    is UsbConnectionState.Connected -> "Đã kết nối" to Color(0xFF22C55E)
                    is UsbConnectionState.AwaitingPermission -> "Chờ cấp quyền" to Color(0xFFF59E0B)
                    is UsbConnectionState.Disconnected -> "Chưa kết nối" to Color(0xFF64748B)
                }
                Surface(
                    color = badgeColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (discoveredDevices.isEmpty()) {
                Text(
                    text = "Chưa phát hiện thiết bị USB OTG nào. Hãy cắm AULA S75 Pro (dây USB hoặc đầu thu 2.4G) rồi bấm Quét.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    discoveredDevices.forEach { dev ->
                        val isActiveDev = (connectionState as? UsbConnectionState.Connected)
                            ?.device?.device?.deviceId == dev.device.deviceId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onConnectSpecificDevice(dev.device) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isActiveDev) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isActiveDev) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = "${dev.productName} (${dev.manufacturerName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "VID: ${dev.vidHex} (${dev.vendorId}) • PID: ${dev.pidHex} (${dev.productId})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = dev.matchedDriver?.let {
                                        "Khớp: ${it.profile.brand} ${it.profile.name} (${dev.linkRole.label})"
                                    } ?: "Chưa khớp model (Raw HID mode)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            val connected = connectionState as? UsbConnectionState.Connected
            if (connected != null) {
                Text(
                    text = "Danh sách UsbInterface (chạm để đổi interface thủ công):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    connected.device.interfaces.forEach { iface: UsbInterfaceInfo ->
                        InterfaceRow(
                            iface = iface,
                            isSelected = iface.index == connected.activeInterfaceIndex,
                            onClick = { onSelectInterface(iface.index) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onScanAndConnect, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Quét & Kết nối USB")
                }
                if (connected != null) {
                    OutlinedButton(onClick = onDisconnect) { Text("Ngắt") }
                }
            }
        }
    }
}

@Composable
fun InterfaceRow(
    iface: UsbInterfaceInfo,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color(0xFF0B1221),
        border = BorderStroke(
            1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Interface #${iface.index} (id=${iface.id}) • ${iface.classLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = "Sub=${iface.interfaceSubclass}, Proto=${iface.interfaceProtocol}" +
                    if (iface.isLikelyConfigInterface) " • Vendor/Config" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val epSummary = if (iface.endpoints.isEmpty()) {
                "Endpoints: Control Endpoint 0"
            } else {
                iface.endpoints.joinToString(" | ") { ep ->
                    "0x%02X %s %s (%dB)".format(ep.address, ep.directionLabel, ep.typeLabel, ep.maxPacketSize)
                }
            }
            Text(
                text = epSummary,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RegisteredDevicesCard(
    drivers: List<DeviceDriver>,
    activeDriver: DeviceDriver,
    onSelectDriver: (DeviceDriver) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Thiết bị đã đăng ký (${drivers.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            drivers.forEach { driver ->
                val p = driver.profile
                val selected = driver.profile.id == activeDriver.profile.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDriver(driver) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color(0xFF0B1221),
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${p.brand} ${p.name} (${p.kind.label})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (p.verified) "Verified • ${p.protocolName}" else "Stub • ${p.protocolName}",
                                fontSize = 11.sp,
                                color = if (p.verified) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                            )
                        }
                        Text(
                            text = p.tagline,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "USB IDs: " + p.usbIds.joinToString(" | ") {
                                "${it.vidHex}:${it.pidHex}(${it.role.name},if=${it.preferredInterface ?: "?"})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HexConsoleCard(
    logs: List<ConsoleLogEntry>,
    onCopyLog: () -> Unit,
    onClearLog: () -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) listState.animateScrollToItem(logs.lastIndex)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hex Console Log (${logs.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onCopyLog,
                        enabled = logs.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Log", fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = onClearLog,
                        enabled = logs.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Xóa", fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(Color(0xFF040710), RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                if (logs.isEmpty()) {
                    Text(
                        text = "Chưa có log TX/RX. Hãy cắm USB OTG để theo dõi gói tin thời gian thực.",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF64748B)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(logs) { entry ->
                            val color = when (entry.level) {
                                LogLevel.TX -> Color(0xFF38BDF8)
                                LogLevel.RX -> Color(0xFF4ADE80)
                                LogLevel.WARN -> Color(0xFFFBBF24)
                                LogLevel.ERROR -> Color(0xFFF87171)
                                LogLevel.INFO -> Color(0xFFCBD5E1)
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

fun resolveDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return uri.lastPathSegment
}
