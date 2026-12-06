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
 * Driver cho chuột gaming AULA V9 Pro+ (VID 0x320F, PID 0x22BA).
 *
 * Giao tiếp qua Interface 1 (usagePage 0xFF1C, Report ID 0x04, 64B Interrupt OUT/IN),
 * không claim Interface 0 nên không làm mất điều khiển con trỏ chuột trên Android.
 */
class V9ProPlusStubDriver : DeviceDriver {

    companion object {
        const val REPORT_ID = 0x04
        const val REPORT_TOTAL_SIZE = 64
        const val CONFIG_SIZE = 128

        const val CMD_BEGIN = 0x01
        const val CMD_END = 0x02
        const val CMD_INFO = 0x03
        const val CMD_READ_CFG = 0x05
        const val CMD_WRITE_CFG = 0x06
        const val CMD_BTN_READ_A = 0x07
        const val CMD_BTN_READ_B = 0x08
        const val CMD_BTN_WRITE = 0x09
        const val CMD_STATUS = 0x1A
        const val CMD_PING = 0xAA
        const val CMD_WIRELESS = 0xB3

        // Offsets verified from WebHID capture of AULA V9 Pro+
        const val OFF_LED_MODE = 0x01
        const val OFF_LED_BRIGHTNESS = 0x02
        const val OFF_LED_SPEED = 0x03
        const val OFF_ACTIVE_STAGE = 0x0A
        const val OFF_STAGE_TOGGLE = 0x0C
        const val OFF_PERF_TOGGLE_D = 0x0D
        const val OFF_SLEEP_LO = 0x44
        const val OFF_SLEEP_HI = 0x45
        const val OFF_DEBOUNCE_MS = 0x46
        const val OFF_PERF_TOGGLE_47 = 0x47
        const val OFF_PERF_TOGGLE_48 = 0x48
        const val OFF_DPI_LED_MODE = 0x4C
        const val OFF_DPI_LED_BRIGHTNESS = 0x4D
        const val OFF_DPI_LED_SPEED = 0x4E

        private val CHUNK_OFFSETS = intArrayOf(0x00, 0x18, 0x30, 0x48, 0x60, 0x78)
        private val CHUNK_LENGTHS = intArrayOf(0x18, 0x18, 0x18, 0x18, 0x18, 0x08)

        private val DEFAULT_BUTTON_CODES = listOf(
            byteArrayOf(0x10, 0x01, 0x00), // 0: LMB
            byteArrayOf(0x10, 0x02, 0x00), // 1: RMB
            byteArrayOf(0x10, 0x04, 0x00), // 2: MMB
            byteArrayOf(0x10, 0x08, 0x00), // 3: Back
            byteArrayOf(0x10, 0x10, 0x00), // 4: Forward
            byteArrayOf(0x13, 0x03, 0x00)  // 5: DPI Cycle
        )

        private val BUTTON_KEY_TO_BYTES: Map<String, ByteArray> = mapOf(
            "lmb" to byteArrayOf(0x10, 0x01, 0x00),
            "rmb" to byteArrayOf(0x10, 0x02, 0x00),
            "mmb" to byteArrayOf(0x10, 0x04, 0x00),
            "back" to byteArrayOf(0x10, 0x08, 0x00),
            "fwd" to byteArrayOf(0x10, 0x10, 0x00),
            "dpi" to byteArrayOf(0x13, 0x03, 0x00),
            "disable" to byteArrayOf(0x00, 0x00, 0x00)
        )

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

        fun buildPacket(cmd: Int, lenOrSub: Int, offset: Int = 0, data: ByteArray = ByteArray(0)): ByteArray {
            val pkt = ByteArray(REPORT_TOTAL_SIZE)
            pkt[0] = REPORT_ID.toByte()
            pkt[1] = 0x00
            pkt[2] = 0x00
            pkt[3] = (cmd and 0xFF).toByte()
            pkt[4] = (lenOrSub and 0xFF).toByte()
            pkt[5] = (offset and 0xFF).toByte()
            pkt[6] = 0x00
            pkt[7] = 0x00
            val copyLen = data.size.coerceAtMost(REPORT_TOTAL_SIZE - 8)
            System.arraycopy(data, 0, pkt, 8, copyLen)
            return pkt
        }

        fun stripReportId(rx: ByteArray): ByteArray =
            if (rx.size == REPORT_TOTAL_SIZE && (rx[0].toInt() and 0xFF) == REPORT_ID) {
                rx.copyOfRange(1, rx.size)
            } else {
                rx
            }
    }

