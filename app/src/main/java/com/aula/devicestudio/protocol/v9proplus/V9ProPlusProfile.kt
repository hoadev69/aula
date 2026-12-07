package com.aula.devicestudio.protocol.v9proplus

import com.aula.devicestudio.protocol.DeviceKind
import com.aula.devicestudio.protocol.DeviceProfile
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.UsbDeviceMatch
import kotlin.math.abs

/**
 * Đặc tả giao thức Acrox / Nordic 64-byte `0x04` cho chuột AULA V9 Pro Plus (`AULA  V9.exe`).
 */
object V9ProPlusProfile {

    const val VID = 0x320F
    const val PID_USB_WIRED = 0x22B7
    const val PID_USB_8K = 0x22BA
    const val PID_DONGLE_A0 = 0x22A0
    const val PID_DONGLE_B8 = 0x22B8

    val PROFILE = DeviceProfile(
        id = "v9proplus",
        brand = "AULA",
        name = "V9 Pro Plus",
        kind = DeviceKind.MOUSE,
        protocolName = "v9-acrox64",
        usbIds = listOf(
            UsbDeviceMatch(VID, PID_USB_WIRED, LinkRole.USB, preferredInterface = 1, preferredUsagePage = 0xFF1C, reportSize = 64),
            UsbDeviceMatch(VID, PID_USB_8K, LinkRole.USB, preferredInterface = 1, preferredUsagePage = 0xFF1C, reportSize = 64),
            UsbDeviceMatch(VID, PID_DONGLE_A0, LinkRole.DONGLE, preferredInterface = 1, preferredUsagePage = 0xFF1C, reportSize = 64),
            UsbDeviceMatch(VID, PID_DONGLE_B8, LinkRole.DONGLE, preferredInterface = 1, preferredUsagePage = 0xFF1C, reportSize = 64)
        ),
        verified = true,
        tagline = "8K wireless & wired gaming mouse (PAW3395 / PAW3950, Nordic 52820/52840)",
        specs = mapOf(
            "Sensor" to "PAW3395 / PAW3950",
            "MCU" to "Nordic 52820 / 52840 (Acrox)",
            "Polling Rate" to "125 – 8000 Hz",
            "DPI Range" to "50 – 26000 DPI (6 stages)",
            "Protocol" to "64B 0x04 Interrupt OUT/IN (MI_01)"
        ),
        features = setOf("dpi", "dpi_stages", "polling", "buttons", "performance", "battery"),
        productMatchRegex = "V9"
    )

    const val REPORT_ID: Byte = 0x04
    const val PACKET_SIZE = 64
    const val MAX_CHUNK = 56 // 0x38 bytes payload per packet
    const val PROFILE_BLOCK_LEN = 0x4B // 75 bytes
    const val PROFILE_STRIDE = 0x60
    const val DPI_STAGE_COUNT = 6

    object Op {
        const val BEGIN = 0x01
        const val END = 0x02
        const val DEVICE_INFO = 0x03
        const val READ_MEM = 0x05
        const val WRITE_MEM = 0x06
        const val READ_BUTTONS_ACTIVE = 0x07
        const val READ_BUTTONS_PROFILE = 0x08
        const val WRITE_BUTTONS_PROFILE = 0x09
        const val READ_MACRO = 0x0A
        const val WRITE_MACRO = 0x0B
        const val WRITE_LIGHT = 0x12
        const val WRITE_KEY_ACTION = 0x15
        const val WRITE_RAPID_FIRE = 0x17
        const val READ_DONGLE_STATUS = 0x1A
        const val READ_FN_MAP = 0x1B
        const val RESET = 0x1C
        const val WRITE_CUSTOM_KEY = 0x27
        const val PING = 0xAA

