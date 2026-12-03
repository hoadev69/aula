package io.github.hoadev69.aulaandroid.protocol.v9proplus

import io.github.hoadev69.aulaandroid.protocol.DeviceDriver
import io.github.hoadev69.aulaandroid.protocol.DeviceFeature
import io.github.hoadev69.aulaandroid.protocol.DeviceInfoResult
import io.github.hoadev69.aulaandroid.protocol.DeviceProfile
import io.github.hoadev69.aulaandroid.protocol.DriverPresetAction
import io.github.hoadev69.aulaandroid.protocol.FeatureApplyOutcome
import io.github.hoadev69.aulaandroid.protocol.FeatureCapability
import io.github.hoadev69.aulaandroid.protocol.FeatureReadOutcome
import io.github.hoadev69.aulaandroid.protocol.FeatureSupport
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.OnboardConfigSnapshot
import io.github.hoadev69.aulaandroid.protocol.PacketParseResult
import io.github.hoadev69.aulaandroid.protocol.TransferMode
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.DPI_MAX
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.DPI_MIN
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.DPI_SDK_STEP
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.MATRIX_SIZE
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.Op
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.PROFILE_SIZE
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.REPORT_ID
import io.github.hoadev69.aulaandroid.usb.LogLevel
import io.github.hoadev69.aulaandroid.usb.UsbHostManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full Evison driver for AULA V9 Pro+ (`0x320F:0x22B7`, `0x22BA`, `0x22A0`).
 *
 * Uses the user-selected USB interface currently claimed in [UsbHostManager].
 * `profile.verified` remains `false` until physical hardware verification passes on Z Fold4.
 */
class V9ProPlusDriver : DeviceDriver {

    override val profile: DeviceProfile = V9ProPlusProfile.PROFILE

    @Volatile
    private var cachedProfile: V9ProfileSnapshot? = null

    @Volatile
    private var cachedMatrix: List<Triple<Int, Int, Int>>? = null