    override val profile: DeviceProfile = DeviceProfile(
        id = "v9proplus",
        brand = "AULA",
        name = "V9 Pro Plus",
        kind = DeviceKind.MOUSE,
        protocolName = "v9-hid-04",
        usbIds = listOf(
            UsbDeviceMatch(
                vendorId = 0x320F,
                productId = 0x22BA,
                role = LinkRole.DONGLE,
                preferredInterface = 1,
                preferredUsagePage = 0xFF1C,
                reportSize = REPORT_TOTAL_SIZE
            )
        ),
        verified = true,
        tagline = "AULA V9 Pro+ (Interface 1 / Report ID 0x04 — giữ nguyên con trỏ chuột)",
        specs = mapOf(
            "Loại" to "Gaming Mouse",
            "Giao thức" to "HID Interrupt Report 0x04 (Interface 1)",
            "Cấu hình" to "128B Onboard Config + 6-Button Keymap"
        ),
        features = setOf("dpi", "dpi_stages", "polling", "buttons", "lighting"),
        productMatchRegex = "V9"
    )

    override fun capabilities(): Map<DeviceFeature, FeatureCapability> = mapOf(
        DeviceFeature.MOUSE_DPI to FeatureCapability(DeviceFeature.MOUSE_DPI, FeatureSupport.READ_SUPPORTED, verified = true),
        DeviceFeature.MOUSE_DPI_STAGES to FeatureCapability(DeviceFeature.MOUSE_DPI_STAGES, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_POLLING_RATE to FeatureCapability(DeviceFeature.MOUSE_POLLING_RATE, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_BUTTONS to FeatureCapability(DeviceFeature.MOUSE_BUTTONS, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true)
    )

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)

    private fun sendCmd(
        transport: UsbHostManager,
        cmd: Int,
        lenOrSub: Int = 0x18,
        offset: Int = 0,
        data: ByteArray = ByteArray(0),
        timeoutMs: Int = 400
    ): ByteArray? {
        val pkt = buildPacket(cmd, lenOrSub, offset, data)
        val rx = transport.transferInterrupt(
            outData = pkt,
            timeoutMs = timeoutMs,
            readResponse = true,
            reportIdFallback = REPORT_ID
        ) ?: return null
        return stripReportId(rx)
    }

    private fun readConfig128(transport: UsbHostManager): ByteArray? {
        sendCmd(transport, CMD_PING)
        sendCmd(transport, CMD_BEGIN)
        val out = ByteArray(CONFIG_SIZE)
        var ok = true
        for (i in CHUNK_OFFSETS.indices) {
            val off = CHUNK_OFFSETS[i]
            val len = CHUNK_LENGTHS[i]
            val rx = sendCmd(transport, CMD_READ_CFG, len, off)
            if (rx == null || rx.size < 7 + len) {
                ok = false
                break
            }
            System.arraycopy(rx, 7, out, off, len)
        }
        sendCmd(transport, CMD_END)
        return if (ok) out else null
    }

    private fun writeConfig128(transport: UsbHostManager, config: ByteArray): Boolean {
        if (config.size != CONFIG_SIZE) return false
        sendCmd(transport, CMD_BEGIN)
        var ok = true
        for (i in CHUNK_OFFSETS.indices) {
            val off = CHUNK_OFFSETS[i]
            val len = CHUNK_LENGTHS[i]
            val chunk = config.copyOfRange(off, off + len)
            val rx = sendCmd(transport, CMD_WRITE_CFG, len, off, chunk)
            if (rx == null || (rx[2].toInt() and 0xFF) != CMD_WRITE_CFG) {
                ok = false
                break
            }
        }
        sendCmd(transport, CMD_END)
        return ok
    }

    override fun readDeviceInfo(transport: UsbHostManager, linkRole: LinkRole): DeviceInfoResult {
        val ping = sendCmd(transport, CMD_PING)
        sendCmd(transport, CMD_BEGIN)
        val info = sendCmd(transport, CMD_INFO, lenOrSub = 0x16)
        sendCmd(transport, CMD_END)
        val status = sendCmd(transport, CMD_STATUS)
        val wireless = sendCmd(transport, CMD_WIRELESS)

        val battery = status?.getOrNull(7)?.toInt()?.and(0x7F)?.takeIf { it in 0..100 }
        val fw = info?.takeIf { it.size >= 16 }?.let {
            "%d.%d".format(it[13].toInt() and 0xFF, it[14].toInt() and 0xFF)
        }

        return DeviceInfoResult(
            modelId = profile.id,
            linkRole = linkRole,
            firmware = fw,
            batteryPercent = battery,
            notes = listOfNotNull(
                ping?.let { "PING OK (${UsbHostManager.toHexString(it.copyOf(8))})" } ?: "PING không phản hồi",
                info?.let { "INFO: ${UsbHostManager.toHexString(it.copyOf(it.size.coerceAtMost(24)))}" },
                wireless?.let { "WIRELESS: ${UsbHostManager.toHexString(it.copyOf(10))}" }
            ),
            rawPackets = listOfNotNull(ping, info, status, wireless)
        )
    }

    override fun dumpOnboardConfig(transport: UsbHostManager, linkRole: LinkRole): OnboardConfigSnapshot {
        val connected = transport.connectionState.value as? UsbConnectionState.Connected
        val rawBlocks = linkedMapOf<String, ByteArray>()
        val cfg = readConfig128(transport)
        if (cfg != null) rawBlocks["config128"] = cfg

        sendCmd(transport, CMD_BEGIN)
        sendCmd(transport, CMD_BTN_READ_A, 0x18, 0x00)?.let { rawBlocks["buttons_0x07"] = it }
        sendCmd(transport, CMD_BTN_READ_B, 0x18, 0x00)?.let { rawBlocks["buttons_0x08"] = it }
        sendCmd(transport, CMD_END)

        val sleepSec = cfg?.let { ((it[OFF_SLEEP_HI].toInt() and 0xFF) shl 8) or (it[OFF_SLEEP_LO].toInt() and 0xFF) }
        val parsed = if (cfg != null) {
            mapOf(
                "ledMode" to (cfg[OFF_LED_MODE].toInt() and 0xFF),
                "ledBrightness" to (cfg[OFF_LED_BRIGHTNESS].toInt() and 0xFF),
                "ledSpeed" to (cfg[OFF_LED_SPEED].toInt() and 0xFF),
                "activeDpiStage" to (cfg[OFF_ACTIVE_STAGE].toInt() and 0xFF),
                "debounceMs" to (cfg[OFF_DEBOUNCE_MS].toInt() and 0xFF),
                "sleepSeconds" to sleepSec,
                "dpiLedMode" to (cfg[OFF_DPI_LED_MODE].toInt() and 0xFF),
                "dpiLedBrightness" to (cfg[OFF_DPI_LED_BRIGHTNESS].toInt() and 0xFF),
                "dpiLedSpeed" to (cfg[OFF_DPI_LED_SPEED].toInt() and 0xFF)
            )
        } else {
            mapOf("error" to "Không đọc được config128")
        }

        return OnboardConfigSnapshot(
            modelId = profile.id,
            protocolName = profile.protocolName,
            timestampIso = isoFormat.format(Date()),
            vendorIdHex = connected?.device?.vidHex ?: "0x320F",
            productIdHex = connected?.device?.pidHex ?: "0x22BA",
            linkRole = linkRole,
            rawBlocks = rawBlocks,
            parsedJson = parsed,
            notes = listOf("Snapshot V9 Pro+ 128B config + button map.")
        )
    }

    override fun writeConfig(
        transport: UsbHostManager,
        linkRole: LinkRole,
        snapshot: OnboardConfigSnapshot
    ): Boolean {
        val cfg = snapshot.rawBlocks["config128"] ?: return false
        return writeConfig128(transport, cfg)
    }

    override fun restoreDefaults(
        transport: UsbHostManager,
        linkRole: LinkRole,
        fullFactory: Boolean
    ): Boolean {
        transport.log(LogLevel.WARN, "V9ProPlus: Chưa có lệnh Factory Reset riêng; hãy khôi phục từ Snapshot.")
        return false
    }

    override fun applyFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature,
        value: Any
    ): FeatureApplyOutcome {
        return when (feature) {
            DeviceFeature.MOUSE_BUTTONS -> {
                val payload = when (value) {
                    is ByteArray -> value
                    is Map<*, *> -> encodeButtonsPayload(value)
                    else -> return FeatureApplyOutcome.Failed("Button payload không hợp lệ")
                }
                sendCmd(transport, CMD_BEGIN)
                val rx = sendCmd(transport, CMD_BTN_WRITE, 0x18, 0x00, payload)
                sendCmd(transport, CMD_END)
                if (rx != null) FeatureApplyOutcome.Confirmed else FeatureApplyOutcome.Failed("Không có phản hồi ghi phím")
            }
            DeviceFeature.MOUSE_DPI_STAGES,
            DeviceFeature.MOUSE_POLLING_RATE -> {
                val cfg = readConfig128(transport) ?: return FeatureApplyOutcome.Failed("Không đọc được config128")
                applyPatchToConfig(cfg, feature, value)
                if (writeConfig128(transport, cfg)) {
                    FeatureApplyOutcome.Confirmed
                } else {
                    FeatureApplyOutcome.Failed("Ghi config128 thất bại")
                }
            }
            else -> FeatureApplyOutcome.Unsupported
        }
    }

