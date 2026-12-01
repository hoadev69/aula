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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.TransferMode
import com.aula.devicestudio.protocol.s75pro.S75ProDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.model.MacroStepItem
import com.aula.devicestudio.ui.model.PaintTool
import com.aula.devicestudio.ui.model.UserMacro
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class KeyActionOption(
    val category: String,
    val title: String,
    val action: S75ProProfile.KeyAction
)

private val KEY_ASSIGN_OPTIONS = listOf(
    KeyActionOption("Standard", "Default Key Function", S75ProProfile.KeyAction.Default),
    KeyActionOption("Standard", "Disable Key", S75ProProfile.KeyAction.Disable),
    KeyActionOption("Media", "Volume Up", S75ProProfile.KeyAction.Media(0xE9)),
    KeyActionOption("Media", "Volume Down", S75ProProfile.KeyAction.Media(0xEA)),
    KeyActionOption("Media", "Mute Audio", S75ProProfile.KeyAction.Media(0xE2)),
    KeyActionOption("Media", "Play / Pause", S75ProProfile.KeyAction.Media(0xCD)),
    KeyActionOption("Media", "Next Track", S75ProProfile.KeyAction.Media(0xB5)),
    KeyActionOption("Media", "Previous Track", S75ProProfile.KeyAction.Media(0xB6)),
    KeyActionOption("Mouse", "Mouse Left Click", S75ProProfile.KeyAction.Mouse(1)),
    KeyActionOption("Mouse", "Mouse Right Click", S75ProProfile.KeyAction.Mouse(3)),
    KeyActionOption("Mouse", "Mouse Middle Click", S75ProProfile.KeyAction.Mouse(2))
)

/**
 * Keyboard Tab 3 — Keys Remapping Workspace (Section 8).
 * Preserves real S75ProDriver.applyKeymap & Feature Report keymap readback.
 */
