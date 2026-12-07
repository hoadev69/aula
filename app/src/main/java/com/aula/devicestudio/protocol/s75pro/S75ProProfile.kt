package com.aula.devicestudio.protocol.s75pro

import com.aula.devicestudio.protocol.DeviceKind
import com.aula.devicestudio.protocol.DeviceProfile
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.UsbDeviceMatch
import java.util.Calendar
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Toàn bộ hằng số, layout 80 phím, keycode HID, chế độ LED, thông số màn hình TFT,
 * và bộ mã hóa gói tin cho AULA S75 Pro (giao thức "aula04" trên chipset Sonix).
 *
 * Tham chiếu trực tiếp từ `ref-aulatoolkit/`:
 * - `src/shared/models/s75pro.ts`
 * - `src/shared/models/s75pro.layout.ts`
 * - `src/shared/protocols/aula04.ts`
 * - `src/shared/keycodes.ts`
 * - `src/shared/screenFrames.ts`
 * - `src/shared/effectTracker.ts`
 */
object S75ProProfile {

    val PROFILE = DeviceProfile(
        id = "s75pro",
        brand = "AULA",
        name = "S75 Pro",
        kind = DeviceKind.KEYBOARD,
        protocolName = "aula04",
        usbIds = listOf(
            // USB wired: MI_03 (HID 3/0/0), 64-byte feature reports (reportId = 0); keeps MI_00 Boot Keyboard unclaimed
            UsbDeviceMatch(vendorId = 0x0C45, productId = 0x800A, role = LinkRole.USB, preferredInterface = 3, reportSize = 64),
            // 2.4G dongle: MI_03, 32-byte output/input reports
            UsbDeviceMatch(vendorId = 0x0C45, productId = 0xFEFE, role = LinkRole.DONGLE, preferredInterface = 3, reportSize = 32),
            // Alternate 2.4G dongle revision
            UsbDeviceMatch(vendorId = 0x05AC, productId = 0x024F, role = LinkRole.DONGLE, preferredInterface = 3, reportSize = 32)
        ),
        verified = true,
        tagline = "75% gasket-mount keyboard with 1.14\" TFT screen and multifunction knob",
        specs = mapOf(
            "Layout" to "75% · 80 keys",
            "Connectivity" to "USB-C · 2.4 GHz · Bluetooth 5.0",
            "Screen" to "1.14\" TFT 135×240 (RGB565)",
            "Battery" to "4000 mAh",
            "Lighting" to "Per-key RGB · 19 effects + Off + Side Bar",
            "Protocol" to "aula04 (USB 64B Feature / 2.4G 32B)"
        ),
        features = setOf(
            "lighting", "perkey", "keymap", "fnLayer", "macros",
            "screen", "settings", "bar", "battery", "clock", "displayBlackout"
        ),
        productMatchRegex = "S75"
    )

    // ---- USB & Dongle protocol constants (aula04.ts) ----

    const val USB_PACKET_SIZE = 64
    const val DONGLE_PACKET_SIZE = 32
    const val BLOCK_BYTES = 0x240 // 576 bytes = 9 x 64-byte packets
    const val BLOCK_PACKETS = BLOCK_BYTES / USB_PACKET_SIZE // 9
    const val LIVE_PACKETS = 8
    const val USER_LIGHT_MODE = 0x80
    const val CMD_DELAY_MS = 35L

    object Op {
        const val BEGIN = 0x18
        const val END = 0x02
        const val APPLY = 0xF0
        const val LIGHT = 0x13
        const val SETTINGS = 0x17
        const val TIME = 0x28
        const val KEYMAP = 0x11
        const val KEYMAP_FN = 0x27
        const val USER_LIGHT = 0x23
        const val USER_LIGHT_READ = 0xF5
        const val LIVE_LIGHT = 0x20
        const val MACRO_BEGIN = 0x19
        const val MACRO = 0x15
        const val SCREEN = 0x72

