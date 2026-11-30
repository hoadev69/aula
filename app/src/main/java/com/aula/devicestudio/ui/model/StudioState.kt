package com.aula.devicestudio.ui.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.ui.graphics.vector.ImageVector
import com.aula.devicestudio.protocol.s75pro.S75ProProfile

enum class StudioTab(val title: String, val icon: ImageVector, val subtitle: String) {
    OVERVIEW("Tổng quan", Icons.Default.Computer, "Thông số & Kết nối"),
    LIGHTING("Ánh sáng", Icons.Default.Palette, "Hiệu ứng LED & Per-Key RGB"),
    KEYS_MACRO("Phím & Macro", Icons.Default.Keyboard, "Ánh xạ phím & Trình sửa Macro"),
    SCREEN("Màn hình LCD", Icons.Default.DisplaySettings, "Màn hình TFT 1.14\" 135×240"),
    SETTINGS_BACKUP("Cài đặt & Backup", Icons.Default.Settings, "Onboard Settings & Quản lý File"),
    HEX_CONSOLE("Hex Console", Icons.Default.Terminal, "Gói tin TX/RX & Gửi lệnh Dev")
}

data class MacroStepItem(
    val kind: String, // "KEY_DOWN", "KEY_UP", "DELAY"
    val code: Int = 0,
    val ms: Int = 50
)

data class UserMacro(
    val id: String,
    val name: String,
    val playMode: Int = 0,
    val steps: List<MacroStepItem> = emptyList()
)

data class KeyboardProfileState(
    val id: String = "profile_1",
    val name: String = "Profile 1",
    val lightMode: Int = 11, // Rolling
    val lightR: Int = 0,
    val lightG: Int = 229,
    val lightB: Int = 255,
    val colorful: Boolean = true,
    val brightness: Int = 5,
    val speed: Int = 3,
    val direction: Int = 0,
    val barMode: Int = 0x20, // Flowing
    val perKeyColors: Map<Int, Triple<Int, Int, Int>> = emptyMap(),
    val keymapBase: Map<Int, S75ProProfile.KeyAction> = emptyMap(),
    val keymapFn: Map<Int, S75ProProfile.KeyAction> = emptyMap(),
    val settings: Map<String, Int> = S75ProProfile.DEFAULT_SETTINGS,
    val macros: List<UserMacro> = listOf(
        UserMacro(
            id = "macro_1",
            name = "Ctrl + C (Copy)",
            steps = listOf(
                MacroStepItem("KEY_DOWN", 0xE0),
                MacroStepItem("KEY_DOWN", 0x06),
                MacroStepItem("DELAY", ms = 40),
                MacroStepItem("KEY_UP", 0x06),
                MacroStepItem("KEY_UP", 0xE0)
            )
        ),
        UserMacro(
            id = "macro_2",
            name = "Ctrl + V (Paste)",
            steps = listOf(
                MacroStepItem("KEY_DOWN", 0xE0),
                MacroStepItem("KEY_DOWN", 0x19),
                MacroStepItem("DELAY", ms = 40),
                MacroStepItem("KEY_UP", 0x19),
                MacroStepItem("KEY_UP", 0xE0)
            )
        )
    )
)

enum class PaintTool(val label: String) {
    BRUSH("Bút vẽ"),
    FILL_ALL("Đổ tất cả"),
    ERASER("Tẩy"),
    SELECT("Chọn phím")
}

data class UndoSnapshot(
    val perKeyColors: Map<Int, Triple<Int, Int, Int>>,
    val keymapBase: Map<Int, S75ProProfile.KeyAction>,
    val keymapFn: Map<Int, S75ProProfile.KeyAction>
)

object DefaultProfiles {
    val INITIAL = listOf(
        KeyboardProfileState(id = "profile_1", name = "Profile 1", lightMode = 11, lightR = 0, lightG = 229, lightB = 255),
        KeyboardProfileState(id = "profile_2", name = "Profile 2", lightMode = 1, lightR = 167, lightG = 139, lightB = 250),
        KeyboardProfileState(id = "profile_3", name = "Profile 3", lightMode = 7, lightR = 74, lightG = 222, lightB = 128)
    )
}
