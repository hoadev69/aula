package io.github.hoadev69.aulaandroid.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.hoadev69.aulaandroid.protocol.DeviceDriver
import io.github.hoadev69.aulaandroid.protocol.DeviceFeature
import io.github.hoadev69.aulaandroid.protocol.DeviceInfoResult
import io.github.hoadev69.aulaandroid.protocol.FeatureSyncState
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.LiveApplyEngine
import io.github.hoadev69.aulaandroid.protocol.LiveApplyStatus
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9DpiStagesUpdate
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9DpiUpdate
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9MouseLightingUpdate
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9PerfUpdate
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProfileSnapshot
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ValueMaps
import io.github.hoadev69.aulaandroid.ui.i18n.I18n
import io.github.hoadev69.aulaandroid.ui.model.MouseButtonSlot
import io.github.hoadev69.aulaandroid.ui.model.MouseTab
import io.github.hoadev69.aulaandroid.ui.model.MouseUiDraftState
import io.github.hoadev69.aulaandroid.ui.model.UserMacro
import io.github.hoadev69.aulaandroid.ui.theme.StudioColors
import io.github.hoadev69.aulaandroid.usb.HID_REPORT_DESCRIPTOR_NOT_AVAILABLE
import io.github.hoadev69.aulaandroid.usb.UsbConnectionState
import io.github.hoadev69.aulaandroid.usb.UsbDeviceSummary
import io.github.hoadev69.aulaandroid.usb.buildUsbDescriptorsJson
import io.github.hoadev69.aulaandroid.usb.classifyUsbInterface
import io.github.hoadev69.aulaandroid.usb.interfaceConfigSelectionStatus
import kotlin.math.roundToInt

/**
 * Dedicated 6-tab Mouse UI Shell (Overview, DPI, Buttons, Performance, Macros, Device) — Section 7,
 * fully localized via I18n.S.
 */
