package com.aula.devicestudio.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.s75pro.S75ProDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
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
 * Keyboard Tab 2 — Lighting Workspace (Section 8).
 * Preserves real S75ProDriver.applyLighting, applyBarLight, and applyPerKeyColors connections.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LightingPanel(
    driver: DeviceDriver,
    scope: CoroutineScope,
    usbHostManager: UsbHostManager,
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
    var direction by remember { mutableStateOf(0) } // 0 = Right/Forward, 1 = Left/Reverse
    var colorful by remember(selectedMode.mode) {
        mutableStateOf(selectedMode.mode in listOf(6, 8, 11, 12, 13))
    }

    val supportsColor = (selectedMode.caps and 0x10) != 0
    val supportsSpeed = (selectedMode.caps and 0x02) != 0
    val supportsBrightness = selectedMode.mode != 0

    ContentGrid(
        leftWeight = 1.35f,
        rightWeight = 1f,
        leftContent = {
            // 1. Live Interactive Keyboard Preview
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

            // 2. Per-Key RGB Canvas Controls
            SettingsCard(
                title = "Per-Key RGB Customization",
                subtitle = "${perKeyColors.size} / 80 keys painted in custom buffer",
                headerRight = {
                    SecondaryActionButton(
                        text = "Clear All",
                        icon = Icons.Default.DeleteOutline,
                        enabled = perKeyColors.isNotEmpty() && !isBusy,
                        onClick = { onUpdatePerKeyColors(emptyMap()) }
                    )
                    PrimaryActionButton(
                        text = "Apply Per-Key RGB",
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
                    label = "Canvas Paint Tool",
                    description = "Use Brush or Fill All to paint keys directly on the keyboard preview above"
                ) {
                    SegmentedControl(
                        options = PaintTool.entries.map { it to it.label },
                        selected = paintTool,
                        onSelect = onSelectPaintTool
                    )
                }
            }
        },
        rightContent = {
            // 3. Effects Selector & Main Lighting Controls
            SettingsCard(
                title = "Lighting Effect & Parameters",
                subtitle = "19 built-in hardware effects + Off"
            ) {
                StudioSelect(
                    label = "Effect Mode",
                    options = S75ProProfile.LIGHT_MODES.map { it to "${it.mode}. ${it.name}" },
                    selected = selectedMode,
                    onSelect = { selectedMode = it },
                    minWidth = 190.dp
                )

                StudioSlider(
                    label = "Brightness",
                    valueText = "$brightness / 10",
                    value = brightness.toFloat(),
                    onValueChange = { brightness = it.roundToInt().coerceIn(0, 10) },
                    valueRange = 0f..10f,
                    steps = 9,
                    enabled = supportsBrightness
                )

                StudioSlider(
                    label = "Animation Speed",
                    valueText = "$speed / 10",
                    value = speed.toFloat(),
                    onValueChange = { speed = it.roundToInt().coerceIn(0, 10) },
                    valueRange = 0f..10f,
                    steps = 9,
                    enabled = supportsSpeed
                )

                SettingRow(label = "Direction", description = "Wave / sweep travel direction") {
                    SegmentedControl(
                        options = listOf(0 to "Left → Right", 1 to "Right → Left"),
                        selected = direction,
                        onSelect = { direction = it },
                        enabled = supportsSpeed
                    )
                }

                HorizontalDivider(color = StudioColors.Border)

                // Color & Effect-Specific Settings
                StudioToggle(
                    label = "Rainbow / Multicolor Cycle",
                    description = "Override static RGB color with spectrum cycling",
                    checked = colorful,
                    onCheckedChange = { colorful = it },
                    enabled = selectedMode.mode != 0
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Active Color Swatch",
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
                                        if (supportsColor) colorful = false
                                    }
                            )
                        }
                    }
                }

                PrimaryActionButton(
                    text = "Apply Effect to Keyboard",
                    icon = Icons.Default.Bolt,
                    enabled = isOnline && !isBusy,
                    onClick = {
                        onSetBusy(true)
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    (driver as? S75ProDriver)?.applyLighting(
                                        transport = usbHostManager,
                                        linkRole = linkRole,
                                        mode = selectedMode.mode,
                                        r = primaryColor.first,
                                        g = primaryColor.second,
                                        b = primaryColor.third,
                                        colorful = colorful,
                                        brightness = brightness,
                                        speed = speed,
                                        direction = direction
                                    )
                                    usbHostManager.log(
                                        LogLevel.INFO,
                                        "Applied Lighting: mode=${selectedMode.name}, bright=$brightness, speed=$speed, dir=$direction"
                                    )
                                }
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Lighting apply error: ${e.message}")
                            } finally {
                                onSetBusy(false)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 4. Effect-Specific / Side Bar Light Strip Card
            SettingsCard(
                title = "Side Light Bar",
                subtitle = "Independent chassis accent bar mode"
            ) {
                StudioSelect(
                    label = "Side Bar Effect",
                    options = S75ProProfile.BAR_MODES.map { b -> b to "%s (0x%02X)".format(b.name, b.mode) },
                    selected = selectedBarMode,
                    onSelect = { selectedBarMode = it }
                )
                SecondaryActionButton(
                    text = "Apply Side Bar Mode",
                    enabled = isOnline && !isBusy,
                    onClick = {
                        onSetBusy(true)
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    (driver as? S75ProDriver)?.applyBarLight(
                                        transport = usbHostManager,
                                        linkRole = linkRole,
                                        mode = selectedBarMode.mode
                                    )
                                    usbHostManager.log(LogLevel.INFO, "Applied Side Bar: ${selectedBarMode.name}")
                                }
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Side Bar error: ${e.message}")
                            } finally {
                                onSetBusy(false)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}