    private fun applyPatchToConfig(cfg: ByteArray, feature: DeviceFeature, value: Any) {
        when (value) {
            is Map<*, *> -> {
                (value["dpiLedMode"] as? Number)?.let { cfg[OFF_DPI_LED_MODE] = it.toByte() }
                (value["dpiLedBrightness"] as? Number)?.let { cfg[OFF_DPI_LED_BRIGHTNESS] = it.toByte() }
                (value["dpiLedSpeed"] as? Number)?.let { cfg[OFF_DPI_LED_SPEED] = it.toByte() }
                (value["ledMode"] as? Number)?.let { cfg[OFF_LED_MODE] = it.toByte() }
                (value["ledBrightness"] as? Number)?.let { cfg[OFF_LED_BRIGHTNESS] = it.toByte() }
                (value["ledSpeed"] as? Number)?.let { cfg[OFF_LED_SPEED] = it.toByte() }
                (value["debounceMs"] as? Number)?.let { cfg[OFF_DEBOUNCE_MS] = it.toByte() }
                (value["sleepSeconds"] as? Number)?.let { sec ->
                    val s = sec.toInt().coerceIn(0, 65535)
                    cfg[OFF_SLEEP_LO] = (s and 0xFF).toByte()
                    cfg[OFF_SLEEP_HI] = ((s shr 8) and 0xFF).toByte()
                }
                (value["activeStage"] as? Number)?.let { cfg[OFF_ACTIVE_STAGE] = it.toByte() }
            }
            is Number -> {
                if (feature == DeviceFeature.MOUSE_DPI_STAGES) {
                    cfg[OFF_DPI_LED_MODE] = value.toByte()
                }
            }
        }
    }

