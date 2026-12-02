package io.github.hoadev69.aulaandroid.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.hoadev69.aulaandroid.protocol.DeviceDriver
import io.github.hoadev69.aulaandroid.protocol.DeviceFeature
import io.github.hoadev69.aulaandroid.protocol.KbLightingConfig
import io.github.hoadev69.aulaandroid.protocol.KbPerKeyConfig
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.LiveApplyEngine
import io.github.hoadev69.aulaandroid.protocol.LiveApplyStatus
import io.github.hoadev69.aulaandroid.protocol.s75pro.S75ProProfile
import io.github.hoadev69.aulaandroid.ui.i18n.I18n
import io.github.hoadev69.aulaandroid.ui.model.LightingEffectDraft
import io.github.hoadev69.aulaandroid.ui.model.PaintTool
import io.github.hoadev69.aulaandroid.ui.theme.StudioColors
import io.github.hoadev69.aulaandroid.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlin.math.roundToInt

// Exact PRESET_COLORS from ref-aulatoolkit/src/renderer/src/components/ui.tsx
private val LIGHTING_SWATCHES = listOf(
    Triple(255, 255, 255), // White
    Triple(255, 90, 31),   // AULA Orange
    Triple(255, 0, 0),     // Red
    Triple(255, 160, 0),   // Amber
    Triple(255, 230, 0),   // Yellow
    Triple(0, 255, 80),    // Green
    Triple(0, 220, 255),   // Cyan
    Triple(0, 90, 255),    // Blue
    Triple(160, 0, 255),   // Purple
    Triple(255, 0, 200)    // Pink
)