        fun nameOf(op: Int): String = when (op and 0xFF) {
            BEGIN -> "BEGIN"
            END -> "END"
            DEVICE_INFO -> "DEVICE_INFO"
            READ_MEM -> "READ_MEM"
            WRITE_MEM -> "WRITE_MEM"
            READ_BUTTONS_ACTIVE -> "READ_BUTTONS_ACTIVE"
            READ_BUTTONS_PROFILE -> "READ_BUTTONS_PROFILE"
            WRITE_BUTTONS_PROFILE -> "WRITE_BUTTONS_PROFILE"
            READ_MACRO -> "READ_MACRO"
            WRITE_MACRO -> "WRITE_MACRO"
            WRITE_LIGHT -> "WRITE_LIGHT"
            WRITE_KEY_ACTION -> "WRITE_KEY_ACTION"
            WRITE_RAPID_FIRE -> "WRITE_RAPID_FIRE"
            READ_DONGLE_STATUS -> "READ_DONGLE_STATUS"
            READ_FN_MAP -> "READ_FN_MAP"
            RESET -> "RESET"
            WRITE_CUSTOM_KEY -> "WRITE_CUSTOM_KEY"
            PING -> "PING"
            else -> "0x%02X".format(op and 0xFF)
        }
    }

    fun buildPacket(
        opcode: Int,
        p1: Int = 0,
        p2: Int = 0,
        p3: Int = 0,
        p4: Int = 0,
        payload: ByteArray? = null,
        payloadOffset: Int = 0,
        payloadLen: Int = 0
    ): ByteArray {
        val buf = ByteArray(PACKET_SIZE)
        buf[0] = REPORT_ID
        buf[3] = (opcode and 0xFF).toByte()
        buf[4] = (p1 and 0xFF).toByte()
        buf[5] = (p2 and 0xFF).toByte()
        buf[6] = (p3 and 0xFF).toByte()
        buf[7] = (p4 and 0xFF).toByte()
        if (payload != null && payloadLen > 0) {
            val len = payloadLen.coerceAtMost(MAX_CHUNK).coerceAtMost(payload.size - payloadOffset)
            if (len > 0) {
                System.arraycopy(payload, payloadOffset, buf, 8, len)
            }
        }
        var sum = 0
        for (i in 3 until PACKET_SIZE) {
            sum += buf[i].toInt() and 0xFF
        }
        buf[1] = (sum and 0xFF).toByte()
        buf[2] = ((sum ushr 8) and 0xFF).toByte()
        return buf
    }

    fun verifyChecksum(packet: ByteArray): Boolean {
        if (packet.size < PACKET_SIZE) return false
        var sum = 0
        for (i in 3 until PACKET_SIZE) {
            sum += packet[i].toInt() and 0xFF
        }
        val lo = packet[1].toInt() and 0xFF
        val hi = packet[2].toInt() and 0xFF
        return lo == (sum and 0xFF) && hi == ((sum ushr 8) and 0xFF)
    }

    val POLLING_RATES = listOf(125, 250, 500, 1000, 2000, 4000, 8000)
    val DEBOUNCE_VALUES_MS = listOf(1, 2, 4, 6, 8, 10)
    val SLEEP_VALUES_SEC = listOf(0, 180, 240, 300, 600, 900, 1200)

    fun pollingHzToIndex(hz: Int): Int {
        val exact = POLLING_RATES.indexOf(hz)
        if (exact >= 0) return exact
        return POLLING_RATES.indices.minByOrNull { abs(POLLING_RATES[it] - hz) } ?: 3
    }

    fun indexToPollingHz(idx: Int): Int = POLLING_RATES.getOrElse(idx) { 1000 }

    fun snapDebounceMs(ms: Int): Int =
        DEBOUNCE_VALUES_MS.minByOrNull { abs(it - ms) } ?: 4

    fun snapSleepSeconds(sec: Int): Int =
        SLEEP_VALUES_SEC.minByOrNull { abs(it - sec) } ?: 300

    data class V9ProfileData(
        val profileIndex: Int,
        val pollingRateHz: Int,
        val activeDpiStage: Int,
        val dpiStageCount: Int,
        val dpiStages: List<Int>,
        val dpiColors: List<Triple<Int, Int, Int>>,
        val liftOffMm: Int, // 10 = 1mm, 20 = 2mm
        val sleepSeconds: Int,
        val clickDebounceMs: Int,
        val motionSync: Boolean,
        val angleSnapping: Boolean,
        val rippleControl: Boolean
    )

