package com.aula.devicestudio.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.backup.ConfigBackupManager
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceInfoResult
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.LiveApplyEngine
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.i18n.I18n
import com.aula.devicestudio.ui.model.KeyboardTab
import com.aula.devicestudio.ui.model.LightingEffectDraft
import com.aula.devicestudio.ui.model.PaintTool
import com.aula.devicestudio.ui.model.UserMacro
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.ui.theme.StudioMotion
import com.aula.devicestudio.usb.UsbConnectionState
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import java.io.File

/**
 * Dedicated 7-tab Keyboard UI Shell (Overview, Lighting, Keys, Macros, Screen, Configuration, Device) — Section 8,
 * fully localized via I18n.S.
 */
@Composable
fun KeyboardShell(
    driver: DeviceDriver,
    scope: CoroutineScope,
    usbHostManager: UsbHostManager,
    liveApplyEngine: LiveApplyEngine,
    backupManager: ConfigBackupManager,
    connectionState: UsbConnectionState,
    deviceInfo: DeviceInfoResult?,
    selectedTab: KeyboardTab,
    onSelectTab: (KeyboardTab) -> Unit,
    activeProfileIndex: Int,
    profiles: List<Pair<Int, String>>,
    onSelectProfile: (Int) -> Unit,
    onImportJson: () -> Unit,
    onExportJson: () -> Unit,
    onExportBackupFile: (File) -> Unit,
    onQuickBackup: () -> Unit,
    onApplyToDevice: () -> Unit,
    onReadDeviceInfo: () -> Unit,
    onRestoreDefaultsRequested: () -> Unit,
    onSelectUsbInterface: (Int) -> Unit,
    onOpenHexConsole: () -> Unit,
    onPlaceholderNotice: (String) -> Unit,
    perKeyColors: Map<Int, Triple<Int, Int, Int>>,
    lightingDraft: LightingEffectDraft,
    onUpdateLightingDraft: (LightingEffectDraft) -> Unit,
    activeHardwareLightingMode: Int?,
    onUpdatePerKeyColors: (Map<Int, Triple<Int, Int, Int>>) -> Unit,
    selectedKeys: Set<Int>,
    selectedKeycode: Int?,
    onSelectAllKeys: () -> Unit,
    onKeyClick: (Int, Boolean) -> Unit,
    onKeyPaint: (Int) -> Unit,
    onKeyRightClick: (Int) -> Unit,
    activeLayer: String,
    onSelectLayer: (String) -> Unit,
    paintTool: PaintTool,
    onSelectPaintTool: (PaintTool) -> Unit,
    primaryColor: Triple<Int, Int, Int>,
    onSelectPrimaryColor: (Triple<Int, Int, Int>) -> Unit,
    keymapBase: Map<Int, S75ProProfile.KeyAction>,
    keymapFn: Map<Int, S75ProProfile.KeyAction>,
    onAssignKeyAction: (Int, S75ProProfile.KeyAction) -> Unit,
    onResetCurrentLayer: () -> Unit,
    macros: List<UserMacro>,
    onUpdateMacros: (List<UserMacro>) -> Unit,
    isBusy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = I18n.S
    val connected = connectionState as? UsbConnectionState.Connected
    val isOnline = connected?.device?.matchedDriver?.profile?.id == driver.profile.id
    val linkRole = connected?.device?.linkRole ?: LinkRole.USB

    val navTabs = remember(s) {
        KeyboardTab.entries.map { NavTabItem(id = it, title = it.localizedTitle(s), icon = it.icon) }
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
            onQuickBackup = onQuickBackup,
            onApplyToDevice = onApplyToDevice,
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

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                (fadeIn(tween(StudioMotion.StandardMs, easing = StudioMotion.EaseOutExpo)) +
                    slideInVertically(tween(StudioMotion.StandardMs, easing = StudioMotion.EaseOutExpo)) { it / 40 })
                    .togetherWith(fadeOut(tween(StudioMotion.MicroMs)))
            },
            label = "keyboardTabContent"
        ) { tab ->
            when (tab) {
                KeyboardTab.OVERVIEW -> KeyboardOverviewSection(
                    driver = driver,
                    isOnline = isOnline,
                    linkRole = if (isOnline) linkRole else null,
                    deviceInfo = deviceInfo,
                    perKeyColors = perKeyColors,
                    selectedKeys = selectedKeys,
                    onKeyClick = onKeyClick,
                    onKeyRightClick = onKeyRightClick,
                    keymapCount = keymapBase.size + keymapFn.size,
                    isBusy = isBusy,
                    onReadDeviceInfo = onReadDeviceInfo
                )
                KeyboardTab.LIGHTING -> LightingPanel(
                    driver = driver,
                    scope = scope,
                    usbHostManager = usbHostManager,
                    liveApplyEngine = liveApplyEngine,
                    isOnline = isOnline,
                    linkRole = linkRole,
                    perKeyColors = perKeyColors,
                    lightingDraft = lightingDraft,
                    onUpdateLightingDraft = onUpdateLightingDraft,
                    activeHardwareLightingMode = activeHardwareLightingMode,
                    onUpdatePerKeyColors = onUpdatePerKeyColors,
                    selectedKeys = selectedKeys,
                    onSelectAllKeys = onSelectAllKeys,
                    onKeyClick = onKeyClick,
                    onKeyPaint = onKeyPaint,
                    onKeyRightClick = onKeyRightClick,
                    primaryColor = primaryColor,
                    onSelectPrimaryColor = onSelectPrimaryColor,
                    paintTool = paintTool,
                    onSelectPaintTool = onSelectPaintTool,
                    isBusy = isBusy,
                    onSetBusy = onSetBusy
                )
                KeyboardTab.KEYS -> KeyboardKeysSection(
                    driver = driver,
                    scope = scope,
                    usbHostManager = usbHostManager,
                    liveApplyEngine = liveApplyEngine,
                    isOnline = isOnline,
                    linkRole = linkRole,
                    selectedKeycode = selectedKeycode,
                    selectedKeys = selectedKeys,
                    onKeyClick = onKeyClick,
                    activeLayer = activeLayer,
                    onSelectLayer = onSelectLayer,
                    keymapActions = if (activeLayer == "Fn") keymapFn else keymapBase,
                    onAssignKeyAction = onAssignKeyAction,
                    onResetLayerLocal = onResetCurrentLayer,
                    macros = macros,
                    isBusy = isBusy,
                    onSetBusy = onSetBusy
                )
                KeyboardTab.MACROS -> {
                    val macroSync = liveApplyEngine.stateFor(driver, com.aula.devicestudio.protocol.DeviceFeature.KB_MACROS)
                    MacrosWorkspacePanel(
                        macros = macros,
                        onUpdateMacros = onUpdateMacros,
                        onPlaceholderNotice = onPlaceholderNotice,
                        macroSyncState = macroSync,
                        isOnline = isOnline,
                        isBusy = isBusy,
                        onApplyMacros = {
                            val defs = macros.map { m ->
                                S75ProProfile.MacroDef(
                                    steps = m.steps.map { st ->
                                        S75ProProfile.MacroStep(kind = st.kind, code = st.code, ms = st.ms)
                                    }
                                )
                            }
                            liveApplyEngine.submit(
                                driver = driver,
                                feature = com.aula.devicestudio.protocol.DeviceFeature.KB_MACROS,
                                value = defs,
                                force = true
                            )
                        }
                    )
                }
                KeyboardTab.SCREEN -> ScreenPanel(
                    driver = driver,
                    scope = scope,
                    usbHostManager = usbHostManager,
                    isOnline = isOnline,
                    linkRole = linkRole,
                    isBusy = isBusy,
                    onSetBusy = onSetBusy,
                    onPlaceholderNotice = onPlaceholderNotice
                )
                KeyboardTab.CONFIGURATION -> SettingsBackupPanel(
                    backupManager = backupManager,
                    usbHostManager = usbHostManager,
                    liveApplyEngine = liveApplyEngine,
                    scope = scope,
                    activeDriver = driver,
                    isOnline = isOnline,
                    linkRole = linkRole,
                    isBusy = isBusy,
                    onSetBusy = onSetBusy,
                    onOpenBackupFile = onImportJson,
                    onExportBackupFile = onExportBackupFile,
                    onRestoreDefaultsRequested = onRestoreDefaultsRequested
                )
                KeyboardTab.DEVICE -> DeviceHardwareSection(
                    driver = driver,
                    connectionState = connectionState,
                    deviceInfo = deviceInfo,
                    isOnline = isOnline,
                    isBusy = isBusy,
                    onReadDeviceInfo = onReadDeviceInfo,
                    onDumpSnapshot = onQuickBackup,
                    onRestoreDefaults = onRestoreDefaultsRequested,
                    onSelectUsbInterface = onSelectUsbInterface,
                    onOpenHexConsole = onOpenHexConsole
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyboardOverviewSection(
    driver: DeviceDriver,
    isOnline: Boolean,
    linkRole: LinkRole?,
    deviceInfo: DeviceInfoResult?,
    perKeyColors: Map<Int, Triple<Int, Int, Int>>,
    selectedKeys: Set<Int>,
    onKeyClick: (Int, Boolean) -> Unit,
    onKeyRightClick: (Int) -> Unit,
    keymapCount: Int,
    isBusy: Boolean,
    onReadDeviceInfo: () -> Unit
) {
    val s = I18n.S
    val p = driver.profile

    ContentGrid(
        leftWeight = 1.3f,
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
                            StatusBadge(
                                text = s.homeProtocolBadge(p.protocolName),
                                color = StudioColors.TextSecondary
                            )
                        }

                        Spacer(Modifier.height(2.dp))
                        SecondaryActionButton(
                            text = s.kbRefreshStatus,
                            icon = Icons.Default.Refresh,
                            enabled = isOnline && !isBusy,
                            onClick = onReadDeviceInfo
                        )
                    }

                    Surface(
                        color = StudioColors.InputBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.size(width = 210.dp, height = 156.dp)
                    ) {
                        DeviceAssetImage(
                            modelId = p.id,
                            kind = p.kind,
                            modifier = Modifier
                                .padding(10.dp)
                                .fillMaxSize()
                        )
                    }
                }
            }

            KeyboardView(
                perKeyColors = perKeyColors,
                selectedKeys = selectedKeys,
                onKeyClick = onKeyClick,
                onKeyPaint = null,
                onKeyRightClick = onKeyRightClick,
                activeLayer = "Overview",
                paintTool = PaintTool.SELECT
            )
        },
        rightContent = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KbStatusTile(
                    label = s.kbPerKeyBufferLabel,
                    value = "${perKeyColors.size} / 80",
                    sub = s.kbCustomLedsSub,
                    modifier = Modifier.weight(1f)
                )
                KbStatusTile(
                    label = s.kbRemappingsLabel,
                    value = "$keymapCount",
                    sub = s.kbBaseFnSub,
                    modifier = Modifier.weight(1f)
                )
            }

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
                SettingsCard(title = s.kbTelemetryTitle) {
                    deviceInfo?.notes?.forEach { note ->
                        Text(text = "• $note", fontSize = 12.sp, color = StudioColors.TextSecondary)
                    }
                }
            }
        }
    )
}

@Composable
private fun KbStatusTile(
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
            Text(text = value, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = StudioColors.TextPrimary)
            Text(text = sub, fontSize = 11.sp, color = StudioColors.TextSecondary)
        }
    }
}
