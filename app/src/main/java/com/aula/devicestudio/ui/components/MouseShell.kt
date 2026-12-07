package com.aula.devicestudio.ui.components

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceFeature
import com.aula.devicestudio.protocol.DeviceInfoResult
import com.aula.devicestudio.protocol.FeatureSyncState
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.LiveApplyEngine
import com.aula.devicestudio.protocol.LiveApplyStatus
import com.aula.devicestudio.ui.i18n.I18n
import com.aula.devicestudio.ui.model.MouseButtonSlot
import com.aula.devicestudio.ui.model.MouseTab
import com.aula.devicestudio.ui.model.MouseUiDraftState
import com.aula.devicestudio.ui.model.UserMacro
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.UsbConnectionState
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
    modifier: Modifier = Modifier
) {
    val s = I18n.S
    var draft by remember(driver.profile.id) { mutableStateOf(MouseUiDraftState()) }
    val featureStates by liveApplyEngine.featureStates.collectAsState()
    val dpiSyncState = featureStates[driver.profile.id to DeviceFeature.MOUSE_DPI]
        ?: liveApplyEngine.stateFor(driver, DeviceFeature.MOUSE_DPI)
    val perfReadback = featureStates[driver.profile.id to DeviceFeature.MOUSE_POLLING_RATE]?.readbackValue as? Map<*, *>
    val buttonsReadback = featureStates[driver.profile.id to DeviceFeature.MOUSE_BUTTONS]?.readbackValue as? Map<*, *>

    androidx.compose.runtime.LaunchedEffect(perfReadback) {
        if (perfReadback != null) {
            val readStages = (perfReadback["dpiStages"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }
            val readColors = (perfReadback["dpiColors"] as? List<*>)?.mapNotNull { item ->
                val t = item as? Triple<*, *, *> ?: return@mapNotNull null
                Triple(
                    (t.first as? Number)?.toInt() ?: 255,
                    (t.second as? Number)?.toInt() ?: 255,
                    (t.third as? Number)?.toInt() ?: 255
                )
            }
            draft = draft.copy(
                pollingRateHz = (perfReadback["pollingRateHz"] as? Number)?.toInt() ?: draft.pollingRateHz,
                dpiStages = if (readStages != null && readStages.size == 6) readStages else draft.dpiStages,
                dpiColors = if (readColors != null && readColors.size == 6) readColors else draft.dpiColors,
                dpiStageCount = (perfReadback["dpiStageCount"] as? Number)?.toInt() ?: draft.dpiStageCount,
                activeDpiStage = (perfReadback["activeDpiStage"] as? Number)?.toInt() ?: draft.activeDpiStage,
                liftOffMm = (perfReadback["liftOffMm"] as? Number)?.toInt() ?: draft.liftOffMm,
                motionSync = (perfReadback["motionSync"] as? Boolean) ?: draft.motionSync,
                angleSnapping = (perfReadback["angleSnapping"] as? Boolean) ?: draft.angleSnapping,
                rippleControl = (perfReadback["rippleControl"] as? Boolean) ?: draft.rippleControl,
                ledMode = (perfReadback["ledMode"] as? Number)?.toInt() ?: draft.ledMode,
                ledBrightness = (perfReadback["ledBrightness"] as? Number)?.toInt() ?: draft.ledBrightness,
                ledSpeed = (perfReadback["ledSpeed"] as? Number)?.toInt() ?: draft.ledSpeed,
                clickDebounceMs = (perfReadback["debounceMs"] as? Number)?.toInt() ?: draft.clickDebounceMs,
                sleepSeconds = (perfReadback["sleepSeconds"] as? Number)?.toInt() ?: draft.sleepSeconds,
                dpiLedMode = (perfReadback["dpiLedMode"] as? Number)?.toInt() ?: draft.dpiLedMode,
                dpiLedBrightness = (perfReadback["dpiLedBrightness"] as? Number)?.toInt() ?: draft.dpiLedBrightness,
                dpiLedSpeed = (perfReadback["dpiLedSpeed"] as? Number)?.toInt() ?: draft.dpiLedSpeed
            )
        }
    }
    androidx.compose.runtime.LaunchedEffect(buttonsReadback) {
        if (buttonsReadback != null) {
            val mapped = buttonsReadback.entries.mapNotNull { (k, v) ->
                val slot = (k as? Number)?.toInt() ?: return@mapNotNull null
                val act = v as? String ?: return@mapNotNull null
                slot to act
            }.toMap()
            draft = draft.copy(buttonAssignments = mapped)
        }
    }
    val connected = connectionState as? UsbConnectionState.Connected
    val isOnline = connected?.device?.matchedDriver?.profile?.id == driver.profile.id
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
                onReadDeviceInfo = onReadDeviceInfo
            )
            MouseTab.DPI -> MouseDpiSection(
                driver = driver,
                draft = draft,
                dpiSyncState = dpiSyncState,
                onUpdateDraft = { next, feature, value, debounceMs ->
                    draft = next
                    liveApplyEngine.submit(
                        driver = driver,
                        feature = feature,
                        value = value,
                        debounceMs = debounceMs,
                        validator = { v ->
                            if (feature == DeviceFeature.MOUSE_DPI) {
                                val dpi = v as? Int ?: return@submit "Invalid DPI"
                                if (dpi !in 50..26000) "DPI out of range (50..26000)" else null
                            } else {
                                null
                            }
                        }
                    )
                }
            )
            MouseTab.BUTTONS -> MouseButtonsSection(
                driver = driver,
                draft = draft,
                macros = macros,
                onUpdateDraft = { draft = it },
                onApplyButtons = { assignments ->
                    liveApplyEngine.submit(
                        driver = driver,
                        feature = DeviceFeature.MOUSE_BUTTONS,
                        value = assignments
                    )
                }
            )
            MouseTab.PERFORMANCE -> MousePerformanceSection(
                draft = draft,
                isWired = linkRole == LinkRole.USB,
                onUpdateDraft = { draft = it },
                onApplySetting = { payload, debounceMs ->
                    liveApplyEngine.submit(
                        driver = driver,
                        feature = DeviceFeature.MOUSE_POLLING_RATE,
                        value = payload,
                        debounceMs = debounceMs
                    )
                }
            )
            MouseTab.MACROS -> MacrosWorkspacePanel(
                macros = macros,
                onUpdateMacros = onUpdateMacros,
                onPlaceholderNotice = onPlaceholderNotice
            )
            MouseTab.DEVICE -> DeviceHardwareSection(
                driver = driver,
                connectionState = connectionState,
                deviceInfo = deviceInfo,
                isOnline = isOnline,
                isBusy = isBusy,
                onReadDeviceInfo = onReadDeviceInfo,
                onDumpSnapshot = onDumpSnapshot,
                onRestoreDefaults = null,
                onSelectUsbInterface = onSelectUsbInterface,
                onOpenHexConsole = onOpenHexConsole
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
    onReadDeviceInfo: () -> Unit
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
                    if (driver.profile.verified) {
                        LiveApplyStatusBadge(dpiSyncState.status)
                    } else {
                        UnintegratedBadge(s.dpiUnintegratedBadge)
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                                onUpdateDraft(next, DeviceFeature.MOUSE_DPI_STAGES, mapOf("activeDpiStage" to idx), 0L)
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

                                    NumericInput(
                                        value = dpiVal,
                                        onValueChange = { nv ->
                                            val snapped = ((nv / 50) * 50).coerceIn(50, 26000)
                                            val updated = draft.dpiStages.toMutableList().apply { this[idx] = snapped }
                                            onUpdateDraft(draft.copy(dpiStages = updated), DeviceFeature.MOUSE_DPI_STAGES, mapOf("dpiStages" to updated), 0L)
                                        },
                                        range = 50..26000,
                                        suffix = "DPI",
                                        enabled = inCycle,
                                        width = 104.dp
                                    )

                                    Box(modifier = Modifier.weight(1f)) {
                                        StudioSlider(
                                            value = dpiVal.toFloat(),
                                            onValueChange = { raw ->
                                                val snapped = ((raw.roundToInt() / 50) * 50).coerceIn(50, 26000)
                                                val updated = draft.dpiStages.toMutableList().apply { this[idx] = snapped }
                                                onUpdateDraft(draft.copy(dpiStages = updated), DeviceFeature.MOUSE_DPI_STAGES, mapOf("dpiStages" to updated), 180L)
                                            },
                                            valueRange = 50f..26000f,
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
                                                    onUpdateDraft(draft.copy(dpiStages = updated), DeviceFeature.MOUSE_DPI_STAGES, mapOf("dpiStages" to updated), 0L)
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
                        onUpdateDraft(draft.copy(dpiStageCount = count, activeDpiStage = active), DeviceFeature.MOUSE_DPI_STAGES, count, 0L)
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
                    onSelect = { onUpdateDraft(draft.copy(dpiLedMode = it), DeviceFeature.MOUSE_DPI_STAGES, it, 0L) }
                )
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
    onUpdateDraft: (MouseUiDraftState) -> Unit,
    onApplyButtons: (Map<Int, String>) -> Unit = {}
) {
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
                    SecondaryActionButton(
                        text = s.btnResetDefaults,
                        icon = Icons.Default.Restore,
                        onClick = {
                            onUpdateDraft(draft.copy(buttonAssignments = emptyMap()))
                            onApplyButtons(emptyMap())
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
                                .clickable { onUpdateDraft(draft.copy(selectedButtonSlot = slot.slot)) }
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
                                        onUpdateDraft(draft.copy(buttonAssignments = next))
                                        onApplyButtons(next)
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
    draft: MouseUiDraftState,
    isWired: Boolean,
    onUpdateDraft: (MouseUiDraftState) -> Unit,
    onApplySetting: (Map<String, Any>, Long) -> Unit = { _, _ -> }
) {
    val s = I18n.S
    val pollingRates = remember { listOf(125, 250, 500, 1000, 2000, 4000, 8000) }

    ContentGrid(
        leftWeight = 1f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = s.perfPollingCardTitle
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
                                    onUpdateDraft(draft.copy(pollingRateHz = hz))
                                    onApplySetting(mapOf("pollingRateHz" to hz), 0L)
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

                SettingRow(label = s.perfSensorModeLabel, description = s.perfSensorModeDesc) {
                    SegmentedControl(
                        options = listOf(0 to s.perfModeLp, 1 to s.perfModeHp, 2 to s.perfModeCorded),
                        selected = draft.sensorMode,
                        onSelect = { onUpdateDraft(draft.copy(sensorMode = it)) }
                    )
                }
            }

            SettingsCard(
                title = s.perfDebouncePowerTitle
            ) {
                StudioSlider(
                    label = s.perfClickDebounceLabel,
                    valueText = "${draft.clickDebounceMs} ms",
                    value = draft.clickDebounceMs.toFloat(),
                    onValueChange = {
                        val ms = it.roundToInt()
                        onUpdateDraft(draft.copy(clickDebounceMs = ms))
                        onApplySetting(mapOf("debounceMs" to ms), 180L)
                    },
                    valueRange = 0f..30f
                )

                StudioSelect(
                    label = s.perfSleepTimeoutLabel,
                    options = listOf(
                        30 to s.perfSleep30s,
                        60 to s.perfSleep1m,
                        300 to s.perfSleep5m,
                        600 to s.perfSleep10m,
                        1800 to s.perfSleep30m
                    ),
                    selected = draft.sleepSeconds,
                    onSelect = {
                        onUpdateDraft(draft.copy(sleepSeconds = it))
                        onApplySetting(mapOf("sleepSeconds" to it), 0L)
                    }
                )

                StudioSelect(
                    label = s.dpiLedTitle,
                    options = listOf(0 to "Off", 1 to "Steady", 2 to "Breathing"),
                    selected = draft.dpiLedMode,
                    onSelect = {
                        onUpdateDraft(draft.copy(dpiLedMode = it))
                        onApplySetting(mapOf("dpiLedMode" to it), 0L)
                    }
                )
                SettingRow(label = "DPI LED Brightness", description = null) {
                    SegmentedControl(
                        options = listOf(0 to "Low", 1 to "Mid", 2 to "High"),
                        selected = draft.dpiLedBrightness,
                        onSelect = {
                            onUpdateDraft(draft.copy(dpiLedBrightness = it))
                            onApplySetting(mapOf("dpiLedBrightness" to it), 0L)
                        }
                    )
                }
                SettingRow(label = "DPI LED Speed", description = null) {
                    SegmentedControl(
                        options = listOf(0 to "Slow", 1 to "Mid", 2 to "Fast"),
                        selected = draft.dpiLedSpeed,
                        onSelect = {
                            onUpdateDraft(draft.copy(dpiLedSpeed = it))
                            onApplySetting(mapOf("dpiLedSpeed" to it), 0L)
                        }
                    )
                }
                HorizontalDivider(color = StudioColors.Border)
                StudioSelect(
                    label = "Mouse LED Mode",
                    options = (0..5).map { it to "Mode $it" },
                    selected = draft.ledMode,
                    onSelect = {
                        onUpdateDraft(draft.copy(ledMode = it))
                        onApplySetting(mapOf("ledMode" to it), 0L)
                    }
                )
                SettingRow(label = "Mouse LED Brightness", description = null) {
                    SegmentedControl(
                        options = listOf(0 to "Low", 1 to "High"),
                        selected = draft.ledBrightness,
                        onSelect = {
                            onUpdateDraft(draft.copy(ledBrightness = it))
                            onApplySetting(mapOf("ledBrightness" to it), 0L)
                        }
                    )
                }
                SettingRow(label = "Mouse LED Speed", description = null) {
                    SegmentedControl(
                        options = listOf(0 to "0", 1 to "1", 2 to "2", 3 to "3"),
                        selected = draft.ledSpeed,
                        onSelect = {
                            onUpdateDraft(draft.copy(ledSpeed = it))
                            onApplySetting(mapOf("ledSpeed" to it), 0L)
                        }
                    )
                }
            }
        },
        rightContent = {
            SettingsCard(
                title = s.perfCalibrationTitle
            ) {
                SettingRow(label = s.perfLodLabel, description = s.perfLodDesc) {
                    SegmentedControl(
                        options = listOf(10 to "1.0 mm", 20 to "2.0 mm"),
                        selected = draft.liftOffMm,
                        onSelect = {
                            onUpdateDraft(draft.copy(liftOffMm = it))
                            onApplySetting(mapOf("lodMm" to it), 0L)
                        }
                    )
                }
                HorizontalDivider(color = StudioColors.Border)
                StudioToggle(
                    label = s.perfMotionSyncLabel,
                    description = s.perfMotionSyncDesc,
                    checked = draft.motionSync,
                    onCheckedChange = {
                        onUpdateDraft(draft.copy(motionSync = it))
                        onApplySetting(mapOf("motionSync" to it), 0L)
                    }
                )
                StudioToggle(
                    label = s.perfAngleSnapLabel,
                    description = s.perfAngleSnapDesc,
                    checked = draft.angleSnapping,
                    onCheckedChange = {
                        onUpdateDraft(draft.copy(angleSnapping = it))
                        onApplySetting(mapOf("angleSnapping" to it), 0L)
                    }
                )
                StudioToggle(
                    label = s.perfRippleLabel,
                    description = s.perfRippleDesc,
                    checked = draft.rippleControl,
                    onCheckedChange = {
                        onUpdateDraft(draft.copy(rippleControl = it))
                        onApplySetting(mapOf("rippleControl" to it), 0L)
                    }
                )
            }

            SettingsCard(
                title = s.perfRapidFireTitle
            ) {
                SettingRow(label = s.perfFireCountLabel, description = s.perfFireCountDesc) {
                    SegmentedControl(
                        options = listOf(0 to s.perfFireHold, 1 to "1×", 2 to "2×", 3 to "3×"),
                        selected = draft.rapidFireTimes,
                        onSelect = { onUpdateDraft(draft.copy(rapidFireTimes = it)) }
                    )
                }
                StudioSlider(
                    label = s.perfFireIntervalLabel,
                    valueText = "${draft.rapidFireIntervalMs} ms",
                    value = draft.rapidFireIntervalMs.toFloat(),
                    onValueChange = { onUpdateDraft(draft.copy(rapidFireIntervalMs = it.roundToInt().coerceIn(1, 255))) },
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
    onOpenHexConsole: () -> Unit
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
            SettingsCard(
                title = s.devUsbInterfacesTitle,
                subtitle = if (connected != null) {
                    "${connected.device.productName} (${connected.device.vidHex}:${connected.device.pidHex})"
                } else {
                    s.devUsbInterfacesHint
                }
            ) {
                if (connected == null) {
                    Text(
                        text = s.devNoActiveUsb,
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        connected.device.interfaces.forEach { iface ->
                            val isSelected = iface.index == connected.activeInterfaceIndex
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectUsbInterface(iface.index) },
                                color = if (isSelected) StudioColors.PrimaryGlow else StudioColors.InputBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) StudioColors.Primary else StudioColors.Border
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
                                            text = "Interface #${iface.index} (id=${iface.id}) · ${iface.classLabel} (${iface.interfaceClass}/${iface.interfaceSubclass}/${iface.interfaceProtocol})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) StudioColors.PrimaryLight else StudioColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        if (isSelected) {
                                            Text(s.statusClaimed, fontSize = 11.sp, color = StudioColors.AccentGreen)
                                        }
                                    }
                                    val eps = if (iface.endpoints.isEmpty()) {
                                        s.devControlEpOnly
                                    } else {
                                        iface.endpoints.joinToString(" | ") { ep ->
                                            "0x%02X %s %s (%dB)".format(ep.address, ep.directionLabel, ep.typeLabel, ep.maxPacketSize)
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
