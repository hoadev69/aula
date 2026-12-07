package com.aula.devicestudio.protocol.v9proplus

import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceFeature
import com.aula.devicestudio.protocol.DeviceInfoResult
import com.aula.devicestudio.protocol.DeviceProfile
import com.aula.devicestudio.protocol.DriverPresetAction
import com.aula.devicestudio.protocol.FeatureApplyOutcome
import com.aula.devicestudio.protocol.FeatureCapability
import com.aula.devicestudio.protocol.FeatureReadOutcome
import com.aula.devicestudio.protocol.FeatureSupport
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.MouseButtonsConfig
import com.aula.devicestudio.protocol.MouseDpiStagesConfig
import com.aula.devicestudio.protocol.MousePerformanceConfig
import com.aula.devicestudio.protocol.OnboardConfigSnapshot
import com.aula.devicestudio.protocol.PacketParseResult
import com.aula.devicestudio.protocol.TransferMode
import com.aula.devicestudio.usb.LogLevel
import com.aula.devicestudio.usb.UsbConnectionState
import com.aula.devicestudio.usb.UsbHostManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Driver hoàn chỉnh cho chuột gaming AULA V9 Pro Plus (giao thức Acrox / Nordic 64-byte `0x04`).
 */
class V9ProPlusDriver : DeviceDriver {

