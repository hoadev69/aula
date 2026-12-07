package com.aula.devicestudio.protocol.v9proplus

import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceFeature
import com.aula.devicestudio.protocol.DeviceInfoResult
import com.aula.devicestudio.protocol.DeviceKind
import com.aula.devicestudio.protocol.DeviceProfile
import com.aula.devicestudio.protocol.DriverPresetAction
import com.aula.devicestudio.protocol.FeatureApplyOutcome
import com.aula.devicestudio.protocol.FeatureCapability
import com.aula.devicestudio.protocol.FeatureReadOutcome
import com.aula.devicestudio.protocol.FeatureSupport
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.OnboardConfigSnapshot
import com.aula.devicestudio.protocol.PacketParseResult
import com.aula.devicestudio.protocol.TransferMode
import com.aula.devicestudio.protocol.UsbDeviceMatch
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbConnectionState
import com.aula.devicestudio.usb.UsbHostManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Driver cho chuột gaming AULA V9 Pro+ & AULA 8K Dongle (VID 0x320F).
 *
 * Tuân thủ đặc tả `AULA V9.exe` (Acrox/Nordic 64-byte `0x04` Interrupt OUT/IN trên Interface 1,
 * UsagePage `0xFF1C`, Usage `0x0092`, 16-bit LE additive checksum tại `buf[1..2]`).
 */
class V9ProPlusStubDriver : DeviceDriver {

