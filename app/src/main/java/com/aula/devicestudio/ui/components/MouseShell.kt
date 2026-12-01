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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceInfoResult
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.ui.model.MouseButtonSlot
import com.aula.devicestudio.ui.model.MouseTab
import com.aula.devicestudio.ui.model.MouseUiDraftState
import com.aula.devicestudio.ui.model.UserMacro
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.UsbConnectionState
import kotlin.math.roundToInt

/**
 * Dedicated 6-tab Mouse UI Shell (Overview, DPI, Buttons, Performance, Macros, Device) — Section 7.
 * Preserves real V9ProPlusStubDriver / UsbHostManager probe & snapshot connections while keeping
 * unconnected DPI/Buttons/Performance controls strictly isolated in MouseUiDraftState (zero fake writes).
 */
@Composable
fun MouseShell(
    driver: DeviceDriver,
    connectionState: UsbConnectionState,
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
    var draft by remember(driver.profile.id) { mutableStateOf(MouseUiDraftState()) }
    val connected = connectionState as? UsbConnectionState.Connected
    val isOnline = connected?.device?.matchedDriver?.profile?.id == driver.profile.id
    val linkRole = connected?.device?.linkRole

    val navTabs = remember {
        MouseTab.entries.map { NavTabItem(id = it, title = it.title, icon = it.icon) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Shared Profile Toolbar
        ProfileToolbar(
            profiles = profiles,
            activeProfileIndex = activeProfileIndex,
            onSelectProfile = onSelectProfile,
            onImportJson = onImportJson,
            onExportJson = onExportJson,
            onQuickBackup = onDumpSnapshot,
            onApplyToDevice = null, // Stub mouse driver has no verified write protocol yet
            isOnline = isOnline,
            isVerifiedDriver = driver.profile.verified,
            isBusy = isBusy,
            onPlaceholderNotice = onPlaceholderNotice
        )

        // Horizontal Mouse Tab Bar
        TabNavigation(
            tabs = navTabs,
            selectedTab = selectedTab,
            onSelectTab = onSelectTab
        )

        // Tab Workspace Content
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
                draft = draft,
                onUpdateDraft = { draft = it }
            )
            MouseTab.BUTTONS -> MouseButtonsSection(
                driver = driver,
                draft = draft,
                macros = macros,
                onUpdateDraft = { draft = it }
            )
            MouseTab.PERFORMANCE -> MousePerformanceSection(
                draft = draft,
                isWired = linkRole == LinkRole.USB,
                onUpdateDraft = { draft = it }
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
                            text = p.tagline,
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
                                UnintegratedBadge("Stub Driver · Chờ xác thực VID/PID")
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryActionButton(
                                text = "Probe GET_REPORT",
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

            // Status summary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricMiniCard(
                    label = "DPI STAGE (UI PREVIEW)",
                    value = "${draft.dpiStages.getOrElse(draft.activeDpiStage) { 800 }} DPI",
                    sub = "Stage ${draft.activeDpiStage + 1} / ${draft.dpiStageCount}",
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    label = "POLLING (UI PREVIEW)",
                    value = "${draft.pollingRateHz} Hz",
                    sub = if (draft.motionSync) "Motion Sync ON" else "Motion Sync OFF",
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    label = "DRIVER PROTOCOL",
                    value = p.protocolName,
                    sub = if (p.verified) "Verified" else "Read-only Stub",
                    modifier = Modifier.weight(1f)
                )
            }
        },
        rightContent = {
            SettingsCard(title = "Specifications") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    p.specs.forEach { (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = k, fontSize = 12.sp, color = StudioColors.TextMuted)
                            Text(text = v, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = StudioColors.TextPrimary)
                        }
                        HorizontalDivider(color = StudioColors.Border.copy(alpha = 0.6f))
                    }
                }
            }

            if (!deviceInfo?.notes.isNullOrEmpty()) {
                SettingsCard(title = "Last Probe Report") {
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
            Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
            Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = StudioColors.TextPrimary)
            Text(text = sub, fontSize = 11.sp, color = StudioColors.TextSecondary)
        }
    }
}

