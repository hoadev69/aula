package com.aula.devicestudio.protocol.s75pro

import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceFeature
import com.aula.devicestudio.protocol.DeviceInfoResult
import com.aula.devicestudio.protocol.DeviceProfile
import com.aula.devicestudio.protocol.DriverPresetAction
import com.aula.devicestudio.protocol.FeatureApplyOutcome
import com.aula.devicestudio.protocol.FeatureCapability
import com.aula.devicestudio.protocol.FeatureReadOutcome
import com.aula.devicestudio.protocol.FeatureSupport
import com.aula.devicestudio.protocol.KbLightingConfig
import com.aula.devicestudio.protocol.KbPerKeyConfig
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.OnboardConfigSnapshot
import com.aula.devicestudio.protocol.PacketParseResult
import com.aula.devicestudio.protocol.TransferMode
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbConnectionState
import com.aula.devicestudio.usb.UsbHostManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Driver đầy đủ cho bàn phím cơ AULA S75 Pro (giao thức `aula04`).
 *
 * Chuyển thể từ `ref-aulatoolkit/src/main/hid/drivers/aula04Driver.ts`:
 * - USB wired (0C45:800A): 64-byte HID Feature Report (reportId = 0), chuỗi lệnh
 *   BEGIN (0x18) -> OP -> DATA -> END (0x02) -> APPLY (0xF0), retry nếu gặp ACK byte[3] == 0xFF.
 * - 2.4G Dongle (0C45:FEFE / 05AC:024F): 32-byte Interrupt/Output frames + checksum.
 */
class S75ProDriver : DeviceDriver {

    override val profile: DeviceProfile = S75ProProfile.PROFILE

    override fun capabilities(): Map<DeviceFeature, FeatureCapability> = mapOf(
        DeviceFeature.KB_LIGHTING to FeatureCapability(DeviceFeature.KB_LIGHTING, FeatureSupport.WRITE_SUPPORTED, verified = true, confirmsWrite = false),
        DeviceFeature.KB_SIDE_BAR to FeatureCapability(DeviceFeature.KB_SIDE_BAR, FeatureSupport.WRITE_SUPPORTED, verified = true, confirmsWrite = false),
        DeviceFeature.KB_PER_KEY_RGB to FeatureCapability(DeviceFeature.KB_PER_KEY_RGB, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = false),
        DeviceFeature.KB_LIVE_LIGHT to FeatureCapability(DeviceFeature.KB_LIVE_LIGHT, FeatureSupport.WRITE_SUPPORTED, verified = true, confirmsWrite = false),
        DeviceFeature.KB_KEYMAP to FeatureCapability(DeviceFeature.KB_KEYMAP, FeatureSupport.WRITE_SUPPORTED, verified = true, confirmsWrite = false),
        DeviceFeature.KB_MACROS to FeatureCapability(DeviceFeature.KB_MACROS, FeatureSupport.WRITE_SUPPORTED, verified = true, confirmsWrite = false),
        DeviceFeature.KB_SETTINGS to FeatureCapability(DeviceFeature.KB_SETTINGS, FeatureSupport.WRITE_SUPPORTED, verified = true, confirmsWrite = false),
        DeviceFeature.KB_SCREEN to FeatureCapability(DeviceFeature.KB_SCREEN, FeatureSupport.WRITE_SUPPORTED, verified = true, confirmsWrite = false),
        DeviceFeature.KB_CLOCK_SYNC to FeatureCapability(DeviceFeature.KB_CLOCK_SYNC, FeatureSupport.WRITE_SUPPORTED, verified = true, confirmsWrite = false)
    )