    fun parseProfileBlock(cfg: ByteArray, linkRole: LinkRole): V9ProfileData {
        require(cfg.size >= PROFILE_BLOCK_LEN) { "Profile block too short: ${cfg.size}" }
        val profileIndex = (cfg[0x00].toInt() and 0xFF).coerceIn(0, 3)
        val rateIdx = if (linkRole == LinkRole.DONGLE) {
            cfg[0x0A].toInt() and 0xFF
        } else {
            cfg[0x0B].toInt() and 0xFF
        }
        val activeStage = (cfg[0x0C].toInt() and 0xFF).coerceIn(0, DPI_STAGE_COUNT - 1)
        val lodRaw = cfg[0x0D].toInt() and 0xFF
        val liftOffMm = if (lodRaw == 1) 20 else 10

        val dpis = ArrayList<Int>(DPI_STAGE_COUNT)
        val colors = ArrayList<Triple<Int, Int, Int>>(DPI_STAGE_COUNT)
        var enabledCount = 0
        for (i in 0 until DPI_STAGE_COUNT) {
            val base = 0x0E + i * 9
            val active = (cfg[base].toInt() and 0xFF) != 0
            if (active) enabledCount++
            val dpiX = (cfg[base + 2].toInt() and 0xFF) or ((cfg[base + 3].toInt() and 0xFF) shl 8)
            dpis.add(dpiX.coerceIn(50, 26000))
            colors.add(
                Triple(
                    cfg[base + 6].toInt() and 0xFF,
                    cfg[base + 7].toInt() and 0xFF,
                    cfg[base + 8].toInt() and 0xFF
                )
            )
        }

        val sleepSec = (cfg[0x44].toInt() and 0xFF) or ((cfg[0x45].toInt() and 0xFF) shl 8)
        val debounce = (cfg[0x46].toInt() and 0xFF).let { if (it in 1..30) it else 4 }
        val motionSync = (cfg[0x47].toInt() and 0xFF) != 0
        val angleSnap = (cfg[0x48].toInt() and 0xFF) != 0
        val ripple = (cfg[0x49].toInt() and 0xFF) != 0

        return V9ProfileData(
            profileIndex = profileIndex,
            pollingRateHz = indexToPollingHz(rateIdx),
            activeDpiStage = activeStage,
            dpiStageCount = enabledCount.coerceIn(1, DPI_STAGE_COUNT),
            dpiStages = dpis,
            dpiColors = colors,
            liftOffMm = liftOffMm,
            sleepSeconds = sleepSec,
            clickDebounceMs = debounce,
            motionSync = motionSync,
            angleSnapping = angleSnap,
            rippleControl = ripple
        )
    }

    fun writePollingRate(cfg: ByteArray, pollingHz: Int) {
        val idx = pollingHzToIndex(pollingHz).toByte()
        cfg[0x0A] = idx // 2.4G Wireless
        cfg[0x0B] = idx // USB Wired
    }

    fun writeDpiStages(
        cfg: ByteArray,
        dpiStages: List<Int>,
        dpiColors: List<Triple<Int, Int, Int>>,
        activeStage: Int,
        stageCount: Int
    ) {
        val count = stageCount.coerceIn(1, DPI_STAGE_COUNT)
        cfg[0x0C] = activeStage.coerceIn(0, count - 1).toByte()
        for (i in 0 until DPI_STAGE_COUNT) {
            val base = 0x0E + i * 9
            val dpi = dpiStages.getOrElse(i) { 800 }.coerceIn(50, 26000)
            val color = dpiColors.getOrElse(i) { Triple(255, 90, 31) }
            cfg[base] = if (i < count) 1 else 0
            cfg[base + 1] = 0 // X=Y locked
            cfg[base + 2] = (dpi and 0xFF).toByte()
            cfg[base + 3] = ((dpi ushr 8) and 0xFF).toByte()
            cfg[base + 4] = (dpi and 0xFF).toByte()
            cfg[base + 5] = ((dpi ushr 8) and 0xFF).toByte()
            cfg[base + 6] = (color.first and 0xFF).toByte()
            cfg[base + 7] = (color.second and 0xFF).toByte()
            cfg[base + 8] = (color.third and 0xFF).toByte()
        }
    }

