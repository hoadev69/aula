package com.aula.devicestudio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.s75pro.S75ProDriver
import com.aula.devicestudio.protocol.s75pro.S75ProProfile
import com.aula.devicestudio.ui.model.UserMacro
import com.aula.devicestudio.ui.theme.StudioColors
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class KeyRemapPreset(
    val title: String,
    val action: S75ProProfile.KeyAction
)

private val COMMON_REMAPS = listOf(
    KeyRemapPreset("Mặc định (Default)", S75ProProfile.KeyAction.Default),
    KeyRemapPreset("Tắt phím (Disable)", S75ProProfile.KeyAction.Disable),
    KeyRemapPreset("Media: Tăng âm lượng", S75ProProfile.KeyAction.Media(0xE9)),
    KeyRemapPreset("Media: Giảm âm lượng", S75ProProfile.KeyAction.Media(0xEA)),
    KeyRemapPreset("Media: Tắt tiếng (Mute)", S75ProProfile.KeyAction.Media(0xE2)),
    KeyRemapPreset("Media: Play / Pause", S75ProProfile.KeyAction.Media(0xCD)),
    KeyRemapPreset("Media: Bài tiếp (Next)", S75ProProfile.KeyAction.Media(0xB5)),
    KeyRemapPreset("Media: Bài trước (Prev)", S75ProProfile.KeyAction.Media(0xB6)),
    KeyRemapPreset("Chuột: Click trái", S75ProProfile.KeyAction.Mouse(1)),
    KeyRemapPreset("Chuột: Click phải", S75ProProfile.KeyAction.Mouse(3)),
    KeyRemapPreset("Chuột: Click giữa", S75ProProfile.KeyAction.Mouse(2))
)

/**
 * Bảng điều khiển gán phím, chuyển layer Base/Fn và quản lý Macro.
 */
