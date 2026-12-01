package com.aula.devicestudio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceFeature
import com.aula.devicestudio.protocol.KbLightingConfig
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.LiveApplyEngine
import com.aula.devicestudio.protocol.s75pro.S75ProDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.i18n.I18n
import com.aula.devicestudio.ui.model.PaintTool
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val LIGHTING_SWATCHES = listOf(
    Triple(255, 90, 31),   // AULA Orange
    Triple(255, 255, 255), // Pure White
    Triple(239, 68, 68),   // Red
    Triple(245, 158, 11),  // Amber
    Triple(34, 197, 94),   // Green
    Triple(6, 182, 212),   // Cyan
    Triple(59, 130, 246),  // Blue
    Triple(168, 85, 247),  // Purple
    Triple(236, 72, 153)   // Pink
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
    onUpdatePerKeyColors: (Map<Int, Triple<Int, Int, Int>>) -> Unit,
    selectedKeys: Set<Int>,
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
    var selectedMode by remember {
        mutableStateOf(
            S75ProProfile.LIGHT_MODES.firstOrNull { it.mode == 11 }
                ?: S75ProProfile.LIGHT_MODES.firstOrNull()
                ?: S75ProProfile.LightModeDef(1, "Static", 0x31)
        )
    }
    var selectedBarMode by remember {
        mutableStateOf(
            S75ProProfile.BAR_MODES.firstOrNull() ?: S75ProProfile.BarModeDef(0x20, "Flowing")
        )
    }
    var brightness by remember { mutableStateOf(5) }
    var speed by remember { mutableStateOf(3) }
    var direction by remember { mutableStateOf(0) }
    var colorful by remember(selectedMode.mode) {
        mutableStateOf(selectedMode.mode in listOf(6, 8, 11, 12, 13))
    }

    val supportsColor = (selectedMode.caps and 0x10) != 0
    val supportsSpeed = (selectedMode.caps and 0x02) != 0
    val supportsBrightness = selectedMode.mode != 0

    val featureStates by liveApplyEngine.featureStates.collectAsState()
    val lightingSyncState = featureStates[driver.profile.id to DeviceFeature.KB_LIGHTING]
        ?: liveApplyEngine.stateFor(driver, DeviceFeature.KB_LIGHTING)
    val barSyncState = featureStates[driver.profile.id to DeviceFeature.KB_SIDE_BAR]
        ?: liveApplyEngine.stateFor(driver, DeviceFeature.KB_SIDE_BAR)

    fun submitLighting(
        debounceMs: Long,
        mode: S75ProProfile.LightModeDef = selectedMode,
        color: Triple<Int, Int, Int> = primaryColor,
        isColorful: Boolean = colorful,
        bright: Int = brightness,
        spd: Int = speed,
        dir: Int = direction
    ) {
        val cfg = KbLightingConfig(
            mode = mode.mode,
            r = color.first.coerceIn(0, 255),
            g = color.second.coerceIn(0, 255),
            b = color.third.coerceIn(0, 255),
            colorful = isColorful,
            brightness = bright,
            speed = spd,
            direction = dir
        )
        liveApplyEngine.submit(
            driver = driver,
            feature = DeviceFeature.KB_LIGHTING,
            value = cfg,
            debounceMs = debounceMs,
            validator = { v ->
                val c = v as? KbLightingConfig ?: return@submit "Invalid lighting config"
                if (c.brightness !in 0..10 || c.speed !in 0..10 || c.direction !in 0..1) {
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
                    SecondaryActionButton(
                        text = s.lightClearAll,
                        icon = Icons.Default.DeleteOutline,
                        enabled = perKeyColors.isNotEmpty() && !isBusy,
                        onClick = { onUpdatePerKeyColors(emptyMap()) }
                    )
                    PrimaryActionButton(
                        text = s.lightApplyPerKey,
                        icon = Icons.Default.Save,
                        enabled = isOnline && !isBusy,
                        onClick = {
                            onSetBusy(true)
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        (driver as? S75ProDriver)?.applyPerKeyColors(
                                            transport = usbHostManager,
                                            linkRole = linkRole,
                                            colors = perKeyColors,
                                            brightness = brightness
                                        )
                                        usbHostManager.log(
                                            LogLevel.INFO,
                                            "Applied Per-Key RGB (${perKeyColors.size} painted keys, brightness=$brightness)"
                                        )
                                    }
                                } catch (e: Exception) {
                                    usbHostManager.log(LogLevel.ERROR, "Per-Key RGB error: ${e.message}")
                                } finally {
                                    onSetBusy(false)
                                }
                            }
                        }
                    )
                }
            ) {
                SettingRow(
                    label = s.lightPaintToolLabel,
                    description = s.lightPaintToolDesc
                ) {
                    SegmentedControl(
                        options = PaintTool.entries.map { it to it.localizedLabel(s) },
                        selected = paintTool,
                        onSelect = onSelectPaintTool
                    )
                }
            }
        },
        rightContent = {
            SettingsCard(
                title = s.lightEffectsTitle,
                subtitle = s.lightEffectsSubtitle,
                headerRight = { LiveApplyStatusBadge(lightingSyncState.status) }
            ) {
                StudioSelect(
                    label = s.lightEffectModeLabel,
                    options = S75ProProfile.LIGHT_MODES.map { it to "${it.mode}. ${s.trDynamic(it.name)}" },
                    selected = selectedMode,
                    onSelect = { mode ->
                        selectedMode = mode
                        val nextColorful = mode.mode in listOf(6, 8, 11, 12, 13)
                        colorful = nextColorful
                        submitLighting(0L, mode = mode, isColorful = nextColorful)
                    },
                    minWidth = 190.dp
                )

                StudioSlider(
                    label = s.lightBrightnessLabel,
                    valueText = "$brightness / 10",
                    value = brightness.toFloat(),
                    onValueChange = {
                        val v = it.roundToInt().coerceIn(0, 10)
                        brightness = v
                        submitLighting(180L, bright = v)
                    },
                    valueRange = 0f..10f,
                    steps = 9,
                    enabled = supportsBrightness
                )

                StudioSlider(
                    label = s.lightSpeedLabel,
                    valueText = "$speed / 10",
                    value = speed.toFloat(),
                    onValueChange = {
                        val v = it.roundToInt().coerceIn(0, 10)
                        speed = v
                        submitLighting(180L, spd = v)
                    },
                    valueRange = 0f..10f,
                    steps = 9,
                    enabled = supportsSpeed
                )

                SettingRow(label = s.lightDirectionLabel, description = s.lightDirectionDesc) {
                    SegmentedControl(
                        options = listOf(0 to s.lightDirLeftToRight, 1 to s.lightDirRightToLeft),
                        selected = direction,
                        onSelect = {
                            direction = it
                            submitLighting(0L, dir = it)
                        },
                        enabled = supportsSpeed
                    )
                }

                HorizontalDivider(color = StudioColors.Border)

                StudioToggle(
                    label = s.lightRainbowLabel,
                    description = s.lightRainbowDesc,
                    checked = colorful,
                    onCheckedChange = {
                        colorful = it
                        submitLighting(0L, isColorful = it)
                    },
                    enabled = selectedMode.mode != 0
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                                    .clickable {
                                        onSelectPrimaryColor(c)
                                        val nextColorful = if (supportsColor) false else colorful
                                        if (supportsColor) colorful = false
                                        submitLighting(0L, color = c, isColorful = nextColorful)
                                    }
                            )
                        }
                    }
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