        fun nameOf(op: Int): String = when (op and 0xFF) {
            BEGIN -> "BEGIN"
            END -> "END"
            APPLY -> "APPLY"
            LIGHT -> "LIGHT"
            SETTINGS -> "SETTINGS"
            TIME -> "TIME"
            KEYMAP -> "KEYMAP"
            KEYMAP_FN -> "KEYMAP_FN"
            USER_LIGHT -> "USER_LIGHT"
            USER_LIGHT_READ -> "USER_LIGHT_READ"
            LIVE_LIGHT -> "LIVE_LIGHT"
            MACRO_BEGIN -> "MACRO_BEGIN"
            MACRO -> "MACRO"
            SCREEN -> "SCREEN"
            else -> "0x%02X".format(op and 0xFF)
        }
    }

    object DongleCmd {
        const val PING = 0x02
        const val LIGHT = 0x05
        const val SETTINGS = 0x07
        const val MACRO = 0x09
        const val LIVE_LIGHT = 0x0B
        const val TIME = 0x0C
        const val BEGIN = 0x0F
        const val KEYMAP = 0x10
        const val KEYMAP_FN = 0x12
        const val USER_LIGHT = 0x14
        const val RESET = 0x1F
        const val BATTERY = 0x20

        fun nameOf(cmd: Int): String = when (cmd and 0xFF) {
            PING -> "PING"
            LIGHT -> "LIGHT"
            SETTINGS -> "SETTINGS"
            MACRO -> "MACRO"
            LIVE_LIGHT -> "LIVE_LIGHT"
            TIME -> "TIME"
            BEGIN -> "BEGIN"
            KEYMAP -> "KEYMAP"
            KEYMAP_FN -> "KEYMAP_FN"
            USER_LIGHT -> "USER_LIGHT"
            RESET -> "RESET"
            BATTERY -> "BATTERY"
            else -> "0x%02X".format(cmd and 0xFF)
        }
    }

    // ---- Lighting modes & Side bar modes (s75pro.ts & effectTracker.ts) ----

    data class LightModeDef(val mode: Int, val name: String, val caps: Int)
    data class BarModeDef(val mode: Int, val name: String)

    val LIGHT_MODES = listOf(
        LightModeDef(1, "Static", 0x31),
        LightModeDef(2, "Single On", 0x33),
        LightModeDef(3, "Single Off", 0x33),
        LightModeDef(4, "Glittering", 0x33),
        LightModeDef(5, "Fluttering", 0x33),
        LightModeDef(6, "Colourful", 0x03),
        LightModeDef(7, "Breath", 0x33),
        LightModeDef(8, "Spectrum", 0x03),
        LightModeDef(9, "Outward", 0x33),
        LightModeDef(10, "Scrolling", 0x3B),
        LightModeDef(11, "Rolling", 0x37),
        LightModeDef(12, "Rotating", 0x37),
        LightModeDef(13, "Explode", 0x33),
        LightModeDef(14, "Launch", 0x33),
        LightModeDef(15, "Ripples", 0x33),
        LightModeDef(16, "Flowing", 0x37),
        LightModeDef(17, "Pulsating", 0x33),
        LightModeDef(18, "Tilt", 0x37),
        LightModeDef(19, "Shuttle", 0x33),
        LightModeDef(0, "Off", 0x00)
    )