    @Suppress("UNCHECKED_CAST")
    override fun applyFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature,
        value: Any
    ): FeatureApplyOutcome {
        return when (feature) {
            DeviceFeature.KB_LIGHTING -> {
                val cfg = value as? KbLightingConfig ?: return FeatureApplyOutcome.Failed("Invalid lighting config")
                applyLighting(
                    transport = transport,
                    linkRole = linkRole,
                    mode = cfg.mode,
                    r = cfg.r,
                    g = cfg.g,
                    b = cfg.b,
                    colorful = cfg.colorful,
                    brightness = cfg.brightness,
                    speed = cfg.speed,
                    direction = cfg.direction
                )
                FeatureApplyOutcome.SentUnconfirmed
            }
            DeviceFeature.KB_SIDE_BAR -> {
                val mode = value as? Int ?: return FeatureApplyOutcome.Failed("Invalid bar mode")
                applyBarLight(transport, linkRole, mode)
                FeatureApplyOutcome.SentUnconfirmed
            }
            DeviceFeature.KB_PER_KEY_RGB -> {
                val cfg = value as? KbPerKeyConfig ?: return FeatureApplyOutcome.Failed("Invalid per-key config")
                applyPerKeyColors(
                    transport = transport,
                    linkRole = linkRole,
                    colors = cfg.colors,
                    brightness = cfg.brightness.coerceIn(0, 5)
                )
                FeatureApplyOutcome.SentUnconfirmed
            }
            DeviceFeature.KB_LIVE_LIGHT -> {
                val colors = value as? Map<Int, Triple<Int, Int, Int>>
                    ?: return FeatureApplyOutcome.Failed("Invalid live light color map")
                applyLiveLight(transport, linkRole, colors)
                FeatureApplyOutcome.SentUnconfirmed
            }
            DeviceFeature.KB_KEYMAP -> {
                val (isFn, rawActions) = when (value) {
                    is com.aula.devicestudio.protocol.KbKeymapConfig -> value.isFnLayer to value.actions
                    is Pair<*, *> -> (value.first as? Boolean ?: false) to (value.second as? Map<*, *> ?: emptyMap<Int, Any>())
                    else -> return FeatureApplyOutcome.Failed("Invalid keymap config")
                }
                val typed = rawActions.entries.mapNotNull { (k, v) ->
                    val code = k as? Int ?: return@mapNotNull null
                    val action = v as? S75ProProfile.KeyAction ?: return@mapNotNull null
                    code to action
                }.toMap()
                applyKeymap(transport, linkRole, isFnLayer = isFn, actions = typed)
                FeatureApplyOutcome.SentUnconfirmed
            }
            DeviceFeature.KB_MACROS -> {
                val macros = value as? List<S75ProProfile.MacroDef>
                    ?: return FeatureApplyOutcome.Failed("Invalid macro list")
                applyMacros(transport, linkRole, macros)
                FeatureApplyOutcome.SentUnconfirmed
            }
            DeviceFeature.KB_SETTINGS -> {
                val settings = value as? Map<String, Int> ?: return FeatureApplyOutcome.Failed("Invalid settings map")
                applySettings(transport, linkRole, settings)
                FeatureApplyOutcome.SentUnconfirmed
            }
            DeviceFeature.KB_CLOCK_SYNC -> {
                syncTime(transport, linkRole, slot = 1)
                FeatureApplyOutcome.SentUnconfirmed
            }
            else -> FeatureApplyOutcome.Unsupported
        }
    }

    override fun readFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature
    ): FeatureReadOutcome {
        return when (feature) {
            DeviceFeature.KB_PER_KEY_RGB -> {
                if (linkRole != LinkRole.USB) {
                    FeatureReadOutcome.Unsupported
                } else {
                    val block = readLivePerKeyBlockUsb(transport)
                        ?: return FeatureReadOutcome.Failed("OP 0xF5 returned no data")
                    val decoded = S75ProProfile.decodeUserLightBlock(block)
                    if (decoded.isEmpty()) {
                        FeatureReadOutcome.Failed("Decoded Per-Key RGB block is empty")
                    } else {
                        FeatureReadOutcome.Value(decoded)
                    }
                }
            }
            else -> FeatureReadOutcome.Unsupported
        }
    }

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
    private val screenUploadBusy = AtomicBoolean(false)

    enum class ScreenUploadStage {
        ACQUIRING_INTERFACE,
        UPLOADING_CHUNKS,
        WAITING_ACK,
        FINALIZING
    }

    sealed class ScreenUploadResult {
        data class Success(val chunks: Int) : ScreenUploadResult()
        data class Failed(val reason: String, val cancelled: Boolean = false) : ScreenUploadResult()
    }

    override fun readDeviceInfo(transport: UsbHostManager, linkRole: LinkRole): DeviceInfoResult {
        if (linkRole == LinkRole.DONGLE) {
            val req = S75ProProfile.dongleFrame(S75ProProfile.DongleCmd.BATTERY, 0x01, 0)
            val rx = transport.transferInterrupt(req, timeoutMs = 600, readResponse = true, purgeBeforeWrite = true)
            val pct = if (rx != null && rx.size >= 4 && (rx[0].toInt() and 0xFF) == S75ProProfile.DongleCmd.BATTERY) {
                (rx[3].toInt() and 0xFF).takeIf { it > 0 }?.coerceAtMost(100)
            } else {
                null
            }
            return DeviceInfoResult(
                modelId = profile.id,
                linkRole = linkRole,
                batteryPercent = pct,
                charging = false,
                notes = listOf(
                    if (pct != null) "Đã đọc pin qua 2.4G Dongle: $pct%"
                    else "Dongle không phản hồi pin (bàn phím có thể đang ngủ hoặc ở chế độ USB/BT)."
                ),
                rawPackets = listOfNotNull(rx)
            )
        }

        // USB Wired: kiểm tra đọc Live LED state (OP 0xF5) để xác thực giao tiếp Feature Report 64-byte
        val block = readLivePerKeyBlockUsb(transport)
        val notes = mutableListOf<String>()
        if (block != null) {
            val decoded = S75ProProfile.decodeUserLightBlock(block)
            val litCount = decoded.values.count { (r, g, b) -> maxOf(r, g, b) >= 12 }
            notes.add("USB Feature Report 64-byte hoạt động (OP 0xF5 đọc được ${decoded.size} slot LED, $litCount phím đang sáng).")
        } else {
            notes.add("Không đọc được OP 0xF5 (kiểm tra đúng USB Interface hoặc thử chế độ USB có dây).")
        }
        notes.add("Lưu ý phần cứng: giao thức aula04 cho phép đọc trạng thái LED thực tế (0xF5) & pin 2.4G (0x20); chưa có lệnh đọc ngược flash Keymap/Macro từ MCU.")

        return DeviceInfoResult(
            modelId = profile.id,
            linkRole = linkRole,
            batteryPercent = null,
            charging = true,
            notes = notes,
            rawPackets = listOfNotNull(block)
        )
    }

    override fun dumpOnboardConfig(transport: UsbHostManager, linkRole: LinkRole): OnboardConfigSnapshot {
        val connected = transport.connectionState.value as? UsbConnectionState.Connected
        val vidHex = connected?.device?.vidHex ?: "0x0C45"
        val pidHex = connected?.device?.pidHex ?: "0x800A"

        val rawBlocks = linkedMapOf<String, ByteArray>()
        val parsedJson = linkedMapOf<String, Any?>()
        val notes = mutableListOf<String>()

        if (linkRole == LinkRole.USB) {
            val perKeyBlock = readLivePerKeyBlockUsb(transport)
            if (perKeyBlock != null) {
                rawBlocks["perKeyLedBlock_576B"] = perKeyBlock
                val colors = S75ProProfile.decodeUserLightBlock(perKeyBlock)
                val colorMap = linkedMapOf<String, List<Int>>()
                S75ProProfile.LAYOUT.forEach { key ->
                    val rgb = colors[key.code]
                    if (rgb != null) {
                        colorMap["0x%02X (%s)".format(key.code, key.name)] = listOf(rgb.first, rgb.second, rgb.third)
                    }
                }
                parsedJson["perKeyColors"] = colorMap
                notes.add("Đã dump 576-byte (9 x 64B) trạng thái LED từng phím qua OP 0xF5.")
            } else {
                notes.add("Đọc OP 0xF5 thất bại hoặc không phản hồi; lưu snapshot cấu hình mặc định S75 Pro.")
            }
        } else {
            val info = readDeviceInfo(transport, linkRole)
            parsedJson["batteryPercent"] = info.batteryPercent
            info.rawPackets.firstOrNull()?.let { rawBlocks["dongleBattery_32B"] = it }
            notes.add("Chế độ 2.4G Dongle chỉ hỗ trợ đọc pin (0x20) và ghi cấu hình 32-byte.")
        }

        // Ghi nhận cấu hình chuẩn S75 Pro vào JSON để làm template chỉnh sửa/khôi phục
        parsedJson["defaultSettings"] = S75ProProfile.DEFAULT_SETTINGS
        parsedJson["lightModesCount"] = S75ProProfile.LIGHT_MODES.size
        parsedJson["layoutKeysCount"] = S75ProProfile.LAYOUT.size

        return OnboardConfigSnapshot(
            modelId = profile.id,
            protocolName = profile.protocolName,
            timestampIso = isoFormat.format(Date()),
            vendorIdHex = vidHex,
            productIdHex = pidHex,
            linkRole = linkRole,
            rawBlocks = rawBlocks,
            parsedJson = parsedJson,
            notes = notes
        )
    }

    override fun writeConfig(
        transport: UsbHostManager,
        linkRole: LinkRole,
        snapshot: OnboardConfigSnapshot
    ): Boolean {
        val perKeyBlock = snapshot.rawBlocks["perKeyLedBlock_576B"]
        val keymapBlock = snapshot.rawBlocks["keymapBlock_576B"]
        val fnKeymapBlock = snapshot.rawBlocks["fnKeymapBlock_576B"]
        val lightPayload = snapshot.rawBlocks["lightPayload_64B"]
        val settingsPayload = snapshot.rawBlocks["settingsPayload_64B"]

        if (linkRole == LinkRole.DONGLE) {
            if (lightPayload != null) {
                sendDongleMany(transport, listOf(S75ProProfile.dongleShort(S75ProProfile.DongleCmd.LIGHT, lightPayload)))
            }
            if (settingsPayload != null) {
                sendDongleMany(transport, listOf(S75ProProfile.dongleShort(S75ProProfile.DongleCmd.SETTINGS, settingsPayload)))
            }
            if (keymapBlock != null) {
                sendDongleMany(transport, S75ProProfile.dongleBlock(S75ProProfile.DongleCmd.KEYMAP, keymapBlock))
            }
            if (fnKeymapBlock != null) {
                sendDongleMany(transport, S75ProProfile.dongleBlock(S75ProProfile.DongleCmd.KEYMAP_FN, fnKeymapBlock))
            }
            if (perKeyBlock != null) {
                val userLightHeader = S75ProProfile.lightPayload(mode = S75ProProfile.USER_LIGHT_MODE, brightness = 5, speed = 0)
                sendDongleMany(transport, listOf(S75ProProfile.dongleShort(S75ProProfile.DongleCmd.LIGHT, userLightHeader)))
                sendDongleMany(transport, S75ProProfile.dongleBlock(S75ProProfile.DongleCmd.USER_LIGHT, perKeyBlock))
            }
            return true
        }

        // USB Wired
        var wroteAny = false
        if (settingsPayload != null) {
            usbWriteSettings(transport, settingsPayload)
            wroteAny = true
        }
        if (keymapBlock != null) {
            usbBlock(transport, S75ProProfile.Op.KEYMAP, keymapBlock)
            wroteAny = true
        }
        if (fnKeymapBlock != null) {
            usbBlock(transport, S75ProProfile.Op.KEYMAP_FN, fnKeymapBlock)
            wroteAny = true
        }
        if (lightPayload != null) {
            usbWrite(transport, S75ProProfile.Op.LIGHT, lightPayload)
            wroteAny = true
        }
        if (perKeyBlock != null && perKeyBlock.size >= S75ProProfile.BLOCK_BYTES) {
            val padded = perKeyBlock.copyOf(S75ProProfile.BLOCK_BYTES)
            // Đảm bảo terminator AA 55 ở 2 byte cuối
            padded[S75ProProfile.BLOCK_BYTES - 2] = 0xAA.toByte()
            padded[S75ProProfile.BLOCK_BYTES - 1] = 0x55.toByte()
            val userLightHeader = S75ProProfile.lightPayload(
                mode = S75ProProfile.USER_LIGHT_MODE,
                colorful = false,
                brightness = 5,
                speed = 0
            )
            usbWrite(transport, S75ProProfile.Op.LIGHT, userLightHeader)
            usbBlock(transport, S75ProProfile.Op.USER_LIGHT, padded)
            wroteAny = true
        }

        if (!wroteAny) {
            transport.log(LogLevel.WARN, "Snapshot không chứa block dữ liệu nào để ghi xuống S75 Pro.")
        }
        return wroteAny
    }

    override fun restoreDefaults(
        transport: UsbHostManager,
        linkRole: LinkRole,
        fullFactory: Boolean
    ): Boolean {
        val emptyKeymap = S75ProProfile.keymapBlock(emptyMap())
        val defaultSettings = S75ProProfile.settingsPayload(S75ProProfile.DEFAULT_SETTINGS)
        val defaultLight = S75ProProfile.lightPayload(
            mode = 11, // Rolling
            r = 255, g = 255, b = 255,
            colorful = true,
            brightness = 5,
            speed = 3,
            direction = 0
        )

        if (linkRole == LinkRole.DONGLE) {
            sendDongleMany(transport, S75ProProfile.dongleBlock(S75ProProfile.DongleCmd.KEYMAP, emptyKeymap))
            sendDongleMany(transport, S75ProProfile.dongleBlock(S75ProProfile.DongleCmd.KEYMAP_FN, emptyKeymap))
            sendDongleMany(transport, listOf(S75ProProfile.dongleShort(S75ProProfile.DongleCmd.SETTINGS, defaultSettings)))
            if (fullFactory) {
                val emptyUserLight = S75ProProfile.userLightBlock(emptyMap())
                sendDongleMany(transport, S75ProProfile.dongleBlock(S75ProProfile.DongleCmd.USER_LIGHT, emptyUserLight))
            }
            sendDongleMany(transport, listOf(S75ProProfile.dongleShort(S75ProProfile.DongleCmd.LIGHT, defaultLight)))
            return true
        }

        // USB Wired: theo thứ tự resetKeyboard() / factoryReset() trong aula04Driver.ts
        val (macroData, macroPackets) = S75ProProfile.emptyMacroBlock()
        usbCmd(transport, S75ProProfile.Op.MACRO_BEGIN)
        usbCmd(transport, S75ProProfile.Op.MACRO, count = macroPackets)
        Thread.sleep(30)
        usbSendBlockChunks(transport, macroData)
        Thread.sleep(30)
        usbCmd(transport, S75ProProfile.Op.END)

        usbBlock(transport, S75ProProfile.Op.KEYMAP, emptyKeymap)
        usbBlock(transport, S75ProProfile.Op.KEYMAP_FN, emptyKeymap)
        usbWriteSettings(transport, defaultSettings)

        if (fullFactory) {
            val emptyUserLight = S75ProProfile.userLightBlock(emptyMap())
            val userLightHeader = S75ProProfile.lightPayload(mode = S75ProProfile.USER_LIGHT_MODE, brightness = 5, speed = 0)
            usbWrite(transport, S75ProProfile.Op.LIGHT, userLightHeader)
            usbBlock(transport, S75ProProfile.Op.USER_LIGHT, emptyUserLight)
            usbWrite(transport, S75ProProfile.Op.LIGHT, S75ProProfile.barPayload(0x20)) // Side bar Flowing
        }

        usbWrite(transport, S75ProProfile.Op.LIGHT, defaultLight)
        return true
    }

    override fun parsePacket(packet: ByteArray, isRx: Boolean): PacketParseResult {
        if (packet.size == S75ProProfile.DONGLE_PACKET_SIZE) {
            val cmd = packet[0].toInt() and 0xFF
            val len = packet[1].toInt() and 0xFF
            val seq = packet[2].toInt() and 0xFF
            val checksum = packet[31].toInt() and 0xFF
            val calc = (0 until 31).sumOf { packet[it].toInt() and 0xFF } and 0xFF
            return PacketParseResult(
                summary = "2.4G Dongle ${if (isRx) "RX" else "TX"} cmd=${S75ProProfile.DongleCmd.nameOf(cmd)}",
                fields = linkedMapOf(
                    "cmd" to "0x%02X (%s)".format(cmd, S75ProProfile.DongleCmd.nameOf(cmd)),
                    "len" to "0x%02X ($len)".format(len),
                    "seq" to "$seq",
                    "checksum" to "0x%02X (expected 0x%02X, ${if (checksum == calc) "OK" else "MISMATCH"})".format(checksum, calc)
                )
            )
        }

        if (packet.size >= 10 && (packet[0].toInt() and 0xFF) == 0x04) {
            val op = packet[1].toInt() and 0xFF
            val b2 = packet[2].toInt() and 0xFF
            val status = packet[3].toInt() and 0xFF
            val count = (packet[8].toInt() and 0xFF) or ((packet[9].toInt() and 0xFF) shl 8)
            val fields = linkedMapOf(
                "header" to "0x04",
                "op" to "0x%02X (%s)".format(op, S75ProProfile.Op.nameOf(op)),
                "b2" to "0x%02X".format(b2),
                "count" to "$count"
            )
            if (isRx) {
                fields["ackByte3"] = when (status) {
                    0x01 -> "0x01 (OK)"
                    0xFF -> "0xFF (BUSY / RETRY)"
                    else -> "0x%02X".format(status)
                }
            }
            return PacketParseResult(
                summary = "USB aula04 ${if (isRx) "RX" else "TX"} op=${S75ProProfile.Op.nameOf(op)}",
                fields = fields
            )
        }

        val hasAa55 = packet.size >= 64 &&
            (packet[packet.size - 2].toInt() and 0xFF) == 0xAA &&
            (packet[packet.size - 1].toInt() and 0xFF) == 0x55
        return PacketParseResult(
            summary = if (hasAa55) "Data Payload (${packet.size}B, có terminator AA 55)" else "Raw Packet (${packet.size}B)",
            fields = mapOf(
                "size" to "${packet.size} bytes",
                "aa55Tag" to hasAa55.toString()
            )
        )
    }

    override fun getPresetActions(): List<DriverPresetAction> {
        return listOf(
            DriverPresetAction(
                id = "s75_read_live_led",
                title = "Đọc LED Per-Key (04 F5, count=9)",
                description = "Lệnh 04 F5 hỏi trạng thái màu LED hiện tại của 80 phím (Feature Report)",
                transferMode = TransferMode.FEATURE_REPORT,
                reportId = 0,
                sampleHex = UsbHostManager.toHexString(
                    S75ProProfile.command(S75ProProfile.Op.USER_LIGHT_READ, 0, S75ProProfile.BLOCK_PACKETS)
                )
            ),
            DriverPresetAction(
                id = "s75_cmd_begin",
                title = "Lệnh BEGIN (04 18)",
                description = "Bắt đầu phiên ghi cấu hình aula04",
                transferMode = TransferMode.FEATURE_REPORT,
                reportId = 0,
                sampleHex = UsbHostManager.toHexString(S75ProProfile.command(S75ProProfile.Op.BEGIN))
            ),
            DriverPresetAction(
                id = "s75_light_cyan",
                title = "Payload LED Static Cyan (AA 55)",
                description = "Payload 64-byte chế độ Static (mode=1) màu #00E5FF, độ sáng 5",
                transferMode = TransferMode.FEATURE_REPORT,
                reportId = 0,
                sampleHex = UsbHostManager.toHexString(
                    S75ProProfile.lightPayload(mode = 1, r = 0x00, g = 0xE5, b = 0xFF, colorful = false, brightness = 5, speed = 3)
                )
            ),
            DriverPresetAction(
                id = "s75_light_rolling",
                title = "Payload LED Rolling Rainbow (AA 55)",
                description = "Payload 64-byte chế độ Rolling mặc định (mode=11, colorful=1)",
                transferMode = TransferMode.FEATURE_REPORT,
                reportId = 0,
                sampleHex = UsbHostManager.toHexString(
                    S75ProProfile.lightPayload(mode = 11, colorful = true, brightness = 5, speed = 3)
                )
            ),
            DriverPresetAction(
                id = "s75_time_sync",
                title = "Payload Đồng bộ đồng hồ TFT (AA 55)",
                description = "Payload 64-byte đồng bộ ngày giờ hiện tại cho màn hình TFT 1.14\"",
                transferMode = TransferMode.FEATURE_REPORT,
                reportId = 0,
                sampleHex = UsbHostManager.toHexString(S75ProProfile.timePayload())
            ),
            DriverPresetAction(
                id = "s75_dongle_battery",
                title = "Đọc Pin 2.4G Dongle (32B cmd 0x20)",
                description = "Gói 32-byte gửi tới dongle MI_03 để đọc % pin S75 Pro",
                transferMode = TransferMode.INTERRUPT_OUT_IN,
                reportId = 0,
                sampleHex = UsbHostManager.toHexString(
                    S75ProProfile.dongleFrame(S75ProProfile.DongleCmd.BATTERY, 0x01, 0)
                )
            )
        )
    }

    // ---- Low-level aula04 sequencing (mirrors aula04Driver.ts) ----

    private fun readLivePerKeyBlockUsb(transport: UsbHostManager): ByteArray? {
        val n = S75ProProfile.BLOCK_PACKETS
        val req = S75ProProfile.command(S75ProProfile.Op.USER_LIGHT_READ, 0, n)
        if (transport.sendFeatureReport(0, req, quiet = false) < 0) return null
        Thread.sleep(5)
        val ack = transport.receiveFeatureReport(0, S75ProProfile.USB_PACKET_SIZE, quiet = false)
        var ok = ack != null && ack.size >= 4 &&
            (ack[1].toInt() and 0xFF) == S75ProProfile.Op.USER_LIGHT_READ &&
            (ack[3].toInt() and 0xFF) == 0x01

        val buf = ByteArray(S75ProProfile.BLOCK_BYTES)
        if (ok) {
            for (i in 0 until n) {
                Thread.sleep(1)
                val chunk = transport.receiveFeatureReport(0, S75ProProfile.USB_PACKET_SIZE, quiet = true)
                if (chunk == null || chunk.size < S75ProProfile.USB_PACKET_SIZE) {
                    ok = false
                    break
                }
                System.arraycopy(chunk, 0, buf, i * S75ProProfile.USB_PACKET_SIZE, S75ProProfile.USB_PACKET_SIZE)
            }
            if (ok) {
                transport.log(
                    LogLevel.RX,
                    "[USER_LIGHT_READ 576B] Đọc thành công 9/9 block (byte đầu: ${UsbHostManager.toHexString(buf.copyOf(16))})"
                )
            }
        }
        transport.sendFeatureReport(0, S75ProProfile.command(S75ProProfile.Op.END), quiet = true)
        Thread.sleep(5)
        transport.receiveFeatureReport(0, S75ProProfile.USB_PACKET_SIZE, quiet = true)
        return if (ok) buf else null
    }

    private fun usbFeature(transport: UsbHostManager, bytes: ByteArray, readback: Boolean): ByteArray? {
        Thread.sleep(S75ProProfile.CMD_DELAY_MS)
        transport.sendFeatureReport(0, bytes)
        if (!readback) return null
        Thread.sleep(S75ProProfile.CMD_DELAY_MS)
        var res = transport.receiveFeatureReport(0, S75ProProfile.USB_PACKET_SIZE)
        if (res != null && res.size >= 4 && res[1] == bytes[1] && (res[3].toInt() and 0xFF) == 0xFF) {
            transport.log(LogLevel.WARN, "S75 Pro báo bận (0xFF), đang thử lại...")
            Thread.sleep(S75ProProfile.CMD_DELAY_MS)
            transport.sendFeatureReport(0, bytes)
            Thread.sleep(S75ProProfile.CMD_DELAY_MS)
            res = transport.receiveFeatureReport(0, S75ProProfile.USB_PACKET_SIZE)
        }
        return res
    }

    private fun usbCmd(
        transport: UsbHostManager,
        op: Int,
        b2: Int = 0,
        count: Int = 0,
        readback: Boolean = true
    ): ByteArray? = usbFeature(transport, S75ProProfile.command(op, b2, count), readback)

    private fun usbSendBlockChunks(transport: UsbHostManager, data: ByteArray) {
        Thread.sleep(S75ProProfile.CMD_DELAY_MS)
        var offset = 0
        while (offset < data.size) {
            val end = (offset + S75ProProfile.USB_PACKET_SIZE).coerceAtMost(data.size)
            val chunk = data.copyOfRange(offset, end).copyOf(S75ProProfile.USB_PACKET_SIZE)
            var sent = -1
            for (tries in 0..10) {
                sent = transport.sendFeatureReport(0, chunk)
                if (sent >= 0) break
                Thread.sleep(S75ProProfile.CMD_DELAY_MS)
            }
            if (sent < 0) {
                transport.log(LogLevel.ERROR, "Gửi chunk ở offset $offset thất bại sau 10 lần thử.")
            }
            Thread.sleep(S75ProProfile.CMD_DELAY_MS)
            offset = end
        }
    }

    private fun usbWrite(transport: UsbHostManager, op: Int, payload: ByteArray, b2: Int = 0, apply: Boolean = true) {
        usbCmd(transport, S75ProProfile.Op.BEGIN)
        usbCmd(transport, op, b2, 1)
        usbFeature(transport, payload, readback = false)
        usbCmd(transport, S75ProProfile.Op.END)
        if (apply) usbCmd(transport, S75ProProfile.Op.APPLY, readback = false)
    }

    private fun usbWriteSettings(transport: UsbHostManager, payload: ByteArray) {
        usbCmd(transport, S75ProProfile.Op.BEGIN)
        usbCmd(transport, S75ProProfile.Op.SETTINGS, b2 = 1, count = 1)
        usbFeature(transport, payload, readback = false)
        usbCmd(transport, S75ProProfile.Op.END)
    }

    private fun usbBlock(transport: UsbHostManager, op: Int, block: ByteArray) {
        usbCmd(transport, S75ProProfile.Op.BEGIN)
        usbCmd(transport, op, 0, S75ProProfile.BLOCK_PACKETS)
        usbSendBlockChunks(transport, block)
        usbCmd(transport, S75ProProfile.Op.END)
        usbCmd(transport, S75ProProfile.Op.APPLY)
    }

    private fun usbFeatureFast(transport: UsbHostManager, bytes: ByteArray, readback: Boolean): ByteArray? {
        Thread.sleep(5)
        transport.sendFeatureReport(0, bytes, quiet = true)
        if (!readback) return null
        Thread.sleep(5)
        var res = transport.receiveFeatureReport(0, S75ProProfile.USB_PACKET_SIZE, quiet = true)
        if (res != null && res.size >= 4 && res[1] == bytes[1] && (res[3].toInt() and 0xFF) == 0xFF) {
            Thread.sleep(5)
            transport.sendFeatureReport(0, bytes, quiet = true)
            Thread.sleep(5)
            res = transport.receiveFeatureReport(0, S75ProProfile.USB_PACKET_SIZE, quiet = true)
        }
        return res
    }

    private fun sendDongleMany(transport: UsbHostManager, frames: List<ByteArray>) {
        frames.forEach { frame ->
            transport.transferInterrupt(frame, timeoutMs = 400, readResponse = true, purgeBeforeWrite = true)
            Thread.sleep(2)
        }
    }

    fun pingDongle(transport: UsbHostManager): Boolean {
        val ping = S75ProProfile.dongleFrame(S75ProProfile.DongleCmd.PING, 0, 0)
        val rx = transport.transferInterrupt(ping, timeoutMs = 200, readResponse = true, purgeBeforeWrite = true)
        return rx != null && rx.size >= 3 && (rx[0].toInt() and 0xFF) == S75ProProfile.DongleCmd.PING
    }

    private fun dongleBegin(transport: UsbHostManager) {
        transport.transferInterrupt(
            S75ProProfile.dongleFrame(S75ProProfile.DongleCmd.BEGIN, 0, 0),
            timeoutMs = 200,
            readResponse = true,
            purgeBeforeWrite = true
        )
        Thread.sleep(50)
    }

    fun applyLighting(
        transport: UsbHostManager,
        linkRole: LinkRole,
        mode: Int,
        r: Int = 255,
        g: Int = 255,
        b: Int = 255,
        colorful: Boolean = false,
        brightness: Int = 5,
        speed: Int = 3,
        direction: Int = 0
    ) {
        val payload = S75ProProfile.lightPayload(mode, r, g, b, colorful, brightness, speed, direction)
        if (linkRole == LinkRole.DONGLE) {
            sendDongleMany(transport, listOf(S75ProProfile.dongleShort(S75ProProfile.DongleCmd.LIGHT, payload)))
        } else {
            usbWrite(transport, S75ProProfile.Op.LIGHT, payload)
        }
    }

    fun applyBarLight(
        transport: UsbHostManager,
        linkRole: LinkRole,
        mode: Int
    ) {
        if (linkRole == LinkRole.DONGLE) {
            val d = ByteArray(28).apply {
                this[0] = (mode and 0xFF).toByte()
                this[14] = 0xAA.toByte()
                this[15] = 0x55.toByte()
            }
            transport.transferInterrupt(
                S75ProProfile.dongleFrame(S75ProProfile.DongleCmd.LIGHT, 0x01, 0, d),
                timeoutMs = 400
            )
        } else {
            usbWrite(transport, S75ProProfile.Op.LIGHT, S75ProProfile.barPayload(mode))
        }
    }

    fun applyPerKeyColors(
        transport: UsbHostManager,
        linkRole: LinkRole,
        colors: Map<Int, Triple<Int, Int, Int>>,
        brightness: Int = 5
    ) {
        val header = S75ProProfile.lightPayload(
            mode = S75ProProfile.USER_LIGHT_MODE,
            colorful = false,
            brightness = brightness,
            speed = 0
        )
        val block = S75ProProfile.userLightBlock(colors)
        if (linkRole == LinkRole.DONGLE) {
            dongleBegin(transport)
            sendDongleMany(transport, listOf(S75ProProfile.dongleShort(S75ProProfile.DongleCmd.LIGHT, header)))
            sendDongleMany(transport, S75ProProfile.dongleBlock(S75ProProfile.DongleCmd.USER_LIGHT, block))
        } else {
            usbWrite(transport, S75ProProfile.Op.LIGHT, header)
            usbBlock(transport, S75ProProfile.Op.USER_LIGHT, block)
        }
    }

    fun applyLiveLight(
        transport: UsbHostManager,
        linkRole: LinkRole,
        colors: Map<Int, Triple<Int, Int, Int>>
    ) {
        val block = S75ProProfile.liveLightBlock(colors)
        if (linkRole == LinkRole.DONGLE) {
            val slice = block.copyOfRange(0, 28)
            transport.transferInterrupt(
                S75ProProfile.dongleFrame(S75ProProfile.DongleCmd.LIVE_LIGHT, 0x1C, 0, slice),
                timeoutMs = 150,
                readResponse = false
            )
            return
        }
        val cmd = S75ProProfile.command(S75ProProfile.Op.LIVE_LIGHT, 0, S75ProProfile.LIVE_PACKETS)
        usbFeatureFast(transport, cmd, readback = true)
        val t0 = System.currentTimeMillis()
        var offset = 0
        while (offset < block.size && (System.currentTimeMillis() - t0) <= 100L) {
            val end = (offset + S75ProProfile.USB_PACKET_SIZE).coerceAtMost(block.size)
            val chunk = block.copyOfRange(offset, end)
            transport.sendFeatureReport(0, chunk, quiet = true)
            Thread.sleep(2)
            offset = end
        }
        usbFeatureFast(transport, S75ProProfile.command(S75ProProfile.Op.END), readback = false)
    }

    fun applyMacros(
        transport: UsbHostManager,
        linkRole: LinkRole,
        macros: List<S75ProProfile.MacroDef>
    ) {
        if (linkRole == LinkRole.DONGLE) {
            sendDongleMany(transport, S75ProProfile.dongleMacroChunks(macros))
        } else {
            val (macroData, macroPackets) = S75ProProfile.macroBlock(macros)
            usbCmd(transport, S75ProProfile.Op.MACRO_BEGIN)
            usbCmd(transport, S75ProProfile.Op.MACRO, count = macroPackets)
            Thread.sleep(30)
            usbSendBlockChunks(transport, macroData)
            Thread.sleep(30)
            usbCmd(transport, S75ProProfile.Op.END)
        }
    }

    fun applyKeymap(
        transport: UsbHostManager,
        linkRole: LinkRole,
        isFnLayer: Boolean,
        actions: Map<Int, S75ProProfile.KeyAction>
    ) {
        val block = S75ProProfile.keymapBlock(actions)
        if (linkRole == LinkRole.DONGLE) {
            val cmd = if (isFnLayer) S75ProProfile.DongleCmd.KEYMAP_FN else S75ProProfile.DongleCmd.KEYMAP
            sendDongleMany(transport, S75ProProfile.dongleBlock(cmd, block))
        } else {
            val op = if (isFnLayer) S75ProProfile.Op.KEYMAP_FN else S75ProProfile.Op.KEYMAP
            usbBlock(transport, op, block)
        }
    }

    fun applySettings(
        transport: UsbHostManager,
        linkRole: LinkRole,
        settings: Map<String, Int>
    ) {
        val payload = S75ProProfile.settingsPayload(settings)
        if (linkRole == LinkRole.DONGLE) {
            sendDongleMany(transport, listOf(S75ProProfile.dongleShort(S75ProProfile.DongleCmd.SETTINGS, payload)))
        } else {
            usbWriteSettings(transport, payload)
        }
    }

    fun syncTime(
        transport: UsbHostManager,
        linkRole: LinkRole,
        slot: Int = 1
    ) {
        val payload = S75ProProfile.timePayload(slot = slot)
        if (linkRole == LinkRole.DONGLE) {
            sendDongleMany(transport, listOf(S75ProProfile.dongleShort(S75ProProfile.DongleCmd.TIME, payload)))
        } else {
            usbCmd(transport, S75ProProfile.Op.BEGIN)
            usbCmd(transport, S75ProProfile.Op.TIME, b2 = 0, count = 1)
            usbFeature(transport, payload, readback = true)
            usbCmd(transport, S75ProProfile.Op.END)
        }
    }

    fun uploadScreen(
        transport: UsbHostManager,
        frames: List<S75ProProfile.ScreenFrame>,
        slot: Int = 1,
        linkRole: LinkRole = LinkRole.USB,
        isCancelled: () -> Boolean = { false },
        onStage: ((ScreenUploadStage) -> Unit)? = null,
        onProgress: ((done: Int, total: Int, ackLatencyMs: Long) -> Unit)? = null
    ): ScreenUploadResult {
        if (linkRole != LinkRole.USB) {
            return ScreenUploadResult.Failed("TFT upload requires USB Wired mode")
        }
        if (frames.isEmpty() || frames.size > S75ProProfile.Screen.MAX_FRAMES) {
            return ScreenUploadResult.Failed("Invalid frame count: ${frames.size}")
        }
        if (!screenUploadBusy.compareAndSet(false, true)) {
            return ScreenUploadResult.Failed("Another TFT upload is already running")
        }

        try {
            val connState = transport.connectionState.value as? UsbConnectionState.Connected
                ?: return ScreenUploadResult.Failed("USB device is not connected")
            val safeSlot = slot.coerceIn(1, 2)
            val (data, chunks) = S75ProProfile.buildScreenImage(frames)

            transport.log(
                LogLevel.INFO,
                "TFT Upload start: ${connState.device.vidHex}:${connState.device.pidHex} " +
                    "mainIface=${connState.activeInterface.id} slot=$safeSlot frames=${frames.size} " +
                    "payload=${data.size}B chunks=$chunks"
            )

            onStage?.invoke(ScreenUploadStage.ACQUIRING_INTERFACE)
            val screenHandle = transport.acquireSecondaryOutInInterface()
                ?: return ScreenUploadResult.Failed(
                    "No dedicated screen HID interface (OUT+IN) available; aborted before BEGIN"
                )

            var began = false
            try {
                val beginRes = usbCmd(transport, S75ProProfile.Op.BEGIN)
                if (beginRes == null) {
                    return ScreenUploadResult.Failed("BEGIN (0x18) failed on main interface #${connState.activeInterface.id}")
                }
                began = true
                transport.log(LogLevel.INFO, "TFT BEGIN (0x18) ok on mainIface=${connState.activeInterface.id}")

                val screenRes = usbCmd(transport, S75ProProfile.Op.SCREEN, b2 = safeSlot, count = chunks)
                if (screenRes == null) {
                    return ScreenUploadResult.Failed("SCREEN (0x72) failed on main interface #${connState.activeInterface.id}")
                }
                transport.log(
                    LogLevel.INFO,
                    "TFT SCREEN (0x72 slot=$safeSlot chunks=$chunks) ok; streaming to screenIface=${screenHandle.interfaceId}"
                )

                val chunkSize = S75ProProfile.Screen.CHUNK_SIZE
                for (i in 0 until chunks) {
                    if (isCancelled() || Thread.currentThread().isInterrupted) {
                        return ScreenUploadResult.Failed("Upload cancelled by user", cancelled = true)
                    }
                    if (transport.connectionState.value !is UsbConnectionState.Connected) {
                        return ScreenUploadResult.Failed("USB disconnected during chunk ${i + 1}/$chunks")
                    }

                    onStage?.invoke(ScreenUploadStage.UPLOADING_CHUNKS)
                    val start = i * chunkSize
                    val chunk = data.copyOfRange(start, start + chunkSize)
                    onStage?.invoke(ScreenUploadStage.WAITING_ACK)

                    when (val tx = transport.transferSecondaryOutAndAck(chunk, writeTimeoutMs = 800, ackTimeoutMs = 300)) {
                        is UsbHostManager.SecondaryTransferResult.Failure -> {
                            transport.log(
                                LogLevel.ERROR,
                                "TFT chunk ${i + 1}/$chunks failed on screenIface=${screenHandle.interfaceId}: ${tx.reason}"
                            )
                            return ScreenUploadResult.Failed("Chunk ${i + 1}/$chunks: ${tx.reason}")
                        }
                        is UsbHostManager.SecondaryTransferResult.Success -> {
                            if (i % 8 == 0 || i == chunks - 1) {
                                transport.log(
                                    LogLevel.INFO,
                                    "TFT chunk ${i + 1}/$chunks ok (${tx.txBytes}B, ack=${tx.ackLatencyMs}ms)"
                                )
                            }
                            onProgress?.invoke(i + 1, chunks, tx.ackLatencyMs)
                        }
                    }
                }

                onStage?.invoke(ScreenUploadStage.FINALIZING)
                val endRes = usbCmd(transport, S75ProProfile.Op.END)
                began = false
                if (endRes == null) {
                    return ScreenUploadResult.Failed("END (0x02) failed on main interface #${connState.activeInterface.id}")
                }
                transport.log(LogLevel.INFO, "TFT Upload completed ($chunks chunks, slot=$safeSlot)")
                return ScreenUploadResult.Success(chunks)
            } finally {
                if (began && transport.connectionState.value is UsbConnectionState.Connected) {
                    runCatching { usbCmd(transport, S75ProProfile.Op.END, readback = false) }
                }
                transport.releaseSecondaryInterface()
            }
        } finally {
            screenUploadBusy.set(false)
        }
    }
}
