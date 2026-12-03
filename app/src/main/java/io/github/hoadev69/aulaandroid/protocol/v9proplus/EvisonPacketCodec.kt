package io.github.hoadev69.aulaandroid.protocol.v9proplus

import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.DPI_BYTES_PER_STAGE
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.DPI_MAX
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.DPI_MIN
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.DPI_SDK_STEP
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.DPI_STAGE_COUNT
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.DPI_START_OFFSET
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.MACRO_SLOT_COUNT
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.MATRIX_BUTTON_COUNT
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.MATRIX_SIZE
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.MAX_MACRO_SIZE
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.Offset
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.Op
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.PROFILE_SIZE
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.REPORT_ID

/**
 * Pure-Kotlin packet framing, chunking, profile, matrix, and macro codec for Evison HID (`V9 Pro+`).
 *
 * Source provenance: `AULA-REL/workspace/analysis/pretty/info-KZTAsXUu.deobf.js` (`q0`, `q()`, `i()`,
 * `p()`, `Q()`, `f()`, `C()`, `getBatteryStatus`, `deviceFirmwareVersion`, `receiverFirmwareVersion`,
 * `getBaseInfo`, `isOnline`).
 * Note: Normal commands use raw unencrypted bytes (`_0()` XOR is only used in `upgradeFirmware()`).
 */
object EvisonPacketCodec {

    fun encodeSessionCommand(
        cmd: Int,
        mode: EvisonLinkMode,
        bufferSize: Int = mode.packetSize
    ): ByteArray {
        require(cmd in Op.SUPPORTED_READ_WRITE_OPS) { "Unsupported or unsafe Evison cmd=0x%02X".format(cmd and 0xFF) }
        return ByteArray(bufferSize.coerceAtLeast(6)).apply {
            this[0] = 0x00
            this[1] = 0x01
            this[2] = (cmd and 0xFF).toByte()
            this[3] = (mode.lengthIndex and 0xFF).toByte()
            this[4] = 0x00
            this[5] = 0x00
        }
    }

    /** Prepends Report ID `4` when a transport requires the reportId at byte 0 (e.g. Interrupt OUT). */
    fun withReportId(frame: ByteArray, reportId: Int = REPORT_ID): ByteArray =
        ByteArray(frame.size + 1).apply {
            this[0] = (reportId and 0xFF).toByte()
            System.arraycopy(frame, 0, this, 1, frame.size)
        }

    fun encodeChunkFrames(
        cmd: Int,
        totalLen: Int,
        payload: ByteArray?,
        mode: EvisonLinkMode,
        startChunk: Int = 0
    ): List<ByteArray> {
        require(cmd in Op.SUPPORTED_READ_WRITE_OPS) { "Unsupported or unsafe Evison cmd=0x%02X".format(cmd and 0xFF) }
        require(totalLen > 0) { "totalLen must be > 0 (was $totalLen)" }
        require(startChunk >= 0) { "startChunk must be >= 0" }
        if (cmd == Op.WRITE_MACRO) {
            require(totalLen <= MAX_MACRO_SIZE) { "Macro buffer exceeds $MAX_MACRO_SIZE bytes ($totalLen)" }
        }
        if (payload != null) {
            require(payload.size == totalLen) { "payload.size (${payload.size}) != totalLen ($totalLen)" }
        }

        val chunkCount = (totalLen + mode.chunkSize - 1) / mode.chunkSize
        val frames = ArrayList<ByteArray>(chunkCount)
        for (q in 0 until chunkCount) {
            val offset = q * mode.chunkSize
            val end = minOf(offset + mode.chunkSize, totalLen)
            val chunkLen = end - offset
            val addr = offset + if (payload != null) startChunk * totalLen else 0
            val lenField = if (q == chunkCount - 1) chunkLen else mode.lengthIndex

            val buf = ByteArray(mode.packetSize)
            buf[0] = 0x00
            buf[1] = 0x00
            buf[2] = (cmd and 0xFF).toByte()
            buf[3] = (lenField and 0xFF).toByte()
            buf[4] = (addr and 0xFF).toByte()
            buf[5] = ((addr shr 8) and 0xFF).toByte()
            buf[6] = 0x00
            if (payload != null) {
                System.arraycopy(payload, offset, buf, 7, chunkLen)
            }
            frames.add(buf)
        }
        return frames
    }

