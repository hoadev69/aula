package io.github.hoadev69.aulaandroid.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import io.github.hoadev69.aulaandroid.protocol.DeviceDriver
import io.github.hoadev69.aulaandroid.protocol.DeviceRegistry
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.TransferMode
import io.github.hoadev69.aulaandroid.protocol.UsbDeviceMatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UsbEndpointInfo(
    val address: Int,
    val direction: Int,
    val directionLabel: String,
    val type: Int,
    val typeLabel: String,
    val maxPacketSize: Int,
    val interval: Int
)

data class UsbInterfaceInfo(
    val index: Int,
    val id: Int,
    val alternateSetting: Int,
    val interfaceClass: Int,
    val classLabel: String,
    val interfaceSubclass: Int,
    val interfaceProtocol: Int,
    val name: String?,
    val endpoints: List<UsbEndpointInfo>,
    val isLikelyConfigInterface: Boolean
)

data class UsbDeviceSummary(
    val device: UsbDevice,
    val deviceName: String,
    val productName: String,
    val manufacturerName: String,
    val vendorId: Int,
    val productId: Int,
    val interfaces: List<UsbInterfaceInfo>,
    val matchedDriver: DeviceDriver?,
    val matchedUsbRule: UsbDeviceMatch?,
    val candidateDriver: DeviceDriver? = null,
    val candidateUsbRule: UsbDeviceMatch? = null
) {
    val vidHex: String get() = "0x%04X".format(vendorId)
    val pidHex: String get() = "0x%04X".format(productId)
    val linkRole: LinkRole get() = matchedUsbRule?.role ?: LinkRole.USB

    fun toDescriptorSnapshot(claimedInterfaceIndex: Int?): UsbDeviceDescriptorSnapshot = UsbDeviceDescriptorSnapshot(
        deviceId = device.deviceId,
        deviceName = deviceName,
        vidHex = vidHex,
        pidHex = pidHex,
        productName = productName,
        manufacturerName = manufacturerName,
        matchedDriverId = matchedDriver?.profile?.id,
        interfaces = interfaces.map { iface ->
            val isClaimed = claimedInterfaceIndex != null && iface.index == claimedInterfaceIndex
            UsbInterfaceSnapshot(
                index = iface.index,
                id = iface.id,
                alternateSetting = iface.alternateSetting,
                interfaceClass = iface.interfaceClass,
                interfaceSubclass = iface.interfaceSubclass,
                interfaceProtocol = iface.interfaceProtocol,
                classification = classifyUsbInterface(
                    interfaceClass = iface.interfaceClass,
                    interfaceSubclass = iface.interfaceSubclass,
                    interfaceProtocol = iface.interfaceProtocol
                ),
                isLikelyConfigInterface = iface.isLikelyConfigInterface,
                configSelectionStatus = interfaceConfigSelectionStatus(
                    isLikelyConfig = iface.isLikelyConfigInterface,
                    isClaimed = isClaimed
                ),
                endpoints = iface.endpoints.map { ep ->
                    UsbEndpointSnapshot(
                        address = ep.address,
                        addressHex = "0x%02X".format(ep.address),
                        direction = ep.directionLabel,
                        type = ep.typeLabel,
                        maxPacketSize = ep.maxPacketSize,
                        interval = ep.interval
                    )
                }
            )
        }
    )
}

sealed class UsbConnectionState {
    data object Disconnected : UsbConnectionState()
    data class AwaitingPermission(val device: UsbDeviceSummary) : UsbConnectionState()
    /** Permission denied or open/claim failed; never shown as connected. */
    data class Failed(val device: UsbDeviceSummary?, val reason: String) : UsbConnectionState()
    data class Connected(
        val device: UsbDeviceSummary,
        val activeInterfaceIndex: Int,
        val activeInterface: UsbInterfaceInfo,
        val hasOutEndpoint: Boolean,
        val hasInEndpoint: Boolean
    ) : UsbConnectionState()
}

enum class LogLevel {
    INFO,
    TX,
    RX,
    WARN,
    ERROR
}

data class ConsoleLogEntry(
    val timestamp: String,
    val level: LogLevel,
    val message: String
)

/**
 * Tầng giao tiếp phần cứng USB Host API (OTG) cho AulaDeviceStudio.
 *
 * Hỗ trợ:
 * - Quét tất cả thiết bị USB OTG đang cắm và khớp với [DeviceRegistry].
 * - Xin quyền `UsbManager.requestPermission` tương thích Android 12–14 (`FLAG_MUTABLE` + explicit package).
 * - Liệt kê toàn bộ `UsbInterface` & `UsbEndpoint` IN/OUT; ưu tiên claim interface theo rule của driver
 *   hoặc interface HID cấu hình, đồng thời cho phép người dùng chọn thủ công trên UI.
 * - Truyền/nhận dữ liệu qua `controlTransfer` (HID Feature Report 0x0300 / Output Report 0x0200)
 *   và `bulkTransfer` (Interrupt/Bulk OUT & IN).
 */