@Composable
fun KeyboardKeysSection(
    driver: DeviceDriver,
    scope: CoroutineScope,
    usbHostManager: UsbHostManager,
    isOnline: Boolean,
    linkRole: LinkRole,
    selectedKeycode: Int?,
    selectedKeys: Set<Int>,
    onKeyClick: (Int, Boolean) -> Unit,
    activeLayer: String,
    onSelectLayer: (String) -> Unit,
    keymapActions: Map<Int, S75ProProfile.KeyAction>,
    onAssignKeyAction: (Int, S75ProProfile.KeyAction) -> Unit,
    onResetLayerLocal: () -> Unit,
    macros: List<UserMacro>,
    isBusy: Boolean,
    onSetBusy: (Boolean) -> Unit
) {
    val keyDef = remember(selectedKeycode) {
        selectedKeycode?.let { code -> S75ProProfile.LAYOUT.firstOrNull { it.code == code } }
    }
    val currentAction = remember(selectedKeycode, keymapActions) {
        selectedKeycode?.let { keymapActions[it] } ?: S75ProProfile.KeyAction.Default
    }

    // Highlight remapped keys in AULA Orange on the keyboard diagram
    val remappedPreviewColors = remember(keymapActions) {
        keymapActions.entries
            .filter { it.value !is S75ProProfile.KeyAction.Default }
            .associate { it.key to Triple(255, 90, 31) }
    }

    ContentGrid(
        leftWeight = 1.35f,
        rightWeight = 1f,
        leftContent = {
            SettingsCard(
                title = if (activeLayer == "Fn") "Fn Layer Keymap" else "Base Layer Keymap",
                subtitle = "${remappedPreviewColors.size} custom binding(s) in $activeLayer layer",
                headerRight = {
                    SegmentedControl(
                        options = listOf("Base" to "Base Layer", "Fn" to "Fn Layer"),
                        selected = activeLayer,
                        onSelect = onSelectLayer
                    )
                    SecondaryActionButton(
                        text = "Reset Layer",
                        icon = Icons.Default.Restore,
                        enabled = keymapActions.isNotEmpty() && !isBusy,
                        onClick = onResetLayerLocal
                    )
                }
            ) {
                KeyboardView(
                    perKeyColors = remappedPreviewColors,
                    selectedKeys = selectedKeys,
                    onKeyClick = onKeyClick,
                    onKeyPaint = null,
                    onKeyRightClick = { code -> onKeyClick(code, false) },
                    activeLayer = activeLayer,
                    paintTool = PaintTool.SELECT
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryActionButton(
                        text = "Read $activeLayer from Device",
                        icon = Icons.Default.Download,
                        enabled = isOnline && !isBusy,
                        onClick = {
                            onSetBusy(true)
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        val isFn = activeLayer == "Fn"
                                        val cmd = if (isFn) S75ProProfile.Op.KEYMAP_FN else S75ProProfile.Op.KEYMAP
                                        val packet = S75ProProfile.command(cmd, 0, S75ProProfile.BLOCK_PACKETS)
                                        val rx = usbHostManager.sendAndReceive(TransferMode.FEATURE_REPORT, 0, packet)
                                        usbHostManager.log(
                                            LogLevel.INFO,
                                            "Read $activeLayer keymap (${rx?.size ?: 0} bytes returned)"
                                        )
                                    }
                                } catch (e: Exception) {
                                    usbHostManager.log(LogLevel.ERROR, "Read keymap error: ${e.message}")
                                } finally {
                                    onSetBusy(false)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    PrimaryActionButton(
                        text = "Apply $activeLayer Keymap",
                        icon = Icons.Default.Save,
                        enabled = isOnline && !isBusy,
                        onClick = {
                            onSetBusy(true)
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        (driver as? S75ProDriver)?.applyKeymap(
                                            transport = usbHostManager,
                                            linkRole = linkRole,
                                            isFnLayer = activeLayer == "Fn",
                                            actions = keymapActions
                                        )
                                        usbHostManager.log(
                                            LogLevel.INFO,
                                            "Applied $activeLayer keymap (${remappedPreviewColors.size} custom keys)"
                                        )
                                    }
                                } catch (e: Exception) {
                                    usbHostManager.log(LogLevel.ERROR, "Apply keymap error: ${e.message}")
                                } finally {
                                    onSetBusy(false)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        rightContent = {
            val actionSummary = describeS75Action(currentAction)
            SettingsCard(
                title = if (keyDef != null) "Assign Key: ${keyDef.name}" else "Key Assignment",
                subtitle = if (keyDef != null) {
                    "HID 0x%02X · Current: %s".format(keyDef.code, actionSummary)
                } else {
                    "Click any key on the keyboard layout to assign an action"
                }
            ) {
                if (keyDef == null) {
                    Text(
                        text = "No key selected. Left-click a keycap on the 80-key layout to view and modify its Base or Fn binding.",
                        fontSize = 13.sp,
                        color = StudioColors.TextMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        KEY_ASSIGN_OPTIONS.forEach { opt ->
                            val isSelected = currentAction == opt.action
                            AssignmentOptionItem(
                                category = opt.category,
                                title = opt.title,
                                isSelected = isSelected,
                                onClick = { onAssignKeyAction(keyDef.code, opt.action) }
                            )
                        }

                        if (macros.isNotEmpty()) {
                            HorizontalDivider(color = StudioColors.Border, modifier = Modifier.padding(vertical = 4.dp))
                            Text("Macros", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
                            macros.forEachIndexed { idx, macro ->
                                val macroAction = S75ProProfile.KeyAction.Macro(idx, macro.playMode, 1)
                                val isSelected = (currentAction as? S75ProProfile.KeyAction.Macro)?.index == idx
                                AssignmentOptionItem(
                                    category = "M${idx + 1}",
                                    title = macro.name,
                                    isSelected = isSelected,
                                    onClick = { onAssignKeyAction(keyDef.code, macroAction) }
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun AssignmentOptionItem(
    category: String,
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .hoverable(interaction)
            .clickable(onClick = onClick),
        color = when {
            isSelected -> StudioColors.PrimaryGlow
            hovered -> StudioColors.PanelHover
            else -> StudioColors.InputBg
        },
        border = BorderStroke(1.dp, if (isSelected) StudioColors.Primary else StudioColors.Border),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusBadge(
                text = category,
                color = if (isSelected) StudioColors.PrimaryLight else StudioColors.TextMuted
            )
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isSelected) StudioColors.TextPrimary else StudioColors.TextSecondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun describeS75Action(action: S75ProProfile.KeyAction): String = when (action) {
    is S75ProProfile.KeyAction.Default -> "Default"
    is S75ProProfile.KeyAction.Disable -> "Disabled"
    is S75ProProfile.KeyAction.Media -> "Media (0x%04X)".format(action.usage)
    is S75ProProfile.KeyAction.Mouse -> "Mouse (#${action.id})"
    is S75ProProfile.KeyAction.Macro -> "Macro M${action.index + 1}"
    is S75ProProfile.KeyAction.Key -> "Key (0x%02X)".format(action.code)
}

/**
 * Shared Desktop Macro Manager Workspace used by Mouse (Tab 5) & Keyboard (Tab 4).
 * Includes Macro list, Macro details, Editor panel, Timeline/event list area, and Record/Action toolbar.
 * TODO(Phase-MacroEngine): Wire live hardware key-capture hook & onboard macro block upload.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacrosWorkspacePanel(
    macros: List<UserMacro>,
    onUpdateMacros: (List<UserMacro>) -> Unit,
    onPlaceholderNotice: (String) -> Unit
) {
    var selectedMacroId by remember(macros.size) {
        mutableStateOf(macros.firstOrNull()?.id)
    }
    val selectedMacro = macros.firstOrNull { it.id == selectedMacroId } ?: macros.firstOrNull()

    ContentGrid(
        leftWeight = 0.85f,
        rightWeight = 1.45f,
        leftContent = {
            SettingsCard(
                title = "Macros (${macros.size})",
                headerRight = {
                    SecondaryActionButton(
                        text = "New Macro",
                        icon = Icons.Default.Add,
                        onClick = {
                            val nextIndex = macros.size + 1
                            val created = UserMacro(
                                id = "macro_${System.currentTimeMillis()}",
                                name = "Macro $nextIndex",
                                steps = emptyList()
                            )
                            onUpdateMacros(macros + created)
                            selectedMacroId = created.id
                        }
                    )
                }
            ) {
                if (macros.isEmpty()) {
                    Text(
                        text = "No macros created yet. Click New Macro to build a sequence.",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        macros.forEachIndexed { idx, m ->
                            val active = m.id == selectedMacro?.id
                            val interaction = remember { MutableInteractionSource() }
                            val hovered by interaction.collectIsHoveredAsState()
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .hoverable(interaction)
                                    .clickable { selectedMacroId = m.id },
                                color = when {
                                    active -> StudioColors.PrimaryGlow
                                    hovered -> StudioColors.PanelHover
                                    else -> StudioColors.InputBg
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (active) StudioColors.Primary else StudioColors.Border
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusBadge(
                                        text = "M${idx + 1}",
                                        color = if (active) StudioColors.PrimaryLight else StudioColors.TextMuted
                                    )
                                    Text(
                                        text = m.name,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        color = StudioColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${m.steps.size} steps",
                                        fontSize = 11.sp,
                                        color = StudioColors.TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        rightContent = {
            SettingsCard(
                title = "Macro Editor",
                headerRight = {
                    UnintegratedBadge("UI Shell · Chưa nối Macro Driver")
                }
            ) {
                if (selectedMacro == null) {
                    Text(
                        text = "Select or create a macro from the left panel.",
                        fontSize = 13.sp,
                        color = StudioColors.TextSecondary
                    )
                } else {
                    // Macro Name + Trigger Mode + Record Toolbar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioColors.InputBg)
                                .border(1.dp, StudioColors.Border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            BasicTextField(
                                value = selectedMacro.name,
                                onValueChange = { newName ->
                                    onUpdateMacros(
                                        macros.map { if (it.id == selectedMacro.id) it.copy(name = newName) else it }
                                    )
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = StudioColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(StudioColors.Primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        StudioSelect(
                            options = listOf(
                                0 to "Play Once",
                                1 to "Repeat While Held",
                                2 to "Toggle Loop"
                            ),
                            selected = selectedMacro.playMode,
                            onSelect = { mode ->
                                onUpdateMacros(
                                    macros.map { if (it.id == selectedMacro.id) it.copy(playMode = mode) else it }
                                )
                            },
                            minWidth = 150.dp
                        )
                    }

                    // Action / Record Toolbar
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SecondaryActionButton(
                            text = "Record Keys (TODO)",
                            icon = Icons.Default.FiberManualRecord,
                            enabled = false,
                            onClick = {
                                onPlaceholderNotice("Live keystroke recording chưa tích hợp trong giai đoạn UI Foundation.")
                            }
                        )
                        SecondaryActionButton(
                            text = "+ 50ms Delay",
                            icon = Icons.Default.Schedule,
                            onClick = {
                                val nextSteps = selectedMacro.steps + MacroStepItem(kind = "DELAY", ms = 50)
                                onUpdateMacros(
                                    macros.map { if (it.id == selectedMacro.id) it.copy(steps = nextSteps) else it }
                                )
                            }
                        )
                        SecondaryActionButton(
                            text = "Clear Steps",
                            icon = Icons.Default.Close,
                            enabled = selectedMacro.steps.isNotEmpty(),
                            onClick = {
                                onUpdateMacros(
                                    macros.map { if (it.id == selectedMacro.id) it.copy(steps = emptyList()) else it }
                                )
                            }
                        )
                        SecondaryActionButton(
                            text = "Delete Macro",
                            icon = Icons.Default.DeleteOutline,
                            danger = true,
                            onClick = {
                                onUpdateMacros(macros.filterNot { it.id == selectedMacro.id })
                            }
                        )
                    }

                    HorizontalDivider(color = StudioColors.Border)

                    // Timeline / Event List Area
                    Text(
                        text = "EVENT TIMELINE (${selectedMacro.steps.size} EVENTS)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = StudioColors.TextMuted
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioColors.InputBg)
                            .border(1.dp, StudioColors.Border, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        if (selectedMacro.steps.isEmpty()) {
                            Text(
                                text = "0 events in sequence. Add steps or delays above.",
                                fontSize = 12.sp,
                                color = StudioColors.TextMuted,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                selectedMacro.steps.forEachIndexed { stepIdx, step ->
                                    MacroStepChip(
                                        step = step,
                                        onRemove = {
                                            val next = selectedMacro.steps.toMutableList().apply { removeAt(stepIdx) }
                                            onUpdateMacros(
                                                macros.map { if (it.id == selectedMacro.id) it.copy(steps = next) else it }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun MacroStepChip(
    step: MacroStepItem,
    onRemove: () -> Unit
) {
    val isDelay = step.kind.equals("DELAY", ignoreCase = true)
    val isDown = step.kind.endsWith("DOWN", ignoreCase = true)
    val color = when {
        isDelay -> StudioColors.AccentAmber
        isDown -> StudioColors.AccentGreen
        else -> StudioColors.TextSecondary
    }
    val keyLabel = S75ProProfile.LAYOUT.firstOrNull { it.code == step.code }?.name
        ?: "0x%02X".format(step.code)
    val text = when {
        isDelay -> "⏱ ${step.ms} ms"
        isDown -> "↓ $keyLabel"
        else -> "↑ $keyLabel"
    }

    Surface(
        color = StudioColors.PanelVariant,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = text,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = color
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(18.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove step",
                    tint = StudioColors.TextMuted,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}