    fun decodeChunkResponse(
        reportId: Int,
        frame: ByteArray,
        mode: EvisonLinkMode
    ): ByteArray? {
        if (reportId != REPORT_ID) return null
        if (frame.size < mode.packetSize || frame.size < 8) return null
        val len = frame[3].toInt() and 0xFF
        if (len <= 0 || 7 + len > frame.size) return null
        return frame.copyOfRange(7, 7 + len)
    }

    fun reassembleChunks(chunks: List<ByteArray>, expectedTotalLen: Int): ByteArray? {
        if (expectedTotalLen <= 0 || chunks.isEmpty()) return null
        val total = chunks.sumOf { it.size }
        if (total != expectedTotalLen) return null
        val out = ByteArray(expectedTotalLen)
        var pos = 0
        for (c in chunks) {
            System.arraycopy(c, 0, out, pos, c.size)
            pos += c.size
        }
        return out
    }

    fun parseBatteryResponse(resp: ByteArray): Int? =
        if (resp.size > 7) (resp[7].toInt() and 0xFF) else null

    fun parseOnlineResponse(resp: ByteArray): Boolean =
        resp.size > 7 && (resp[7].toInt() and 0xFF) != 0

    fun parseReceiverFwResponse(resp: ByteArray): String? {
        if (resp.size <= 8) return null
        val hex = "%02X%02X".format(resp[7].toInt() and 0xFF, resp[8].toInt() and 0xFF)
        return hex.toCharArray().joinToString(".")
    }

    fun parseBaseInfoConfigId(data: ByteArray): Int? =
        if (data.size >= 10) (data[7].toInt() and 0xFF) else null

    fun parseDeviceFwVersion(data: ByteArray): String? {
        if (data.size < 22) return null
        val hex = "%02X%02X".format(data[20].toInt() and 0xFF, data[21].toInt() and 0xFF)
        return hex.toCharArray().joinToString(".")
    }

    fun parseProfile(raw: ByteArray): V9ProfileSnapshot? {
        if (raw.size != PROFILE_SIZE) return null
        fun u8(off: Int): Int = raw[off].toInt() and 0xFF
        val stages = (0 until DPI_STAGE_COUNT).map { i ->
            val base = DPI_START_OFFSET + i * DPI_BYTES_PER_STAGE
            val xVal = u8(base + 2) or (u8(base + 3) shl 8)
            val yVal = u8(base + 4) or (u8(base + 5) shl 8)
            V9DpiStage(
                index = i,
                enabled = u8(base) != 0,
                xyLock = u8(base + 1) != 0,
                xDpi = xVal,
                yDpi = yVal,
                colorR = u8(base + 6),
                colorG = u8(base + 7),
                colorB = u8(base + 8)
            )
        }
        val sleepSec = u8(Offset.DEEP_SLEEP_LOW) or (u8(Offset.DEEP_SLEEP_HIGH) shl 8)
        return V9ProfileSnapshot(
            rawBytes = raw.copyOf(),
            profileIndex = u8(Offset.PROFILE_INDEX),
            ledIndex = u8(Offset.LED_INDEX),
            brightness = u8(Offset.BRIGHTNESS),
            speed = u8(Offset.SPEED),
            direction = u8(Offset.DIRECTION),
            isColorful = u8(Offset.IS_COLORFUL) != 0,
            colorR = u8(Offset.COLOR_R),
            colorG = u8(Offset.COLOR_G),
            colorB = u8(Offset.COLOR_B),
            reportRate1 = u8(Offset.REPORT_RATE_1),
            reportRate = u8(Offset.REPORT_RATE),
            dpiRank = u8(Offset.DPI_RANK),
            liftHeight = u8(Offset.LIFT_HEIGHT),
            dpiStages = stages,
            deepSleepSeconds = sleepSec,
            keyPressDelayCode = u8(Offset.KEY_PRESS_DELAY),
            mobileSync = u8(Offset.MOBILE_SYNC) != 0,
            linearCalibration = u8(Offset.LINEAR_CALIBRATION) != 0,
            sensorRotation = u8(Offset.SENSOR_ROTATION),
            dpiEffectsIndex = u8(Offset.DPI_EFFECTS_INDEX),
            dpiBrightness = u8(Offset.DPI_BRIGHTNESS),
            dpiSpeed = u8(Offset.DPI_SPEED)
        )
    }