class UsbHostManager(private val context: Context) {

    companion object {
        private const val ACTION_USB_PERMISSION = "io.github.hoadev69.aulaandroid.USB_PERMISSION"

        private const val HID_REQ_GET_REPORT = 0x01
        private const val HID_REQ_SET_REPORT = 0x09
        private const val HID_REPORT_TYPE_OUTPUT = 0x0200
        private const val HID_REPORT_TYPE_FEATURE = 0x0300

        private const val REQ_TYPE_CLASS_INTERFACE_OUT =
            UsbConstants.USB_DIR_OUT or UsbConstants.USB_TYPE_CLASS or 0x01 // 0x21
        private const val REQ_TYPE_CLASS_INTERFACE_IN =
            UsbConstants.USB_DIR_IN or UsbConstants.USB_TYPE_CLASS or 0x01  // 0xA1

        private const val DEFAULT_TIMEOUT_MS = 1000
        private const val MAX_LOG_ENTRIES = 600

        fun toHexString(bytes: ByteArray, separator: String = " "): String =
            bytes.joinToString(separator) { "%02X".format(it.toInt() and 0xFF) }

        fun parseHexString(hexInput: String, padToSize: Int? = null): ByteArray {
            val cleaned = hexInput
                .replace("0x", "", ignoreCase = true)
                .replace("0X", "")
                .replace(Regex("[\\s,;:-]+"), "")
                .trim()
            require(cleaned.isNotEmpty()) { "Chuỗi Hex đang trống" }
            require(cleaned.length % 2 == 0) { "Độ dài Hex phải chẵn (hiện có ${cleaned.length} ký tự)" }
            require(cleaned.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                "Chuỗi chứa ký tự không phải Hex"
            }
            val raw = ByteArray(cleaned.length / 2) { i ->
                cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            if (padToSize == null) return raw
            require(raw.size <= padToSize) { "Vượt quá kích thước $padToSize byte (hiện có ${raw.size})" }
            return raw.copyOf(padToSize)
        }
    }

    private val usbManager: UsbManager =
        context.applicationContext.getSystemService(Context.USB_SERVICE) as UsbManager

    private val transferLock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private var connection: UsbDeviceConnection? = null
    private var activeDevice: UsbDevice? = null
    private var claimedInterface: UsbInterface? = null
    private var outEndpoint: UsbEndpoint? = null
    private var inEndpoint: UsbEndpoint? = null

    // Secondary HID interface dedicated to bulk/interrupt screen transfers (separate from MI_00)
    private var secondaryInterface: UsbInterface? = null
    private var secondaryOutEndpoint: UsbEndpoint? = null
    private var secondaryInEndpoint: UsbEndpoint? = null
    private var receiversRegistered = false

    data class SecondaryInterfaceHandle(
        val interfaceIndex: Int,
        val interfaceId: Int,
        val outEndpointAddress: Int,
        val inEndpointAddress: Int
    )

    sealed class SecondaryTransferResult {
        data class Success(
            val txBytes: Int,
            val rxBytes: ByteArray,
            val ackLatencyMs: Long
        ) : SecondaryTransferResult()

        data class Failure(
            val reason: String,
            val timedOut: Boolean = false,
            val disconnected: Boolean = false
        ) : SecondaryTransferResult()
    }

    // Devices whose permission was denied; auto-connect will not re-prompt until the user acts (Rescan / click).
    private val deniedDeviceIds = mutableSetOf<Int>()
    // Saved Dongle deviceId during a Dongle -> USB upgrade so failure/denial can restore Dongle.
    private var fallbackDeviceId: Int? = null

    private val _connectionState = MutableStateFlow<UsbConnectionState>(UsbConnectionState.Disconnected)
    val connectionState: StateFlow<UsbConnectionState> = _connectionState.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<UsbDeviceSummary>>(emptyList())
    val discoveredDevices: StateFlow<List<UsbDeviceSummary>> = _discoveredDevices.asStateFlow()

    private val _logs = MutableStateFlow<List<ConsoleLogEntry>>(emptyList())
    val logs: StateFlow<List<ConsoleLogEntry>> = _logs.asStateFlow()

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        UsbManager.EXTRA_DEVICE,
                        UsbDevice::class.java
                    )
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted && device != null) {
                        log(LogLevel.INFO, "Đã cấp quyền USB cho ${device.deviceName}")
                        openAndClaimBestInterface(device)
                    } else {
                        log(LogLevel.WARN, "Người dùng từ chối quyền USB (${device?.deviceName ?: "unknown"})")
                        device?.let { deniedDeviceIds.add(it.deviceId) }
                        if (!restoreFallbackIfPresent()) {
                            _connectionState.value = UsbConnectionState.Failed(
                                device?.let { buildDeviceSummary(it) }, "USB permission denied"
                            )
                        }
                    }
                }

                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        UsbManager.EXTRA_DEVICE,
                        UsbDevice::class.java
                    )
                    log(
                        LogLevel.INFO,
                        "Phát hiện USB mới cắm: ${device?.let { formatVidPid(it) } ?: "unknown"}"
                    )
                    scanAndConnect(device)
                }

                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        UsbManager.EXTRA_DEVICE,
                        UsbDevice::class.java
                    )
                    log(LogLevel.WARN, "Thiết bị USB đã rút: ${device?.deviceName ?: "unknown"}")
                    if (device != null) {
                        deniedDeviceIds.remove(device.deviceId)
                        if (fallbackDeviceId == device.deviceId) fallbackDeviceId = null
                    }
                    val awaiting = (_connectionState.value as? UsbConnectionState.AwaitingPermission)?.device?.device
                    if (device != null && activeDevice?.deviceId == device.deviceId) {
                        disconnect()
                        scanAndConnect()
                    } else if (device != null && awaiting?.deviceId == device.deviceId) {
                        if (!restoreFallbackIfPresent()) {
                            _connectionState.value = UsbConnectionState.Disconnected
                            refreshDeviceList()
                        }
                    } else {
                        refreshDeviceList()
                    }
                }
            }
        }
    }

    fun registerReceivers() {
        if (receiversRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(
            context.applicationContext,
            usbReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        receiversRegistered = true
        log(LogLevel.INFO, "UsbHostManager đã sẵn sàng lắng nghe sự kiện OTG.")
    }

    fun unregisterReceivers() {
        if (!receiversRegistered) return
        runCatching {
            context.applicationContext.unregisterReceiver(usbReceiver)
        }
        receiversRegistered = false
    }

    fun refreshDeviceList(): List<UsbDeviceSummary> {
        val list = usbManager.deviceList.values
            .sortedBy { it.deviceId }
            .map { buildDeviceSummary(it) }
        _discoveredDevices.value = list
        return list
    }

    /**
     * Auto-connect entry point (startup, hot-plug, Rescan). Connects only devices matched to an implemented driver.
     * Safe against duplicate events: it never reopens the device that is already connected / awaiting permission,
     * never replaces an active connection on its own, and never re-prompts a device whose permission was denied
     * unless [userInitiated] is true.
     */
    fun scanAndConnect(preferredDevice: UsbDevice? = null, userInitiated: Boolean = false) {
        val summaries = refreshDeviceList()
        summaries.forEach { dev ->
            val driverNote = when {
                dev.matchedDriver != null ->
                    " -> Khớp driver: ${dev.matchedDriver.profile.brand} ${dev.matchedDriver.profile.name} (${dev.linkRole.label})"
                dev.candidateDriver != null ->
                    " -> Phát hiện candidate chưa xác thực: ${dev.candidateDriver.profile.brand} ${dev.candidateDriver.profile.name} (${dev.candidateUsbRule?.role?.label ?: "USB"}) — chỉ đọc descriptor"
                else -> " -> Không có driver được hỗ trợ (bỏ qua)"
            }
            log(
                LogLevel.INFO,
                "USB: ${dev.productName} (${dev.vidHex}:${dev.pidHex} / Dec ${dev.vendorId}:${dev.productId}), " +
                    "${dev.interfaces.size} interface$driverNote"
            )
        }

        val state = _connectionState.value
        val activeConnected = (state as? UsbConnectionState.Connected)?.device?.toCandidate()
        val activeAwaiting = (state as? UsbConnectionState.AwaitingPermission)?.device?.toCandidate()
        val supported = summaries.filter { it.matchedDriver != null }

        if (preferredDevice != null && supported.none { it.device.deviceId == preferredDevice.deviceId }) {
            log(LogLevel.INFO, "Bỏ qua thiết bị chưa được hỗ trợ: ${formatVidPid(preferredDevice)}")
            return
        }
        if (supported.isEmpty() && activeConnected == null) {
            log(LogLevel.WARN, "Không có thiết bị được hỗ trợ nào đang cắm.")
            return
        }

        when (
            val plan = planUsbScan(
                activeConnected = activeConnected,
                activeAwaiting = activeAwaiting,
                candidates = summaries.map { it.toCandidate() },
                preferredDeviceId = preferredDevice?.deviceId,
                deniedDeviceIds = deniedDeviceIds,
                userInitiated = userInitiated,
            )
        ) {
            UsbScanPlan.None -> return
            UsbScanPlan.DisconnectStale -> {
                disconnect()
                scanAndConnect(preferredDevice = preferredDevice, userInitiated = userInitiated)
                return
            }
            is UsbScanPlan.Connect -> {
                val target = supported.firstOrNull { it.device.deviceId == plan.targetDeviceId } ?: return
                fallbackDeviceId = if (plan.isUpgradeFromDongle) {
                    activeConnected?.deviceId
                } else {
                    null
                }
                if (plan.isUpgradeFromDongle) {
                    log(
                        LogLevel.INFO,
                        "Phát hiện USB có dây (${formatVidPid(target.device)}), chuyển từ ${LinkRole.DONGLE.label} sang ${LinkRole.USB.label}."
                    )
                }
                if (userInitiated) deniedDeviceIds.remove(target.device.deviceId)
                connectToDevice(target.device)
            }
        }
    }

    private fun UsbDeviceSummary.toCandidate(): UsbCandidate =
        UsbCandidate(
            deviceId = device.deviceId,
            driverId = matchedDriver?.profile?.id,
            linkRole = linkRole,
        )

    private fun restoreFallbackIfPresent(): Boolean {
        val id = fallbackDeviceId ?: return false
        fallbackDeviceId = null
        val device = usbManager.deviceList.values.firstOrNull { it.deviceId == id } ?: return false
        if (!usbManager.hasPermission(device)) return false
        log(LogLevel.INFO, "Khôi phục kết nối dự phòng: ${formatVidPid(device)}")
        openAndClaimBestInterface(device)
        return true
    }

    fun connectToDevice(device: UsbDevice) {
        deniedDeviceIds.remove(device.deviceId) // explicit user action may re-prompt
        val summary = buildDeviceSummary(device)
        if (!usbManager.hasPermission(device)) {
            if ((_connectionState.value as? UsbConnectionState.AwaitingPermission)?.device?.device?.deviceId == device.deviceId) return
            log(
                LogLevel.INFO,
                "Đang xin quyền USB Host cho ${summary.productName} (${summary.vidHex}:${summary.pidHex})..."
            )
            _connectionState.value = UsbConnectionState.AwaitingPermission(summary)
            usbManager.requestPermission(device, createPermissionPendingIntent())
            return
        }
        openAndClaimBestInterface(device)
    }

    private fun openAndClaimBestInterface(device: UsbDevice) {
        val summary = buildDeviceSummary(device)
        synchronized(transferLock) {
            closeInternal()
            val conn = usbManager.openDevice(device)
            if (conn == null) {
                log(LogLevel.ERROR, "Không thể mở UsbDeviceConnection cho ${summary.deviceName}")
                if (!restoreFallbackIfPresent()) {
                    _connectionState.value = UsbConnectionState.Failed(summary, "Could not open USB device")
                }
                return
            }
            connection = conn
            activeDevice = device
        }

        if (summary.interfaces.isEmpty()) {
            log(LogLevel.ERROR, "Thiết bị không có UsbInterface nào.")
            disconnect()
            return
        }

        val preferredId = summary.matchedUsbRule?.preferredInterface
        val bestIdx = selectConfigInterfaceIndex(
            interfaces = summary.interfaces.map {
                UsbInterfaceCandidate(it.index, it.id, it.isLikelyConfigInterface)
            },
            preferredInterfaceId = preferredId
        )

        if (bestIdx >= 0 && selectInterface(bestIdx)) {
            fallbackDeviceId = null
        } else {
            if (bestIdx < 0) {
                log(LogLevel.ERROR, "Không tìm thấy USB config interface hợp lệ (đã loại trừ Boot Keyboard/Mouse).")
            }
            synchronized(transferLock) { closeInternal() }
            if (!restoreFallbackIfPresent()) {
                _connectionState.value = UsbConnectionState.Failed(
                    summary,
                    if (bestIdx < 0) "No valid vendor/HID config interface found" else "Could not claim USB interface"
                )
            }
        }
    }

    fun selectInterface(interfaceListIndex: Int): Boolean {
        synchronized(transferLock) {
            val device = activeDevice ?: run {
                log(LogLevel.WARN, "Chưa có thiết bị nào đang mở.")
                return false
            }
            val conn = connection ?: run {
                log(LogLevel.WARN, "UsbDeviceConnection chưa mở.")
                return false
            }
            if (interfaceListIndex !in 0 until device.interfaceCount) {
                log(LogLevel.ERROR, "Interface index $interfaceListIndex không hợp lệ.")
                return false
            }

            claimedInterface?.let { prev -> runCatching { conn.releaseInterface(prev) } }

            val usbInterface = device.getInterface(interfaceListIndex)
            val claimed = conn.claimInterface(usbInterface, true)
            if (!claimed) {
                log(LogLevel.ERROR, "claimInterface(idx=$interfaceListIndex, id=${usbInterface.id}, force=true) thất bại!")
                return false
            }

            claimedInterface = usbInterface
            outEndpoint = findEndpoint(usbInterface, UsbConstants.USB_DIR_OUT)
            inEndpoint = findEndpoint(usbInterface, UsbConstants.USB_DIR_IN)

            val summary = buildDeviceSummary(device)
            val ifaceInfo = summary.interfaces[interfaceListIndex]
            _connectionState.value = UsbConnectionState.Connected(
                device = summary,
                activeInterfaceIndex = interfaceListIndex,
                activeInterface = ifaceInfo,
                hasOutEndpoint = outEndpoint != null,
                hasInEndpoint = inEndpoint != null
            )

            log(
                LogLevel.INFO,
                "Đã claim Interface #$interfaceListIndex (id=${ifaceInfo.id}, class=${ifaceInfo.classLabel}, " +
                    "sub=${ifaceInfo.interfaceSubclass}, proto=${ifaceInfo.interfaceProtocol}, " +
                    "OUT=${outEndpoint?.let { "0x%02X".format(it.address) } ?: "none"}, " +
                    "IN=${inEndpoint?.let { "0x%02X".format(it.address) } ?: "none"})"
            )
            return true
        }
    }

    fun disconnect() {
        synchronized(transferLock) {
            closeInternal()
            _connectionState.value = UsbConnectionState.Disconnected
        }
        refreshDeviceList()
        log(LogLevel.INFO, "Đã ngắt kết nối USB.")
    }

    private fun closeInternal() {
        releaseSecondaryInterfaceInternal()
        val conn = connection
        val iface = claimedInterface
        if (conn != null && iface != null) runCatching { conn.releaseInterface(iface) }
        if (conn != null) runCatching { conn.close() }
        claimedInterface = null
        outEndpoint = null
        inEndpoint = null
        connection = null
        activeDevice = null
    }

    private fun releaseSecondaryInterfaceInternal() {
        val conn = connection
        val sec = secondaryInterface
        if (conn != null && sec != null) runCatching { conn.releaseInterface(sec) }
        secondaryInterface = null
        secondaryOutEndpoint = null
        secondaryInEndpoint = null
    }

    /**
     * Claims a secondary HID interface (separate from main MI_00) that exposes both OUT and IN
     * endpoints for 4096-byte TFT screen transfers, excluding Boot Keyboard/Mouse interfaces.
     */
    fun acquireSecondaryOutInInterface(): SecondaryInterfaceHandle? {
        synchronized(transferLock) {
            val conn = connection ?: return null
            val device = activeDevice ?: return null
            val mainIface = claimedInterface ?: return null
            releaseSecondaryInterfaceInternal()

            val candidates = mutableListOf<Triple<Int, UsbInterface, Pair<UsbEndpoint, UsbEndpoint>>>()
            for (idx in 0 until device.interfaceCount) {
                val iface = device.getInterface(idx)
                if (iface.id == mainIface.id) continue
                val isBootHid = iface.interfaceClass == UsbConstants.USB_CLASS_HID &&
                    iface.interfaceSubclass == 1 &&
                    (iface.interfaceProtocol == 1 || iface.interfaceProtocol == 2)
                if (isBootHid) continue

                val epOut = findEndpoint(iface, UsbConstants.USB_DIR_OUT) ?: continue
                val epIn = findEndpoint(iface, UsbConstants.USB_DIR_IN) ?: continue
                candidates.add(Triple(idx, iface, epOut to epIn))
            }

            if (candidates.isEmpty()) {
                log(LogLevel.ERROR, "Không tìm thấy interface phụ (OUT+IN) tách biệt khỏi main #${mainIface.id}.")
                return null
            }

            // Prefer vendor-specific or higher OUT maxPacketSize / later HID collection
            val sorted = candidates.sortedWith(
                compareByDescending<Triple<Int, UsbInterface, Pair<UsbEndpoint, UsbEndpoint>>> {
                    it.second.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC
                }.thenByDescending { it.third.first.maxPacketSize }
                    .thenByDescending { it.first }
            )

            for ((idx, iface, eps) in sorted) {
                val (epOut, epIn) = eps
                if (conn.claimInterface(iface, true)) {
                    secondaryInterface = iface
                    secondaryOutEndpoint = epOut
                    secondaryInEndpoint = epIn
                    log(
                        LogLevel.INFO,
                        "Screen interface acquired: #$idx (id=${iface.id}, OUT=0x%02X, IN=0x%02X, mainId=${mainIface.id})"
                            .format(epOut.address, epIn.address)
                    )
                    return SecondaryInterfaceHandle(idx, iface.id, epOut.address, epIn.address)
                }
            }

            log(LogLevel.ERROR, "claimInterface thất bại trên toàn bộ ${sorted.size} screen candidate.")
            return null
        }
    }

    fun releaseSecondaryInterface() {
        synchronized(transferLock) {
            val hadSec = secondaryInterface != null
            releaseSecondaryInterfaceInternal()
            if (hadSec) log(LogLevel.INFO, "Screen interface released.")
        }
    }

    /**
     * Writes an exact 4096-byte screen chunk on the secondary interface OUT endpoint (no EP0 fallback)
     * and waits for the IN ACK within [ackTimeoutMs] (mirrors aula04Driver.ts nextInput(300)).
     */
    fun transferSecondaryOutAndAck(
        outData: ByteArray,
        writeTimeoutMs: Int = 800,
        ackTimeoutMs: Int = 300
    ): SecondaryTransferResult {
        synchronized(transferLock) {
            val conn = connection ?: return SecondaryTransferResult.Failure("USB disconnected", disconnected = true)
            if (secondaryInterface == null) {
                return SecondaryTransferResult.Failure("Screen interface not claimed")
            }
            val epOut = secondaryOutEndpoint
                ?: return SecondaryTransferResult.Failure("Screen OUT endpoint missing")
            val epIn = secondaryInEndpoint
                ?: return SecondaryTransferResult.Failure("Screen IN endpoint missing")

            val sent = conn.bulkTransfer(epOut, outData, outData.size, writeTimeoutMs)
            if (sent < 0) {
                return SecondaryTransferResult.Failure("Screen OUT write failed (ret=$sent)")
            }

            val rxBuf = ByteArray(epIn.maxPacketSize.coerceAtLeast(64))
            val t0 = System.nanoTime()
            val rxLen = conn.bulkTransfer(epIn, rxBuf, rxBuf.size, ackTimeoutMs)
            val latencyMs = (System.nanoTime() - t0) / 1_000_000L
            if (rxLen < 0) {
                return SecondaryTransferResult.Failure(
                    reason = "Screen chunk ACK timeout (${ackTimeoutMs}ms)",
                    timedOut = true
                )
            }
            return SecondaryTransferResult.Success(
                txBytes = sent,
                rxBytes = rxBuf.copyOf(rxLen),
                ackLatencyMs = latencyMs
            )
        }
    }

    fun sendFeatureReport(
        reportId: Int,
        payload: ByteArray,
        prependReportIdWhenNonZero: Boolean = false,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        quiet: Boolean = false
    ): Int {
        synchronized(transferLock) {
            val conn = connection ?: run {
                if (!quiet) log(LogLevel.ERROR, "sendFeatureReport: Chưa kết nối USB.")
                return -1
            }
            val iface = claimedInterface ?: run {
                if (!quiet) log(LogLevel.ERROR, "sendFeatureReport: Chưa claim interface.")
                return -1
            }

            val buffer = if (prependReportIdWhenNonZero && (reportId and 0xFF) != 0) {
                ByteArray(payload.size + 1).apply {
                    this[0] = (reportId and 0xFF).toByte()
                    System.arraycopy(payload, 0, this, 1, payload.size)
                }
            } else {
                payload
            }

            val wValue = HID_REPORT_TYPE_FEATURE or (reportId and 0xFF)
            val transferred = conn.controlTransfer(
                REQ_TYPE_CLASS_INTERFACE_OUT,
                HID_REQ_SET_REPORT,
                wValue,
                iface.id,
                buffer,
                buffer.size,
                timeoutMs
            )

            if (!quiet) {
                log(
                    if (transferred >= 0) LogLevel.TX else LogLevel.ERROR,
                    "[FEAT SET rId=0x%02X iface=%d ret=%d] %s".format(
                        reportId and 0xFF,
                        iface.id,
                        transferred,
                        toHexString(buffer)
                    )
                )
            }
            return transferred
        }
    }

    fun receiveFeatureReport(
        reportId: Int,
        size: Int = 64,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        quiet: Boolean = false
    ): ByteArray? {
        synchronized(transferLock) {
            val conn = connection ?: run {
                if (!quiet) log(LogLevel.ERROR, "receiveFeatureReport: Chưa kết nối USB.")
                return null
            }
            val iface = claimedInterface ?: run {
                if (!quiet) log(LogLevel.ERROR, "receiveFeatureReport: Chưa claim interface.")
                return null
            }

            val buffer = ByteArray(size.coerceAtLeast(1))
            val wValue = HID_REPORT_TYPE_FEATURE or (reportId and 0xFF)
            val received = conn.controlTransfer(
                REQ_TYPE_CLASS_INTERFACE_IN,
                HID_REQ_GET_REPORT,
                wValue,
                iface.id,
                buffer,
                buffer.size,
                timeoutMs
            )

            if (received < 0) {
                if (!quiet) {
                    log(
                        LogLevel.ERROR,
                        "[FEAT GET rId=0x%02X iface=%d] Lỗi (ret=%d)".format(
                            reportId and 0xFF,
                            iface.id,
                            received
                        )
                    )
                }
                return null
            }

            val result = buffer.copyOf(received)
            if (!quiet) {
                log(
                    LogLevel.RX,
                    "[FEAT GET rId=0x%02X len=%d] %s".format(
                        reportId and 0xFF,
                        received,
                        toHexString(result)
                    )
                )
            }
            return result
        }
    }

    fun sendOutputReportControl(
        reportId: Int,
        payload: ByteArray,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        quiet: Boolean = false
    ): Int {
        synchronized(transferLock) {
            val conn = connection ?: return -1
            val iface = claimedInterface ?: return -1
            val wValue = HID_REPORT_TYPE_OUTPUT or (reportId and 0xFF)
            val sent = conn.controlTransfer(
                REQ_TYPE_CLASS_INTERFACE_OUT,
                HID_REQ_SET_REPORT,
                wValue,
                iface.id,
                payload,
                payload.size,
                timeoutMs
            )
            if (!quiet) {
                log(
                    if (sent >= 0) LogLevel.TX else LogLevel.ERROR,
                    "[CTRL OUT rId=0x%02X iface=%d ret=%d] %s".format(
                        reportId and 0xFF,
                        iface.id,
                        sent,
                        toHexString(payload)
                    )
                )
            }
            return sent
        }
    }

    fun transferInterrupt(
        outData: ByteArray,
        timeoutMs: Int = 600,
        readResponse: Boolean = true,
        reportIdFallback: Int = 0,
        quiet: Boolean = false
    ): ByteArray? {
        synchronized(transferLock) {
            val conn = connection ?: run {
                if (!quiet) log(LogLevel.ERROR, "transferInterrupt: Chưa kết nối USB.")
                return null
            }
            val iface = claimedInterface ?: run {
                if (!quiet) log(LogLevel.ERROR, "transferInterrupt: Chưa claim interface.")
                return null
            }

            val epOut = outEndpoint
            val txSize = epOut?.maxPacketSize?.coerceAtLeast(outData.size) ?: outData.size
            val txBuf = if (outData.size == txSize) outData else outData.copyOf(txSize)

            val txBytes = if (epOut != null) {
                val sent = conn.bulkTransfer(epOut, txBuf, txBuf.size, timeoutMs)
                if (!quiet) {
                    log(
                        if (sent >= 0) LogLevel.TX else LogLevel.ERROR,
                        "[INT OUT ep=0x%02X ret=%d] %s".format(
                            epOut.address,
                            sent,
                            toHexString(txBuf)
                        )
                    )
                }
                sent
            } else {
                if (!quiet) {
                    log(
                        LogLevel.WARN,
                        "Interface #${iface.id} không có OUT endpoint; dùng Control Output Report (0x0200)."
                    )
                }
                sendOutputReportControl(reportIdFallback, txBuf, timeoutMs, quiet)
            }

            if (txBytes < 0 || !readResponse) return null

            val epIn = inEndpoint ?: run {
                if (!quiet) log(LogLevel.WARN, "Interface #${iface.id} không có IN endpoint để đọc phản hồi.")
                return null
            }

            val rxSize = epIn.maxPacketSize.coerceAtLeast(outData.size)
            val rxBuf = ByteArray(rxSize)
            val received = conn.bulkTransfer(epIn, rxBuf, rxBuf.size, timeoutMs)
            if (received < 0) {
                if (!quiet) {
                    log(
                        LogLevel.WARN,
                        "[INT IN ep=0x%02X] Timeout / không có phản hồi (ret=%d)".format(
                            epIn.address,
                            received
                        )
                    )
                }
                return null
            }

            val result = rxBuf.copyOf(received)
            if (!quiet) {
                log(
                    LogLevel.RX,
                    "[INT IN ep=0x%02X len=%d] %s".format(
                        epIn.address,
                        received,
                        toHexString(result)
                    )
                )
            }
            return result
        }
    }

    fun readInterruptIn(timeoutMs: Int = DEFAULT_TIMEOUT_MS, quiet: Boolean = false): ByteArray? {
        synchronized(transferLock) {
            val conn = connection ?: return null
            val epIn = inEndpoint ?: return null
            val rxBuf = ByteArray(epIn.maxPacketSize.coerceAtLeast(64))
            val received = conn.bulkTransfer(epIn, rxBuf, rxBuf.size, timeoutMs)
            if (received < 0) {
                if (!quiet) log(LogLevel.WARN, "[INT IN ep=0x%02X] Timeout (ret=%d)".format(epIn.address, received))
                return null
            }
            val result = rxBuf.copyOf(received)
            if (!quiet) log(LogLevel.RX, "[INT IN ep=0x%02X len=%d] %s".format(epIn.address, received, toHexString(result)))
            return result
        }
    }

    fun sendAndReceive(
        mode: TransferMode,
        reportId: Int,
        payload: ByteArray,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS
    ): ByteArray? {
        return when (mode) {
            TransferMode.FEATURE_REPORT -> {
                val sent = sendFeatureReport(reportId = reportId, payload = payload, timeoutMs = timeoutMs)
                if (sent < 0) return null
                receiveFeatureReport(reportId = reportId, size = payload.size.coerceAtLeast(64), timeoutMs = timeoutMs)
            }
            TransferMode.INTERRUPT_OUT_IN -> {
                transferInterrupt(
                    outData = payload,
                    timeoutMs = timeoutMs,
                    readResponse = true,
                    reportIdFallback = reportId
                )
            }
        }
    }

    fun log(level: LogLevel, message: String) {
        val entry = ConsoleLogEntry(
            timestamp = timeFormat.format(Date()),
            level = level,
            message = message
        )
        val current = _logs.value
        _logs.value = if (current.size >= MAX_LOG_ENTRIES) {
            current.drop(current.size - MAX_LOG_ENTRIES + 1) + entry
        } else {
            current + entry
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun formatLogsForClipboard(): String {
        return _logs.value.joinToString("\n") { "[${it.timestamp}] [${it.level.name}] ${it.message}" }
    }

    private fun createPermissionPendingIntent(): PendingIntent {
        val intent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(context.applicationContext, 0, intent, flags)
    }

    private fun buildDeviceSummary(device: UsbDevice): UsbDeviceSummary {
        val interfaces = (0 until device.interfaceCount).map { idx ->
            val iface = device.getInterface(idx)
            val endpoints = (0 until iface.endpointCount).map { epIdx ->
                val ep = iface.getEndpoint(epIdx)
                UsbEndpointInfo(
                    address = ep.address,
                    direction = ep.direction,
                    directionLabel = if (ep.direction == UsbConstants.USB_DIR_IN) "IN" else "OUT",
                    type = ep.type,
                    typeLabel = endpointTypeName(ep.type),
                    maxPacketSize = ep.maxPacketSize,
                    interval = ep.interval
                )
            }
            UsbInterfaceInfo(
                index = idx,
                id = iface.id,
                alternateSetting = iface.alternateSetting,
                interfaceClass = iface.interfaceClass,
                classLabel = usbClassName(iface.interfaceClass),
                interfaceSubclass = iface.interfaceSubclass,
                interfaceProtocol = iface.interfaceProtocol,
                name = iface.name,
                endpoints = endpoints,
                isLikelyConfigInterface = isLikelyVendorConfigInterface(idx, iface, endpoints)
            )
        }

        val matches = DeviceRegistry.matchDevice(device.vendorId, device.productId, device.productName)
        val bestMatch = matches.firstOrNull()
        val candidateMatch = if (bestMatch == null) {
            DeviceRegistry.matchCandidate(device.vendorId, device.productId, device.productName).firstOrNull()
        } else null

        return UsbDeviceSummary(
            device = device,
            deviceName = device.deviceName,
            productName = device.productName?.takeIf { it.isNotBlank() } ?: "USB Device",
            manufacturerName = device.manufacturerName?.takeIf { it.isNotBlank() } ?: "Unknown",
            vendorId = device.vendorId,
            productId = device.productId,
            interfaces = interfaces,
            matchedDriver = bestMatch?.first,
            matchedUsbRule = bestMatch?.second,
            candidateDriver = candidateMatch?.first,
            candidateUsbRule = candidateMatch?.second
        )
    }

    private fun isLikelyVendorConfigInterface(
        index: Int,
        iface: UsbInterface,
        endpoints: List<UsbEndpointInfo>
    ): Boolean = isLikelyConfigInterfaceDescriptor(
        index = index,
        interfaceClass = iface.interfaceClass,
        interfaceSubclass = iface.interfaceSubclass,
        interfaceProtocol = iface.interfaceProtocol,
        hasOutEndpoint = endpoints.any { it.direction == UsbConstants.USB_DIR_OUT }
    )

    private fun findEndpoint(usbInterface: UsbInterface, direction: Int): UsbEndpoint? {
        var fallback: UsbEndpoint? = null
        for (i in 0 until usbInterface.endpointCount) {
            val ep = usbInterface.getEndpoint(i)
            if (ep.direction == direction) {
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_INT ||
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK
                ) {
                    return ep
                }
                fallback = ep
            }
        }
        return fallback
    }

    private fun usbClassName(usbClass: Int): String = when (usbClass) {
        UsbConstants.USB_CLASS_HID -> "HID (3)"
        UsbConstants.USB_CLASS_VENDOR_SPEC -> "Vendor (255)"
        UsbConstants.USB_CLASS_COMM -> "CDC (2)"
        UsbConstants.USB_CLASS_MASS_STORAGE -> "MassStorage (8)"
        UsbConstants.USB_CLASS_HUB -> "Hub (9)"
        else -> "Class($usbClass)"
    }

    private fun endpointTypeName(type: Int): String = when (type) {
        UsbConstants.USB_ENDPOINT_XFER_CONTROL -> "CTRL"
        UsbConstants.USB_ENDPOINT_XFER_ISOC -> "ISOC"
        UsbConstants.USB_ENDPOINT_XFER_BULK -> "BULK"
        UsbConstants.USB_ENDPOINT_XFER_INT -> "INT"
        else -> "TYPE($type)"
    }

    private fun formatVidPid(device: UsbDevice): String =
        "0x%04X:0x%04X".format(device.vendorId, device.productId)

    fun toHexString(bytes: ByteArray, separator: String = " "): String =
        Companion.toHexString(bytes, separator)

    fun parseHexString(hexInput: String, padToSize: Int? = null): ByteArray =
        Companion.parseHexString(hexInput, padToSize)
}