    companion object {
        const val REPORT_ID = 0x04
        const val REPORT_TOTAL_SIZE = 64
        const val MAX_CHUNK = 56
        const val PROFILE_BLOCK_SIZE = 80 // 0x50: covers 0x00..0x49 (AULA V9.exe) + 0x4C..0x4E (DPI LED)
        const val PROFILE_STRIDE = 0x60

        const val CMD_BEGIN = 0x01
        const val CMD_END = 0x02
        const val CMD_INFO = 0x03
        const val CMD_READ_MEM = 0x05
        const val CMD_WRITE_MEM = 0x06
        const val CMD_BTN_READ_ACTIVE = 0x07
        const val CMD_BTN_READ_PROFILE = 0x08
        const val CMD_BTN_WRITE = 0x09
        const val CMD_PING = 0xAA

        // Profile block offsets (0x00..0x4F)
        const val OFF_LED_MODE = 0x01
        const val OFF_LED_BRIGHTNESS = 0x02
        const val OFF_LED_SPEED = 0x03
        const val OFF_POLLING_24G = 0x0A
        const val OFF_POLLING_USB = 0x0B
        const val OFF_ACTIVE_STAGE = 0x0C
        const val OFF_LOD = 0x0D
        const val OFF_DPI_TABLE = 0x0E // 6 stages x 9 bytes = 54 bytes (0x0E..0x43)
        const val DPI_STAGE_BYTES = 9
        const val DPI_STAGE_COUNT = 6
        const val OFF_SLEEP_LO = 0x44
        const val OFF_SLEEP_HI = 0x45
        const val OFF_DEBOUNCE_MS = 0x46
        const val OFF_MOTION_SYNC = 0x47
        const val OFF_ANGLE_SNAP = 0x48
        const val OFF_RIPPLE_CONTROL = 0x49
        const val OFF_DPI_LED_MODE = 0x4C
        const val OFF_DPI_LED_BRIGHTNESS = 0x4D
        const val OFF_DPI_LED_SPEED = 0x4E

        private val POLLING_HZ_TABLE = intArrayOf(125, 250, 500, 1000, 2000, 4000, 8000)

        fun pollingHzToIndex(hz: Int): Int {
            val idx = POLLING_HZ_TABLE.indexOf(hz)
            return if (idx >= 0) idx else 3 // default 1000Hz
        }

        fun pollingIndexToHz(idx: Int): Int =
            POLLING_HZ_TABLE.getOrElse(idx.coerceIn(0, POLLING_HZ_TABLE.lastIndex)) { 1000 }

        private val DEFAULT_BUTTON_CODES = listOf(
            byteArrayOf(0x10, 0x01, 0x00), // 0: Left Click
            byteArrayOf(0x10, 0x02, 0x00), // 1: Right Click
            byteArrayOf(0x10, 0x04, 0x00), // 2: Middle Click
            byteArrayOf(0x10, 0x08, 0x00), // 3: Back (M4)
            byteArrayOf(0x10, 0x10, 0x00), // 4: Forward (M5)
            byteArrayOf(0x13, 0x03, 0x00)  // 5: DPI Loop
        )

        private val BUTTON_KEY_TO_BYTES: Map<String, ByteArray> = mapOf(
            "lmb" to byteArrayOf(0x10, 0x01, 0x00),
            "rmb" to byteArrayOf(0x10, 0x02, 0x00),
            "mmb" to byteArrayOf(0x10, 0x04, 0x00),
            "back" to byteArrayOf(0x10, 0x08, 0x00),
            "fwd" to byteArrayOf(0x10, 0x10, 0x00),
            "dpi+" to byteArrayOf(0x13, 0x01, 0x00),
            "dpi-" to byteArrayOf(0x13, 0x02, 0x00),
            "dpi" to byteArrayOf(0x13, 0x03, 0x00),
            "rate_loop" to byteArrayOf(0x15, 0x03, 0x00),
            "disable" to byteArrayOf(0x00, 0x00, 0x00)
        )

        fun buildPacket(
            opcode: Int,
            lenOrP1: Int = 0,
            addrLo: Int = 0,
            addrHi: Int = 0,
            reserved: Int = 0,
            data: ByteArray = ByteArray(0)
        ): ByteArray {
            val buf = ByteArray(REPORT_TOTAL_SIZE)
            buf[0] = REPORT_ID.toByte()
            buf[3] = (opcode and 0xFF).toByte()
            buf[4] = (lenOrP1 and 0xFF).toByte()
            buf[5] = (addrLo and 0xFF).toByte()
            buf[6] = (addrHi and 0xFF).toByte()
            buf[7] = (reserved and 0xFF).toByte()
            val copyLen = data.size.coerceAtMost(REPORT_TOTAL_SIZE - 8)
            if (copyLen > 0) {
                System.arraycopy(data, 0, buf, 8, copyLen)
            }
            var sum = 0
            for (i in 3 until REPORT_TOTAL_SIZE) {
                sum += buf[i].toInt() and 0xFF
            }
            buf[1] = (sum and 0xFF).toByte()
            buf[2] = ((sum ushr 8) and 0xFF).toByte()
            return buf
        }

        fun stripReportId(rx: ByteArray): ByteArray =
            if (rx.size == REPORT_TOTAL_SIZE && (rx[0].toInt() and 0xFF) == REPORT_ID) {
                rx.copyOfRange(1, rx.size)
            } else {
                rx
            }

        fun encodeButtonsPayload(assignments: Map<*, *>): ByteArray {
            val out = ByteArray(18)
            for (slot in 0 until 6) {
                val key = assignments[slot] as? String
                val code = (if (key != null && key != "default") BUTTON_KEY_TO_BYTES[key] else null)
                    ?: DEFAULT_BUTTON_CODES[slot]
                System.arraycopy(code, 0, out, slot * 3, 3)
            }
            return out
        }

        fun decodeButtonsPayload(rxBody: ByteArray): Map<Int, String> {
            val result = linkedMapOf<Int, String>()
            if (rxBody.size < 7 + 18) return result
            for (slot in 0 until 6) {
                val b0 = rxBody[7 + slot * 3]
                val b1 = rxBody[7 + slot * 3 + 1]
                val b2 = rxBody[7 + slot * 3 + 2]
                val def = DEFAULT_BUTTON_CODES[slot]
                if (b0 == def[0] && b1 == def[1] && b2 == def[2]) continue
                val matched = BUTTON_KEY_TO_BYTES.entries.firstOrNull { (_, code) ->
                    code[0] == b0 && code[1] == b1 && code[2] == b2
                }?.key
                if (matched != null) result[slot] = matched
            }
            return result
        }
    }