    fun writePerformance(
        cfg: ByteArray,
        liftOffMm: Int,
        motionSync: Boolean,
        angleSnapping: Boolean,
        rippleControl: Boolean,
        clickDebounceMs: Int,
        sleepSeconds: Int
    ) {
        cfg[0x0D] = if (liftOffMm >= 20) 1 else 0
        val sleep = snapSleepSeconds(sleepSeconds)
        cfg[0x44] = (sleep and 0xFF).toByte()
        cfg[0x45] = ((sleep ushr 8) and 0xFF).toByte()
        cfg[0x46] = snapDebounceMs(clickDebounceMs).toByte()
        cfg[0x47] = if (motionSync) 1 else 0
        cfg[0x48] = if (angleSnapping) 1 else 0
        cfg[0x49] = if (rippleControl) 1 else 0
    }

    // ---- 3-Byte Button Mapping (0x0069E208) ----

    private val DEFAULT_BUTTON_BYTES = mapOf(
        0 to byteArrayOf(0x10, 0x01, 0x00), // Left Click
        1 to byteArrayOf(0x10, 0x02, 0x00), // Right Click
        2 to byteArrayOf(0x10, 0x04, 0x00), // Middle Click
        3 to byteArrayOf(0x10, 0x08, 0x00), // Back (M4)
        4 to byteArrayOf(0x10, 0x10, 0x00), // Forward (M5)
        5 to byteArrayOf(0x13, 0x03, 0x00)  // DPI Loop
    )

    private val ACTION_KEY_TO_BYTES = mapOf(
        "lmb" to byteArrayOf(0x10, 0x01, 0x00),
        "rmb" to byteArrayOf(0x10, 0x02, 0x00),
        "mmb" to byteArrayOf(0x10, 0x04, 0x00),
        "back" to byteArrayOf(0x10, 0x08, 0x00),
        "fwd" to byteArrayOf(0x10, 0x10, 0x00),
        "dpi+" to byteArrayOf(0x13, 0x01, 0x00),
        "dpi-" to byteArrayOf(0x13, 0x02, 0x00),
        "dpi" to byteArrayOf(0x13, 0x03, 0x00),
        "rate" to byteArrayOf(0x15, 0x03, 0x00),
        "disable" to byteArrayOf(0x00, 0x00, 0x00)
    )

    fun encodeButtonAssignments(assignments: Map<Int, String>, buttonCount: Int = 6): ByteArray {
        val count = buttonCount.coerceIn(1, 16)
        val out = ByteArray(count * 3)
        for (slot in 0 until count) {
            val key = assignments[slot]
            val bytes = if (key == null || key == "default") {
                DEFAULT_BUTTON_BYTES[slot] ?: byteArrayOf(0x00, 0x00, 0x00)
            } else {
                ACTION_KEY_TO_BYTES[key] ?: DEFAULT_BUTTON_BYTES[slot] ?: byteArrayOf(0x00, 0x00, 0x00)
            }
            System.arraycopy(bytes, 0, out, slot * 3, 3)
        }
        return out
    }

    fun decodeButtonAssignments(raw: ByteArray): Map<Int, String> {
        val count = (raw.size / 3).coerceAtMost(16)
        val out = linkedMapOf<Int, String>()
        for (slot in 0 until count) {
            val b0 = raw[slot * 3]
            val b1 = raw[slot * 3 + 1]
            val b2 = raw[slot * 3 + 2]
            val def = DEFAULT_BUTTON_BYTES[slot]
            if (def != null && def[0] == b0 && def[1] == b1 && def[2] == b2) {
                continue // default
            }
            val matched = ACTION_KEY_TO_BYTES.entries.firstOrNull {
                it.value[0] == b0 && it.value[1] == b1 && it.value[2] == b2
            }?.key
            if (matched != null) {
                out[slot] = matched
            }
        }
        return out
    }
}
