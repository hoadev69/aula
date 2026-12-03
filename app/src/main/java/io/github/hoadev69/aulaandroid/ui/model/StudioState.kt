package io.github.hoadev69.aulaandroid.ui.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.hoadev69.aulaandroid.protocol.s75pro.S75ProProfile
import io.github.hoadev69.aulaandroid.ui.i18n.AppStrings

enum class AppDestination {
    HOME,
    DEVICE,
    APP_SETTINGS
}

/**
 * 6-tab navigation shell dedicated to Mouse devices (Section 7).
 */
enum class MouseTab(val title: String, val icon: ImageVector) {
    OVERVIEW("Overview", Icons.Default.Dashboard),
    DPI("DPI", Icons.Default.Speed),
    BUTTONS("Buttons", Icons.Default.Mouse),
    PERFORMANCE("Performance", Icons.Default.Tune),
    MACROS("Macros", Icons.Default.PlayCircle),
    DEVICE("Device", Icons.Default.Build);

    fun localizedTitle(s: AppStrings): String = when (this) {
        OVERVIEW -> s.tabOverview
        DPI -> s.tabDpi
        BUTTONS -> s.tabButtons
        PERFORMANCE -> s.tabPerformance
        MACROS -> s.tabMacros
        DEVICE -> s.tabDevice
    }
}

/**
 * 7-tab navigation shell dedicated to Keyboard devices (Section 8).
 */
enum class KeyboardTab(val title: String, val icon: ImageVector) {
    OVERVIEW("Overview", Icons.Default.Dashboard),
    LIGHTING("Lighting", Icons.Default.Lightbulb),
    KEYS("Keys", Icons.Default.Keyboard),
    MACROS("Macros", Icons.Default.PlayCircle),
    SCREEN("Screen", Icons.Default.DisplaySettings),
    CONFIGURATION("Configuration", Icons.Default.Tune),
    DEVICE("Device", Icons.Default.Build);

    fun localizedTitle(s: AppStrings): String = when (this) {
        OVERVIEW -> s.tabOverview
        LIGHTING -> s.tabLighting
        KEYS -> s.tabKeys
        MACROS -> s.tabMacros
        SCREEN -> s.tabScreen
        CONFIGURATION -> s.tabConfiguration
        DEVICE -> s.tabDevice
    }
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
    val lightMode: Int = 11,
    val lightR: Int = 255,
    val lightG: Int = 90,
    val lightB: Int = 31,
    val colorful: Boolean = true,
    val brightness: Int = 5,
    val speed: Int = 3,
    val direction: Int = 0,
    val barMode: Int = 0x20,
    val perKeyColors: Map<Int, Triple<Int, Int, Int>> = emptyMap(),
    val keymapBase: Map<Int, S75ProProfile.KeyAction> = emptyMap(),
    val keymapFn: Map<Int, S75ProProfile.KeyAction> = emptyMap(),
    val settings: Map<String, Int> = S75ProProfile.DEFAULT_SETTINGS,
    val macros: List<UserMacro> = listOf(
        UserMacro(
            id = "macro_1",
            name = "Copy (Ctrl + C)",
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
            name = "Paste (Ctrl + V)",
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

/**
 * Local UI-only preview state for the Mouse UI Shell (DPI, Buttons, Performance).
 * Kept strictly separated from driver persistence until real Mouse HID opcodes are integrated.
 */
data class MouseButtonSlot(
    val slot: Int,
    val name: String,
    val normX: Float,
    val normY: Float,
    val locked: Boolean = false
) {
    fun localizedName(s: AppStrings): String = when (slot) {
        0 -> s.btnSlotLeft
        1 -> s.btnSlotRight
        2 -> s.btnSlotMiddle
        4 -> s.btnSlotForward
        3 -> s.btnSlotBack
        5 -> s.btnSlotDpi
        else -> name
    }
}

data class MouseUiDraftState(
    val dpiStages: List<Int> = listOf(400, 800, 1600, 2400, 3200, 6400),
    val dpiYDpis: List<Int> = listOf(400, 800, 1600, 2400, 3200, 6400),
    val dpiXyLocks: List<Boolean> = List(6) { true },
    val dpiColors: List<Triple<Int, Int, Int>> = listOf(
        Triple(239, 68, 68),
        Triple(59, 130, 246),
        Triple(34, 197, 94),
        Triple(245, 158, 11),
        Triple(168, 85, 247),
        Triple(255, 90, 31)
    ),
    val activeDpiStage: Int = 1,
    val dpiStageCount: Int = 4,
    val dpiLedMode: Int = 1, // 0=Off, 1=Steady, 2=Breathing
    val dpiLedBrightness: Int = 2, // 0..2
    val dpiLedSpeed: Int = 1, // 0..2
    val selectedButtonSlot: Int? = 1,
    val buttonAssignments: Map<Int, String> = emptyMap(),
    val pollingRateHz: Int = 1000,
    val sensorMode: Int = 1, // 0=LP, 1=HP, 2=Corded
    val liftOffMm: Int = 10, // 10 = 1.0mm, 20 = 2.0mm
    val motionSync: Boolean = true,
    val angleSnapping: Boolean = false,
    val rippleControl: Boolean = false,
    val sensorRotation: Int = 0,
    val mouseLedIndex: Int = 1,
    val mouseLedBrightness: Int = 4,
    val mouseLedSpeed: Int = 2,
    val mouseLedColorful: Boolean = true,
    val clickDebounceMs: Int = 4,
    val sleepSeconds: Int = 300,
    val receiverLedMode: Int = 0,
    val rapidFireTimes: Int = 3,
    val rapidFireIntervalMs: Int = 20
) {
    companion object {
        val DEFAULT_BUTTON_SLOTS = listOf(
            MouseButtonSlot(0, "Left Click", 0.36f, 0.28f, locked = true),
            MouseButtonSlot(1, "Right Click", 0.64f, 0.28f),
            MouseButtonSlot(2, "Middle Click (Wheel)", 0.50f, 0.22f),
            MouseButtonSlot(4, "Side Forward (M5)", 0.27f, 0.42f),
            MouseButtonSlot(3, "Side Back (M4)", 0.27f, 0.54f),
            MouseButtonSlot(5, "DPI Cycle Button", 0.50f, 0.35f)
        )
    }
}

enum class PaintTool(val label: String) {
    SELECT("Select"),
    BRUSH("Brush"),
    FILL_ALL("Fill All"),
    ERASER("Eraser");

    fun localizedLabel(s: AppStrings): String = when (this) {
        SELECT -> s.toolSelect
        BRUSH -> s.toolBrush
        FILL_ALL -> s.toolFillAll
        ERASER -> s.toolEraser
    }
}

data class LightingEffectDraft(
    val mode: Int = 11,
    val brightness: Int = 5,
    val speed: Int = 3,
    val direction: Int = 0,
    val colorful: Boolean = true
)

object DefaultProfiles {
    val INITIAL = listOf(
        KeyboardProfileState(id = "profile_1", name = "Profile 1", lightMode = 11, lightR = 255, lightG = 90, lightB = 31),
        KeyboardProfileState(id = "profile_2", name = "Profile 2", lightMode = 1, lightR = 255, lightG = 138, lightB = 76),
        KeyboardProfileState(id = "profile_3", name = "Profile 3", lightMode = 7, lightR = 232, lightG = 235, lightB = 242)
    )
}