    override val profile: DeviceProfile = DeviceProfile(
        id = "v9proplus",
        brand = "AULA",
        name = "V9 Pro Plus",
        kind = DeviceKind.MOUSE,
        protocolName = "v9-hid-04",
        usbIds = listOf(
            UsbDeviceMatch(0x320F, 0x22B7, LinkRole.USB, preferredInterface = 1, preferredUsagePage = 0xFF1C, reportSize = REPORT_TOTAL_SIZE),
            UsbDeviceMatch(0x320F, 0x22BA, LinkRole.DONGLE, preferredInterface = 1, preferredUsagePage = 0xFF1C, reportSize = REPORT_TOTAL_SIZE),
            UsbDeviceMatch(0x320F, 0x22A0, LinkRole.DONGLE, preferredInterface = 1, preferredUsagePage = 0xFF1C, reportSize = REPORT_TOTAL_SIZE),
            UsbDeviceMatch(0x320F, 0x22B8, LinkRole.DONGLE, preferredInterface = 1, preferredUsagePage = 0xFF1C, reportSize = REPORT_TOTAL_SIZE)
        ),
        verified = true,
        tagline = "AULA V9 Pro+ / 8K Dongle (HID Interrupt 0x04, Interface 1)",
        specs = mapOf(
            "Loại" to "Gaming Mouse (PAW3395 / PAW3950)",
            "Giao thức" to "64B 0x04 Interrupt + 16-bit LE Checksum",
            "Cấu hình" to "4 Profiles × 80B + 6 DPI Stages + 6 Buttons"
        ),
        features = setOf("dpi", "dpi_stages", "polling", "buttons", "performance", "lighting"),
        productMatchRegex = "V9|8K"
    )

