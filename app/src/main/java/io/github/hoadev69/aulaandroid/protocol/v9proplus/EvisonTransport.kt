package io.github.hoadev69.aulaandroid.protocol.v9proplus

import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.Op
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusProfile.REPORT_ID
import io.github.hoadev69.aulaandroid.usb.UsbConnectionState
import io.github.hoadev69.aulaandroid.usb.UsbHostManager

sealed class EvisonResult<out T> {
    data class Success<T>(val value: T) : EvisonResult<T>()
    data object NotConnected : EvisonResult<Nothing>()
    data class Failed(val reason: String) : EvisonResult<Nothing>()
}

/** Abstraction over packet I/O so EvisonTransport can be unit-tested on JVM without Android USB. */
interface EvisonPacketIo {
    val isConnected: Boolean
    fun exchange(frameWithReportId: ByteArray, reportId: Int, timeoutMs: Int): ByteArray?
}

class UsbHostManagerEvisonIo(
    private val usbHostManager: UsbHostManager
) : EvisonPacketIo {
    private enum class ControlMode { OUTPUT_WITH_ID, OUTPUT_NO_ID, FEATURE_WITH_ID }

    @Volatile
    private var lastWorkingMode: ControlMode? = null

    override val isConnected: Boolean
        get() = usbHostManager.connectionState.value is UsbConnectionState.Connected

    override fun exchange(frameWithReportId: ByteArray, reportId: Int, timeoutMs: Int): ByteArray? {
        val conn = usbHostManager.connectionState.value as? UsbConnectionState.Connected ?: return null
        if (conn.hasOutEndpoint) {
            return usbHostManager.transferInterrupt(
                outData = frameWithReportId,
                timeoutMs = timeoutMs,
                readResponse = true,
                reportIdFallback = reportId,
                quiet = false
            )
        }

        val noId = if (frameWithReportId.size > 1 && (frameWithReportId[0].toInt() and 0xFF) == reportId) {
            frameWithReportId.copyOfRange(1, frameWithReportId.size)
        } else {
            frameWithReportId
        }
        val order = lastWorkingMode?.let { listOf(it) + ControlMode.entries.filter { m -> m != it } }
            ?: ControlMode.entries

        for (mode in order) {
            val probeTimeout = if (lastWorkingMode == null) timeoutMs.coerceAtMost(350) else timeoutMs
            val rx = when (mode) {
                ControlMode.OUTPUT_WITH_ID -> usbHostManager.transferInterrupt(
                    outData = frameWithReportId,
                    timeoutMs = probeTimeout,
                    readResponse = true,
                    reportIdFallback = reportId,
                    quiet = false
                )
                ControlMode.OUTPUT_NO_ID -> {
                    val sent = usbHostManager.sendOutputReportControl(reportId, noId, probeTimeout, quiet = false)
                    if (sent >= 0) usbHostManager.readInterruptIn(probeTimeout, quiet = false) else null
                }
                ControlMode.FEATURE_WITH_ID -> {
                    val sent = usbHostManager.sendFeatureReport(
                        reportId = reportId,
                        payload = noId,
                        prependReportIdWhenNonZero = true,
                        timeoutMs = probeTimeout,
                        quiet = false
                    )
                    if (sent >= 0) {
                        usbHostManager.readInterruptIn(probeTimeout, quiet = false)
                            ?: usbHostManager.receiveFeatureReport(reportId, 64, probeTimeout, quiet = false)
                    } else null
                }
            }
            if (rx != null) {
                lastWorkingMode = mode
                return rx
            }
        }
        return null
    }
}

/**
 * Evison Report ID 4 session & chunk transport matching `info-KZTAsXUu.deobf.js` (`q0`).
 * Always uses the user-selected USB interface currently claimed in [UsbHostManager].
 */