@Composable
fun KeysMacroPanel(
    driver: DeviceDriver,
    scope: CoroutineScope,
    usbHostManager: UsbHostManager? = null,
    linkRole: LinkRole = LinkRole.USB,
    selectedKeycode: Int? = null,
    activeLayer: String = "Base",
    onSelectLayer: ((String) -> Unit)? = null,
    keymapActions: Map<Int, S75ProProfile.KeyAction> = emptyMap(),
    onAssignKeyAction: ((code: Int, action: S75ProProfile.KeyAction) -> Unit)? = null,
    macros: List<UserMacro> = emptyList(),
    isBusy: Boolean = false,
    onSetBusy: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var layer by remember(activeLayer) { mutableStateOf(activeLayer) }
    var remapDropdownExpanded by remember { mutableStateOf(false) }

    val keyDef = remember(selectedKeycode) {
        selectedKeycode?.let { code -> S75ProProfile.LAYOUT.firstOrNull { it.code == code } }
    }

    val currentAction = remember(selectedKeycode, keymapActions) {
        selectedKeycode?.let { keymapActions[it] } ?: S75ProProfile.KeyAction.Default
    }

    val actionLabel = when (currentAction) {
        is S75ProProfile.KeyAction.Default -> "Mặc định (Default)"
        is S75ProProfile.KeyAction.Disable -> "Tắt phím (Disable)"
        is S75ProProfile.KeyAction.Media -> "Media (Usage 0x%04X)".format((currentAction as S75ProProfile.KeyAction.Media).usage)
        is S75ProProfile.KeyAction.Mouse -> "Chuột (ID ${(currentAction as S75ProProfile.KeyAction.Mouse).id})"
        is S75ProProfile.KeyAction.Macro -> "Macro #${(currentAction as S75ProProfile.KeyAction.Macro).index}"
        is S75ProProfile.KeyAction.Key -> "Phím 0x%02X".format((currentAction as S75ProProfile.KeyAction.Key).code)
    }

    val isConnected = usbHostManager != null

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StudioColors.Panel),
        border = BorderStroke(1.dp, StudioColors.Border),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Keyboard, contentDescription = null, tint = StudioColors.Primary)
                    Text(
                        text = "Phím & Macro",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioColors.TextPrimary
                    )
                }
                Surface(
                    color = StudioColors.PanelVariant,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, StudioColors.Border)
                ) {
                    Text(
                        text = "Layer: $layer",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StudioColors.Primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = StudioColors.Border, thickness = 1.dp)

            // 1. LAYER CHUYỂN ĐỔI (BASE / FN)
            Text(text = "Chọn lớp phím (Layer):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Base", "Fn").forEach { l ->
                    FilterChip(
                        selected = layer == l,
                        onClick = {
                            layer = l
                            onSelectLayer?.invoke(l)
                        },
                        label = { Text("Lớp $l", fontSize = 12.sp) }
                    )
                }
            }

            // 2. THÔNG TIN PHÍM ĐANG CHỌN VÀ GÁN CHỨC NĂNG (KEY REMAP)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = StudioColors.PanelVariant,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, StudioColors.Border)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (keyDef != null) "Phím đang chọn: ${keyDef.name}" else "Chưa chọn phím nào",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (keyDef != null) StudioColors.Primary else StudioColors.TextMuted
                    )
                    Text(
                        text = if (keyDef != null) "Mã HID: 0x%02X • Đang gán: $actionLabel".format(keyDef.code)
                        else "Nhấp chuột vào một phím trên sơ đồ bàn phím bên trái để gán chức năng.",
                        fontSize = 11.sp,
                        color = StudioColors.TextSecondary
                    )

                    if (keyDef != null) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { remapDropdownExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Gán lại chức năng: $actionLabel", fontSize = 12.sp)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = remapDropdownExpanded,
                                onDismissRequest = { remapDropdownExpanded = false }
                            ) {
                                COMMON_REMAPS.forEach { item ->
                                    DropdownMenuItem(
                                        text = { Text(item.title) },
                                        onClick = {
                                            onAssignKeyAction?.invoke(keyDef.code, item.action)
                                            remapDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. DANH SÁCH MACRO
            Text(text = "Danh sách Macro (${macros.size}):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StudioColors.TextMuted)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                macros.forEach { m ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = StudioColors.PanelHover,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, StudioColors.Border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = m.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${m.steps.size} bước • ID: ${m.id}",
                                    fontSize = 10.sp,
                                    color = StudioColors.TextMuted
                                )
                            }
                            if (keyDef != null) {
                                OutlinedButton(
                                    onClick = {
                                        onAssignKeyAction?.invoke(keyDef.code, S75ProProfile.KeyAction.Macro(0, 0, 1))
                                    }
                                ) {
                                    Text("Gán vào ${keyDef.name}", fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 4. NÚT THAO TÁC ĐỌC VÀ GHI KEYMAP THỰC TẾ
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val transport = usbHostManager ?: return@Button
                        onSetBusy?.invoke(true)
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    transport.log(LogLevel.INFO, "Đang đọc Keymap lớp $layer từ bàn phím...")
                                    val isFn = layer == "Fn"
                                    val cmd = if (isFn) S75ProProfile.Op.KEYMAP_FN else S75ProProfile.Op.KEYMAP
                                    val packet = S75ProProfile.command(cmd, 0, S75ProProfile.BLOCK_PACKETS)
                                    val rx = transport.sendAndReceive(com.aula.devicestudio.protocol.TransferMode.FEATURE_REPORT, 0, packet)
                                    transport.log(
                                        LogLevel.INFO,
                                        "Đã đọc Keymap lớp $layer (${rx?.size ?: 0} bytes nhận được từ bàn phím)."
                                    )
                                }
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Lỗi đọc keymap: ${e.message}")
                            } finally {
                                onSetBusy?.invoke(false)
                            }
                        }
                    },
                    enabled = !isBusy && isConnected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Đọc Keymap lớp $layer từ bàn phím")
                }

                Button(
                    onClick = {
                        val transport = usbHostManager ?: return@Button
                        val s75 = driver as? S75ProDriver ?: return@Button
                        onSetBusy?.invoke(true)
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    transport.log(LogLevel.INFO, "Đang ghi Keymap lớp $layer (${keymapActions.size} phím tùy chỉnh)...")
                                    s75.applyKeymap(
                                        transport = transport,
                                        linkRole = linkRole,
                                        isFnLayer = layer == "Fn",
                                        actions = keymapActions
                                    )
                                    transport.log(LogLevel.INFO, "Ghi Keymap lớp $layer hoàn tất thành công.")
                                }
                            } catch (e: Exception) {
                                usbHostManager.log(LogLevel.ERROR, "Lỗi ghi keymap: ${e.message}")
                            } finally {
                                onSetBusy?.invoke(false)
                            }
                        }
                    },
                    enabled = !isBusy && isConnected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Áp dụng Keymap lớp $layer vào bàn phím")
                }
            }
        }
    }
}