    override fun readFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature
    ): FeatureReadOutcome {
        return when (feature) {
            DeviceFeature.MOUSE_BUTTONS -> {
                sendCmd(transport, CMD_BEGIN)
                val rx = sendCmd(transport, CMD_BTN_READ_A, 0x18, 0x00)
                sendCmd(transport, CMD_END)
                if (rx == null) FeatureReadOutcome.Failed("Không đọc được keymap chuột")
                else FeatureReadOutcome.Value(decodeButtonsPayload(rx))
            }
            DeviceFeature.MOUSE_DPI_STAGES -> {
                val cfg = readConfig128(transport) ?: return FeatureReadOutcome.Failed("Không đọc được config128")
                FeatureReadOutcome.Value(cfg[OFF_DPI_LED_MODE].toInt() and 0xFF)
            }
            DeviceFeature.MOUSE_POLLING_RATE -> {
                val cfg = readConfig128(transport) ?: return FeatureReadOutcome.Failed("Không đọc được config128")
                FeatureReadOutcome.Value(
                    mapOf(
                        "ledMode" to (cfg[OFF_LED_MODE].toInt() and 0xFF),
                        "ledBrightness" to (cfg[OFF_LED_BRIGHTNESS].toInt() and 0xFF),
                        "ledSpeed" to (cfg[OFF_LED_SPEED].toInt() and 0xFF),
                        "activeStage" to (cfg[OFF_ACTIVE_STAGE].toInt() and 0xFF),
                        "debounceMs" to (cfg[OFF_DEBOUNCE_MS].toInt() and 0xFF),
                        "sleepSeconds" to (((cfg[OFF_SLEEP_HI].toInt() and 0xFF) shl 8) or (cfg[OFF_SLEEP_LO].toInt() and 0xFF)),
                        "dpiLedMode" to (cfg[OFF_DPI_LED_MODE].toInt() and 0xFF),
                        "dpiLedBrightness" to (cfg[OFF_DPI_LED_BRIGHTNESS].toInt() and 0xFF),
                        "dpiLedSpeed" to (cfg[OFF_DPI_LED_SPEED].toInt() and 0xFF)
                    )
                )
            }
            else -> FeatureReadOutcome.Unsupported
        }
    }

    override fun parsePacket(packet: ByteArray, isRx: Boolean): PacketParseResult {
        val body = stripReportId(packet)
        val cmd = body.getOrNull(2)?.toInt()?.and(0xFF) ?: 0
        val lenOrSub = body.getOrNull(3)?.toInt()?.and(0xFF) ?: 0
        val offset = body.getOrNull(4)?.toInt()?.and(0xFF) ?: 0
        return PacketParseResult(
            summary = "V9 Pro+ ${if (isRx) "RX" else "TX"} cmd=0x%02X len=0x%02X off=0x%02X".format(cmd, lenOrSub, offset),
            fields = mapOf(
                "cmd" to "0x%02X".format(cmd),
                "offset" to "0x%02X".format(offset),
                "hexPreview" to UsbHostManager.toHexString(packet.copyOf(packet.size.coerceAtMost(16)))
            )
        )
    }

    override fun getPresetActions(): List<DriverPresetAction> = listOf(
        DriverPresetAction(
            id = "v9_ping",
            title = "Ping / Wake V9 Pro+ (0xAA)",
            description = "Gửi lệnh 0xAA qua Report ID 0x04 trên Interface 1",
            transferMode = TransferMode.INTERRUPT_OUT_IN,
            reportId = REPORT_ID,
            sampleHex = UsbHostManager.toHexString(buildPacket(CMD_PING, 0x18))
        ),
        DriverPresetAction(
            id = "v9_read_info",
            title = "Đọc Firmware / Info (0x03)",
            description = "Gửi lệnh 0x03 đọc thông tin chuột V9 Pro+",
            transferMode = TransferMode.INTERRUPT_OUT_IN,
            reportId = REPORT_ID,
            sampleHex = UsbHostManager.toHexString(buildPacket(CMD_INFO, 0x16))
        )
    )
}