    /** Thứ tự xoay núm (knob) / Fn trên S75 Pro: 1 → 19 → 0 (Off) → 1 */
    val KNOB_EFFECT_ORDER = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 0)

    val BAR_MODES = listOf(
        BarModeDef(0x20, "Flowing"),
        BarModeDef(0x21, "Red"),
        BarModeDef(0x22, "Blue"),
        BarModeDef(0x23, "Neon"),
        BarModeDef(0x24, "Off")
    )

    val DEFAULT_SETTINGS = mapOf(
        "winLock" to 0,
        "altF4" to 0,
        "altTab" to 0,
        "fnSwitch" to 0, // 0 = Momentary, 1 = Toggle
        "sleep" to 0,    // 0 = Never, 1 = 1m, 2 = 5m, 3 = 30m
        "response" to 1  // 1 = Fastest .. 5 = Safest
    )

    // ---- TFT Screen 1.14" 135x240 (s75pro.ts & screenFrames.ts) ----

    object Screen {
        const val WIDTH = 135
        const val HEIGHT = 240
        const val HEAD_LENGTH = 256
        const val MAX_FRAMES = 141
        const val CHUNK_SIZE = 4096
        const val MIN_FRAME_DELAY_MS = 30
    }

    data class TimedFrame(val delayMs: Int)
    data class FittedFrame(val index: Int, val delayMs: Int)
    data class ScreenFrame(val pixelsRgb565: ByteArray, val delayMs: Int)

    fun fitFrames(frames: List<TimedFrame>, maxFrames: Int = Screen.MAX_FRAMES, minDelayMs: Int = 0): List<FittedFrame> {
        if (frames.size <= maxFrames && frames.all { it.delayMs >= minDelayMs }) {
            return frames.mapIndexed { idx, f -> FittedFrame(idx, f.delayMs) }
        }
        val starts = IntArray(frames.size)
        var total = 0
        for (i in frames.indices) {
            starts[i] = total
            total += frames[i].delayMs
        }
        val count = max(
            1,
            min(maxFrames, if (minDelayMs > 0) floor(total.toDouble() / minDelayMs).toInt() else maxFrames)
        )
        val step = total.toDouble() / count
        val out = mutableListOf<Pair<Int, Double>>()
        var i = 0
        for (k in 0 until count) {
            val t = k * step
            while (i + 1 < frames.size && starts[i + 1] <= t) i++
            if (out.isNotEmpty() && out.last().first == i) {
                val last = out.removeAt(out.lastIndex)
                out.add(last.first to (last.second + step))
            } else {
                out.add(i to step)
            }
        }
        return out.map { FittedFrame(it.first, it.second.roundToInt()) }
    }

    fun rgbaToRgb565(rgba: ByteArray, width: Int = Screen.WIDTH, height: Int = Screen.HEIGHT): ByteArray {
        val out = ByteArray(width * height * 2)
        var o = 0
        for (i in 0 until width * height) {
            val r = rgba[i * 4].toInt() and 0xFF
            val g = rgba[i * 4 + 1].toInt() and 0xFF
            val b = rgba[i * 4 + 2].toInt() and 0xFF
            val v = ((r and 0xF8) shl 8) or ((g and 0xFC) shl 3) or (b shr 3)
            out[o++] = (v and 0xFF).toByte()
            out[o++] = ((v shr 8) and 0xFF).toByte()
        }
        return out
    }

    fun buildScreenImage(frames: List<ScreenFrame>): Pair<ByteArray, Int> {
        val frameSize = Screen.WIDTH * Screen.HEIGHT * 2
        val total = Screen.HEAD_LENGTH + frameSize * frames.size
        val chunks = (total + Screen.CHUNK_SIZE - 1) / Screen.CHUNK_SIZE
        val buf = ByteArray(chunks * Screen.CHUNK_SIZE) { 0xFF.toByte() }
        buf[0] = (frames.size and 0xFF).toByte()
        frames.forEachIndexed { idx, frame ->
            val delayUnits = (frame.delayMs.toDouble() / 2.0).roundToInt().coerceIn(1, 255)
            buf[1 + idx] = delayUnits.toByte()
            val copyLen = min(frameSize, frame.pixelsRgb565.size)
            System.arraycopy(frame.pixelsRgb565, 0, buf, Screen.HEAD_LENGTH + idx * frameSize, copyLen)
        }
        return buf to chunks
    }

    // ---- 80-key Layout (s75pro.layout.ts) ----

    data class KeyDef(
        val code: Int,
        val name: String,
        val idx: Int,
        val light: Int,
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int
    )

    val LAYOUT: List<KeyDef> = listOf(
        KeyDef(0x29, "Esc", 1, 1, 97, 32, 30, 30),
        KeyDef(0x3A, "F1", 2, 2, 143, 32, 30, 30),
        KeyDef(0x3B, "F2", 3, 3, 180, 32, 30, 30),
        KeyDef(0x3C, "F3", 4, 4, 217, 32, 30, 30),
        KeyDef(0x3D, "F4", 5, 5, 254, 32, 30, 30),
        KeyDef(0x3E, "F5", 6, 6, 302, 32, 30, 30),
        KeyDef(0x3F, "F6", 7, 7, 339, 32, 30, 30),
        KeyDef(0x40, "F7", 8, 8, 376, 32, 30, 30),
        KeyDef(0x41, "F8", 9, 9, 413, 32, 30, 30),
        KeyDef(0x42, "F9", 10, 10, 461, 32, 30, 30),
        KeyDef(0x43, "F10", 11, 11, 498, 32, 30, 30),
        KeyDef(0x44, "F11", 12, 12, 535, 32, 30, 30),
        KeyDef(0x45, "F12", 13, 13, 572, 32, 30, 30),
        KeyDef(0x4C, "del", 119, 119, 618, 32, 30, 30),
        KeyDef(0x35, "~`", 19, 19, 97, 83, 30, 30),
        KeyDef(0x1E, "!1", 20, 20, 134, 83, 30, 30),
        KeyDef(0x1F, "@2", 21, 21, 171, 83, 30, 30),
        KeyDef(0x20, "#3", 22, 22, 208, 83, 30, 30),
        KeyDef(0x21, "$4", 23, 23, 245, 83, 30, 30),
        KeyDef(0x22, "%5", 24, 24, 282, 83, 30, 30),
        KeyDef(0x23, "^6", 25, 25, 319, 83, 30, 30),
        KeyDef(0x24, "&7", 26, 26, 356, 83, 30, 30),
        KeyDef(0x25, "*8", 27, 27, 393, 83, 30, 30),
        KeyDef(0x26, "(9", 28, 28, 431, 83, 30, 30),
        KeyDef(0x27, ")0", 29, 29, 469, 83, 30, 30),
        KeyDef(0x2D, "_-", 30, 30, 506, 83, 30, 30),
        KeyDef(0x2E, "+=", 31, 31, 543, 83, 30, 30),
        KeyDef(0x2A, "Backspace", 103, 103, 581, 83, 67, 30),
        KeyDef(0x4A, "home", 117, 117, 672, 83, 30, 30),
        KeyDef(0x2B, "Tab", 37, 37, 97, 121, 48, 30),
        KeyDef(0x14, "Q", 38, 38, 153, 121, 30, 30),
        KeyDef(0x1A, "W", 39, 39, 190, 121, 30, 30),
        KeyDef(0x08, "E", 40, 40, 227, 121, 30, 30),
        KeyDef(0x15, "R", 41, 41, 264, 121, 30, 30),
        KeyDef(0x17, "T", 42, 42, 301, 121, 30, 30),
        KeyDef(0x1C, "Y", 43, 43, 338, 121, 30, 30),
        KeyDef(0x18, "U", 44, 44, 376, 121, 30, 30),
        KeyDef(0x0C, "I", 45, 45, 413, 121, 30, 30),
        KeyDef(0x12, "O", 46, 46, 450, 121, 30, 30),
        KeyDef(0x13, "P", 47, 47, 487, 121, 30, 30),
        KeyDef(0x2F, "{[", 48, 48, 524, 121, 30, 30),
        KeyDef(0x30, "}}", 49, 49, 562, 121, 30, 30),
        KeyDef(0x31, "|\\", 67, 67, 600, 121, 48, 30),
        KeyDef(0x4D, "end", 120, 120, 672, 121, 30, 30),
        KeyDef(0x39, "CapsLock", 55, 55, 97, 157, 58, 30),
        KeyDef(0x04, "A", 56, 56, 162, 157, 30, 30),
        KeyDef(0x16, "S", 57, 57, 199, 157, 30, 30),
        KeyDef(0x07, "D", 58, 58, 237, 157, 30, 30),
        KeyDef(0x09, "F", 59, 59, 274, 157, 30, 30),
        KeyDef(0x0A, "G", 60, 60, 311, 157, 30, 30),
        KeyDef(0x0B, "H", 61, 61, 348, 157, 30, 30),
        KeyDef(0x0D, "J", 62, 62, 385, 157, 30, 30),
        KeyDef(0x0E, "K", 63, 63, 422, 157, 30, 30),
        KeyDef(0x0F, "L", 64, 64, 460, 157, 30, 30),
        KeyDef(0x33, ":;", 65, 65, 497, 157, 30, 30),
        KeyDef(0x34, "\"'", 66, 66, 534, 157, 30, 30),
        KeyDef(0x28, "Enter", 85, 85, 571, 157, 77, 30),
        KeyDef(0xE1, "Shift_L", 73, 73, 97, 195, 77, 30),
        KeyDef(0x1D, "Z", 74, 74, 181, 195, 30, 30),
        KeyDef(0x1B, "X", 75, 75, 219, 195, 30, 30),
        KeyDef(0x06, "C", 76, 76, 256, 195, 30, 30),
        KeyDef(0x19, "V", 77, 77, 293, 195, 30, 30),
        KeyDef(0x05, "B", 78, 78, 330, 195, 30, 30),
        KeyDef(0x11, "N", 79, 79, 367, 195, 30, 30),
        KeyDef(0x10, "M", 80, 80, 404, 195, 30, 30),
        KeyDef(0x36, ",<", 81, 81, 442, 195, 30, 30),
        KeyDef(0x37, ".>", 82, 82, 479, 195, 30, 30),
        KeyDef(0x38, "/?", 83, 83, 516, 195, 30, 30),
        KeyDef(0xE5, "Shift_R", 84, 84, 554, 195, 58, 30),
        KeyDef(0x52, "↑", 101, 101, 626, 202, 30, 30),
        KeyDef(0xE0, "Ctrl_L", 91, 91, 97, 233, 40, 30),
        KeyDef(0xE3, "Win_L", 92, 92, 144, 233, 40, 30),
        KeyDef(0xE2, "Alt_L", 93, 93, 191, 233, 40, 30),
        KeyDef(0x2C, "Space", 94, 94, 237, 233, 224, 30),
        KeyDef(0xE6, "Alt_R", 95, 95, 471, 233, 30, 30),
        KeyDef(0xAF, "Fn", 96, 96, 508, 233, 30, 30),
        KeyDef(0xE4, "Ctrl_R", 98, 98, 545, 233, 30, 30),
        KeyDef(0x50, "←", 99, 99, 588, 238, 30, 30),
        KeyDef(0x51, "↓", 100, 100, 626, 238, 30, 30),
        KeyDef(0x4F, "→", 102, 102, 664, 238, 30, 30)
    )

    // ---- Keycode & KeyAction encoding (keycodes.ts & aula04.ts) ----

    sealed class KeyAction {
        data object Default : KeyAction()
        data object Disable : KeyAction()
        data class Key(val code: Int, val mods: Int = 0) : KeyAction()
        data class Mouse(val id: Int) : KeyAction()
        data class Media(val usage: Int) : KeyAction()
        data class Macro(val index: Int, val mode: Int, val loops: Int = 1) : KeyAction()
    }

    private val MOUSE_BYTES = mapOf(
        1 to (0x01 to 0x01),
        3 to (0x01 to 0x02),
        2 to (0x01 to 0x04),
        4 to (0x01 to 0x03),
        5 to (0x03 to 0x01),
        6 to (0x03 to 0xFF),
        7 to (0x01 to 0x08),
        8 to (0x01 to 0x10)
    )

    fun isModifier(code: Int): Boolean = code in 0xE0..0xE7
    fun modifierBit(code: Int): Int = 1 shl (code - 0xE0)

    fun encodeKeyAction(action: KeyAction?): ByteArray? = when (action) {
        null, is KeyAction.Default -> null
        is KeyAction.Disable -> byteArrayOf(0x05, 0x03, 0x00, 0x00)
        is KeyAction.Key -> {
            val mods = action.mods and 0xFF
            if (isModifier(action.code)) {
                byteArrayOf(0x02, (mods or modifierBit(action.code)).toByte(), 0x00, 0x00)
            } else {
                byteArrayOf(0x02, mods.toByte(), (action.code and 0xFF).toByte(), 0x00)
            }
        }
        is KeyAction.Mouse -> MOUSE_BYTES[action.id]?.let { (b1, b2) ->
            byteArrayOf(0x01, b1.toByte(), b2.toByte(), 0x00)
        }
        is KeyAction.Media -> byteArrayOf(
            0x03,
            (action.usage and 0xFF).toByte(),
            ((action.usage shr 8) and 0xFF).toByte(),
            0x00
        )
        is KeyAction.Macro -> byteArrayOf(
            0x06,
            (action.index and 0xFF).toByte(),
            (action.mode and 0xFF).toByte(),
            (action.loops and 0xFF).toByte()
        )
    }

    // ---- Packet & Block Builders (aula04.ts) ----

    private fun tagAa55(buf: ByteArray, offset: Int) {
        buf[offset] = 0xAA.toByte()
        buf[offset + 1] = 0x55.toByte()
    }

    fun command(op: Int, b2: Int = 0, count: Int = 0): ByteArray {
        val b = ByteArray(USB_PACKET_SIZE)
        b[0] = 0x04
        b[1] = (op and 0xFF).toByte()
        b[2] = (b2 and 0xFF).toByte()
        b[8] = (count and 0xFF).toByte()
        b[9] = ((count shr 8) and 0xFF).toByte()
        return b
    }

    fun lightPayload(
        mode: Int,
        r: Int = 255,
        g: Int = 255,
        b: Int = 255,
        colorful: Boolean = false,
        brightness: Int = 5,
        speed: Int = 3,
        direction: Int = 0
    ): ByteArray {
        val p = ByteArray(USB_PACKET_SIZE)
        p[0] = (mode and 0xFF).toByte()
        p[1] = (r and 0xFF).toByte()
        p[2] = (g and 0xFF).toByte()
        p[3] = (b and 0xFF).toByte()
        p[8] = if (colorful) 1 else 0
        p[9] = (brightness and 0xFF).toByte()
        p[10] = (speed and 0xFF).toByte()
        p[11] = (direction and 0xFF).toByte()
        tagAa55(p, 62)
        return p
    }

    fun barPayload(mode: Int): ByteArray {
        val p = ByteArray(USB_PACKET_SIZE)
        p[0] = (mode and 0xFF).toByte()
        tagAa55(p, 62)
        return p
    }

    fun settingsPayload(settings: Map<String, Int>): ByteArray {
        val p = ByteArray(USB_PACKET_SIZE)
        p[0] = 0x00
        p[1] = 0x01
        p[2] = if ((settings["winLock"] ?: 0) != 0) 1 else 0
        p[3] = if ((settings["altF4"] ?: 0) != 0) 1 else 0
        p[4] = if ((settings["altTab"] ?: 0) != 0) 1 else 0
        p[5] = (settings["fnSwitch"] ?: 0).toByte()
        p[6] = (settings["sleep"] ?: 0).toByte()
        p[8] = (settings["response"] ?: 1).toByte()
        tagAa55(p, 62)
        return p
    }

    fun timePayload(cal: Calendar = Calendar.getInstance(), slot: Int = 1): ByteArray {
        val p = ByteArray(USB_PACKET_SIZE)
        p[1] = (slot and 0xFF).toByte()
        p[2] = 0x5A
        p[3] = (cal.get(Calendar.YEAR) % 100).toByte()
        p[4] = (cal.get(Calendar.MONTH) + 1).toByte()
        p[5] = cal.get(Calendar.DAY_OF_MONTH).toByte()
        p[6] = cal.get(Calendar.HOUR_OF_DAY).toByte()
        p[7] = cal.get(Calendar.MINUTE).toByte()
        p[8] = cal.get(Calendar.SECOND).toByte()
        p[10] = (cal.get(Calendar.DAY_OF_WEEK) - 1).toByte() // JS Date.getDay(): 0=Sun..6=Sat
        tagAa55(p, 62)
        return p
    }

    fun keymapBlock(actions: Map<Int, KeyAction>): ByteArray {
        val buf = ByteArray(BLOCK_BYTES)
        for (k in LAYOUT) {
            val encoded = encodeKeyAction(actions[k.code]) ?: continue
            val off = k.idx * 4
            if (off + 4 <= BLOCK_BYTES - 2) {
                System.arraycopy(encoded, 0, buf, off, 4)
            }
        }
        tagAa55(buf, BLOCK_BYTES - 2)
        return buf
    }

    fun userLightBlock(colors: Map<Int, Triple<Int, Int, Int>>): ByteArray {
        val buf = ByteArray(BLOCK_BYTES)
        for (k in LAYOUT) {
            val rgb = colors[k.code] ?: continue
            val off = k.light * 4
            if (off + 4 <= BLOCK_BYTES - 2) {
                buf[off] = (k.light and 0xFF).toByte()
                buf[off + 1] = (rgb.first and 0xFF).toByte()
                buf[off + 2] = (rgb.second and 0xFF).toByte()
                buf[off + 3] = (rgb.third and 0xFF).toByte()
            }
        }
        tagAa55(buf, BLOCK_BYTES - 2)
        return buf
    }

    fun decodeUserLightBlock(buf: ByteArray): Map<Int, Triple<Int, Int, Int>> {
        val result = linkedMapOf<Int, Triple<Int, Int, Int>>()
        for (k in LAYOUT) {
            val off = k.light * 4
            if (off + 3 < buf.size) {
                result[k.code] = Triple(
                    buf[off + 1].toInt() and 0xFF,
                    buf[off + 2].toInt() and 0xFF,
                    buf[off + 3].toInt() and 0xFF
                )
            }
        }
        return result
    }

    fun liveLightBlock(colors: Map<Int, Triple<Int, Int, Int>>): ByteArray {
        val buf = ByteArray(LIVE_PACKETS * USB_PACKET_SIZE)
        LAYOUT.take(buf.size / 4).forEachIndexed { i, k ->
            val rgb = colors[k.code]
            val off = i * 4
            buf[off] = (k.light and 0xFF).toByte()
            if (rgb != null) {
                buf[off + 1] = (rgb.first and 0xFF).toByte()
                buf[off + 2] = (rgb.second and 0xFF).toByte()
                buf[off + 3] = (rgb.third and 0xFF).toByte()
            }
        }
        return buf
    }

    // ---- Macros (aula04.ts) ----

    object MacroEvent {
        const val KEY_DOWN = 0xB0
        const val KEY_UP = 0x30
        const val MOUSE_DOWN = 0x90
        const val MOUSE_UP = 0x10
        const val DELAY = 0x50
    }

    data class MacroStep(
        val kind: String, // "KEY_DOWN", "KEY_UP", "MOUSE_DOWN", "MOUSE_UP", "DELAY"
        val code: Int = 0,
        val ms: Int = 50
    )

    data class MacroDef(
        val steps: List<MacroStep> = emptyList()
    )

    private const val MACRO_TABLE = 400
    private const val MACRO_MAX = 0xE00

    private fun macroBody(macros: List<MacroDef>): Pair<ByteArray, Int> {
        val buf = ByteArray(MACRO_MAX)
        var off = MACRO_TABLE
        val capped = macros.take(100)
        for (i in 0 until 100) {
            val steps = capped.getOrNull(i)?.steps.orEmpty()
            if (steps.isEmpty()) {
                buf[i * 4] = 0xFF.toByte()
                buf[i * 4 + 1] = 0xFF.toByte()
                buf[i * 4 + 2] = 0xFF.toByte()
                buf[i * 4 + 3] = 0xFF.toByte()
                continue
            }
            require(off + 8 + steps.size * 4 <= MACRO_MAX - 64) { "Macro memory full (max ${MACRO_MAX - 64}B)" }
            buf[i * 4] = (off and 0xFF).toByte()
            buf[i * 4 + 1] = ((off ushr 8) and 0xFF).toByte()
            buf[off] = (steps.size and 0xFF).toByte()
            buf[off + 1] = ((steps.size ushr 8) and 0xFF).toByte()
            steps.forEachIndexed { j, s ->
                val o = off + 8 + j * 4
                when (s.kind.uppercase()) {
                    "DELAY" -> {
                        val ms = s.ms.coerceIn(10, 0xFFFF)
                        buf[o] = (ms and 0xFF).toByte()
                        buf[o + 1] = ((ms ushr 8) and 0xFF).toByte()
                        buf[o + 2] = 0x00
                        buf[o + 3] = MacroEvent.DELAY.toByte()
                    }
                    "KEY_DOWN" -> {
                        buf[o + 2] = (s.code and 0xFF).toByte()
                        buf[o + 3] = MacroEvent.KEY_DOWN.toByte()
                    }
                    "KEY_UP" -> {
                        buf[o + 2] = (s.code and 0xFF).toByte()
                        buf[o + 3] = MacroEvent.KEY_UP.toByte()
                    }
                    "MOUSE_DOWN" -> {
                        buf[o + 2] = (s.code and 0xFF).toByte()
                        buf[o + 3] = MacroEvent.MOUSE_DOWN.toByte()
                    }
                    "MOUSE_UP" -> {
                        buf[o + 2] = (s.code and 0xFF).toByte()
                        buf[o + 3] = MacroEvent.MOUSE_UP.toByte()
                    }
                }
            }
            off += 8 + steps.size * 4
        }
        return buf to off
    }

    fun macroBlock(macros: List<MacroDef>): Pair<ByteArray, Int> {
        val (buf, len) = macroBody(macros)
        val packets = (len shr 6) + if (len % 64 == 0) 1 else 2
        val out = buf.copyOf(packets * USB_PACKET_SIZE)
        tagAa55(out, out.size - 2)
        return out to packets
    }

    fun macroBlockWireless(macros: List<MacroDef>): Triple<ByteArray, Int, Int> {
        val (buf, len) = macroBody(macros)
        val chunks = (len / 28) + 1 + if (len % 28 != 0) 1 else 0
        val out = ByteArray(chunks * 28)
        System.arraycopy(buf, 0, out, 0, min(len, out.size))
        tagAa55(out, out.size - 2)
        return Triple(out, chunks, len % 28)
    }

    fun dongleMacroChunks(macros: List<MacroDef>): List<ByteArray> {
        val (data, chunks, lastLen) = macroBlockWireless(macros)
        return (0 until chunks).map { i ->
            val start = i * 28
            val slice = data.copyOfRange(start, min(start + 28, data.size))
            val len = if (i == chunks - 1 && lastLen != 0) lastLen else 0x1C
            dongleFrame(DongleCmd.MACRO, len, i, slice)
        }
    }

    fun emptyMacroBlock(): Pair<ByteArray, Int> = macroBlock(emptyList())

    // ---- 2.4 GHz Dongle 32-byte framing ----

    fun dongleFrame(cmd: Int, len: Int, seq: Int, data: ByteArray = ByteArray(0)): ByteArray {
        val b = ByteArray(DONGLE_PACKET_SIZE)
        b[0] = (cmd and 0xFF).toByte()
        b[1] = (len and 0xFF).toByte()
        b[2] = (seq and 0xFF).toByte()
        val copyLen = min(28, data.size)
        System.arraycopy(data, 0, b, 3, copyLen)
        var sum = 0
        for (i in 0 until 31) sum += (b[i].toInt() and 0xFF)
        b[31] = (sum and 0xFF).toByte()
        return b
    }

    fun dongleShort(cmd: Int, usbPayload: ByteArray): ByteArray {
        val d = ByteArray(28)
        System.arraycopy(usbPayload, 0, d, 0, min(14, usbPayload.size))
        tagAa55(d, 14)
        return dongleFrame(cmd, 0x10, 0, d)
    }

    fun dongleBlock(cmd: Int, block576: ByteArray): List<ByteArray> {
        val frames = ArrayList<ByteArray>(21)
        for (i in 0 until 21) {
            val start = i * 28
            val end = min(start + 28, block576.size)
            val slice = if (start < block576.size) block576.copyOfRange(start, end) else ByteArray(0)
            frames.add(dongleFrame(cmd, if (i == 20) 0x10 else 0x1C, i, slice))
        }
        return frames
    }
}