/**
 * Mouse Tab 2 — DPI Stage Editor (Section 7).
 * TODO(Phase-MouseDriver): Connect stage values, active stage, stage count & LED mode to Mouse HID reports.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MouseDpiSection(
    draft: MouseUiDraftState,
    onUpdateDraft: (MouseUiDraftState) -> Unit
) {
    val quickPresets = remember { listOf(400, 800, 1600, 3200, 6400) }
    ContentGrid(
        leftWeight = 1.45f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = "DPI Stages",
                subtitle = "50 – 26,000 DPI · 50 DPI step",
                headerRight = { UnintegratedBadge("UI Shell · Chưa nối DPI Driver") }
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
                                    // Stage color badge + active selector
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
                                                onUpdateDraft(draft.copy(activeDpiStage = idx))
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
                                            onUpdateDraft(draft.copy(dpiStages = updated))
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
                                                onUpdateDraft(draft.copy(dpiStages = updated))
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
                                                    onUpdateDraft(draft.copy(dpiStages = updated))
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
            SettingsCard(title = "Stages in Cycle") {
                StudioSlider(
                    label = "Active stages",
                    valueText = "${draft.dpiStageCount} / 6",
                    value = draft.dpiStageCount.toFloat(),
                    onValueChange = { v ->
                        val count = v.roundToInt().coerceIn(1, 6)
                        val active = draft.activeDpiStage.coerceAtMost(count - 1)
                        onUpdateDraft(draft.copy(dpiStageCount = count, activeDpiStage = active))
                    },
                    valueRange = 1f..6f,
                    steps = 4
                )
                Text(
                    text = "Current stage: Stage ${draft.activeDpiStage + 1} (${draft.dpiStages.getOrElse(draft.activeDpiStage) { 800 }} DPI)",
                    fontSize = 12.sp,
                    color = StudioColors.TextSecondary
                )
            }

            SettingsCard(title = "DPI Indicator LED") {
                SegmentedControl(
                    options = listOf(0 to "Off", 1 to "Steady", 2 to "Breathing"),
                    selected = draft.dpiLedMode,
                    onSelect = { onUpdateDraft(draft.copy(dpiLedMode = it)) }
                )
            }

            SettingsCard(title = "Sensor Architecture") {
                Text(text = "PixArt PAW3395 / PAW3950 Class (Reference)", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = StudioColors.TextPrimary)
                Text(
                    text = "Changes above are local UI preview state only. Hardware write will activate once V9 Pro Plus opcode capture is completed.",
                    fontSize = 12.sp,
                    color = StudioColors.TextMuted
                )
            }
        }
    )
}

/**
 * Mouse Tab 3 — Button Mapping (Section 7).
 * TODO(Phase-MouseDriver): Connect button slot assignments to Mouse HID protocol.
 */