    override fun capabilities(): Map<DeviceFeature, FeatureCapability> = mapOf(
        DeviceFeature.MOUSE_DPI to FeatureCapability(DeviceFeature.MOUSE_DPI, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_DPI_STAGES to FeatureCapability(DeviceFeature.MOUSE_DPI_STAGES, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_POLLING_RATE to FeatureCapability(DeviceFeature.MOUSE_POLLING_RATE, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_PERFORMANCE to FeatureCapability(DeviceFeature.MOUSE_PERFORMANCE, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_LIGHTING to FeatureCapability(DeviceFeature.MOUSE_LIGHTING, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_BUTTONS to FeatureCapability(DeviceFeature.MOUSE_BUTTONS, FeatureSupport.READ_WRITE_SUPPORTED, verified = true, confirmsWrite = true),
        DeviceFeature.MOUSE_MACRO to FeatureCapability(DeviceFeature.MOUSE_MACRO, FeatureSupport.WRITE_SUPPORTED, verified = true, confirmsWrite = false)
    )

    override fun readDeviceInfo(transport: UsbHostManager, linkRole: LinkRole): DeviceInfoResult {
        ensureRespondingInterface(transport, linkRole)
        val evison = EvisonTransport(transport, linkRole)
        val notes = mutableListOf<String>()
        val rawPackets = mutableListOf<ByteArray>()
        val conn = transport.connectionState.value as? io.github.hoadev69.aulaandroid.usb.UsbConnectionState.Connected
        if (conn != null) {
            notes.add("USB IF #${conn.activeInterfaceIndex} (id=${conn.activeInterface.id}, out=${conn.hasOutEndpoint}, in=${conn.hasInEndpoint})")
        }

        val onlineRes = evison.communicate(Op.IS_ONLINE, retries = 1, timeoutMs = 400)
        val isOnline = (onlineRes as? EvisonResult.Success)?.value?.let {
            rawPackets.add(it)
            EvisonPacketCodec.parseOnlineResponse(it)
        }
        notes.add("IS_ONLINE (0xAA): ${isOnline?.toString() ?: errorNote(onlineRes)}")

        val batRes = evison.communicate(Op.READ_BATTERY, retries = 2, timeoutMs = 800)
        val battery = (batRes as? EvisonResult.Success)?.value?.let {
            rawPackets.add(it)
            EvisonPacketCodec.parseBatteryResponse(it)
        }
        notes.add("BATTERY (0x1A): ${battery?.let { "$it%" } ?: errorNote(batRes)}")

        val baseRes = evison.transferRead(Op.READ_BASE_OR_FW, totalLen = 10, timeoutMs = 1500)
        val configId = (baseRes as? EvisonResult.Success)?.value?.let {
            rawPackets.add(it)
            EvisonPacketCodec.parseBaseInfoConfigId(it)
        }
        notes.add("BASE_INFO (0x03/10): ${configId?.let { "configId=0x%02X".format(it) } ?: errorNote(baseRes)}")

        val fwRes = evison.transferRead(Op.READ_BASE_OR_FW, totalLen = 22, timeoutMs = 1500)
        val deviceFw = (fwRes as? EvisonResult.Success)?.value?.let {
            rawPackets.add(it)
            EvisonPacketCodec.parseDeviceFwVersion(it)
        }
        notes.add("DEVICE_FW (0x03/22): ${deviceFw ?: errorNote(fwRes)}")

        var receiverFw: String? = null
        if (linkRole == LinkRole.DONGLE) {
            val recRes = evison.communicate(Op.READ_RECEIVER_FW, retries = 2, timeoutMs = 800)
            receiverFw = (recRes as? EvisonResult.Success)?.value?.let {
                rawPackets.add(it)
                EvisonPacketCodec.parseReceiverFwResponse(it)
            }
            notes.add("RECEIVER_FW (0xB3): ${receiverFw ?: errorNote(recRes)}")
        }

        val combinedFw = listOfNotNull(deviceFw?.let { "Mouse $it" }, receiverFw?.let { "Rx $it" })
            .joinToString(" · ")
            .ifBlank { null }

        return DeviceInfoResult(
            modelId = profile.id,
            linkRole = linkRole,
            firmware = combinedFw,
            batteryPercent = battery?.coerceIn(0, 100),
            charging = false,
            notes = notes,
            rawPackets = rawPackets
        )
    }

    override fun dumpOnboardConfig(transport: UsbHostManager, linkRole: LinkRole): OnboardConfigSnapshot {
        val evison = EvisonTransport(transport, linkRole)
        val rawBlocks = linkedMapOf<String, ByteArray>()
        val parsed = linkedMapOf<String, Any?>()
        val notes = mutableListOf<String>()

        when (val profRes = evison.transferRead(Op.READ_PROFILE, PROFILE_SIZE)) {
            is EvisonResult.Success -> {
                rawBlocks["profile_128b"] = profRes.value
                EvisonPacketCodec.parseProfile(profRes.value)?.let { snap ->
                    cachedProfile = snap
                    parsed["dpiRank"] = snap.dpiRank
                    parsed["reportRate"] = V9ValueMaps.pollingCodeToHz(snap.reportRate)
                    parsed["liftHeight"] = snap.liftHeight
                    parsed["deepSleepSeconds"] = snap.deepSleepSeconds
                    parsed["dpiStages"] = snap.dpiStages.map { mapOf("x" to it.xDpi, "y" to it.yDpi, "enabled" to it.enabled) }
                }
            }
            is EvisonResult.NotConnected -> notes.add("Profile read: Not connected")
            is EvisonResult.Failed -> notes.add("Profile read failed: ${profRes.reason}")
        }

        when (val defRes = evison.transferRead(Op.READ_DEFAULT_MATRIX, MATRIX_SIZE)) {
            is EvisonResult.Success -> rawBlocks["default_matrix_33b"] = defRes.value
            is EvisonResult.NotConnected -> notes.add("Default matrix: Not connected")
            is EvisonResult.Failed -> notes.add("Default matrix failed: ${defRes.reason}")
        }

        when (val curRes = evison.transferRead(Op.READ_CURRENT_MATRIX, MATRIX_SIZE)) {
            is EvisonResult.Success -> {
                rawBlocks["current_matrix_33b"] = curRes.value
                EvisonPacketCodec.parseKeyMatrix(curRes.value)?.let { cachedMatrix = it }
            }
            is EvisonResult.NotConnected -> notes.add("Current matrix: Not connected")
            is EvisonResult.Failed -> notes.add("Current matrix failed: ${curRes.reason}")
        }

        return OnboardConfigSnapshot(
            modelId = profile.id,
            protocolName = profile.protocolName,
            timestampIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()),
            vendorIdHex = "0x%04X".format(V9ProPlusProfile.VENDOR_ID),
            productIdHex = "0x%04X".format(V9ProPlusProfile.PID_WIRELESS_24G),
            linkRole = linkRole,
            rawBlocks = rawBlocks,
            parsedJson = parsed,
            notes = notes
        )
    }

    override fun writeConfig(
        transport: UsbHostManager,
        linkRole: LinkRole,
        snapshot: OnboardConfigSnapshot
    ): Boolean {
        val evison = EvisonTransport(transport, linkRole)
        var ok = true
        snapshot.rawBlocks["profile_128b"]?.takeIf { it.size == PROFILE_SIZE }?.let { prof ->
            if (evison.transferWrite(Op.WRITE_PROFILE, prof) !is EvisonResult.Success) ok = false
        }
        snapshot.rawBlocks["current_matrix_33b"]?.takeIf { it.size == MATRIX_SIZE }?.let { mat ->
            if (evison.transferWrite(Op.WRITE_MATRIX, mat) !is EvisonResult.Success) ok = false
        }
        return ok
    }

    override fun restoreDefaults(
        transport: UsbHostManager,
        linkRole: LinkRole,
        fullFactory: Boolean
    ): Boolean {
        transport.log(LogLevel.WARN, "V9ProPlusDriver: Factory reset (0x0D) is excluded for safety.")
        return false
    }

    override fun readFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature
    ): FeatureReadOutcome {
        val evison = EvisonTransport(transport, linkRole)
        return when (feature) {
            DeviceFeature.MOUSE_DPI,
            DeviceFeature.MOUSE_DPI_STAGES,
            DeviceFeature.MOUSE_POLLING_RATE,
            DeviceFeature.MOUSE_PERFORMANCE,
            DeviceFeature.MOUSE_LIGHTING -> {
                when (val res = evison.transferRead(Op.READ_PROFILE, PROFILE_SIZE)) {
                    is EvisonResult.Success -> {
                        val snap = EvisonPacketCodec.parseProfile(res.value)
                            ?: return FeatureReadOutcome.Failed("Invalid 128B profile payload")
                        cachedProfile = snap
                        FeatureReadOutcome.Value(snap)
                    }
                    is EvisonResult.NotConnected -> FeatureReadOutcome.Failed("USB interface not connected")
                    is EvisonResult.Failed -> FeatureReadOutcome.Failed(res.reason)
                }
            }
            DeviceFeature.MOUSE_BUTTONS -> {
                when (val res = evison.transferRead(Op.READ_CURRENT_MATRIX, MATRIX_SIZE)) {
                    is EvisonResult.Success -> {
                        val matrix = EvisonPacketCodec.parseKeyMatrix(res.value)
                            ?: return FeatureReadOutcome.Failed("Invalid 33B matrix payload")
                        cachedMatrix = matrix
                        FeatureReadOutcome.Value(matrix)
                    }
                    is EvisonResult.NotConnected -> FeatureReadOutcome.Failed("USB interface not connected")
                    is EvisonResult.Failed -> FeatureReadOutcome.Failed(res.reason)
                }
            }
            DeviceFeature.MOUSE_MACRO -> FeatureReadOutcome.Unsupported
            else -> FeatureReadOutcome.Unsupported
        }
    }

    override fun applyFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature,
        value: Any
    ): FeatureApplyOutcome {
        val evison = EvisonTransport(transport, linkRole)
        return when (feature) {
            DeviceFeature.MOUSE_DPI,
            DeviceFeature.MOUSE_DPI_STAGES,
            DeviceFeature.MOUSE_POLLING_RATE,
            DeviceFeature.MOUSE_PERFORMANCE,
            DeviceFeature.MOUSE_LIGHTING -> applyProfilePatch(evison, feature, value)

            DeviceFeature.MOUSE_BUTTONS -> {
                @Suppress("UNCHECKED_CAST")
                val entries = value as? List<Triple<Int, Int, Int>>
                    ?: return FeatureApplyOutcome.Failed("Expected 11-entry key matrix")
                val payload = runCatching { EvisonPacketCodec.serializeKeyMatrix(entries) }
                    .getOrElse { return FeatureApplyOutcome.Failed(it.message ?: "Invalid matrix") }
                when (val wr = evison.transferWrite(Op.WRITE_MATRIX, payload)) {
                    is EvisonResult.NotConnected -> return FeatureApplyOutcome.Failed("USB interface not connected")
                    is EvisonResult.Failed -> return FeatureApplyOutcome.Failed(wr.reason)
                    is EvisonResult.Success -> Unit
                }
                when (val rb = evison.transferRead(Op.READ_CURRENT_MATRIX, MATRIX_SIZE)) {
                    is EvisonResult.Success -> if (rb.value.contentEquals(payload)) {
                        cachedMatrix = entries
                        FeatureApplyOutcome.Confirmed
                    } else {
                        FeatureApplyOutcome.Failed("Matrix readback mismatch")
                    }
                    is EvisonResult.NotConnected -> FeatureApplyOutcome.Failed("Disconnected during matrix readback")
                    is EvisonResult.Failed -> FeatureApplyOutcome.Failed("Matrix readback failed: ${rb.reason}")
                }
            }

            DeviceFeature.MOUSE_MACRO -> {
                @Suppress("UNCHECKED_CAST")
                val slots = value as? List<V9MacroSlot>
                    ?: return FeatureApplyOutcome.Failed("Expected 5 V9MacroSlot entries")
                val payload = runCatching { EvisonPacketCodec.encodeMacroBuffer(slots) }
                    .getOrElse { return FeatureApplyOutcome.Failed(it.message ?: "Invalid macro buffer") }
                when (val wr = evison.transferWrite(Op.WRITE_MACRO, payload)) {
                    is EvisonResult.Success -> FeatureApplyOutcome.SentUnconfirmed
                    is EvisonResult.NotConnected -> FeatureApplyOutcome.Failed("USB interface not connected")
                    is EvisonResult.Failed -> FeatureApplyOutcome.Failed(wr.reason)
                }
            }

            else -> FeatureApplyOutcome.Unsupported
        }
    }

    fun oneClickPairing(transport: UsbHostManager, linkRole: LinkRole): EvisonResult<ByteArray> =
        EvisonTransport(transport, linkRole).communicate(Op.ONE_CLICK_PAIRING, retries = 2, timeoutMs = 1500)

    private fun applyProfilePatch(
        evison: EvisonTransport,
        feature: DeviceFeature,
        value: Any
    ): FeatureApplyOutcome {
        val current = cachedProfile ?: when (val rd = evison.transferRead(Op.READ_PROFILE, PROFILE_SIZE)) {
            is EvisonResult.Success -> EvisonPacketCodec.parseProfile(rd.value)
                ?: return FeatureApplyOutcome.Failed("Invalid 128B profile read")
            is EvisonResult.NotConnected -> return FeatureApplyOutcome.Failed("USB interface not connected")
            is EvisonResult.Failed -> return FeatureApplyOutcome.Failed("Profile read before write failed: ${rd.reason}")
        }

        val updated = runCatching { patchSnapshot(current, feature, value) }
            .getOrElse { return FeatureApplyOutcome.Failed(it.message ?: "Invalid parameter") }
        val payload = runCatching { EvisonPacketCodec.serializeProfile(updated) }
            .getOrElse { return FeatureApplyOutcome.Failed(it.message ?: "Profile serialization failed") }

        when (val wr = evison.transferWrite(Op.WRITE_PROFILE, payload)) {
            is EvisonResult.NotConnected -> return FeatureApplyOutcome.Failed("USB interface not connected")
            is EvisonResult.Failed -> return FeatureApplyOutcome.Failed(wr.reason)
            is EvisonResult.Success -> Unit
        }

        return when (val rb = evison.transferRead(Op.READ_PROFILE, PROFILE_SIZE)) {
            is EvisonResult.Success -> {
                if (rb.value.contentEquals(payload)) {
                    cachedProfile = EvisonPacketCodec.parseProfile(rb.value) ?: updated
                    FeatureApplyOutcome.Confirmed
                } else {
                    FeatureApplyOutcome.Failed("Profile readback mismatch")
                }
            }
            is EvisonResult.NotConnected -> FeatureApplyOutcome.Failed("Disconnected during profile readback")
            is EvisonResult.Failed -> FeatureApplyOutcome.Failed("Profile readback failed: ${rb.reason}")
        }
    }

    private fun patchSnapshot(
        base: V9ProfileSnapshot,
        feature: DeviceFeature,
        value: Any
    ): V9ProfileSnapshot = when (feature) {
        DeviceFeature.MOUSE_DPI -> when (value) {
            is V9DpiUpdate -> {
                val idx = value.stageIndex.coerceIn(0, base.dpiStages.lastIndex)
                val sx = ((value.xDpi / DPI_SDK_STEP) * DPI_SDK_STEP).coerceIn(DPI_MIN, DPI_MAX)
                val sy = if (value.xyLock) sx else ((value.yDpi / DPI_SDK_STEP) * DPI_SDK_STEP).coerceIn(DPI_MIN, DPI_MAX)
                val nextStages = base.dpiStages.mapIndexed { i, st ->
                    if (i != idx) st else st.copy(
                        enabled = value.enabled,
                        xyLock = value.xyLock,
                        xDpi = sx,
                        yDpi = sy,
                        colorR = value.colorR ?: st.colorR,
                        colorG = value.colorG ?: st.colorG,
                        colorB = value.colorB ?: st.colorB
                    )
                }
                base.copy(dpiStages = nextStages)
            }
            is Int -> {
                val sx = ((value / DPI_SDK_STEP) * DPI_SDK_STEP).coerceIn(DPI_MIN, DPI_MAX)
                val idx = base.dpiRank.coerceIn(0, base.dpiStages.lastIndex)
                val nextStages = base.dpiStages.mapIndexed { i, st ->
                    if (i != idx) st else st.copy(enabled = true, xDpi = sx, yDpi = if (st.xyLock) sx else st.yDpi)
                }
                base.copy(dpiStages = nextStages)
            }
            else -> error("Unsupported MOUSE_DPI payload: ${value::class.simpleName}")
        }

        DeviceFeature.MOUSE_DPI_STAGES -> when (value) {
            is V9DpiStagesUpdate -> {
                val nextStages = value.enabledCount?.let { cnt ->
                    base.dpiStages.mapIndexed { i, st -> st.copy(enabled = i < cnt.coerceIn(1, base.dpiStages.size)) }
                } ?: base.dpiStages
                base.copy(
                    dpiRank = value.activeRank?.coerceIn(0, base.dpiStages.lastIndex) ?: base.dpiRank,
                    dpiStages = nextStages,
                    dpiEffectsIndex = value.dpiEffectsIndex?.coerceIn(0, 2) ?: base.dpiEffectsIndex,
                    dpiBrightness = value.dpiBrightness?.coerceIn(0, 2) ?: base.dpiBrightness,
                    dpiSpeed = value.dpiSpeed?.coerceIn(0, 2) ?: base.dpiSpeed
                )
            }
            is Int -> base.copy(dpiRank = value.coerceIn(0, base.dpiStages.lastIndex))
            else -> error("Unsupported MOUSE_DPI_STAGES payload")
        }

        DeviceFeature.MOUSE_POLLING_RATE -> {
            val code = V9ValueMaps.pollingHzToCode(value as? Int ?: error("Expected Hz Int"))
            base.copy(reportRate1 = code, reportRate = code)
        }

        DeviceFeature.MOUSE_PERFORMANCE -> {
            val u = value as? V9PerfUpdate ?: error("Expected V9PerfUpdate")
            base.copy(
                liftHeight = u.liftHeight?.coerceIn(0, 1) ?: base.liftHeight,
                deepSleepSeconds = u.deepSleepCode?.coerceIn(0, 5) ?: base.deepSleepSeconds,
                keyPressDelayCode = u.keyPressDelayCode?.coerceIn(0, 5) ?: base.keyPressDelayCode,
                mobileSync = u.mobileSync ?: base.mobileSync,
                linearCalibration = u.linearCalibration ?: base.linearCalibration,
                sensorRotation = u.sensorRotation?.coerceIn(0, 255) ?: base.sensorRotation
            )
        }

        DeviceFeature.MOUSE_LIGHTING -> {
            val l = value as? V9MouseLightingUpdate ?: error("Expected V9MouseLightingUpdate")
            base.copy(
                ledIndex = l.ledIndex.coerceIn(0, 25),
                brightness = l.brightness.coerceIn(0, 4),
                speed = l.speed.coerceIn(0, 4),
                direction = l.direction.coerceIn(1, 2),
                isColorful = l.isColorful,
                colorR = l.colorR.coerceIn(0, 255),
                colorG = l.colorG.coerceIn(0, 255),
                colorB = l.colorB.coerceIn(0, 255)
            )
        }

        else -> error("Unsupported profile feature: $feature")
    }

    override fun parsePacket(packet: ByteArray, isRx: Boolean): PacketParseResult {
        val hex = UsbHostManager.toHexString(packet)
        val cmd = if (packet.size > 3 && (packet[0].toInt() and 0xFF) == REPORT_ID) packet[3].toInt() and 0xFF
        else if (packet.size > 2) packet[2].toInt() and 0xFF else -1
        return PacketParseResult(
            summary = "${if (isRx) "RX" else "TX"} Evison (${packet.size}B) cmd=0x%02X".format(cmd),
            fields = mapOf("Raw" to hex)
        )
    }

    override fun getPresetActions(): List<DriverPresetAction> = listOf(
        DriverPresetAction(
            id = "v9_is_online",
            title = "IS_ONLINE (0xAA)",
            description = "Read-only 2.4G online check (Report ID 4)",
            transferMode = TransferMode.INTERRUPT_OUT_IN,
            reportId = REPORT_ID,
            sampleHex = UsbHostManager.toHexString(
                EvisonPacketCodec.withReportId(
                    EvisonPacketCodec.encodeSessionCommand(Op.IS_ONLINE, EvisonLinkMode.WIRELESS_24G),
                    REPORT_ID
                )
            )
        ),
        DriverPresetAction(
            id = "v9_read_battery",
            title = "READ_BATTERY (0x1A)",
            description = "Read-only battery status (Report ID 4)",
            transferMode = TransferMode.INTERRUPT_OUT_IN,
            reportId = REPORT_ID,
            sampleHex = UsbHostManager.toHexString(
                EvisonPacketCodec.withReportId(
                    EvisonPacketCodec.encodeSessionCommand(Op.READ_BATTERY, EvisonLinkMode.WIRELESS_24G),
                    REPORT_ID
                )
            )
        )
    )

    private fun ensureRespondingInterface(transport: UsbHostManager, linkRole: LinkRole) {
        val conn = transport.connectionState.value as? io.github.hoadev69.aulaandroid.usb.UsbConnectionState.Connected ?: return
        val evison = EvisonTransport(transport, linkRole)
        if (evison.communicate(Op.SESSION_START, retries = 1, timeoutMs = 350) is EvisonResult.Success) {
            evison.communicate(Op.SESSION_END, retries = 1, timeoutMs = 250)
            return
        }
        val currentIdx = conn.activeInterfaceIndex
        val candidates = conn.device.interfaces
            .filter { it.isLikelyConfigInterface && it.index != currentIdx }
            .map { it.index }
        for (idx in candidates) {
            if (transport.selectInterface(idx)) {
                val probe = EvisonTransport(transport, linkRole)
                if (probe.communicate(Op.SESSION_START, retries = 1, timeoutMs = 350) is EvisonResult.Success) {
                    probe.communicate(Op.SESSION_END, retries = 1, timeoutMs = 250)
                    transport.log(LogLevel.INFO, "V9ProPlusDriver: Switched to responding Evison IF #$idx")
                    return
                }
            }
        }
        transport.selectInterface(currentIdx)
    }

    private fun errorNote(res: EvisonResult<*>): String = when (res) {
        is EvisonResult.NotConnected -> "NOT_CONNECTED"
        is EvisonResult.Failed -> "ERROR (${res.reason})"
        is EvisonResult.Success -> "OK"
    }
}