    override fun capabilities(): Map<DeviceFeature, FeatureCapability> = mapOf(
        DeviceFeature.MOUSE_DPI to FeatureCapability(DeviceFeature.MOUSE_DPI, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_DPI_STAGES to FeatureCapability(DeviceFeature.MOUSE_DPI_STAGES, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_POLLING_RATE to FeatureCapability(DeviceFeature.MOUSE_POLLING_RATE, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_BUTTONS to FeatureCapability(DeviceFeature.MOUSE_BUTTONS, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_PERFORMANCE to FeatureCapability(DeviceFeature.MOUSE_PERFORMANCE, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true)
    )

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)

    private fun transact(
        transport: UsbHostManager,
        opcode: Int,
        lenOrP1: Int = 0,
        addr: Int = 0,
        data: ByteArray = ByteArray(0),
        timeoutMs: Int = 500
    ): ByteArray? {
        val pkt = buildPacket(
            opcode = opcode,
            lenOrP1 = lenOrP1,
            addrLo = addr and 0xFF,
            addrHi = (addr ushr 8) and 0xFF,
            data = data
        )
        val rx = transport.transferInterrupt(
            outData = pkt,
            timeoutMs = timeoutMs,
            readResponse = true,
            reportIdFallback = REPORT_ID
        ) ?: return null
        return stripReportId(rx)
    }

    private fun isOnline(transport: UsbHostManager): Pair<Boolean, ByteArray?> {
        val rx = transact(transport, CMD_PING) ?: return false to null
        val status = rx.getOrNull(6)?.toInt()?.and(0xFF) ?: 0xFF
        val onlineFlag = rx.getOrNull(7)?.toInt()?.and(0xFF) ?: 0x00
        val ok = onlineFlag == 0xFF && status != 0xFF && status != 0xFE
        return ok to rx
    }

    private fun readMemory(transport: UsbHostManager, startAddr: Int, totalLen: Int): ByteArray? {
        val out = ByteArray(totalLen)
        var offset = 0
        while (offset < totalLen) {
            val chunkLen = (totalLen - offset).coerceAtMost(MAX_CHUNK)
            val rx = transact(transport, CMD_READ_MEM, lenOrP1 = chunkLen, addr = startAddr + offset)
            if (rx == null || rx.size < 7 + chunkLen) return null
            System.arraycopy(rx, 7, out, offset, chunkLen)
            offset += chunkLen
        }
        return out
    }

    private fun writeMemory(transport: UsbHostManager, startAddr: Int, data: ByteArray): Boolean {
        var offset = 0
        while (offset < data.size) {
            val chunkLen = (data.size - offset).coerceAtMost(MAX_CHUNK)
            val chunk = data.copyOfRange(offset, offset + chunkLen)
            val rx = transact(transport, CMD_WRITE_MEM, lenOrP1 = chunkLen, addr = startAddr + offset, data = chunk)
            if (rx == null || (rx[2].toInt() and 0xFF) != CMD_WRITE_MEM) return false
            offset += chunkLen
        }
        return true
    }

    private fun readActiveProfileIndex(transport: UsbHostManager): Int {
        val rx = readMemory(transport, 0x0000, 1) ?: return 0
        return (rx[0].toInt() and 0xFF).coerceIn(0, 3)
    }

    private fun readProfileBlock(transport: UsbHostManager): Pair<Int, ByteArray>? {
        val (online, _) = isOnline(transport)
        if (!online) return null
        transact(transport, CMD_BEGIN)
        return try {
            val profileIdx = readActiveProfileIndex(transport)
            val block = readMemory(transport, profileIdx * PROFILE_STRIDE, PROFILE_BLOCK_SIZE) ?: return null
            profileIdx to block
        } finally {
            transact(transport, CMD_END, lenOrP1 = 1)
        }
    }

    override fun readDeviceInfo(transport: UsbHostManager, linkRole: LinkRole): DeviceInfoResult {
        val (online, pingRx) = isOnline(transport)
        if (!online) {
            return DeviceInfoResult(
                modelId = profile.id,
                linkRole = linkRole,
                notes = listOf("Chuột đang ngủ hoặc mất kết nối không dây — hãy di chuyển/click chuột để đánh thức."),
                rawPackets = listOfNotNull(pingRx)
            )
        }

        transact(transport, CMD_BEGIN)
        val infoRx = transact(transport, CMD_INFO)
        transact(transport, CMD_END, lenOrP1 = 1)

        val status = infoRx?.getOrNull(6)?.toInt()?.and(0xFF) ?: 0xFF
        val battery = if (infoRx != null && infoRx.size >= 15 && status != 0xFF && status != 0xFE) {
            (infoRx[14].toInt() and 0xFF).takeIf { it in 0..100 }
        } else null
        val sensorId = if (infoRx != null && infoRx.size >= 18) {
            ((infoRx[17].toInt() and 0xFF) shl 8) or (infoRx[16].toInt() and 0xFF)
        } else 0
        val sensorName = when (sensorId) {
            0x3395 -> "PAW3395"
            0x3950 -> "PAW3950"
            else -> if (sensorId != 0) "0x%04X".format(sensorId) else null
        }

        return DeviceInfoResult(
            modelId = profile.id,
            linkRole = linkRole,
            firmware = sensorName,
            batteryPercent = battery,
            notes = listOfNotNull(
                "PING OK (${UsbHostManager.toHexString(pingRx!!.copyOf(8))})",
                sensorName?.let { "Sensor: $it" },
                battery?.let { "Pin: $it%" }
            ),
            rawPackets = listOfNotNull(pingRx, infoRx)
        )
    }

    override fun dumpOnboardConfig(transport: UsbHostManager, linkRole: LinkRole): OnboardConfigSnapshot {
        val connected = transport.connectionState.value as? UsbConnectionState.Connected
        val rawBlocks = linkedMapOf<String, ByteArray>()
        val pair = readProfileBlock(transport)
        if (pair != null) {
            rawBlocks["profileIndex"] = byteArrayOf(pair.first.toByte())
            rawBlocks["configBlock"] = pair.second
        }

        transact(transport, CMD_BEGIN)
        transact(transport, CMD_BTN_READ_ACTIVE, lenOrP1 = 18)?.let { rawBlocks["buttons_0x07"] = it }
        transact(transport, CMD_END, lenOrP1 = 1)

        val parsed = pair?.second?.let { parseConfigToMap(it, linkRole) }
            ?: mapOf("error" to "Chuột đang ngủ hoặc không đọc được cấu hình")

        return OnboardConfigSnapshot(
            modelId = profile.id,
            protocolName = profile.protocolName,
            timestampIso = isoFormat.format(Date()),
            vendorIdHex = connected?.device?.vidHex ?: "0x320F",
            productIdHex = connected?.device?.pidHex ?: "0x22BA",
            linkRole = linkRole,
            rawBlocks = rawBlocks,
            parsedJson = parsed,
            notes = listOf("Snapshot V9 Pro+ (${PROFILE_BLOCK_SIZE}B profile block + keymap).")
        )
    }

    override fun writeConfig(
        transport: UsbHostManager,
        linkRole: LinkRole,
        snapshot: OnboardConfigSnapshot
    ): Boolean {
        val cfg = snapshot.rawBlocks["configBlock"] ?: return false
        val profIdx = snapshot.rawBlocks["profileIndex"]?.firstOrNull()?.toInt()?.and(0x03) ?: 0
        val (online, _) = isOnline(transport)
        if (!online) return false
        transact(transport, CMD_BEGIN)
        val ok = writeMemory(transport, profIdx * PROFILE_STRIDE, cfg)
        transact(transport, CMD_END, lenOrP1 = 1)
        return ok
    }

    override fun restoreDefaults(
        transport: UsbHostManager,
        linkRole: LinkRole,
        fullFactory: Boolean
    ): Boolean {
        transport.log(LogLevel.WARN, "V9ProPlus: Hãy dùng Snapshot để khôi phục cấu hình.")
        return false
    }

    override fun applyFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature,
        value: Any
    ): FeatureApplyOutcome {
        val (online, _) = isOnline(transport)
        if (!online) return FeatureApplyOutcome.Failed("Chuột đang ngủ — di chuyển/click chuột để đánh thức")

        if (feature == DeviceFeature.MOUSE_BUTTONS) {
            val payload = when (value) {
                is ByteArray -> value
                is Map<*, *> -> encodeButtonsPayload(value)
                else -> return FeatureApplyOutcome.Failed("Button payload không hợp lệ")
            }
            transact(transport, CMD_BEGIN)
            val rx = transact(transport, CMD_BTN_WRITE, lenOrP1 = payload.size, addr = 0, data = payload)
            transact(transport, CMD_END, lenOrP1 = 1)
            return if (rx != null) FeatureApplyOutcome.Confirmed else FeatureApplyOutcome.Failed("Ghi keymap thất bại")
        }

        transact(transport, CMD_BEGIN)
        return try {
            val profileIdx = readActiveProfileIndex(transport)
            val addr = profileIdx * PROFILE_STRIDE
            val cfg = readMemory(transport, addr, PROFILE_BLOCK_SIZE)
                ?: return FeatureApplyOutcome.Failed("Không đọc được bộ nhớ chuột")
            patchConfig(cfg, feature, value)
            if (writeMemory(transport, addr, cfg)) {
                FeatureApplyOutcome.Confirmed
            } else {
                FeatureApplyOutcome.Failed("Ghi cấu hình thất bại")
            }
        } finally {
            transact(transport, CMD_END, lenOrP1 = 1)
        }
    }

    private fun patchConfig(cfg: ByteArray, feature: DeviceFeature, value: Any) {
        when (value) {
            is Map<*, *> -> {
                (value["pollingRateHz"] as? Number)?.let { hz ->
                    val idx24 = pollingHzToIndex(hz.toInt())
                    cfg[OFF_POLLING_24G] = idx24.toByte()
                    cfg[OFF_POLLING_USB] = idx24.coerceAtLeast(2).toByte()
                }
                (value["activeDpiStage"] as? Number)?.let { cfg[OFF_ACTIVE_STAGE] = it.toInt().coerceIn(0, 5).toByte() }
                (value["dpiStageCount"] as? Number)?.let { count ->
                    val c = count.toInt().coerceIn(1, DPI_STAGE_COUNT)
                    for (i in 0 until DPI_STAGE_COUNT) {
                        cfg[OFF_DPI_TABLE + i * DPI_STAGE_BYTES] = if (i < c) 1 else 0
                    }
                }
                (value["dpiStages"] as? List<*>)?.let { list ->
                    for (i in 0 until list.size.coerceAtMost(DPI_STAGE_COUNT)) {
                        val dpi = (list[i] as? Number)?.toInt()?.coerceIn(50, 26000) ?: continue
                        val base = OFF_DPI_TABLE + i * DPI_STAGE_BYTES
                        cfg[base + 2] = (dpi and 0xFF).toByte()
                        cfg[base + 3] = ((dpi ushr 8) and 0xFF).toByte()
                        cfg[base + 4] = (dpi and 0xFF).toByte()
                        cfg[base + 5] = ((dpi ushr 8) and 0xFF).toByte()
                    }
                }
                (value["dpiColors"] as? List<*>)?.let { list ->
                    for (i in 0 until list.size.coerceAtMost(DPI_STAGE_COUNT)) {
                        val rgb = list[i] as? Triple<*, *, *> ?: continue
                        val base = OFF_DPI_TABLE + i * DPI_STAGE_BYTES
                        cfg[base + 6] = ((rgb.first as? Number)?.toInt()?.coerceIn(0, 255) ?: 255).toByte()
                        cfg[base + 7] = ((rgb.second as? Number)?.toInt()?.coerceIn(0, 255) ?: 255).toByte()
                        cfg[base + 8] = ((rgb.third as? Number)?.toInt()?.coerceIn(0, 255) ?: 255).toByte()
                    }
                }
                (value["lodMm"] as? Number)?.let { mm ->
                    cfg[OFF_LOD] = if (mm.toInt() >= 20 || mm.toInt() == 2) 1 else 0
                }
                (value["motionSync"] as? Boolean)?.let { cfg[OFF_MOTION_SYNC] = if (it) 1 else 0 }
                (value["angleSnapping"] as? Boolean)?.let { cfg[OFF_ANGLE_SNAP] = if (it) 1 else 0 }
                (value["rippleControl"] as? Boolean)?.let { cfg[OFF_RIPPLE_CONTROL] = if (it) 1 else 0 }
                (value["debounceMs"] as? Number)?.let { cfg[OFF_DEBOUNCE_MS] = it.toInt().coerceIn(1, 20).toByte() }
                (value["sleepSeconds"] as? Number)?.let { sec ->
                    val s = sec.toInt().coerceIn(0, 65535)
                    cfg[OFF_SLEEP_LO] = (s and 0xFF).toByte()
                    cfg[OFF_SLEEP_HI] = ((s ushr 8) and 0xFF).toByte()
                }
                (value["ledMode"] as? Number)?.let { cfg[OFF_LED_MODE] = it.toByte() }
                (value["ledBrightness"] as? Number)?.let { cfg[OFF_LED_BRIGHTNESS] = it.toByte() }
                (value["ledSpeed"] as? Number)?.let { cfg[OFF_LED_SPEED] = it.toByte() }
                (value["dpiLedMode"] as? Number)?.let { cfg[OFF_DPI_LED_MODE] = it.toByte() }
                (value["dpiLedBrightness"] as? Number)?.let { cfg[OFF_DPI_LED_BRIGHTNESS] = it.toByte() }
                (value["dpiLedSpeed"] as? Number)?.let { cfg[OFF_DPI_LED_SPEED] = it.toByte() }
            }
            is Number -> when (feature) {
                DeviceFeature.MOUSE_DPI_STAGES -> cfg[OFF_DPI_LED_MODE] = value.toByte()
                DeviceFeature.MOUSE_POLLING_RATE -> {
                    val idx24 = pollingHzToIndex(value.toInt())
                    cfg[OFF_POLLING_24G] = idx24.toByte()
                    cfg[OFF_POLLING_USB] = idx24.coerceAtLeast(2).toByte()
                }
                DeviceFeature.MOUSE_DPI -> {
                    val stage = (cfg[OFF_ACTIVE_STAGE].toInt() and 0xFF).coerceIn(0, DPI_STAGE_COUNT - 1)
                    val dpi = value.toInt().coerceIn(50, 26000)
                    val base = OFF_DPI_TABLE + stage * DPI_STAGE_BYTES
                    cfg[base + 2] = (dpi and 0xFF).toByte()
                    cfg[base + 3] = ((dpi ushr 8) and 0xFF).toByte()
                    cfg[base + 4] = (dpi and 0xFF).toByte()
                    cfg[base + 5] = ((dpi ushr 8) and 0xFF).toByte()
                }
                else -> Unit
            }
        }
    }

    private fun parseConfigToMap(cfg: ByteArray, linkRole: LinkRole): Map<String, Any> {
        val dpiStages = ArrayList<Int>(DPI_STAGE_COUNT)
        val dpiColors = ArrayList<Triple<Int, Int, Int>>(DPI_STAGE_COUNT)
        var enabledCount = 0
        for (i in 0 until DPI_STAGE_COUNT) {
            val base = OFF_DPI_TABLE + i * DPI_STAGE_BYTES
            if ((cfg[base].toInt() and 0xFF) != 0) enabledCount++
            val dpiX = ((cfg[base + 3].toInt() and 0xFF) shl 8) or (cfg[base + 2].toInt() and 0xFF)
            dpiStages.add(dpiX.coerceIn(50, 26000))
            dpiColors.add(
                Triple(
                    cfg[base + 6].toInt() and 0xFF,
                    cfg[base + 7].toInt() and 0xFF,
                    cfg[base + 8].toInt() and 0xFF
                )
            )
        }
        val pollIdx = if (linkRole == LinkRole.USB) {
            (cfg[OFF_POLLING_USB].toInt() and 0xFF)
        } else {
            (cfg[OFF_POLLING_24G].toInt() and 0xFF)
        }
        return mapOf(
            "pollingRateHz" to pollingIndexToHz(pollIdx),
            "activeDpiStage" to (cfg[OFF_ACTIVE_STAGE].toInt() and 0xFF).coerceIn(0, 5),
            "dpiStageCount" to enabledCount.coerceIn(1, DPI_STAGE_COUNT),
            "dpiStages" to dpiStages,
            "dpiColors" to dpiColors,
            "liftOffMm" to if ((cfg[OFF_LOD].toInt() and 0xFF) != 0) 20 else 10,
            "motionSync" to ((cfg[OFF_MOTION_SYNC].toInt() and 0xFF) != 0),
            "angleSnapping" to ((cfg[OFF_ANGLE_SNAP].toInt() and 0xFF) != 0),
            "rippleControl" to ((cfg[OFF_RIPPLE_CONTROL].toInt() and 0xFF) != 0),
            "debounceMs" to (cfg[OFF_DEBOUNCE_MS].toInt() and 0xFF),
            "sleepSeconds" to (((cfg[OFF_SLEEP_HI].toInt() and 0xFF) shl 8) or (cfg[OFF_SLEEP_LO].toInt() and 0xFF)),
            "ledMode" to (cfg[OFF_LED_MODE].toInt() and 0xFF),
            "ledBrightness" to (cfg[OFF_LED_BRIGHTNESS].toInt() and 0xFF),
            "ledSpeed" to (cfg[OFF_LED_SPEED].toInt() and 0xFF),
            "dpiLedMode" to (cfg[OFF_DPI_LED_MODE].toInt() and 0xFF),
            "dpiLedBrightness" to (cfg[OFF_DPI_LED_BRIGHTNESS].toInt() and 0xFF),
            "dpiLedSpeed" to (cfg[OFF_DPI_LED_SPEED].toInt() and 0xFF)
        )
    }

    override fun readFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature
    ): FeatureReadOutcome {
        return when (feature) {
            DeviceFeature.MOUSE_BUTTONS -> {
                val (online, _) = isOnline(transport)
                if (!online) return FeatureReadOutcome.Failed("Chuột đang ngủ")
                transact(transport, CMD_BEGIN)
                val rx = transact(transport, CMD_BTN_READ_ACTIVE, lenOrP1 = 18)
                transact(transport, CMD_END, lenOrP1 = 1)
                if (rx == null) FeatureReadOutcome.Failed("Không đọc được keymap chuột")
                else FeatureReadOutcome.Value(decodeButtonsPayload(rx))
            }
            DeviceFeature.MOUSE_PERFORMANCE,
            DeviceFeature.MOUSE_POLLING_RATE -> {
                val pair = readProfileBlock(transport) ?: return FeatureReadOutcome.Failed("Không đọc được cấu hình chuột")
                FeatureReadOutcome.Value(parseConfigToMap(pair.second, linkRole))
            }
            else -> FeatureReadOutcome.Unsupported
        }
    }

    override fun parsePacket(packet: ByteArray, isRx: Boolean): PacketParseResult {
        val body = stripReportId(packet)
        val cmd = body.getOrNull(2)?.toInt()?.and(0xFF) ?: 0
        val p1 = body.getOrNull(3)?.toInt()?.and(0xFF) ?: 0
        val addr = ((body.getOrNull(5)?.toInt()?.and(0xFF) ?: 0) shl 8) or (body.getOrNull(4)?.toInt()?.and(0xFF) ?: 0)
        return PacketParseResult(
            summary = "V9 Pro+ ${if (isRx) "RX" else "TX"} cmd=0x%02X len=0x%02X addr=0x%04X".format(cmd, p1, addr),
            fields = mapOf(
                "cmd" to "0x%02X".format(cmd),
                "addr" to "0x%04X".format(addr),
                "hexPreview" to UsbHostManager.toHexString(packet.copyOf(packet.size.coerceAtMost(16)))
            )
        )
    }

    override fun getPresetActions(): List<DriverPresetAction> = listOf(
        DriverPresetAction(
            id = "v9_ping",
            title = "Ping / Online Check (0xAA)",
            description = "Gửi lệnh 0xAA kèm 16-bit LE checksum qua Report ID 0x04",
            transferMode = TransferMode.INTERRUPT_OUT_IN,
            reportId = REPORT_ID,
            sampleHex = UsbHostManager.toHexString(buildPacket(CMD_PING))
        ),
        DriverPresetAction(
            id = "v9_read_info",
            title = "Đọc Pin & Sensor (0x03)",
            description = "Gửi lệnh 0x03 đọc % pin và ID cảm biến PAW3395/3950",
            transferMode = TransferMode.INTERRUPT_OUT_IN,
            reportId = REPORT_ID,
            sampleHex = UsbHostManager.toHexString(buildPacket(CMD_INFO))
        )
    )
}