    override val profile: DeviceProfile = V9ProPlusProfile.PROFILE

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)

    private class MouseSleepingException(message: String) : IllegalStateException(message)

    override fun capabilities(): Map<DeviceFeature, FeatureCapability> = mapOf(
        DeviceFeature.MOUSE_DPI to FeatureCapability(DeviceFeature.MOUSE_DPI, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_DPI_STAGES to FeatureCapability(DeviceFeature.MOUSE_DPI_STAGES, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_POLLING_RATE to FeatureCapability(DeviceFeature.MOUSE_POLLING_RATE, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_BUTTONS to FeatureCapability(DeviceFeature.MOUSE_BUTTONS, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_PERFORMANCE to FeatureCapability(DeviceFeature.MOUSE_PERFORMANCE, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_BATTERY to FeatureCapability(DeviceFeature.MOUSE_BATTERY, FeatureSupport.READ_SUPPORTED, verified = true, confirmsWrite = false)
    )

    // ---- Low-level 0x04 Interrupt OUT/IN transport ----

    private fun transact(transport: UsbHostManager, tx: ByteArray, isDongle: Boolean): ByteArray? {
        val writeTimeout = if (isDongle) 5000 else 1000
        val readTimeout = if (isDongle) 500 else 1000
        val expectedOp = tx[3].toInt() and 0xFF

        for (attempt in 0..2) {
            val rx = transport.transferInterrupt(
                outData = tx,
                timeoutMs = writeTimeout,
                readResponse = true,
                interTransferDelayMs = 20L,
                readTimeoutMs = readTimeout,
                purgeBeforeWrite = isDongle && attempt == 0
            ) ?: continue

            if (rx.size >= 8) {
                val rxOp = rx[3].toInt() and 0xFF
                if (isDongle && rxOp == V9ProPlusProfile.Op.PING && expectedOp != V9ProPlusProfile.Op.PING) {
                    throw MouseSleepingException("Chuột V9 Pro+ đang ngủ hoặc mất kết nối 2.4G — hãy di chuyển/click chuột để đánh thức.")
                }
                if (rxOp == expectedOp) {
                    return rx
                }
            }
        }
        return null
    }

    private fun pingOnline(transport: UsbHostManager, isDongle: Boolean): Boolean {
        val rx = transact(transport, V9ProPlusProfile.buildPacket(V9ProPlusProfile.Op.PING), isDongle) ?: return false
        val status = rx[7].toInt() and 0xFF
        val onlineFlag = rx[8].toInt() and 0xFF
        return onlineFlag == 0xFF && status != 0xFF && status != 0xFE
    }

    private fun readMemory(transport: UsbHostManager, isDongle: Boolean, addr: Int, len: Int): ByteArray? {
        val out = ByteArray(len)
        var offset = 0
        while (offset < len) {
            val chunkLen = (len - offset).coerceAtMost(V9ProPlusProfile.MAX_CHUNK)
            val curAddr = addr + offset
            val tx = V9ProPlusProfile.buildPacket(
                opcode = V9ProPlusProfile.Op.READ_MEM,
                p1 = chunkLen,
                p2 = curAddr and 0xFF,
                p3 = (curAddr ushr 8) and 0xFF
            )
            val rx = transact(transport, tx, isDongle) ?: return null
            if (rx.size < 8 + chunkLen) return null
            System.arraycopy(rx, 8, out, offset, chunkLen)
            offset += chunkLen
        }
        return out
    }

    private fun writeMemory(transport: UsbHostManager, isDongle: Boolean, addr: Int, data: ByteArray): Boolean {
        var offset = 0
        while (offset < data.size) {
            val chunkLen = (data.size - offset).coerceAtMost(V9ProPlusProfile.MAX_CHUNK)
            val curAddr = addr + offset
            val tx = V9ProPlusProfile.buildPacket(
                opcode = V9ProPlusProfile.Op.WRITE_MEM,
                p1 = chunkLen,
                p2 = curAddr and 0xFF,
                p3 = (curAddr ushr 8) and 0xFF,
                payload = data,
                payloadOffset = offset,
                payloadLen = chunkLen
            )
            transact(transport, tx, isDongle) ?: return false
            offset += chunkLen
        }
        return true
    }

    private fun readActiveButtons(transport: UsbHostManager, isDongle: Boolean, buttonCount: Int): ByteArray? {
        val len = (buttonCount.coerceIn(1, 16)) * 3
        val tx = V9ProPlusProfile.buildPacket(V9ProPlusProfile.Op.READ_BUTTONS_ACTIVE, p1 = len)
        val rx = transact(transport, tx, isDongle) ?: return null
        if (rx.size < 8 + len) return null
        return rx.copyOfRange(8, 8 + len)
    }

    private fun writeProfileButtons(transport: UsbHostManager, isDongle: Boolean, profileIdx: Int, data: ByteArray): Boolean {
        var offset = 0
        val baseAddr = (profileIdx and 0x03) shl 9
        while (offset < data.size) {
            val chunkLen = (data.size - offset).coerceAtMost(V9ProPlusProfile.MAX_CHUNK)
            val curAddr = baseAddr + offset
            val tx = V9ProPlusProfile.buildPacket(
                opcode = V9ProPlusProfile.Op.WRITE_BUTTONS_PROFILE,
                p1 = chunkLen,
                p2 = curAddr and 0xFF,
                p3 = (curAddr ushr 8) and 0xFF,
                payload = data,
                payloadOffset = offset,
                payloadLen = chunkLen
            )
            transact(transport, tx, isDongle) ?: return false
            offset += chunkLen
        }
        return true
    }

    private inline fun <T> withConfigSession(
        transport: UsbHostManager,
        linkRole: LinkRole,
        block: (isDongle: Boolean) -> T
    ): T {
        val isDongle = linkRole == LinkRole.DONGLE
        if (!pingOnline(transport, isDongle)) {
            throw MouseSleepingException("Chuột V9 Pro+ không phản hồi Ping (0xAA) — kiểm tra kết nối hoặc đánh thức chuột.")
        }
        transact(transport, V9ProPlusProfile.buildPacket(V9ProPlusProfile.Op.BEGIN), isDongle)
            ?: throw IllegalStateException("V9 Pro+ BEGIN (0x01) failed")
        return try {
            block(isDongle)
        } finally {
            runCatching {
                transact(transport, V9ProPlusProfile.buildPacket(V9ProPlusProfile.Op.END, p1 = 1), isDongle)
            }
        }
    }

    private data class V9DeviceStatus(
        val buttonCount: Int,
        val batteryPercent: Int?,
        val sensorId: Int
    )

    private fun readStatusCmd03(transport: UsbHostManager, isDongle: Boolean): V9DeviceStatus? {
        val rx = transact(transport, V9ProPlusProfile.buildPacket(V9ProPlusProfile.Op.DEVICE_INFO), isDongle) ?: return null
        val flag = rx[7].toInt() and 0xFF
        if (flag == 0xFF || flag == 0xFE) return null
        val buttonCount = (rx[13].toInt() and 0xFF).takeIf { it in 1..16 } ?: 6
        val battery = (rx[15].toInt() and 0xFF).coerceIn(0, 100)
        val sensorId = (rx[17].toInt() and 0xFF) or ((rx[18].toInt() and 0xFF) shl 8)
        return V9DeviceStatus(buttonCount, battery, sensorId)
    }

    // ---- DeviceDriver implementation ----

    override fun readDeviceInfo(transport: UsbHostManager, linkRole: LinkRole): DeviceInfoResult {
        return try {
            withConfigSession(transport, linkRole) { isDongle ->
                val status = readStatusCmd03(transport, isDongle)
                val sensorLabel = when (status?.sensorId) {
                    0x3395 -> "PAW3395"
                    0x3950 -> "PAW3950"
                    null -> "Unknown"
                    else -> "0x%04X".format(status.sensorId)
                }
                DeviceInfoResult(
                    modelId = profile.id,
                    linkRole = linkRole,
                    firmware = sensorLabel,
                    batteryPercent = status?.batteryPercent,
                    charging = linkRole == LinkRole.USB,
                    notes = listOfNotNull(
                        "Sensor: $sensorLabel · Nút: ${status?.buttonCount ?: 6}",
                        status?.batteryPercent?.let { "Pin: $it%" }
                    )
                )
            }
        } catch (e: Exception) {
            transport.log(LogLevel.WARN, "V9ProPlusDriver.readDeviceInfo: ${e.message}")
            DeviceInfoResult(
                modelId = profile.id,
                linkRole = linkRole,
                notes = listOf(e.message ?: "Không đọc được thông tin chuột V9 Pro+")
            )
        }
    }

    override fun readFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature
    ): FeatureReadOutcome {
        return try {
            withConfigSession(transport, linkRole) { isDongle ->
                when (feature) {
                    DeviceFeature.MOUSE_BATTERY -> {
                        val st = readStatusCmd03(transport, isDongle)
                            ?: return@withConfigSession FeatureReadOutcome.Failed("cmd_03 returned offline/busy")
                        FeatureReadOutcome.Value(st.batteryPercent ?: 0)
                    }
                    DeviceFeature.MOUSE_BUTTONS -> {
                        val st = readStatusCmd03(transport, isDongle)
                        val count = st?.buttonCount ?: 6
                        val raw = readActiveButtons(transport, isDongle, count)
                            ?: return@withConfigSession FeatureReadOutcome.Failed("cmd_07 returned no data")
                        FeatureReadOutcome.Value(MouseButtonsConfig(V9ProPlusProfile.decodeButtonAssignments(raw)))
                    }
                    DeviceFeature.MOUSE_DPI,
                    DeviceFeature.MOUSE_DPI_STAGES,
                    DeviceFeature.MOUSE_POLLING_RATE,
                    DeviceFeature.MOUSE_PERFORMANCE -> {
                        val profBytes = readMemory(transport, isDongle, 0x0000, 1)
                            ?: return@withConfigSession FeatureReadOutcome.Failed("Read active profile failed")
                        val profIdx = (profBytes[0].toInt() and 0xFF).coerceIn(0, 3)
                        val cfg = readMemory(transport, isDongle, profIdx * V9ProPlusProfile.PROFILE_STRIDE, V9ProPlusProfile.PROFILE_BLOCK_LEN)
                            ?: return@withConfigSession FeatureReadOutcome.Failed("Read profile block failed")
                        val parsed = V9ProPlusProfile.parseProfileBlock(cfg, linkRole)
                        when (feature) {
                            DeviceFeature.MOUSE_DPI -> FeatureReadOutcome.Value(parsed.dpiStages.getOrElse(parsed.activeDpiStage) { 800 })
                            DeviceFeature.MOUSE_DPI_STAGES -> FeatureReadOutcome.Value(
                                MouseDpiStagesConfig(
                                    dpiStages = parsed.dpiStages,
                                    dpiColors = parsed.dpiColors,
                                    activeStage = parsed.activeDpiStage,
                                    stageCount = parsed.dpiStageCount
                                )
                            )
                            DeviceFeature.MOUSE_POLLING_RATE -> FeatureReadOutcome.Value(parsed.pollingRateHz)
                            DeviceFeature.MOUSE_PERFORMANCE -> FeatureReadOutcome.Value(
                                MousePerformanceConfig(
                                    liftOffMm = parsed.liftOffMm,
                                    motionSync = parsed.motionSync,
                                    angleSnapping = parsed.angleSnapping,
                                    rippleControl = parsed.rippleControl,
                                    clickDebounceMs = parsed.clickDebounceMs,
                                    sleepSeconds = parsed.sleepSeconds
                                )
                            )
                            else -> FeatureReadOutcome.Unsupported
                        }
                    }
                    else -> FeatureReadOutcome.Unsupported
                }
            }
        } catch (e: Exception) {
            FeatureReadOutcome.Failed(e.message ?: "V9 read error")
        }
    }

    override fun applyFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature,
        value: Any
    ): FeatureApplyOutcome {
        return try {
            withConfigSession(transport, linkRole) { isDongle ->
                val profBytes = readMemory(transport, isDongle, 0x0000, 1)
                    ?: return@withConfigSession FeatureApplyOutcome.Failed("Read active profile failed")
                val profIdx = (profBytes[0].toInt() and 0xFF).coerceIn(0, 3)
                val profAddr = profIdx * V9ProPlusProfile.PROFILE_STRIDE

                if (feature == DeviceFeature.MOUSE_BUTTONS) {
                    val cfg = value as? MouseButtonsConfig
                        ?: return@withConfigSession FeatureApplyOutcome.Failed("Invalid buttons config")
                    val st = readStatusCmd03(transport, isDongle)
                    val encoded = V9ProPlusProfile.encodeButtonAssignments(cfg.assignments, st?.buttonCount ?: 6)
                    val ok = writeProfileButtons(transport, isDongle, profIdx, encoded)
                    return@withConfigSession if (ok) FeatureApplyOutcome.Confirmed else FeatureApplyOutcome.Failed("cmd_09 write failed")
                }

                val block = readMemory(transport, isDongle, profAddr, V9ProPlusProfile.PROFILE_BLOCK_LEN)
                    ?: return@withConfigSession FeatureApplyOutcome.Failed("Read profile block failed")

                when (feature) {
                    DeviceFeature.MOUSE_DPI -> {
                        val dpi = value as? Int ?: return@withConfigSession FeatureApplyOutcome.Failed("Invalid DPI")
                        val parsed = V9ProPlusProfile.parseProfileBlock(block, linkRole)
                        val updatedDpis = parsed.dpiStages.toMutableList().apply {
                            this[parsed.activeDpiStage] = dpi.coerceIn(50, 26000)
                        }
                        V9ProPlusProfile.writeDpiStages(block, updatedDpis, parsed.dpiColors, parsed.activeDpiStage, parsed.dpiStageCount)
                    }
                    DeviceFeature.MOUSE_DPI_STAGES -> {
                        val cfg = value as? MouseDpiStagesConfig
                            ?: return@withConfigSession FeatureApplyOutcome.Failed("Invalid DPI stages config")
                        V9ProPlusProfile.writeDpiStages(block, cfg.dpiStages, cfg.dpiColors, cfg.activeStage, cfg.stageCount)
                    }
                    DeviceFeature.MOUSE_POLLING_RATE -> {
                        val hz = value as? Int ?: return@withConfigSession FeatureApplyOutcome.Failed("Invalid polling rate")
                        V9ProPlusProfile.writePollingRate(block, hz)
                    }
                    DeviceFeature.MOUSE_PERFORMANCE -> {
                        val cfg = value as? MousePerformanceConfig
                            ?: return@withConfigSession FeatureApplyOutcome.Failed("Invalid performance config")
                        V9ProPlusProfile.writePerformance(
                            block,
                            liftOffMm = cfg.liftOffMm,
                            motionSync = cfg.motionSync,
                            angleSnapping = cfg.angleSnapping,
                            rippleControl = cfg.rippleControl,
                            clickDebounceMs = cfg.clickDebounceMs,
                            sleepSeconds = cfg.sleepSeconds
                        )
                    }
                    else -> return@withConfigSession FeatureApplyOutcome.Unsupported
                }

                val ok = writeMemory(transport, isDongle, profAddr, block)
                if (ok) FeatureApplyOutcome.Confirmed else FeatureApplyOutcome.Failed("cmd_06 write failed")
            }
        } catch (e: Exception) {
            FeatureApplyOutcome.Failed(e.message ?: "V9 apply error")
        }
    }

    override fun dumpOnboardConfig(transport: UsbHostManager, linkRole: LinkRole): OnboardConfigSnapshot {
        val connected = transport.connectionState.value as? UsbConnectionState.Connected
        val rawBlocks = linkedMapOf<String, ByteArray>()
        val parsedJson = linkedMapOf<String, Any?>()
        val notes = mutableListOf<String>()

        try {
            withConfigSession(transport, linkRole) { isDongle ->
                val status = readStatusCmd03(transport, isDongle)
                val profBytes = readMemory(transport, isDongle, 0x0000, 1)
                val profIdx = (profBytes?.get(0)?.toInt()?.and(0xFF) ?: 0).coerceIn(0, 3)
                val cfg = readMemory(transport, isDongle, profIdx * V9ProPlusProfile.PROFILE_STRIDE, V9ProPlusProfile.PROFILE_BLOCK_LEN)
                if (cfg != null) {
                    rawBlocks["profileBlock_75B"] = cfg
                    val parsed = V9ProPlusProfile.parseProfileBlock(cfg, linkRole)
                    parsedJson["profileIndex"] = parsed.profileIndex
                    parsedJson["pollingRateHz"] = parsed.pollingRateHz
                    parsedJson["activeDpiStage"] = parsed.activeDpiStage
                    parsedJson["dpiStages"] = parsed.dpiStages
                    parsedJson["liftOffMm"] = parsed.liftOffMm
                    parsedJson["clickDebounceMs"] = parsed.clickDebounceMs
                    parsedJson["sleepSeconds"] = parsed.sleepSeconds
                    parsedJson["motionSync"] = parsed.motionSync
                    parsedJson["angleSnapping"] = parsed.angleSnapping
                    parsedJson["rippleControl"] = parsed.rippleControl
                    notes.add("Đã dump khối cấu hình 75-byte tại profile #$profIdx.")
                }
                val btnCount = status?.buttonCount ?: 6
                val buttons = readActiveButtons(transport, isDongle, btnCount)
                if (buttons != null) {
                    rawBlocks["buttonsBlock"] = buttons
                    parsedJson["buttonAssignments"] = V9ProPlusProfile.decodeButtonAssignments(buttons)
                }
                status?.batteryPercent?.let { parsedJson["batteryPercent"] = it }
            }
        } catch (e: Exception) {
            notes.add("Dump thất bại: ${e.message}")
        }

        return OnboardConfigSnapshot(
            modelId = profile.id,
            protocolName = profile.protocolName,
            timestampIso = isoFormat.format(Date()),
            vendorIdHex = connected?.device?.vidHex ?: "0x320F",
            productIdHex = connected?.device?.pidHex ?: "0x22B7",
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
        val cfg = snapshot.rawBlocks["profileBlock_75B"]
        val buttons = snapshot.rawBlocks["buttonsBlock"]
        if (cfg == null && buttons == null) return false

        return try {
            withConfigSession(transport, linkRole) { isDongle ->
                val profBytes = readMemory(transport, isDongle, 0x0000, 1)
                val profIdx = (profBytes?.get(0)?.toInt()?.and(0xFF) ?: 0).coerceIn(0, 3)
                var ok = true
                if (cfg != null && cfg.size >= V9ProPlusProfile.PROFILE_BLOCK_LEN) {
                    ok = ok && writeMemory(
                        transport,
                        isDongle,
                        profIdx * V9ProPlusProfile.PROFILE_STRIDE,
                        cfg.copyOf(V9ProPlusProfile.PROFILE_BLOCK_LEN)
                    )
                }
                if (buttons != null && buttons.isNotEmpty()) {
                    ok = ok && writeProfileButtons(transport, isDongle, profIdx, buttons)
                }
                ok
            }
        } catch (e: Exception) {
            transport.log(LogLevel.ERROR, "V9ProPlusDriver.writeConfig: ${e.message}")
            false
        }
    }

    override fun restoreDefaults(
        transport: UsbHostManager,
        linkRole: LinkRole,
        fullFactory: Boolean
    ): Boolean {
        return try {
            withConfigSession(transport, linkRole) { isDongle ->
                val tx = V9ProPlusProfile.buildPacket(
                    opcode = V9ProPlusProfile.Op.RESET,
                    p1 = if (fullFactory) 1 else 0
                )
                transact(transport, tx, isDongle) != null
            }
        } catch (e: Exception) {
            transport.log(LogLevel.ERROR, "V9ProPlusDriver.restoreDefaults: ${e.message}")
            false
        }
    }

    override fun parsePacket(packet: ByteArray, isRx: Boolean): PacketParseResult {
        if (packet.size >= V9ProPlusProfile.PACKET_SIZE && packet[0] == V9ProPlusProfile.REPORT_ID) {
            val op = packet[3].toInt() and 0xFF
            val p1 = packet[4].toInt() and 0xFF
            val p2 = packet[5].toInt() and 0xFF
            val p3 = packet[6].toInt() and 0xFF
            val chkOk = V9ProPlusProfile.verifyChecksum(packet)
            return PacketParseResult(
                summary = "V9 Acrox64 ${if (isRx) "RX" else "TX"} op=${V9ProPlusProfile.Op.nameOf(op)}",
                fields = linkedMapOf(
                    "reportId" to "0x04",
                    "op" to "0x%02X (%s)".format(op, V9ProPlusProfile.Op.nameOf(op)),
                    "p1_len" to "0x%02X ($p1)".format(p1),
                    "addr" to "0x%02X%02X".format(p3, p2),
                    "checksum" to if (chkOk) "OK" else "MISMATCH"
                )
            )
        }
        return PacketParseResult(
            summary = "V9 Raw ${if (isRx) "RX" else "TX"} (${packet.size}B)",
            fields = mapOf("hex" to UsbHostManager.toHexString(packet.copyOf(packet.size.coerceAtMost(16))))
        )
    }

    override fun getPresetActions(): List<DriverPresetAction> = listOf(
        DriverPresetAction(
            id = "v9_ping_aa",
            title = "Ping Online (0xAA)",
            description = "Kiểm tra chuột V9 Pro+ đang thức và online (64B Interrupt OUT/IN)",
            transferMode = TransferMode.INTERRUPT_OUT_IN,
            reportId = 0x04,
            sampleHex = UsbHostManager.toHexString(V9ProPlusProfile.buildPacket(V9ProPlusProfile.Op.PING))
        ),
        DriverPresetAction(
            id = "v9_info_03",
            title = "Đọc Device Info & Pin (0x03)",
            description = "Đọc số nút, % pin (rx[15]) và mã sensor PAW3395/3950 (rx[17..18])",
            transferMode = TransferMode.INTERRUPT_OUT_IN,
            reportId = 0x04,
            sampleHex = UsbHostManager.toHexString(V9ProPlusProfile.buildPacket(V9ProPlusProfile.Op.DEVICE_INFO))
        )
    )
}
