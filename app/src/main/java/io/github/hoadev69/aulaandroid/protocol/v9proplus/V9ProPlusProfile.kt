package io.github.hoadev69.aulaandroid.protocol.v9proplus

import io.github.hoadev69.aulaandroid.protocol.DeviceKind
import io.github.hoadev69.aulaandroid.protocol.DeviceProfile
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.UsbDeviceMatch

/**
 * Pure-Kotlin constants, USB IDs, and data models for AULA V9 Pro+ (`AULAV9ProPlus`, Evison SDK).
 *
 * Source provenance: `AULA-REL/workspace/analysis/pretty/info-KZTAsXUu.deobf.js` (`AULAV9ProPlus`)
 * and `AULA-REL/workspace/analysis/devices.json` (`0x320F`).
 * Note: `verified = false` until physical USB descriptors & hardware tests complete in Phase 2B+.
 */
object V9ProPlusProfile {

    const val VENDOR_ID = 0x320F
    const val PID_WIRED = 0x22B7
    const val PID_WIRELESS_24G = 0x22BA
    const val PID_DONGLE_8K = 0x22A0
    const val USAGE_PAGE_EVISON = 0xFF1C
    const val USAGE_EVISON = 0x92

    const val REPORT_ID = 4
    const val WIRED_PACKET_SIZE = 63
    const val WIRED_CHUNK_SIZE = 56
    const val WIRELESS_PACKET_SIZE = 31
    const val WIRELESS_CHUNK_SIZE = 24

    const val PROFILE_SIZE = 128
    const val MATRIX_SIZE = 33
    const val MATRIX_BUTTON_COUNT = 11
    const val MAX_MACRO_SIZE = 3072
    const val MACRO_SLOT_COUNT = 5

    const val DPI_STAGE_COUNT = 6
    const val DPI_START_OFFSET = 14
    const val DPI_BYTES_PER_STAGE = 9
    const val DPI_MIN = 100
    const val DPI_MAX = 42000
    const val DPI_SDK_STEP = 50

    /** Safe read/config opcodes verified from `info-KZTAsXUu.deobf.js` (excludes 0x0D reset & FW upgrade). */
    object Op {
        const val SESSION_START = 0x01
        const val SESSION_END = 0x02
        const val READ_BASE_OR_FW = 0x03
        const val READ_PROFILE = 0x05
        const val WRITE_PROFILE = 0x06
        const val READ_DEFAULT_MATRIX = 0x07
        const val READ_CURRENT_MATRIX = 0x08
        const val WRITE_MATRIX = 0x09
        const val WRITE_MACRO = 0x15
        const val READ_BATTERY = 0x1A
        const val IS_ONLINE = 0xAA
        const val ONE_CLICK_PAIRING = 0xB2
        const val READ_RECEIVER_FW = 0xB3

        val SUPPORTED_READ_WRITE_OPS: Set<Int> = setOf(
            SESSION_START, SESSION_END, READ_BASE_OR_FW,
            READ_PROFILE, WRITE_PROFILE,
            READ_DEFAULT_MATRIX, READ_CURRENT_MATRIX, WRITE_MATRIX,
            WRITE_MACRO, READ_BATTERY, IS_ONLINE, ONE_CLICK_PAIRING, READ_RECEIVER_FW
        )
    }

    /** Profile buffer byte offsets verified from `AULAV9ProPlus.functionZone.fields`. */
    object Offset {
        const val PROFILE_INDEX = 0
        const val LED_INDEX = 1
        const val BRIGHTNESS = 2
        const val SPEED = 3
        const val DIRECTION = 4
        const val IS_COLORFUL = 5
        const val COLOR_R = 6
        const val COLOR_G = 7
        const val COLOR_B = 8
        const val REPORT_RATE_1 = 10
        const val REPORT_RATE = 11
        const val DPI_RANK = 12
        const val LIFT_HEIGHT = 13
        const val DEEP_SLEEP_LOW = 68
        const val DEEP_SLEEP_HIGH = 69
        const val KEY_PRESS_DELAY = 70
        const val MOBILE_SYNC = 71
        const val LINEAR_CALIBRATION = 72
        const val SENSOR_ROTATION = 74
        const val DPI_EFFECTS_INDEX = 76
        const val DPI_BRIGHTNESS = 77
        const val DPI_SPEED = 78
    }

    val PROFILE = DeviceProfile(
        id = "v9proplus",
        brand = "AULA",
        name = "V9 Pro Plus",
        kind = DeviceKind.MOUSE,
        protocolName = "evison-hidsdk",
        usbIds = listOf(
            UsbDeviceMatch(
                vendorId = VENDOR_ID,
                productId = PID_WIRED,
                role = LinkRole.USB,
                preferredInterface = null,
                preferredUsagePage = USAGE_PAGE_EVISON,
                reportSize = WIRED_PACKET_SIZE + 1
            ),
            UsbDeviceMatch(
                vendorId = VENDOR_ID,
                productId = PID_WIRELESS_24G,
                role = LinkRole.DONGLE,
                preferredInterface = null,
                preferredUsagePage = USAGE_PAGE_EVISON,
                reportSize = WIRELESS_PACKET_SIZE + 1
            ),
            UsbDeviceMatch(
                vendorId = VENDOR_ID,
                productId = PID_DONGLE_8K,
                role = LinkRole.DONGLE,
                preferredInterface = null,
                preferredUsagePage = USAGE_PAGE_EVISON,
                reportSize = WIRELESS_PACKET_SIZE + 1
            )
        ),
        verified = false,
        tagline = "V9 Pro Plus Evison protocol model (Phase 2A offline foundation)",
        specs = mapOf(
            "DPI" to "100–42000 (SDK step 50)",
            "Report Rate" to "125Hz–8KHz",
            "Protocol" to "evison-hidsdk (Report ID 4)"
        ),
        features = setOf("dpi", "polling", "lighting", "buttons", "macro", "battery"),
        productMatchRegex = "V9\\s*Pro\\s*\\+?"
    )
}