    fun serializeProfile(snapshot: V9ProfileSnapshot): ByteArray {
        require(snapshot.rawBytes.size == PROFILE_SIZE) { "rawBytes must be $PROFILE_SIZE bytes" }
        require(snapshot.dpiStages.size == DPI_STAGE_COUNT) { "Expected $DPI_STAGE_COUNT DPI stages" }
        val out = snapshot.rawBytes.copyOf()

        out[Offset.PROFILE_INDEX] = snapshot.profileIndex.coerceIn(0, 5).toByte()
        out[Offset.LED_INDEX] = snapshot.ledIndex.coerceIn(0, 25).toByte()
        out[Offset.BRIGHTNESS] = snapshot.brightness.coerceIn(0, 4).toByte()
        out[Offset.SPEED] = snapshot.speed.coerceIn(0, 4).toByte()
        out[Offset.DIRECTION] = snapshot.direction.coerceIn(1, 2).toByte()
        out[Offset.IS_COLORFUL] = (if (snapshot.isColorful) 1 else 0).toByte()
        out[Offset.COLOR_R] = snapshot.colorR.coerceIn(0, 255).toByte()
        out[Offset.COLOR_G] = snapshot.colorG.coerceIn(0, 255).toByte()
        out[Offset.COLOR_B] = snapshot.colorB.coerceIn(0, 255).toByte()
        out[Offset.REPORT_RATE_1] = snapshot.reportRate1.coerceIn(0, 6).toByte()
        out[Offset.REPORT_RATE] = snapshot.reportRate.coerceIn(0, 6).toByte()
        out[Offset.DPI_RANK] = snapshot.dpiRank.coerceIn(0, DPI_STAGE_COUNT - 1).toByte()
        out[Offset.LIFT_HEIGHT] = snapshot.liftHeight.coerceIn(0, 1).toByte()
        out[Offset.DEEP_SLEEP_LOW] = (snapshot.deepSleepSeconds and 0xFF).toByte()
        out[Offset.DEEP_SLEEP_HIGH] = ((snapshot.deepSleepSeconds shr 8) and 0xFF).toByte()
        out[Offset.KEY_PRESS_DELAY] = (snapshot.keyPressDelayCode and 0xFF).toByte()
        out[Offset.MOBILE_SYNC] = (if (snapshot.mobileSync) 1 else 0).toByte()
        out[Offset.LINEAR_CALIBRATION] = (if (snapshot.linearCalibration) 1 else 0).toByte()
        out[Offset.SENSOR_ROTATION] = (snapshot.sensorRotation and 0xFF).toByte()
        out[Offset.DPI_EFFECTS_INDEX] = snapshot.dpiEffectsIndex.coerceIn(0, 2).toByte()
        out[Offset.DPI_BRIGHTNESS] = snapshot.dpiBrightness.coerceIn(0, 2).toByte()
        out[Offset.DPI_SPEED] = snapshot.dpiSpeed.coerceIn(0, 2).toByte()

        snapshot.dpiStages.forEachIndexed { idx, st ->
            val (x, y) = if (!st.enabled && st.xDpi == 0 && st.yDpi == 0) {
                0 to 0
            } else {
                val cx = st.xDpi.coerceIn(DPI_MIN, DPI_MAX)
                val cy = st.yDpi.coerceIn(DPI_MIN, DPI_MAX)
                require(cx % DPI_SDK_STEP == 0 && cy % DPI_SDK_STEP == 0) {
                    "DPI values ($cx, $cy) must be multiples of $DPI_SDK_STEP"
                }
                cx to cy
            }
            val base = DPI_START_OFFSET + idx * DPI_BYTES_PER_STAGE
            out[base] = (if (st.enabled) 1 else 0).toByte()
            out[base + 1] = (if (st.xyLock) 1 else 0).toByte()
            out[base + 2] = (x and 0xFF).toByte()
            out[base + 3] = ((x shr 8) and 0xFF).toByte()
            out[base + 4] = (y and 0xFF).toByte()
            out[base + 5] = ((y shr 8) and 0xFF).toByte()
            out[base + 6] = st.colorR.coerceIn(0, 255).toByte()
            out[base + 7] = st.colorG.coerceIn(0, 255).toByte()
            out[base + 8] = st.colorB.coerceIn(0, 255).toByte()
        }
        return out
    }