@Composable
fun MouseShell(
    driver: DeviceDriver,
    connectionState: UsbConnectionState,
    liveApplyEngine: LiveApplyEngine,
    deviceInfo: DeviceInfoResult?,
    selectedTab: MouseTab,
    onSelectTab: (MouseTab) -> Unit,
    activeProfileIndex: Int,
    profiles: List<Pair<Int, String>>,
    onSelectProfile: (Int) -> Unit,
    onImportJson: () -> Unit,
    onExportJson: () -> Unit,
    onReadDeviceInfo: () -> Unit,
    onDumpSnapshot: () -> Unit,
    onSelectUsbInterface: (Int) -> Unit,
    onOpenHexConsole: () -> Unit,
    onPlaceholderNotice: (String) -> Unit,
    macros: List<UserMacro>,
    onUpdateMacros: (List<UserMacro>) -> Unit,
    isBusy: Boolean,
    discoveredDevices: List<UsbDeviceSummary> = emptyList(),
    onExportDescriptorsJson: ((String) -> Unit)? = null,
    onConnectUsbDevice: ((android.hardware.usb.UsbDevice) -> Unit)? = null,
    syncFeatureValues: Map<DeviceFeature, Any> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val s = I18n.S
    var draft by remember(driver.profile.id) { mutableStateOf(MouseUiDraftState()) }
    LaunchedEffect(syncFeatureValues[DeviceFeature.MOUSE_DPI]) {
        val snap = syncFeatureValues[DeviceFeature.MOUSE_DPI] as? V9ProfileSnapshot ?: return@LaunchedEffect
        draft = draft.copy(
            dpiStages = snap.dpiStages.map { if (it.xDpi in 100..42000) it.xDpi else 800 },
            dpiYDpis = snap.dpiStages.map { if (it.yDpi in 100..42000) it.yDpi else 800 },
            dpiXyLocks = snap.dpiStages.map { it.xyLock },
            dpiColors = snap.dpiStages.map { Triple(it.colorR, it.colorG, it.colorB) },
            activeDpiStage = snap.dpiRank.coerceIn(0, 5),
            dpiStageCount = snap.dpiStages.count { it.enabled }.coerceIn(1, 6),
            dpiLedMode = snap.dpiEffectsIndex.coerceIn(0, 2),
            dpiLedBrightness = snap.dpiBrightness.coerceIn(0, 2),
            dpiLedSpeed = snap.dpiSpeed.coerceIn(0, 2),
            pollingRateHz = V9ValueMaps.pollingCodeToHz(snap.reportRate),
            liftOffMm = if (snap.liftHeight == 0) 7 else 20,
            motionSync = snap.mobileSync,
            angleSnapping = snap.linearCalibration,
            sensorRotation = snap.sensorRotation.coerceIn(0, 30),
            mouseLedIndex = snap.ledIndex.coerceIn(0, 5),
            mouseLedBrightness = snap.brightness.coerceIn(0, 4),
            mouseLedSpeed = snap.speed.coerceIn(0, 4),
            mouseLedColorful = snap.isColorful,
            clickDebounceMs = V9ValueMaps.debounceCodeToMs(snap.keyPressDelayCode),
            sleepSeconds = V9ValueMaps.deepSleepCodeToSeconds(snap.deepSleepSeconds)
        )
    }
    val featureStates by liveApplyEngine.featureStates.collectAsState()
    val dpiSyncState = featureStates[driver.profile.id to DeviceFeature.MOUSE_DPI]
        ?: liveApplyEngine.stateFor(driver, DeviceFeature.MOUSE_DPI)
    val connected = connectionState as? UsbConnectionState.Connected
    val isOnline = (connected?.device?.matchedDriver ?: connected?.device?.candidateDriver)?.profile?.id == driver.profile.id
    val linkRole = connected?.device?.linkRole

    val navTabs = remember(s) {
        MouseTab.entries.map { NavTabItem(id = it, title = it.localizedTitle(s), icon = it.icon) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ProfileToolbar(
            profiles = profiles,
            activeProfileIndex = activeProfileIndex,
            onSelectProfile = onSelectProfile,
            onImportJson = onImportJson,
            onExportJson = onExportJson,
            onQuickBackup = onDumpSnapshot,
            onApplyToDevice = null,
            isOnline = isOnline,
            isVerifiedDriver = driver.profile.verified,
            isBusy = isBusy,
            onPlaceholderNotice = onPlaceholderNotice
        )

        TabNavigation(
            tabs = navTabs,
            selectedTab = selectedTab,
            onSelectTab = onSelectTab
        )

        when (selectedTab) {
            MouseTab.OVERVIEW -> MouseOverviewSection(
                driver = driver,
                isOnline = isOnline,
                linkRole = linkRole,
                deviceInfo = deviceInfo,
                draft = draft,
                isBusy = isBusy,
                onReadDeviceInfo = onReadDeviceInfo,
                onUpdateLighting = { next, upd ->
                    draft = next
                    liveApplyEngine.submit(driver = driver, feature = DeviceFeature.MOUSE_LIGHTING, value = upd, debounceMs = 150L)
                }
            )
            MouseTab.DPI -> MouseDpiSection(
                driver = driver,
                draft = draft,
                dpiSyncState = dpiSyncState,
                onUpdateDraft = { next, feature, value, debounceMs ->
                    draft = next
                    val maxDpi = if (driver.profile.id == "v9proplus") 42000 else 26000
                    val minDpi = if (driver.profile.id == "v9proplus") 100 else 50
                    liveApplyEngine.submit(
                        driver = driver,
                        feature = feature,
                        value = value,
                        debounceMs = debounceMs,
                        validator = { v ->
                            when (v) {
                                is V9DpiUpdate -> if (v.xDpi !in minDpi..maxDpi) "DPI out of range ($minDpi..$maxDpi)" else null
                                is Int -> if (feature == DeviceFeature.MOUSE_DPI && v !in minDpi..maxDpi) "DPI out of range ($minDpi..$maxDpi)" else null
                                else -> null
                            }
                        }
                    )
                }
            )
            MouseTab.BUTTONS -> MouseButtonsSection(
                driver = driver,
                draft = draft,
                macros = macros,
                onUpdateDraft = { next, matrixEntries ->
                    draft = next
                    if (matrixEntries != null) {
                        liveApplyEngine.submit(driver = driver, feature = DeviceFeature.MOUSE_BUTTONS, value = matrixEntries)
                    }
                }
            )
            MouseTab.PERFORMANCE -> MousePerformanceSection(
                driver = driver,
                draft = draft,
                isWired = linkRole == LinkRole.USB,
                onUpdateDraft = { next, feature, value, debounceMs ->
                    draft = next
                    if (feature != null && value != null) {
                        liveApplyEngine.submit(driver = driver, feature = feature, value = value, debounceMs = debounceMs)
                    }
                }
            )
            MouseTab.MACROS -> MacrosWorkspacePanel(
                macros = macros,
                onUpdateMacros = { updated ->
                    onUpdateMacros(updated)
                    if (driver.profile.id == "v9proplus") {
                        val slots = (0 until 5).map { idx ->
                            val m = updated.getOrNull(idx)
                            io.github.hoadev69.aulaandroid.protocol.v9proplus.V9MacroSlot(
                                actions = m?.steps?.map { st ->
                                    io.github.hoadev69.aulaandroid.protocol.v9proplus.V9MacroAction(
                                        delayMs = st.ms,
                                        isDown = st.kind == "KEY_DOWN",
                                        keyTypeNibble = 0x00,
                                        hidKeyCode = st.code
                                    )
                                } ?: emptyList()
                            )
                        }
                        liveApplyEngine.submit(driver = driver, feature = DeviceFeature.MOUSE_MACRO, value = slots)
                    }
                },
                onPlaceholderNotice = onPlaceholderNotice
            )
            MouseTab.DEVICE -> DeviceHardwareSection(
                driver = driver,
                connectionState = connectionState,
                discoveredDevices = discoveredDevices,
                deviceInfo = deviceInfo,
                isOnline = isOnline,
                isBusy = isBusy,
                onReadDeviceInfo = onReadDeviceInfo,
                onDumpSnapshot = onDumpSnapshot,
                onRestoreDefaults = null,
                onSelectUsbInterface = onSelectUsbInterface,
                onOpenHexConsole = onOpenHexConsole,
                onExportDescriptorsJson = onExportDescriptorsJson,
                onConnectUsbDevice = onConnectUsbDevice
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MouseOverviewSection(
    driver: DeviceDriver,
    isOnline: Boolean,
    linkRole: LinkRole?,
    deviceInfo: DeviceInfoResult?,
    draft: MouseUiDraftState,
    isBusy: Boolean,
    onReadDeviceInfo: () -> Unit,
    onUpdateLighting: (MouseUiDraftState, V9MouseLightingUpdate) -> Unit
) {
    val s = I18n.S
    val p = driver.profile
    ContentGrid(
        leftWeight = 1.25f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = p.brand,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp,
                            color = StudioColors.TextMuted
                        )
                        Text(
                            text = p.name,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = StudioColors.TextPrimary
                        )
                        Text(
                            text = s.trDynamic(p.tagline),
                            fontSize = 13.sp,
                            color = StudioColors.TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ConnectionBadge(isOnline = isOnline, linkRole = linkRole)
                            BatteryIndicator(
                                percent = deviceInfo?.batteryPercent,
                                charging = deviceInfo?.charging ?: false
                            )
                            if (!p.verified) {
                                UnintegratedBadge(s.mouseStubBadge)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryActionButton(
                                text = s.mouseProbeReport,
                                icon = Icons.Default.Refresh,
                                enabled = isOnline && !isBusy,
                                onClick = onReadDeviceInfo
                            )
                        }
                    }

                    Surface(
                        color = StudioColors.InputBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.size(width = 180.dp, height = 180.dp)
                    ) {
                        DeviceAssetImage(
                            modelId = p.id,
                            kind = p.kind,
                            modifier = Modifier
                                .padding(14.dp)
                                .fillMaxSize()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricMiniCard(
                    label = s.mouseMetricDpiLabel,
                    value = "${draft.dpiStages.getOrElse(draft.activeDpiStage) { 800 }} DPI",
                    sub = s.mouseMetricStageSub(draft.activeDpiStage + 1, draft.dpiStageCount),
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    label = s.mouseMetricPollingLabel,
                    value = "${draft.pollingRateHz} Hz",
                    sub = if (draft.motionSync) s.mouseMotionSyncOn else s.mouseMotionSyncOff,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    label = s.mouseMetricProtocolLabel,
                    value = p.protocolName,
                    sub = if (p.verified) s.statusVerified else s.statusReadOnlyStub,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        rightContent = {
            SettingsCard(title = s.specsTitle) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    p.specs.forEach { (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = s.trDynamic(k), fontSize = 12.sp, color = StudioColors.TextMuted)
                            Text(text = s.trDynamic(v), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = StudioColors.TextPrimary)
                        }
                        HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f))
                    }
                }
            }

            if (p.id == "v9proplus") {
                SettingsCard(title = "Mouse Lighting (Evison)") {
                    StudioSelect(
                        label = "Effect",
                        options = listOf(0 to "Off", 1 to "Steady", 2 to "Breathing", 3 to "Neon", 4 to "Wave", 5 to "Flash"),
                        selected = draft.mouseLedIndex,
                        onSelect = { idx ->
                            val next = draft.copy(mouseLedIndex = idx)
                            onUpdateLighting(
                                next,
                                V9MouseLightingUpdate(idx, next.mouseLedBrightness, next.mouseLedSpeed, 1, next.mouseLedColorful, 255, 90, 31)
                            )
                        }
                    )
                    StudioSlider(
                        label = "Brightness",
                        valueText = "${draft.mouseLedBrightness} / 4",
                        value = draft.mouseLedBrightness.toFloat(),
                        onValueChange = { v ->
                            val b = v.roundToInt().coerceIn(0, 4)
                            val next = draft.copy(mouseLedBrightness = b)
                            onUpdateLighting(
                                next,
                                V9MouseLightingUpdate(next.mouseLedIndex, b, next.mouseLedSpeed, 1, next.mouseLedColorful, 255, 90, 31)
                            )
                        },
                        valueRange = 0f..4f,
                        steps = 3
                    )
                    StudioSlider(
                        label = "Speed",
                        valueText = "${draft.mouseLedSpeed} / 4",
                        value = draft.mouseLedSpeed.toFloat(),
                        onValueChange = { v ->
                            val sp = v.roundToInt().coerceIn(0, 4)
                            val next = draft.copy(mouseLedSpeed = sp)
                            onUpdateLighting(
                                next,
                                V9MouseLightingUpdate(next.mouseLedIndex, next.mouseLedBrightness, sp, 1, next.mouseLedColorful, 255, 90, 31)
                            )
                        },
                        valueRange = 0f..4f,
                        steps = 3
                    )
                    StudioToggle(
                        label = "Colorful",
                        checked = draft.mouseLedColorful,
                        onCheckedChange = { c ->
                            val next = draft.copy(mouseLedColorful = c)
                            onUpdateLighting(
                                next,
                                V9MouseLightingUpdate(next.mouseLedIndex, next.mouseLedBrightness, next.mouseLedSpeed, 1, c, 255, 90, 31)
                            )
                        }
                    )
                }
            }

            if (!deviceInfo?.notes.isNullOrEmpty()) {
                SettingsCard(title = s.mouseLastProbeTitle) {
                    deviceInfo?.notes?.forEach { note ->
                        Text(text = "• $note", fontSize = 12.sp, color = StudioColors.TextSecondary)
                    }
                }
            }
        }
    )
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = StudioColors.Panel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StudioColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = StudioColors.TextPrimary)
            Text(text = sub, fontSize = 11.sp, color = StudioColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MouseDpiSection(
    driver: DeviceDriver,
    draft: MouseUiDraftState,
    dpiSyncState: FeatureSyncState,
    onUpdateDraft: (MouseUiDraftState, DeviceFeature, Any, Long) -> Unit
) {
    val s = I18n.S
    val quickPresets = remember { listOf(400, 800, 1600, 3200, 6400) }
    ContentGrid(
        leftWeight = 1.45f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = s.dpiStagesTitle,
                subtitle = s.dpiStagesSubtitle,
                headerRight = {
                    if (driver.profile.verified || driver.capabilities()[DeviceFeature.MOUSE_DPI]?.verified == true) {
                        LiveApplyStatusBadge(dpiSyncState.status)
                    } else {
                        UnintegratedBadge(s.dpiUnintegratedBadge)
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    dpiSyncState.errorMessage?.let { err ->
                        Text(
                            text = err,
                            fontSize = 11.sp,
                            color = StudioColors.AccentRed
                        )
                    }
                    draft.dpiStages.forEachIndexed { idx, dpiVal ->
                        val inCycle = idx < draft.dpiStageCount
                        val isActive = idx == draft.activeDpiStage
                        val rgb = draft.dpiColors.getOrElse(idx) { Triple(255, 90, 31) }
                        val stageColor = Color(
                            rgb.first.coerceIn(0, 255),
                            rgb.second.coerceIn(0, 255),
                            rgb.third.coerceIn(0, 255)
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (inCycle) 1f else 0.45f),
                            color = if (isActive) StudioColors.PrimaryGlow else StudioColors.InputBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isActive) StudioColors.Primary else StudioColors.Border
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(stageColor)
                                            .border(
                                                width = if (isActive) 2.dp else 1.dp,
                                                color = if (isActive) Color.White else Color.Black.copy(alpha = 0.4f),
                                                shape = CircleShape
                                            )
                                            .clickable(enabled = inCycle) {
                                                val next = draft.copy(activeDpiStage = idx)
                                                val payload: Any = if (driver.profile.id == "v9proplus") {
                                                    V9DpiStagesUpdate(activeRank = idx)
                                                } else {
                                                    next.dpiStages.getOrElse(idx) { 800 }
                                                }
                                                onUpdateDraft(next, DeviceFeature.MOUSE_DPI_STAGES, payload, 0L)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0B0D12)
                                        )
                                    }

                                    val minDpi = if (driver.profile.id == "v9proplus") 100 else 50
                                    val maxDpi = if (driver.profile.id == "v9proplus") 42000 else 26000
                                    NumericInput(
                                        value = dpiVal,
                                        onValueChange = { nv ->
                                            val snapped = ((nv / 50) * 50).coerceIn(minDpi, maxDpi)
                                            val updated = draft.dpiStages.toMutableList().apply { this[idx] = snapped }
                                            val payload: Any = if (driver.profile.id == "v9proplus") {
                                                V9DpiUpdate(stageIndex = idx, xDpi = snapped, yDpi = snapped, xyLock = true, enabled = inCycle)
                                            } else snapped
                                            onUpdateDraft(draft.copy(dpiStages = updated), DeviceFeature.MOUSE_DPI, payload, 0L)
                                        },
                                        range = minDpi..maxDpi,
                                        suffix = "DPI",
                                        enabled = inCycle,
                                        width = 104.dp
                                    )

                                    Box(modifier = Modifier.weight(1f)) {
                                        StudioSlider(
                                            value = dpiVal.toFloat(),
                                            onValueChange = { raw ->
                                                val snapped = ((raw.roundToInt() / 50) * 50).coerceIn(minDpi, maxDpi)
                                                val updated = draft.dpiStages.toMutableList().apply { this[idx] = snapped }
                                                val payload: Any = if (driver.profile.id == "v9proplus") {
                                                    V9DpiUpdate(stageIndex = idx, xDpi = snapped, yDpi = snapped, xyLock = true, enabled = inCycle)
                                                } else snapped
                                                onUpdateDraft(draft.copy(dpiStages = updated), DeviceFeature.MOUSE_DPI, payload, 180L)
                                            },
                                            valueRange = minDpi.toFloat()..maxDpi.toFloat(),
                                            enabled = inCycle
                                        )
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    quickPresets.forEach { preset ->
                                        Surface(
                                            color = if (dpiVal == preset) StudioColors.Primary.copy(alpha = 0.22f) else StudioColors.Panel,
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, if (dpiVal == preset) StudioColors.Primary else StudioColors.Border),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable(enabled = inCycle) {
                                                    val updated = draft.dpiStages.toMutableList().apply { this[idx] = preset }
                                                    val xyLock = draft.dpiXyLocks.getOrElse(idx) { true }
                                                    val yVal = if (xyLock) preset else draft.dpiYDpis.getOrElse(idx) { preset }
                                                    val payload: Any = if (driver.profile.id == "v9proplus") {
                                                        V9DpiUpdate(stageIndex = idx, xDpi = preset, yDpi = yVal, xyLock = xyLock, enabled = inCycle)
                                                    } else preset
                                                    onUpdateDraft(draft.copy(dpiStages = updated), DeviceFeature.MOUSE_DPI, payload, 0L)
                                                }
                                        ) {
                                            Text(
                                                text = "$preset",
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = StudioColors.TextSecondary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                if (driver.profile.id == "v9proplus") {
                                    val xyLock = draft.dpiXyLocks.getOrElse(idx) { true }
                                    val yDpi = draft.dpiYDpis.getOrElse(idx) { dpiVal }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        StudioToggle(
                                            label = "X/Y Lock",
                                            checked = xyLock,
                                            onCheckedChange = { locked ->
                                                val locks = draft.dpiXyLocks.toMutableList().apply { this[idx] = locked }
                                                val ys = draft.dpiYDpis.toMutableList().apply { if (locked) this[idx] = dpiVal }
                                                onUpdateDraft(
                                                    draft.copy(dpiXyLocks = locks, dpiYDpis = ys),
                                                    DeviceFeature.MOUSE_DPI,
                                                    V9DpiUpdate(idx, dpiVal, ys[idx], locked, inCycle),
                                                    0L
                                                )
                                            }
                                        )
                                        if (!xyLock) {
                                            NumericInput(
                                                value = yDpi,
                                                onValueChange = { nv ->
                                                    val snapped = ((nv / 50) * 50).coerceIn(100, 42000)
                                                    val ys = draft.dpiYDpis.toMutableList().apply { this[idx] = snapped }
                                                    onUpdateDraft(
                                                        draft.copy(dpiYDpis = ys),
                                                        DeviceFeature.MOUSE_DPI,
                                                        V9DpiUpdate(idx, dpiVal, snapped, false, inCycle),
                                                        0L
                                                    )
                                                },
                                                range = 100..42000,
                                                suffix = "Y",
                                                enabled = inCycle,
                                                width = 92.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        rightContent = {
            SettingsCard(title = s.dpiCyclesTitle) {
                StudioSlider(
                    label = s.dpiActiveStagesLabel,
                    valueText = "${draft.dpiStageCount} / 6",
                    value = draft.dpiStageCount.toFloat(),
                    onValueChange = { v ->
                        val count = v.roundToInt().coerceIn(1, 6)
                        val active = draft.activeDpiStage.coerceAtMost(count - 1)
                        val payload: Any = if (driver.profile.id == "v9proplus") {
                            V9DpiStagesUpdate(activeRank = active, enabledCount = count)
                        } else count
                        onUpdateDraft(draft.copy(dpiStageCount = count, activeDpiStage = active), DeviceFeature.MOUSE_DPI_STAGES, payload, 0L)
                    },
                    valueRange = 1f..6f,
                    steps = 4
                )
                Text(
                    text = s.dpiCurrentStageFmt(
                        draft.activeDpiStage + 1,
                        draft.dpiStages.getOrElse(draft.activeDpiStage) { 800 }
                    ),
                    fontSize = 12.sp,
                    color = StudioColors.TextSecondary
                )
            }

            SettingsCard(title = s.dpiLedTitle) {
                SegmentedControl(
                    options = listOf(0 to s.dpiLedOff, 1 to s.dpiLedSteady, 2 to s.dpiLedBreathing),
                    selected = draft.dpiLedMode,
                    onSelect = {
                        val payload: Any = if (driver.profile.id == "v9proplus") {
                            V9DpiStagesUpdate(dpiEffectsIndex = it)
                        } else it
                        onUpdateDraft(draft.copy(dpiLedMode = it), DeviceFeature.MOUSE_DPI_STAGES, payload, 0L)
                    }
                )
                if (driver.profile.id == "v9proplus") {
                    SettingRow(label = "DPI Brightness") {
                        SegmentedControl(
                            options = listOf(0 to "Low", 1 to "Med", 2 to "High"),
                            selected = draft.dpiLedBrightness,
                            onSelect = { b ->
                                onUpdateDraft(draft.copy(dpiLedBrightness = b), DeviceFeature.MOUSE_DPI_STAGES, V9DpiStagesUpdate(dpiBrightness = b), 0L)
                            }
                        )
                    }
                    SettingRow(label = "DPI Speed") {
                        SegmentedControl(
                            options = listOf(0 to "Slow", 1 to "Med", 2 to "Fast"),
                            selected = draft.dpiLedSpeed,
                            onSelect = { sp ->
                                onUpdateDraft(draft.copy(dpiLedSpeed = sp), DeviceFeature.MOUSE_DPI_STAGES, V9DpiStagesUpdate(dpiSpeed = sp), 0L)
                            }
                        )
                    }
                }
            }

            SettingsCard(title = s.dpiSensorArchTitle) {
                Text(text = s.dpiSensorArchName, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = StudioColors.TextPrimary)
                Text(
                    text = s.dpiSensorArchNote,
                    fontSize = 12.sp,
                    color = StudioColors.TextMuted
                )
            }
        }
    )
}

@Composable
private fun MouseButtonsSection(
    driver: DeviceDriver,
    draft: MouseUiDraftState,
    macros: List<UserMacro>,
    onUpdateDraft: (MouseUiDraftState, List<Triple<Int, Int, Int>>?) -> Unit
) {
    fun buildMatrix(assignments: Map<Int, String>): List<Triple<Int, Int, Int>>? {
        if (driver.profile.id != "v9proplus") return null
        val defaultCodes = listOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x0A)
        return (0 until 11).map { slot ->
            val key = assignments[slot] ?: "default"
            when {
                key == "default" -> Triple(0x01, defaultCodes.getOrElse(slot) { 0x00 }, 0x00)
                key == "lmb" -> Triple(0x01, 0x01, 0x00)
                key == "rmb" -> Triple(0x01, 0x02, 0x00)
                key == "mmb" -> Triple(0x01, 0x03, 0x00)
                key == "back" -> Triple(0x01, 0x04, 0x00)
                key == "fwd" -> Triple(0x01, 0x05, 0x00)
                key == "dpi" -> Triple(0x01, 0x0A, 0x00)
                key == "disable" -> Triple(0x00, 0x00, 0x00)
                key.startsWith("macro:") -> {
                    val mIdx = macros.indexOfFirst { "macro:${it.id}" == key }.coerceIn(0, 4)
                    Triple(0x03, mIdx, 0x01)
                }
                else -> Triple(0x01, defaultCodes.getOrElse(slot) { 0x00 }, 0x00)
            }
        }
    }
    val s = I18n.S
    val slots = remember { MouseUiDraftState.DEFAULT_BUTTON_SLOTS }
    val selectedSlot: MouseButtonSlot? = slots.firstOrNull { it.slot == draft.selectedButtonSlot }
    val assignmentCategories = remember(macros, s) {
        buildList {
            add("default" to s.btnActDefault)
            add("lmb" to s.btnActLeft)
            add("rmb" to s.btnActRight)
            add("mmb" to s.btnActMiddle)
            add("fwd" to s.btnActForward)
            add("back" to s.btnActBack)
            add("dpi" to s.btnActDpiCycle)
            add("play" to s.btnActMediaPlay)
            add("vol+" to s.btnActMediaVolUp)
            add("vol-" to s.btnActMediaVolDown)
            macros.forEach { m -> add("macro:${m.id}" to s.btnActMacroFmt(m.name)) }
            add("disable" to s.btnActDisable)
        }
    }

    ContentGrid(
        leftWeight = 1.25f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = s.btnLayoutTitle,
                subtitle = s.btnLayoutSubtitle,
                headerRight = {
                    UnintegratedBadge(s.commonUiShellShort)
                    SecondaryActionButton(
                        text = s.btnResetDefaults,
                        icon = Icons.Default.Restore,
                        onClick = {
                            val next = draft.copy(buttonAssignments = emptyMap())
                            onUpdateDraft(next, buildMatrix(next.buttonAssignments))
                        }
                    )
                }
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.InputBg)
                        .border(1.dp, StudioColors.Border, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val wPx = constraints.maxWidth
                    val hPx = constraints.maxHeight

                    DeviceAssetImage(
                        modelId = driver.profile.id,
                        kind = driver.profile.kind,
                        modifier = Modifier
                            .size(270.dp)
                            .alpha(0.92f)
                    )

                    slots.forEach { slot ->
                        val active = slot.slot == draft.selectedButtonSlot
                        val assignedKey = draft.buttonAssignments[slot.slot]
                        val assignedText = assignedKey?.let { ak ->
                            assignmentCategories.firstOrNull { it.first == ak }?.second ?: ak
                        }
                        val xOff = ((slot.normX - 0.5f) * wPx * 0.72f).roundToInt()
                        val yOff = ((slot.normY - 0.5f) * hPx * 0.80f).roundToInt()
                        val slotTitle = slot.localizedName(s)

                        Row(
                            modifier = Modifier
                                .offset { IntOffset(xOff, yOff) }
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) StudioColors.Primary else StudioColors.PanelVariant)
                                .border(
                                    1.dp,
                                    if (active) Color.White else StudioColors.Primary.copy(alpha = 0.7f),
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable { onUpdateDraft(draft.copy(selectedButtonSlot = slot.slot), null) }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (active) Color.White else StudioColors.Primary)
                            )
                            Text(
                                text = if (assignedText != null) "${slot.slot + 1}. $assignedText" else "${slot.slot + 1}. $slotTitle",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.White else StudioColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        rightContent = {
            SettingsCard(
                title = selectedSlot?.let { s.btnAssignSelectedTitle(it.localizedName(s)) } ?: s.btnAssignTitle,
                subtitle = s.btnAssignSubtitle
            ) {
                if (selectedSlot == null) {
                    Text(s.btnSelectHotspotHint, fontSize = 13.sp, color = StudioColors.TextSecondary)
                } else if (selectedSlot.locked) {
                    StatusBadge(text = s.btnLeftClickLockedBadge, color = StudioColors.TextSecondary, icon = Icons.Default.Info)
                    Text(
                        text = s.btnLeftClickLockedHint,
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                } else {
                    val current = draft.buttonAssignments[selectedSlot.slot] ?: "default"
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        assignmentCategories.forEach { (key, desc) ->
                            val isChosen = current == key
                            val interaction = remember { MutableInteractionSource() }
                            val hovered by interaction.collectIsHoveredAsState()
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .hoverable(interaction)
                                    .clickable {
                                        val next = if (key == "default") {
                                            draft.buttonAssignments - selectedSlot.slot
                                        } else {
                                            draft.buttonAssignments + (selectedSlot.slot to key)
                                        }
                                        onUpdateDraft(draft.copy(buttonAssignments = next), buildMatrix(next))
                                    },
                                color = when {
                                    isChosen -> StudioColors.PrimaryGlow
                                    hovered -> StudioColors.PanelHover
                                    else -> StudioColors.InputBg
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isChosen) StudioColors.Primary else StudioColors.Border
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = desc,
                                        fontSize = 13.sp,
                                        color = if (isChosen) StudioColors.PrimaryLight else StudioColors.TextPrimary,
                                        fontWeight = if (isChosen) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isChosen) {
                                        Text(s.commonSelected, fontSize = 11.sp, color = StudioColors.PrimaryLight)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MousePerformanceSection(
    driver: DeviceDriver,
    draft: MouseUiDraftState,
    isWired: Boolean,
    onUpdateDraft: (MouseUiDraftState, DeviceFeature?, Any?, Long) -> Unit
) {
    val s = I18n.S
    val isV9 = driver.profile.id == "v9proplus"
    val pollingRates = remember { listOf(125, 250, 500, 1000, 2000, 4000, 8000) }

    ContentGrid(
        leftWeight = 1f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = s.perfPollingCardTitle,
                headerRight = { UnintegratedBadge(s.commonUiShellShort) }
            ) {
                Text(text = s.perfReportRateLabel, fontSize = 12.sp, color = StudioColors.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pollingRates.forEach { hz ->
                        val active = draft.pollingRateHz == hz
                        val label = if (hz >= 1000) "${hz / 1000}K Hz" else "$hz Hz"
                        Surface(
                            color = if (active) StudioColors.Primary else StudioColors.InputBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) StudioColors.Primary else StudioColors.Border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onUpdateDraft(
                                        draft.copy(pollingRateHz = hz),
                                        DeviceFeature.MOUSE_POLLING_RATE,
                                        hz,
                                        0L
                                    )
                                }
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.White else StudioColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                if (isWired) {
                    Text(
                        text = s.perfWiredNote,
                        fontSize = 11.sp,
                        color = StudioColors.TextMuted
                    )
                }

                HorizontalDivider(color = StudioColors.Border)

                SettingRow(
                    label = s.perfSensorModeLabel,
                    description = if (isV9) "UNSUPPORTED on V9 Pro+" else s.perfSensorModeDesc
                ) {
                    SegmentedControl(
                        options = listOf(0 to s.perfModeLp, 1 to s.perfModeHp, 2 to s.perfModeCorded),
                        selected = draft.sensorMode,
                        onSelect = {
                            if (!isV9) onUpdateDraft(draft.copy(sensorMode = it), null, null, 0L)
                        }
                    )
                }
            }

            SettingsCard(
                title = s.perfDebouncePowerTitle,
                headerRight = {
                    if (!isV9) UnintegratedBadge(s.commonUiShellShort)
                }
            ) {
                StudioSlider(
                    label = s.perfClickDebounceLabel,
                    valueText = "${draft.clickDebounceMs} ms",
                    value = draft.clickDebounceMs.toFloat(),
                    onValueChange = { raw ->
                        val ms = raw.roundToInt()
                        val code = V9ValueMaps.msToDebounceCode(ms)
                        val mappedMs = if (isV9) V9ValueMaps.debounceCodeToMs(code) else ms
                        onUpdateDraft(
                            draft.copy(clickDebounceMs = mappedMs),
                            DeviceFeature.MOUSE_PERFORMANCE,
                            V9PerfUpdate(keyPressDelayCode = code),
                            150L
                        )
                    },
                    valueRange = if (isV9) 1f..10f else 0f..30f
                )

                StudioSelect(
                    label = s.perfSleepTimeoutLabel,
                    options = if (isV9) listOf(
                        180 to "3 min",
                        240 to "4 min",
                        300 to s.perfSleep5m,
                        600 to s.perfSleep10m,
                        900 to "15 min",
                        1200 to "20 min"
                    ) else listOf(
                        30 to s.perfSleep30s,
                        60 to s.perfSleep1m,
                        300 to s.perfSleep5m,
                        600 to s.perfSleep10m,
                        1800 to s.perfSleep30m
                    ),
                    selected = draft.sleepSeconds,
                    onSelect = { sec ->
                        val code = V9ValueMaps.secondsToDeepSleepCode(sec)
                        onUpdateDraft(
                            draft.copy(sleepSeconds = sec),
                            DeviceFeature.MOUSE_PERFORMANCE,
                            V9PerfUpdate(deepSleepCode = code),
                            0L
                        )
                    }
                )

                StudioSelect(
                    label = s.perfReceiverLedLabel,
                    options = if (isV9) listOf(0 to "UNSUPPORTED on V9 Pro+") else listOf(
                        0 to s.perfRecConnBattery,
                        1 to s.perfRecPollingColor,
                        2 to s.perfRecBatteryWarn,
                        3 to s.perfRecLedOff
                    ),
                    selected = draft.receiverLedMode,
                    onSelect = {
                        if (!isV9) onUpdateDraft(draft.copy(receiverLedMode = it), null, null, 0L)
                    }
                )
            }
        },
        rightContent = {
            SettingsCard(
                title = s.perfCalibrationTitle,
                headerRight = { if (!isV9) UnintegratedBadge(s.commonUiShellShort) }
            ) {
                SettingRow(label = s.perfLodLabel, description = s.perfLodDesc) {
                    SegmentedControl(
                        options = if (isV9) listOf(7 to "Low (0)", 20 to "High (1)")
                        else listOf(7 to "0.7 mm", 10 to "1.0 mm", 20 to "2.0 mm"),
                        selected = draft.liftOffMm,
                        onSelect = { mm ->
                            val lodCode = if (mm <= 10) 0 else 1
                            onUpdateDraft(
                                draft.copy(liftOffMm = mm),
                                DeviceFeature.MOUSE_PERFORMANCE,
                                V9PerfUpdate(liftHeight = lodCode),
                                0L
                            )
                        }
                    )
                }
                HorizontalDivider(color = StudioColors.Border)
                StudioToggle(
                    label = s.perfMotionSyncLabel,
                    description = s.perfMotionSyncDesc,
                    checked = draft.motionSync,
                    onCheckedChange = { on ->
                        onUpdateDraft(
                            draft.copy(motionSync = on),
                            DeviceFeature.MOUSE_PERFORMANCE,
                            V9PerfUpdate(mobileSync = on),
                            0L
                        )
                    }
                )
                StudioToggle(
                    label = s.perfAngleSnapLabel,
                    description = if (isV9) "Linear Calibration (Evison offset 72)" else s.perfAngleSnapDesc,
                    checked = draft.angleSnapping,
                    onCheckedChange = { on ->
                        onUpdateDraft(
                            draft.copy(angleSnapping = on),
                            DeviceFeature.MOUSE_PERFORMANCE,
                            V9PerfUpdate(linearCalibration = on),
                            0L
                        )
                    }
                )
                StudioToggle(
                    label = s.perfRippleLabel,
                    description = if (isV9) "UNSUPPORTED on V9 Pro+" else s.perfRippleDesc,
                    checked = draft.rippleControl,
                    onCheckedChange = {
                        if (!isV9) onUpdateDraft(draft.copy(rippleControl = it), null, null, 0L)
                    }
                )
                if (isV9) {
                    HorizontalDivider(color = StudioColors.Border)
                    StudioSlider(
                        label = "Sensor Rotation",
                        valueText = "${draft.sensorRotation}°",
                        value = draft.sensorRotation.toFloat(),
                        onValueChange = { raw ->
                            val rot = raw.roundToInt().coerceIn(0, 30)
                            onUpdateDraft(
                                draft.copy(sensorRotation = rot),
                                DeviceFeature.MOUSE_PERFORMANCE,
                                V9PerfUpdate(sensorRotation = rot),
                                150L
                            )
                        },
                        valueRange = 0f..30f
                    )
                }
            }

            SettingsCard(
                title = s.perfRapidFireTitle,
                headerRight = {
                    UnintegratedBadge(if (isV9) "UNSUPPORTED" else s.commonUiShellShort)
                }
            ) {
                SettingRow(label = s.perfFireCountLabel, description = s.perfFireCountDesc) {
                    SegmentedControl(
                        options = listOf(0 to s.perfFireHold, 1 to "1×", 2 to "2×", 3 to "3×"),
                        selected = draft.rapidFireTimes,
                        onSelect = {
                            if (!isV9) onUpdateDraft(draft.copy(rapidFireTimes = it), null, null, 0L)
                        }
                    )
                }
                StudioSlider(
                    label = s.perfFireIntervalLabel,
                    valueText = "${draft.rapidFireIntervalMs} ms",
                    value = draft.rapidFireIntervalMs.toFloat(),
                    onValueChange = {
                        if (!isV9) onUpdateDraft(draft.copy(rapidFireIntervalMs = it.roundToInt().coerceIn(1, 255)), null, null, 0L)
                    },
                    valueRange = 1f..255f
                )
            }
        }
    )
}

/**
 * Shared Device Tab Hardware & Connection Inspector used by both Mouse (Tab 6) and Keyboard (Tab 7),
 * fully localized via I18n.S.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceHardwareSection(
    driver: DeviceDriver,
    connectionState: UsbConnectionState,
    deviceInfo: DeviceInfoResult?,
    isOnline: Boolean,
    isBusy: Boolean,
    onReadDeviceInfo: () -> Unit,
    onDumpSnapshot: () -> Unit,
    onRestoreDefaults: (() -> Unit)?,
    onSelectUsbInterface: (Int) -> Unit,
    onOpenHexConsole: () -> Unit,
    discoveredDevices: List<UsbDeviceSummary> = emptyList(),
    onExportDescriptorsJson: ((String) -> Unit)? = null,
    onConnectUsbDevice: ((android.hardware.usb.UsbDevice) -> Unit)? = null
) {
    val s = I18n.S
    val p = driver.profile
    val connected = connectionState as? UsbConnectionState.Connected

    ContentGrid(
        leftWeight = 1.1f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = s.devHwInfoTitle,
                subtitle = s.devHwProtocolFmt(p.brand, p.name, p.protocolName)
            ) {
                SettingRow(label = s.devModelIdLabel, description = s.devModelIdDesc) {
                    Text(p.id, fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = StudioColors.TextPrimary)
                }
                SettingRow(label = s.devConnStateLabel) {
                    ConnectionBadge(isOnline = isOnline, linkRole = connected?.device?.linkRole)
                }
                SettingRow(label = s.devFirmwareLabel) {
                    Text(
                        text = deviceInfo?.firmware ?: if (isOnline) s.devClickRefresh else "—",
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        color = StudioColors.TextPrimary
                    )
                }
                SettingRow(label = s.devBatteryLabel) {
                    if (deviceInfo?.batteryPercent != null) {
                        BatteryIndicator(percent = deviceInfo.batteryPercent, charging = deviceInfo.charging)
                    } else {
                        Text(s.devBatteryWired, fontSize = 12.sp, color = StudioColors.TextMuted)
                    }
                }
                SettingRow(label = s.devUsbRulesLabel.trim()) {
                    Column(horizontalAlignment = Alignment.End) {
                        p.usbIds.forEach { rule ->
                            Text(
                                text = "${rule.vidHex}:${rule.pidHex} (${rule.role.name}, if=${rule.preferredInterface ?: "auto"})",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = StudioColors.TextSecondary
                            )
                        }
                    }
                }

                HorizontalDivider(color = StudioColors.Border)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryActionButton(
                        text = s.devReadInfoBtn,
                        icon = Icons.Default.Refresh,
                        enabled = isOnline && !isBusy,
                        onClick = onReadDeviceInfo
                    )
                    SecondaryActionButton(
                        text = s.devDumpBackupBtn,
                        icon = Icons.Default.Save,
                        enabled = isOnline && !isBusy,
                        onClick = onDumpSnapshot
                    )
                }
            }

            if (onRestoreDefaults != null) {
                SettingsCard(
                    title = s.devResetCardTitle,
                    subtitle = s.devResetCardSubtitle
                ) {
                    Text(
                        text = s.devResetCardBody(p.name),
                        fontSize = 12.sp,
                        color = StudioColors.TextSecondary
                    )
                    SecondaryActionButton(
                        text = s.devRestoreDefaultsBtn,
                        icon = Icons.Default.Restore,
                        danger = true,
                        enabled = isOnline && !isBusy,
                        onClick = onRestoreDefaults
                    )
                }
            }
        },
        rightContent = {
            val clipboard = LocalClipboardManager.current
            val devicesToShow = remember(discoveredDevices, connected) {
                if (discoveredDevices.isNotEmpty()) discoveredDevices else listOfNotNull(connected?.device)
            }
            SettingsCard(
                title = s.devUsbInterfacesTitle,
                subtitle = when {
                    connected != null -> "${connected.device.productName} (${connected.device.vidHex}:${connected.device.pidHex})"
                    devicesToShow.isNotEmpty() -> "${devicesToShow.size} USB device(s) discovered"
                    else -> s.devUsbInterfacesHint
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "HID Report Descriptor: $HID_REPORT_DESCRIPTOR_NOT_AVAILABLE",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = StudioColors.TextMuted
                    )
                    if (devicesToShow.isEmpty()) {
                        Text(
                            text = s.devNoActiveUsb,
                            fontSize = 12.sp,
                            color = StudioColors.TextMuted
                        )
                    } else {
                        devicesToShow.forEach { dev ->
                            val isConnectedDev = connected?.device?.device?.deviceId == dev.device.deviceId
                            val claimedIndex = if (isConnectedDev) connected?.activeInterfaceIndex else null
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val candidateLabel = dev.candidateDriver?.let {
                                    " · [UNVERIFIED CANDIDATE: ${it.profile.name}]"
                                }.orEmpty()
                                Text(
                                    text = "${dev.productName} (${dev.vidHex}:${dev.pidHex}) · ${dev.manufacturerName}$candidateLabel",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (dev.candidateDriver != null) StudioColors.AccentAmber else StudioColors.TextPrimary
                                )
                                if (!isConnectedDev && dev.candidateDriver != null && onConnectUsbDevice != null) {
                                    SecondaryActionButton(
                                        text = "Connect USB (Manual Interface Test)",
                                        icon = Icons.Default.Refresh,
                                        onClick = { onConnectUsbDevice(dev.device) }
                                    )
                                }
                                dev.interfaces.forEach { iface ->
                                    val isSelected = claimedIndex != null && iface.index == claimedIndex
                                    val classification = classifyUsbInterface(
                                        interfaceClass = iface.interfaceClass,
                                        interfaceSubclass = iface.interfaceSubclass,
                                        interfaceProtocol = iface.interfaceProtocol
                                    )
                                    val selectionStatus = interfaceConfigSelectionStatus(
                                        isLikelyConfig = iface.isLikelyConfigInterface,
                                        isClaimed = isSelected
                                    )
                                    val canSelect = isConnectedDev && iface.isLikelyConfigInterface
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .then(
                                                if (canSelect) Modifier.clickable { onSelectUsbInterface(iface.index) }
                                                else Modifier
                                            ),
                                        color = if (isSelected) StudioColors.PrimaryGlow else StudioColors.InputBg,
                                        border = BorderStroke(
                                            1.dp,
                                            when {
                                                isSelected -> StudioColors.Primary
                                                iface.isLikelyConfigInterface -> StudioColors.Border
                                                else -> StudioColors.Border.copy(alpha = 0.5f)
                                            }
                                        ),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "IF #${iface.index} (id=${iface.id}, alt=${iface.alternateSetting}) · $classification",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isSelected) StudioColors.PrimaryLight else StudioColors.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                )
                                                Text(
                                                    text = selectionStatus,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = when {
                                                        isSelected -> StudioColors.AccentGreen
                                                        iface.isLikelyConfigInterface -> StudioColors.PrimaryLight
                                                        else -> StudioColors.TextMuted
                                                    }
                                                )
                                            }
                                            val eps = if (iface.endpoints.isEmpty()) {
                                                s.devControlEpOnly
                                            } else {
                                                iface.endpoints.joinToString(" | ") { ep ->
                                                    "0x%02X %s %s (%dB, int=%d)".format(
                                                        ep.address,
                                                        ep.directionLabel,
                                                        ep.typeLabel,
                                                        ep.maxPacketSize,
                                                        ep.interval
                                                    )
                                                }
                                            }
                                            Text(
                                                text = eps,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = StudioColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        SecondaryActionButton(
                            text = "Export JSON",
                            icon = Icons.Default.Save,
                            onClick = {
                                val json = buildUsbDescriptorsJson(
                                    devicesToShow.map { dev ->
                                        val claimed = if (connected?.device?.device?.deviceId == dev.device.deviceId) {
                                            connected.activeInterfaceIndex
                                        } else null
                                        dev.toDescriptorSnapshot(claimed)
                                    }
                                )
                                clipboard.setText(AnnotatedString(json))
                                onExportDescriptorsJson?.invoke(json)
                            }
                        )
                    }
                }
            }

            SettingsCard(
                title = s.devDiagnosticsTitle,
                subtitle = s.devDiagnosticsSubtitle
            ) {
                SecondaryActionButton(
                    text = s.devOpenHexConsoleBtn,
                    icon = Icons.Default.Code,
                    onClick = onOpenHexConsole
                )
            }
        }
    )
}