enum class EvisonLinkMode(
    val code: Int,
    val chunkSize: Int,
    val packetSize: Int,
    val lengthIndex: Int
) {
    WIRED(
        code = 1,
        chunkSize = V9ProPlusProfile.WIRED_CHUNK_SIZE,
        packetSize = V9ProPlusProfile.WIRED_PACKET_SIZE,
        lengthIndex = V9ProPlusProfile.WIRED_CHUNK_SIZE
    ),
    WIRELESS_24G(
        code = 2,
        chunkSize = V9ProPlusProfile.WIRELESS_CHUNK_SIZE,
        packetSize = V9ProPlusProfile.WIRELESS_PACKET_SIZE,
        lengthIndex = V9ProPlusProfile.WIRELESS_CHUNK_SIZE
    )
}

data class V9DpiStage(
    val index: Int,
    val enabled: Boolean,
    val xyLock: Boolean,
    val xDpi: Int,
    val yDpi: Int,
    val colorR: Int,
    val colorG: Int,
    val colorB: Int
)

data class V9ProfileSnapshot(
    val rawBytes: ByteArray,
    val profileIndex: Int,
    val ledIndex: Int,
    val brightness: Int,
    val speed: Int,
    val direction: Int,
    val isColorful: Boolean,
    val colorR: Int,
    val colorG: Int,
    val colorB: Int,
    val reportRate1: Int,
    val reportRate: Int,
    val dpiRank: Int,
    val liftHeight: Int,
    val dpiStages: List<V9DpiStage>,
    val deepSleepSeconds: Int,
    val keyPressDelayCode: Int,
    val mobileSync: Boolean,
    val linearCalibration: Boolean,
    val sensorRotation: Int,
    val dpiEffectsIndex: Int,
    val dpiBrightness: Int,
    val dpiSpeed: Int
)

data class V9MacroAction(
    val delayMs: Int,
    val isDown: Boolean,
    val keyTypeNibble: Int, // 0x09 mouse, 0x00 keyboard, 0x01 media
    val hidKeyCode: Int
)

data class V9MacroSlot(
    val actions: List<V9MacroAction>
)

data class V9DpiUpdate(
    val stageIndex: Int,
    val xDpi: Int,
    val yDpi: Int = xDpi,
    val xyLock: Boolean = true,
    val enabled: Boolean = true,
    val colorR: Int? = null,
    val colorG: Int? = null,
    val colorB: Int? = null
)

data class V9DpiStagesUpdate(
    val activeRank: Int? = null,
    val enabledCount: Int? = null,
    val dpiEffectsIndex: Int? = null,
    val dpiBrightness: Int? = null,
    val dpiSpeed: Int? = null
)

data class V9PerfUpdate(
    val liftHeight: Int? = null,
    val deepSleepCode: Int? = null,
    val keyPressDelayCode: Int? = null,
    val mobileSync: Boolean? = null,
    val linearCalibration: Boolean? = null,
    val sensorRotation: Int? = null
)

data class V9MouseLightingUpdate(
    val ledIndex: Int,
    val brightness: Int,
    val speed: Int,
    val direction: Int,
    val isColorful: Boolean,
    val colorR: Int,
    val colorG: Int,
    val colorB: Int
)

object V9ValueMaps {
    val POLLING_HZ = listOf(125, 250, 500, 1000, 2000, 4000, 8000)
    val DEEP_SLEEP_SECONDS = listOf(180, 240, 300, 600, 900, 1200) // 3m, 4m, 5m, 10m, 15m, 20m
    val DEBOUNCE_MS = listOf(1, 2, 4, 6, 8, 10)

    fun pollingHzToCode(hz: Int): Int = POLLING_HZ.indexOf(hz).let { if (it >= 0) it else 3 }
    fun pollingCodeToHz(code: Int): Int = POLLING_HZ.getOrElse(code.coerceIn(0, 6)) { 1000 }

    fun secondsToDeepSleepCode(sec: Int): Int {
        val exact = DEEP_SLEEP_SECONDS.indexOf(sec)
        if (exact >= 0) return exact
        return DEEP_SLEEP_SECONDS.indices.minByOrNull { kotlin.math.abs(DEEP_SLEEP_SECONDS[it] - sec) } ?: 2
    }
    fun deepSleepCodeToSeconds(code: Int): Int = DEEP_SLEEP_SECONDS.getOrElse(code.coerceIn(0, 5)) { 300 }

    fun msToDebounceCode(ms: Int): Int {
        val exact = DEBOUNCE_MS.indexOf(ms)
        if (exact >= 0) return exact
        return DEBOUNCE_MS.indices.minByOrNull { kotlin.math.abs(DEBOUNCE_MS[it] - ms) } ?: 2
    }
    fun debounceCodeToMs(code: Int): Int = DEBOUNCE_MS.getOrElse(code.coerceIn(0, 5)) { 4 }
}