    fun parseKeyMatrix(raw: ByteArray): List<Triple<Int, Int, Int>>? {
        if (raw.size != MATRIX_SIZE) return null
        return (0 until MATRIX_BUTTON_COUNT).map { idx ->
            val off = idx * 3
            Triple(
                raw[off].toInt() and 0xFF,
                raw[off + 1].toInt() and 0xFF,
                raw[off + 2].toInt() and 0xFF
            )
        }
    }

    fun serializeKeyMatrix(entries: List<Triple<Int, Int, Int>>): ByteArray {
        require(entries.size == MATRIX_BUTTON_COUNT) { "Expected $MATRIX_BUTTON_COUNT matrix entries" }
        val out = ByteArray(MATRIX_SIZE)
        entries.forEachIndexed { idx, (b0, b1, b2) ->
            val off = idx * 3
            out[off] = (b0 and 0xFF).toByte()
            out[off + 1] = (b1 and 0xFF).toByte()
            out[off + 2] = (b2 and 0xFF).toByte()
        }
        return out
    }

    /**
     * Encodes 5 macro slots per `info-KZTAsXUu.deobf.js` (`C(o)` at offset `414700`).
     * Validates total length <= `MAX_MACRO_SIZE` (3072 bytes).
     */
    fun encodeMacroBuffer(slots: List<V9MacroSlot>): ByteArray {
        require(slots.size == MACRO_SLOT_COUNT) { "Expected $MACRO_SLOT_COUNT macro slots" }
        val headerSize = 16 + MACRO_SLOT_COUNT * 2 // 26 bytes
        val totalActions = slots.sumOf { it.actions.size }
        val totalSize = headerSize + MACRO_SLOT_COUNT * 4 + totalActions * 4
        require(totalSize <= MAX_MACRO_SIZE) { "Macro buffer exceeds $MAX_MACRO_SIZE bytes ($totalSize)" }

        val out = ByteArray(totalSize)
        out[0] = 0xAA.toByte()
        out[1] = 0x55.toByte()
        out[2] = 0x82.toByte()
        out[3] = 0x00
        out[4] = 0x05
        out[5] = 0x00

        var cursor = 26
        slots.forEachIndexed { i, slot ->
            out[16 + i * 2] = (cursor and 0xFF).toByte()
            out[16 + i * 2 + 1] = 0x00
            cursor += 4 * (slot.actions.size + 1)
        }

        var pos = 26
        for (slot in slots) {
            val len = slot.actions.size
            out[pos++] = (len and 0xFF).toByte()
            out[pos++] = ((len shr 8) and 0xFF).toByte()
            out[pos++] = 0x00
            out[pos++] = 0x00
            for (act in slot.actions) {
                val d = act.delayMs.coerceIn(0, 0xFFFF)
                val statusBit = if (act.isDown) 0x80 else 0x00
                val typeAndStatus = statusBit or (act.keyTypeNibble and 0x7F)
                out[pos++] = (d and 0xFF).toByte()
                out[pos++] = ((d shr 8) and 0xFF).toByte()
                out[pos++] = (typeAndStatus and 0xFF).toByte()
                out[pos++] = (act.hidKeyCode and 0xFF).toByte()
            }
        }
        return out
    }
}