@Composable
private fun MouseButtonsSection(
    driver: DeviceDriver,
    draft: MouseUiDraftState,
    macros: List<UserMacro>,
    onUpdateDraft: (MouseUiDraftState) -> Unit
) {
    val slots = remember { MouseUiDraftState.DEFAULT_BUTTON_SLOTS }
    val selectedSlot: MouseButtonSlot? = slots.firstOrNull { it.slot == draft.selectedButtonSlot }
    val assignmentCategories = remember(macros) {
        buildList {
            add("Default" to "Default Mouse Function")
            add("Left Click" to "Mouse · Left Click")
            add("Right Click" to "Mouse · Right Click")
            add("Middle Click" to "Mouse · Middle Click")
            add("Forward" to "Mouse · Browser Forward")
            add("Back" to "Mouse · Browser Back")
            add("DPI Cycle" to "DPI · Next Stage")
            add("Media Play/Pause" to "Media · Play / Pause")
            add("Media Vol+" to "Media · Volume Up")
            add("Media Vol-" to "Media · Volume Down")
            macros.forEach { m -> add("Macro: ${m.name}" to "Macro · ${m.name}") }
            add("Disabled" to "Disable Button")
        }
    }

    ContentGrid(
        leftWeight = 1.25f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = "Mouse Button Layout",
                subtitle = "Click a hotspot on the diagram to inspect or assign",
                headerRight = {
                    UnintegratedBadge("UI Shell")
                    SecondaryActionButton(
                        text = "Reset Defaults",
                        icon = Icons.Default.Restore,
                        onClick = { onUpdateDraft(draft.copy(buttonAssignments = emptyMap())) }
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
                        val assigned = draft.buttonAssignments[slot.slot]
                        val xOff = ((slot.normX - 0.5f) * wPx * 0.72f).roundToInt()
                        val yOff = ((slot.normY - 0.5f) * hPx * 0.80f).roundToInt()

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
                                text = if (assigned != null) "${slot.slot + 1}. $assigned" else "${slot.slot + 1}. ${slot.name}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.White else StudioColors.TextPrimary
                            )
                        }
                    }
                }
            }
        },
        rightContent = {
            SettingsCard(
                title = selectedSlot?.let { "Assign: ${it.name}" } ?: "Button Assignment",
                subtitle = "UI preview state — hardware button write not yet integrated"
            ) {
                if (selectedSlot == null) {
                    Text("Select a button hotspot on the mouse diagram.", fontSize = 13.sp, color = StudioColors.TextSecondary)
                } else if (selectedSlot.locked) {
                    StatusBadge(text = "Primary Left Click Locked", color = StudioColors.TextSecondary, icon = Icons.Default.Info)
                    Text(
                        text = "Left Click is locked by safety policy unless another button is assigned as Primary Click first.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                } else {
                    val current = draft.buttonAssignments[selectedSlot.slot] ?: "Default"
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
                                        val next = if (key == "Default") {
                                            draft.buttonAssignments - selectedSlot.slot
                                        } else {
                                            draft.buttonAssignments + (selectedSlot.slot to key)
                                        }
                                        onUpdateDraft(draft.copy(buttonAssignments = next))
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
                                        fontWeight = if (isChosen) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    if (isChosen) {
                                        Text("Selected", fontSize = 11.sp, color = StudioColors.PrimaryLight)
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

/**
 * Mouse Tab 4 — Performance Settings (Section 7).
 * Covers all 10 required areas: Polling Rate, Sensor Mode, Lift-off Distance, Motion Sync,
 * Angle Snapping, Ripple Control, Click Debounce, Sleep Time, Receiver LED, Rapid Fire.
 * TODO(Phase-MouseDriver): Wire performance parameters to real mouse feature reports.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MousePerformanceSection(
    draft: MouseUiDraftState,
    isWired: Boolean,
    onUpdateDraft: (MouseUiDraftState) -> Unit
) {
    val pollingRates = remember { listOf(125, 250, 500, 1000, 2000, 4000, 8000) }

    ContentGrid(
        leftWeight = 1f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = "Polling Rate & Sensor Mode",
                headerRight = { UnintegratedBadge("UI Shell") }
            ) {
                Text(text = "Report Rate (Hz)", fontSize = 12.sp, color = StudioColors.TextSecondary)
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
                                .clickable { onUpdateDraft(draft.copy(pollingRateHz = hz)) }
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
                        text = "Note: Above 1000 Hz typically requires 2.4G 4K/8K high-speed receiver.",
                        fontSize = 11.sp,
                        color = StudioColors.TextMuted
                    )
                }

                HorizontalDivider(color = StudioColors.Border)

                SettingRow(label = "Sensor Mode", description = "Power vs tracking responsiveness") {
                    SegmentedControl(
                        options = listOf(0 to "LP", 1 to "HP", 2 to "Corded"),
                        selected = draft.sensorMode,
                        onSelect = { onUpdateDraft(draft.copy(sensorMode = it)) }
                    )
                }
            }

            SettingsCard(
                title = "Debounce, Power & Receiver",
                headerRight = { UnintegratedBadge("UI Shell") }
            ) {
                StudioSlider(
                    label = "Click Debounce",
                    valueText = "${draft.clickDebounceMs} ms",
                    value = draft.clickDebounceMs.toFloat(),
                    onValueChange = { onUpdateDraft(draft.copy(clickDebounceMs = it.roundToInt())) },
                    valueRange = 0f..30f
                )

                StudioSelect(
                    label = "Sleep Timeout",
                    options = listOf(
                        30 to "30 sec",
                        60 to "1 min",
                        300 to "5 min",
                        600 to "10 min",
                        1800 to "30 min"
                    ),
                    selected = draft.sleepSeconds,
                    onSelect = { onUpdateDraft(draft.copy(sleepSeconds = it)) }
                )

                StudioSelect(
                    label = "Receiver LED Mode",
                    options = listOf(
                        0 to "Connection + Battery",
                        1 to "Polling Rate Color",
                        2 to "Battery Warning Only",
                        3 to "LED Off"
                    ),
                    selected = draft.receiverLedMode,
                    onSelect = { onUpdateDraft(draft.copy(receiverLedMode = it)) }
                )
            }
        },
        rightContent = {
            SettingsCard(
                title = "Sensor Calibration",
                headerRight = { UnintegratedBadge("UI Shell") }
            ) {
                SettingRow(label = "Lift-off Distance (LOD)", description = "Tracking cutoff height") {
                    SegmentedControl(
                        options = listOf(7 to "0.7 mm", 10 to "1.0 mm", 20 to "2.0 mm"),
                        selected = draft.liftOffMm,
                        onSelect = { onUpdateDraft(draft.copy(liftOffMm = it)) }
                    )
                }
                HorizontalDivider(color = StudioColors.Border)
                StudioToggle(
                    label = "Motion Sync",
                    description = "Synchronize sensor SPI reads with USB polling intervals",
                    checked = draft.motionSync,
                    onCheckedChange = { onUpdateDraft(draft.copy(motionSync = it)) }
                )
                StudioToggle(
                    label = "Angle Snapping",
                    description = "Smooth slight diagonal jitter into straight horizontal/vertical lines",
                    checked = draft.angleSnapping,
                    onCheckedChange = { onUpdateDraft(draft.copy(angleSnapping = it)) }
                )
                StudioToggle(
                    label = "Ripple Control",
                    description = "Reduce high-DPI jitter above 3200 DPI (adds minimal smoothing)",
                    checked = draft.rippleControl,
                    onCheckedChange = { onUpdateDraft(draft.copy(rippleControl = it)) }
                )
            }

            SettingsCard(
                title = "Rapid Fire",
                headerRight = { UnintegratedBadge("UI Shell") }
            ) {
                SettingRow(label = "Fire Count", description = "Clicks triggered per press") {
                    SegmentedControl(
                        options = listOf(0 to "Hold", 1 to "1×", 2 to "2×", 3 to "3×"),
                        selected = draft.rapidFireTimes,
                        onSelect = { onUpdateDraft(draft.copy(rapidFireTimes = it)) }
                    )
                }
                StudioSlider(
                    label = "Fire Interval",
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
 * Shared Device Tab Hardware & Connection Inspector used by both Mouse (Tab 6) and Keyboard (Tab 7).
 * Preserves 100% of real UsbHostManager interface claiming, readDeviceInfo, dumpOnboardConfig,
 * restoreDefaults, and Packet Console launcher.
 */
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
    val p = driver.profile
    val connected = connectionState as? UsbConnectionState.Connected

    ContentGrid(
        leftWeight = 1.1f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = "Hardware & Connection Information",
                subtitle = "${p.brand} ${p.name} · Protocol ${p.protocolName}"
            ) {
                SettingRow(label = "Model ID", description = "Internal registry identifier") {
                    Text(p.id, fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = StudioColors.TextPrimary)
                }
                SettingRow(label = "Connection State") {
                    ConnectionBadge(isOnline = isOnline, linkRole = connected?.device?.linkRole)
                }
                SettingRow(label = "Firmware Version") {
                    Text(
                        text = deviceInfo?.firmware ?: if (isOnline) "Click Refresh Info" else "—",
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        color = StudioColors.TextPrimary
                    )
                }
                SettingRow(label = "Battery Level") {
                    if (deviceInfo?.batteryPercent != null) {
                        BatteryIndicator(percent = deviceInfo.batteryPercent, charging = deviceInfo.charging)
                    } else {
                        Text("Not reported / Wired", fontSize = 12.sp, color = StudioColors.TextMuted)
                    }
                }
                SettingRow(label = "Registered USB Rules") {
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryActionButton(
                        text = "Read Device Info",
                        icon = Icons.Default.Refresh,
                        enabled = isOnline && !isBusy,
                        onClick = onReadDeviceInfo
                    )
                    SecondaryActionButton(
                        text = "Dump Onboard Backup",
                        icon = Icons.Default.Save,
                        enabled = isOnline && !isBusy,
                        onClick = onDumpSnapshot
                    )
                }
            }

            if (onRestoreDefaults != null) {
                SettingsCard(
                    title = "Device Reset & Recovery",
                    subtitle = "Restore onboard keymap, lighting, settings or full factory memory"
                ) {
                    Text(
                        text = "Resets onboard configuration of ${p.name}. Make sure to create an Onboard Backup before performing a factory reset.",
                        fontSize = 12.sp,
                        color = StudioColors.TextSecondary
                    )
                    SecondaryActionButton(
                        text = "Restore Defaults / Factory Reset…",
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
                title = "USB HID Interfaces",
                subtitle = if (connected != null) {
                    "${connected.device.productName} (${connected.device.vidHex}:${connected.device.pidHex})"
                } else {
                    "Connect via USB OTG to inspect claimed HID interfaces & endpoints"
                }
            ) {
                if (connected == null) {
                    Text(
                        text = "No active USB connection.",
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
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Interface #${iface.index} (id=${iface.id}) · ${iface.classLabel}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) StudioColors.PrimaryLight else StudioColors.TextPrimary
                                        )
                                        if (isSelected) {
                                            Text("Claimed", fontSize = 11.sp, color = StudioColors.AccentGreen)
                                        }
                                    }
                                    val eps = if (iface.endpoints.isEmpty()) {
                                        "Control EP0 only"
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
                title = "Advanced Protocol Diagnostics",
                subtitle = "Inspect TX/RX HID reports or send raw Feature/Interrupt frames"
            ) {
                SecondaryActionButton(
                    text = "Open Raw Hex & Packet Console",
                    icon = Icons.Default.Code,
                    onClick = onOpenHexConsole
                )
            }
        }
    )
}