/**
 * Keyboard Tab 2 — Lighting Workspace (Section 8), localized via I18n.S.
 * Preserves real S75ProDriver.applyLighting, applyBarLight, and applyPerKeyColors connections.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LightingPanel(
    driver: DeviceDriver,
    scope: CoroutineScope,
    usbHostManager: UsbHostManager,
    liveApplyEngine: LiveApplyEngine,
    isOnline: Boolean,
    linkRole: LinkRole,
    perKeyColors: Map<Int, Triple<Int, Int, Int>>,
    lightingDraft: LightingEffectDraft,
    onUpdateLightingDraft: (LightingEffectDraft) -> Unit,
    activeHardwareLightingMode: Int?,
    onUpdatePerKeyColors: (Map<Int, Triple<Int, Int, Int>>) -> Unit,
    selectedKeys: Set<Int>,
    onSelectAllKeys: () -> Unit,
    onKeyClick: (Int, Boolean) -> Unit,
    onKeyPaint: (Int) -> Unit,
    onKeyRightClick: (Int) -> Unit,
    primaryColor: Triple<Int, Int, Int>,
    onSelectPrimaryColor: (Triple<Int, Int, Int>) -> Unit,
    paintTool: PaintTool,
    onSelectPaintTool: (PaintTool) -> Unit,
    isBusy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = I18n.S
    val selectedMode = remember(lightingDraft.mode) {
        S75ProProfile.LIGHT_MODES.firstOrNull { it.mode == lightingDraft.mode }
            ?: S75ProProfile.LIGHT_MODES.firstOrNull()
            ?: S75ProProfile.LightModeDef(1, "Static", 0x31)
    }
    var selectedBarMode by remember {
        mutableStateOf(
            S75ProProfile.BAR_MODES.firstOrNull() ?: S75ProProfile.BarModeDef(0x20, "Flowing")
        )
    }
    val brightness = lightingDraft.brightness
    val speed = lightingDraft.speed
    val direction = lightingDraft.direction
    val colorful = lightingDraft.colorful
    var showCustomRgb by remember { mutableStateOf(false) }

    // Exact CAP bitmask from ref-aulatoolkit LightingPanel.tsx:
    // BRIGHTNESS=0x01, SPEED=0x02, DIR_LR=0x04, DIR_UD=0x08, COLORFUL=0x10, COLOR=0x20
    val supportsBrightness = (selectedMode.caps and 0x01) != 0
    val supportsSpeed = (selectedMode.caps and 0x02) != 0
    val supportsDirLR = (selectedMode.caps and 0x04) != 0
    val supportsDirUD = (selectedMode.caps and 0x08) != 0
    val supportsColorful = (selectedMode.caps and 0x10) != 0
    val supportsColor = (selectedMode.caps and 0x20) != 0

    val featureStates by liveApplyEngine.featureStates.collectAsState()
    val lightingSyncState = featureStates[driver.profile.id to DeviceFeature.KB_LIGHTING]
        ?: liveApplyEngine.stateFor(driver, DeviceFeature.KB_LIGHTING)
    val perKeySyncState = featureStates[driver.profile.id to DeviceFeature.KB_PER_KEY_RGB]
        ?: liveApplyEngine.stateFor(driver, DeviceFeature.KB_PER_KEY_RGB)
    val barSyncState = featureStates[driver.profile.id to DeviceFeature.KB_SIDE_BAR]
        ?: liveApplyEngine.stateFor(driver, DeviceFeature.KB_SIDE_BAR)

    fun submitLighting(
        debounceMs: Long,
        draft: LightingEffectDraft = lightingDraft,
        color: Triple<Int, Int, Int> = primaryColor,
        force: Boolean = false
    ) {
        onUpdateLightingDraft(draft)
        val cfg = KbLightingConfig(
            mode = draft.mode,
            r = color.first.coerceIn(0, 255),
            g = color.second.coerceIn(0, 255),
            b = color.third.coerceIn(0, 255),
            colorful = draft.colorful,
            brightness = draft.brightness,
            speed = draft.speed,
            direction = draft.direction
        )
        liveApplyEngine.submit(
            driver = driver,
            feature = DeviceFeature.KB_LIGHTING,
            value = cfg,
            debounceMs = debounceMs,
            force = force,
            validator = { v ->
                val c = v as? KbLightingConfig ?: return@submit "Invalid lighting config"
                if (c.brightness !in 0..5 || c.speed !in 0..5 || c.direction !in 0..3) {
                    "Lighting parameter out of range"
                } else {
                    null
                }
            }
        )
    }

    ContentGrid(
        leftWeight = 1.35f,
        rightWeight = 1f,
        leftContent = {
            KeyboardView(
                perKeyColors = perKeyColors,
                selectedKeys = selectedKeys,
                onKeyClick = onKeyClick,
                onKeyPaint = onKeyPaint,
                onKeyRightClick = onKeyRightClick,
                activeLayer = "Lighting",
                paintTool = paintTool,
                onSelectPaintTool = onSelectPaintTool,
                primaryColor = primaryColor,
                modifier = modifier
            )

            SettingsCard(
                title = s.lightPerKeyTitle,
                subtitle = s.lightPerKeySubtitle(perKeyColors.size),
                headerRight = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveApplyStatusBadge(perKeySyncState.status)
                        PrimaryActionButton(
                            text = s.lightApplyPerKey,
                            icon = Icons.Default.Save,
                            enabled = isOnline && !isBusy && perKeySyncState.status != LiveApplyStatus.APPLYING,
                            onClick = {
                                liveApplyEngine.submit(
                                    driver = driver,
                                    feature = DeviceFeature.KB_PER_KEY_RGB,
                                    value = KbPerKeyConfig(perKeyColors, brightness.coerceIn(0, 5)),
                                    debounceMs = 0L,
                                    force = true,
                                    validator = { v ->
                                        val cfg = v as? KbPerKeyConfig ?: return@submit "Invalid per-key config"
                                        if (cfg.brightness !in 0..5) "Brightness out of range" else null
                                    }
                                )
                            }
                        )
                    }
                }
            ) {
                // Single unified Per-Key toolbar
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val pointerTools = remember {
                        listOf(PaintTool.SELECT, PaintTool.BRUSH, PaintTool.ERASER)
                    }
                    SegmentedControl(
                        options = pointerTools.map { it to it.localizedLabel(s) },
                        selected = if (paintTool in pointerTools) paintTool else PaintTool.SELECT,
                        onSelect = onSelectPaintTool
                    )
                    SecondaryActionButton(
                        text = s.lightSelectAll,
                        onClick = onSelectAllKeys
                    )
                    SecondaryActionButton(
                        text = s.lightFillAll,
                        enabled = !isBusy,
                        onClick = {
                            onUpdatePerKeyColors(S75ProProfile.LAYOUT.associate { it.code to primaryColor })
                        }
                    )
                    if (selectedKeys.isNotEmpty()) {
                        SecondaryActionButton(
                            text = s.lightClearSelected,
                            enabled = !isBusy && selectedKeys.any { perKeyColors.containsKey(it) },
                            onClick = { onUpdatePerKeyColors(perKeyColors - selectedKeys) }
                        )
                    }
                    SecondaryActionButton(
                        text = s.lightClearAll,
                        icon = Icons.Default.DeleteOutline,
                        enabled = perKeyColors.isNotEmpty() && !isBusy,
                        onClick = { onUpdatePerKeyColors(emptyMap()) }
                    )
                }

                HorizontalDivider(color = StudioColors.Border)

                // Color Palette & Custom RGB Picker directly below toolbar
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(
                                        Color(
                                            primaryColor.first.coerceIn(0, 255),
                                            primaryColor.second.coerceIn(0, 255),
                                            primaryColor.third.coerceIn(0, 255)
                                        )
                                    )
                                    .border(1.dp, StudioColors.BorderLight, RoundedCornerShape(5.dp))
                            )
                            Text(
                                text = s.lightActiveSwatchLabel,
                                fontSize = 12.sp,
                                color = StudioColors.TextSecondary
                            )
                            Text(
                                text = "#%02X%02X%02X".format(
                                    primaryColor.first.coerceIn(0, 255),
                                    primaryColor.second.coerceIn(0, 255),
                                    primaryColor.third.coerceIn(0, 255)
                                ),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = StudioColors.TextPrimary
                            )
                        }
                        SecondaryActionButton(
                            text = s.lightCustomRgbLabel,
                            onClick = { showCustomRgb = !showCustomRgb }
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LIGHTING_SWATCHES.forEach { c ->
                            val isChosen = primaryColor == c
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(c.first, c.second, c.third))
                                    .border(
                                        width = if (isChosen) 2.5.dp else 1.dp,
                                        color = if (isChosen) Color.White else StudioColors.BorderLight,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectPrimaryColor(c) }
                            )
                        }
                    }

                    if (showCustomRgb) {
                        StudioSlider(
                            label = "R",
                            valueText = "${primaryColor.first}",
                            value = primaryColor.first.toFloat(),
                            onValueChange = {
                                onSelectPrimaryColor(primaryColor.copy(first = it.roundToInt().coerceIn(0, 255)))
                            },
                            valueRange = 0f..255f
                        )
                        StudioSlider(
                            label = "G",
                            valueText = "${primaryColor.second}",
                            value = primaryColor.second.toFloat(),
                            onValueChange = {
                                onSelectPrimaryColor(primaryColor.copy(second = it.roundToInt().coerceIn(0, 255)))
                            },
                            valueRange = 0f..255f
                        )
                        StudioSlider(
                            label = "B",
                            valueText = "${primaryColor.third}",
                            value = primaryColor.third.toFloat(),
                            onValueChange = {
                                onSelectPrimaryColor(primaryColor.copy(third = it.roundToInt().coerceIn(0, 255)))
                            },
                            valueRange = 0f..255f
                        )
                    }
                }
            }
        },
        rightContent = {
            SettingsCard(
                title = s.lightEffectsTitle,
                subtitle = s.lightEffectsSubtitle,
                headerRight = { LiveApplyStatusBadge(lightingSyncState.status) }
            ) {
                if (activeHardwareLightingMode == S75ProProfile.USER_LIGHT_MODE) {
                    Text(
                        text = s.lightPerKeyActiveNotice,
                        fontSize = 11.sp,
                        color = StudioColors.PrimaryLight
                    )
                }

                StudioSelect(
                    label = s.lightEffectModeLabel,
                    options = S75ProProfile.LIGHT_MODES.map { it to "${it.mode}. ${s.trDynamic(it.name)}" },
                    selected = selectedMode,
                    onSelect = { mode ->
                        val modeHasDirUD = (mode.caps and 0x08) != 0
                        val modeHasDirLR = (mode.caps and 0x04) != 0
                        val nextDir = when {
                            modeHasDirUD && direction !in 2..3 -> 2
                            modeHasDirLR && direction !in 0..1 -> 0
                            else -> direction
                        }
                        val nextColorful = if ((mode.caps and 0x10) != 0) {
                            mode.mode in listOf(11, 12, 13)
                        } else {
                            false
                        }
                        submitLighting(
                            debounceMs = 0L,
                            draft = lightingDraft.copy(
                                mode = mode.mode,
                                direction = nextDir,
                                colorful = nextColorful
                            ),
                            force = activeHardwareLightingMode == S75ProProfile.USER_LIGHT_MODE
                        )
                    },
                    minWidth = 190.dp
                )

                if (supportsBrightness) {
                    StudioSlider(
                        label = s.lightBrightnessLabel,
                        valueText = "$brightness / 5",
                        value = brightness.toFloat(),
                        onValueChange = {
                            val v = it.roundToInt().coerceIn(0, 5)
                            submitLighting(
                                debounceMs = 180L,
                                draft = lightingDraft.copy(brightness = v),
                                force = activeHardwareLightingMode == S75ProProfile.USER_LIGHT_MODE
                            )
                        },
                        valueRange = 0f..5f,
                        steps = 4
                    )
                }

                if (supportsSpeed) {
                    StudioSlider(
                        label = s.lightSpeedLabel,
                        valueText = "$speed / 5",
                        value = speed.toFloat(),
                        onValueChange = {
                            val v = it.roundToInt().coerceIn(0, 5)
                            submitLighting(
                                debounceMs = 180L,
                                draft = lightingDraft.copy(speed = v),
                                force = activeHardwareLightingMode == S75ProProfile.USER_LIGHT_MODE
                            )
                        },
                        valueRange = 0f..5f,
                        steps = 4
                    )
                }

                if (supportsDirLR || supportsDirUD) {
                    val dirOptions = buildList {
                        if (supportsDirLR) {
                            add(0 to s.lightDirLeftToRight)
                            add(1 to s.lightDirRightToLeft)
                        }
                        if (supportsDirUD) {
                            add(2 to s.lightDirUp)
                            add(3 to s.lightDirDown)
                        }
                    }
                    SettingRow(label = s.lightDirectionLabel, description = s.lightDirectionDesc) {
                        SegmentedControl(
                            options = dirOptions,
                            selected = direction,
                            onSelect = {
                                submitLighting(
                                    debounceMs = 0L,
                                    draft = lightingDraft.copy(direction = it),
                                    force = activeHardwareLightingMode == S75ProProfile.USER_LIGHT_MODE
                                )
                            }
                        )
                    }
                }

                if (supportsColorful) {
                    HorizontalDivider(color = StudioColors.Border)
                    StudioToggle(
                        label = s.lightRainbowLabel,
                        description = s.lightRainbowDesc,
                        checked = colorful,
                        onCheckedChange = {
                            submitLighting(
                                debounceMs = 0L,
                                draft = lightingDraft.copy(colorful = it),
                                force = activeHardwareLightingMode == S75ProProfile.USER_LIGHT_MODE
                            )
                        }
                    )
                }
            }

            SettingsCard(
                title = s.lightSideBarTitle,
                subtitle = s.lightSideBarSubtitle,
                headerRight = { LiveApplyStatusBadge(barSyncState.status) }
            ) {
                StudioSelect(
                    label = s.lightSideBarEffectLabel,
                    options = S75ProProfile.BAR_MODES.map { b ->
                        b to "%s (0x%02X)".format(s.trDynamic(b.name), b.mode)
                    },
                    selected = selectedBarMode,
                    onSelect = {
                        selectedBarMode = it
                        liveApplyEngine.submit(
                            driver = driver,
                            feature = DeviceFeature.KB_SIDE_BAR,
                            value = it.mode,
                            debounceMs = 0L
                        )
                    }
                )
            }
        }
    )
}