class EvisonTransport(
    private val io: EvisonPacketIo,
    private val mode: EvisonLinkMode
) {
    constructor(usbHostManager: UsbHostManager, linkRole: LinkRole) : this(
        io = UsbHostManagerEvisonIo(usbHostManager),
        mode = if (linkRole == LinkRole.DONGLE) EvisonLinkMode.WIRELESS_24G else EvisonLinkMode.WIRED
    )

    fun communicate(
        cmd: Int,
        retries: Int = DEFAULT_RETRIES,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS
    ): EvisonResult<ByteArray> {
        if (!io.isConnected) return EvisonResult.NotConnected
        val tx = EvisonPacketCodec.withReportId(
            EvisonPacketCodec.encodeSessionCommand(cmd, mode, bufferSize = V9ProPlusProfile.WIRED_PACKET_SIZE),
            REPORT_ID
        )
        var lastErr = "No response for cmd=0x%02X".format(cmd and 0xFF)
        for (attempt in 1..retries.coerceAtLeast(1)) {
            if (!io.isConnected) return EvisonResult.NotConnected
            val rx = io.exchange(tx, REPORT_ID, timeoutMs)
            if (rx != null) {
                val frame = normalizeRxFrame(rx, mode)
                if (frame != null) return EvisonResult.Success(frame)
                lastErr = "Invalid RX frame length (${rx.size}B) for cmd=0x%02X".format(cmd and 0xFF)
            }
        }
        return EvisonResult.Failed(lastErr)
    }

    fun transferRead(
        cmd: Int,
        totalLen: Int,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS
    ): EvisonResult<ByteArray> {
        if (!io.isConnected) return EvisonResult.NotConnected
        val startRes = communicate(Op.SESSION_START, retries = DEFAULT_RETRIES, timeoutMs = timeoutMs)
        if (startRes !is EvisonResult.Success) {
            return when (startRes) {
                is EvisonResult.NotConnected -> EvisonResult.NotConnected
                is EvisonResult.Failed -> EvisonResult.Failed("SESSION_START failed: ${startRes.reason}")
                is EvisonResult.Success -> error("unreachable")
            }
        }
        try {
            val frames = EvisonPacketCodec.encodeChunkFrames(cmd, totalLen, payload = null, mode = mode)
            val chunks = ArrayList<ByteArray>(frames.size)
            for (frame in frames) {
                if (!io.isConnected) return EvisonResult.NotConnected
                val rx = io.exchange(EvisonPacketCodec.withReportId(frame, REPORT_ID), REPORT_ID, timeoutMs)
                    ?: return EvisonResult.Failed("Timeout reading chunk for cmd=0x%02X".format(cmd and 0xFF))
                val rxFrame = normalizeRxFrame(rx, mode)
                    ?: return EvisonResult.Failed("Malformed RX chunk (${rx.size}B) for cmd=0x%02X".format(cmd and 0xFF))
                val decoded = EvisonPacketCodec.decodeChunkResponse(REPORT_ID, rxFrame, mode)
                    ?: return EvisonResult.Failed("Invalid chunk header/len for cmd=0x%02X".format(cmd and 0xFF))
                chunks.add(decoded)
            }
            val merged = EvisonPacketCodec.reassembleChunks(chunks, totalLen)
                ?: return EvisonResult.Failed("Reassembly mismatch for cmd=0x%02X (expected ${totalLen}B)".format(cmd and 0xFF))
            return EvisonResult.Success(merged)
        } finally {
            if (io.isConnected) {
                communicate(Op.SESSION_END, retries = 1, timeoutMs = 500)
            }
        }
    }

    fun transferWrite(
        cmd: Int,
        payload: ByteArray,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS
    ): EvisonResult<Unit> {
        if (!io.isConnected) return EvisonResult.NotConnected
        val startRes = communicate(Op.SESSION_START, retries = DEFAULT_RETRIES, timeoutMs = timeoutMs)
        if (startRes !is EvisonResult.Success) {
            return when (startRes) {
                is EvisonResult.NotConnected -> EvisonResult.NotConnected
                is EvisonResult.Failed -> EvisonResult.Failed("SESSION_START failed: ${startRes.reason}")
                is EvisonResult.Success -> error("unreachable")
            }
        }
        try {
            val frames = EvisonPacketCodec.encodeChunkFrames(cmd, payload.size, payload = payload, mode = mode)
            for (frame in frames) {
                if (!io.isConnected) return EvisonResult.NotConnected
                val rx = io.exchange(EvisonPacketCodec.withReportId(frame, REPORT_ID), REPORT_ID, timeoutMs)
                    ?: return EvisonResult.Failed("Timeout writing chunk for cmd=0x%02X".format(cmd and 0xFF))
                if (normalizeRxFrame(rx, mode) == null) {
                    return EvisonResult.Failed("Malformed write ACK (${rx.size}B) for cmd=0x%02X".format(cmd and 0xFF))
                }
            }
            return EvisonResult.Success(Unit)
        } finally {
            if (io.isConnected) {
                communicate(Op.SESSION_END, retries = 1, timeoutMs = 500)
            }
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 2000
        const val DEFAULT_RETRIES = 3

        /**
         * Android Interrupt IN may include Report ID `0x04` at byte 0 (64B/32B) or omit it (63B/31B).
         * Normalizes both to the `mode.packetSize` frame expected by [EvisonPacketCodec].
         */
        fun normalizeRxFrame(raw: ByteArray, mode: EvisonLinkMode): ByteArray? = when {
            raw.size >= mode.packetSize + 1 && (raw[0].toInt() and 0xFF) == REPORT_ID ->
                raw.copyOfRange(1, mode.packetSize + 1)
            raw.size >= mode.packetSize ->
                raw.copyOfRange(0, mode.packetSize)
            else -> null
        }
    }
}
