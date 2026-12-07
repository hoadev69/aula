package com.aula.devicestudio.usb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.aula.devicestudio.hidraw.HidReportType
import com.aula.devicestudio.hidraw.HidrawDeviceInfo
import com.aula.devicestudio.hidraw.RootHidService
import com.aula.devicestudio.hidraw.RootErrorCode
import com.aula.devicestudio.hidraw.RootLaunchException
import com.aula.devicestudio.protocol.DeviceDriver
import com.aula.devicestudio.protocol.DeviceRegistry
import com.aula.devicestudio.protocol.LinkRole
import com.aula.devicestudio.protocol.TransferMode
import com.aula.devicestudio.protocol.UsbDeviceMatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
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
    val matchedUsbRule: UsbDeviceMatch?
) {
    val vidHex: String get() = "0x%04X".format(vendorId)
    val pidHex: String get() = "0x%04X".format(productId)
    val linkRole: LinkRole get() = matchedUsbRule?.role ?: LinkRole.USB
}

sealed class UsbConnectionState {
    data object Disconnected : UsbConnectionState()
    /** Open failed; never shown as connected. */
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
 * Tầng giao tiếp phần cứng Root HIDRAW cho AulaDeviceStudio (không dùng Android USB Host để claim/mở thiết bị).
 *
 * - `UsbManager.deviceList` chỉ dùng để liệt kê/khớp [DeviceRegistry] (không cần quyền USB, không claim interface).
 * - Truyền/nhận dữ liệu qua `/dev/hidraw*` bằng daemon root ([RootHidService]); kernel HID driver vẫn được giữ
 *   nên con trỏ chuột và bàn phím tiếp tục hoạt động.
 */
class UsbHostManager(private val context: Context) {

    companion object {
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

    private var activeDevice: UsbDevice? = null
    private var receiversRegistered = false

    // Root HIDRAW backend (preferred on rooted devices so kernel HID driver stays bound)
    private val rootHidService = RootHidService(context)
    private val rootScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var rootConnectJob: Job? = null
    private var rootActiveDeviceId: String? = null
    private var rootSecondaryDeviceId: String? = null
    private var rootActiveInterfaceId: Int = -1
    private var rootNodesByInterface: Map<Int, HidrawDeviceInfo> = emptyMap()

    private data class RootDeviceSession(
        val device: UsbDevice,
        val summary: UsbDeviceSummary,
        val mainNodeId: String,
        val activeInterfaceIndex: Int,
        val activeInterfaceId: Int,
        val nodesByInterface: Map<Int, HidrawDeviceInfo>,
        val connectedState: UsbConnectionState.Connected
    )

    private val rootSessions = linkedMapOf<Int, RootDeviceSession>()
    private val _connectedSessions = MutableStateFlow<Map<String, UsbConnectionState.Connected>>(emptyMap())
    val connectedSessions: StateFlow<Map<String, UsbConnectionState.Connected>> = _connectedSessions.asStateFlow()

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
                    if (device != null && rootSessions.containsKey(device.deviceId)) {
                        val wasActive = activeDevice?.deviceId == device.deviceId
                        val removed = synchronized(transferLock) { rootSessions.remove(device.deviceId) }
                        if (removed != null) {
                            rootScope.launch { rootHidService.close(removed.mainNodeId) }
                        }
                        if (wasActive) {
                            val next = synchronized(transferLock) { rootSessions.values.firstOrNull() }
                            if (next != null) {
                                activateSession(next)
                            } else {
                                disconnect()
                            }
                        } else {
                            publishConnectedSessions()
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
            val driverNote = dev.matchedDriver?.let {
                " -> Khớp driver: ${it.profile.brand} ${it.profile.name} (${dev.linkRole.label})"
            } ?: " -> Không có driver được hỗ trợ (bỏ qua)"
            log(
                LogLevel.INFO,
                "USB: ${dev.productName} (${dev.vidHex}:${dev.pidHex} / Dec ${dev.vendorId}:${dev.productId}), " +
                    "${dev.interfaces.size} interface$driverNote"
            )
        }

        val state = _connectionState.value
        val activeConnected = (state as? UsbConnectionState.Connected)?.device?.toCandidate()
        val supported = summaries.filter { it.matchedDriver != null }

        if (preferredDevice != null && supported.none { it.device.deviceId == preferredDevice.deviceId }) {
            log(LogLevel.INFO, "Bỏ qua thiết bị chưa được hỗ trợ: ${formatVidPid(preferredDevice)}")
            return
        }
        if (supported.isEmpty() && activeConnected == null) {
            log(LogLevel.WARN, "Không có thiết bị được hỗ trợ nào đang cắm.")
            return
        }

        // Prune detached sessions
        val presentIds = summaries.map { it.device.deviceId }.toSet()
        val staleSessions = synchronized(transferLock) {
            val stale = rootSessions.keys.filter { it !in presentIds }.mapNotNull { rootSessions.remove(it) }
            stale
        }
        if (staleSessions.isNotEmpty()) {
            rootScope.launch { staleSessions.forEach { rootHidService.close(it.mainNodeId) } }
            publishConnectedSessions()
        }

        if (preferredDevice != null) {
            val target = supported.firstOrNull { it.device.deviceId == preferredDevice.deviceId } ?: return
            if (userInitiated) deniedDeviceIds.remove(target.device.deviceId)
            connectToDevice(target.device)
            return
        }

        // Auto-connect ALL supported devices simultaneously
        val toOpen = supported.filter { dev ->
            val drvId = dev.matchedDriver?.profile?.id
            val existing = synchronized(transferLock) { rootSessions[dev.device.deviceId] }
            val sameDriverUsbUpgrade = drvId != null && dev.linkRole == LinkRole.USB &&
                synchronized(transferLock) {
                    rootSessions.values.any { it.summary.matchedDriver?.profile?.id == drvId && it.summary.linkRole == LinkRole.DONGLE }
                }
            (existing == null || sameDriverUsbUpgrade) && (userInitiated || dev.device.deviceId !in deniedDeviceIds)
        }
        if (toOpen.isNotEmpty()) {
            connectAllViaRootHidraw(toOpen.map { it.device })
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
        log(LogLevel.INFO, "Khôi phục kết nối dự phòng: ${formatVidPid(device)}")
        connectAllViaRootHidraw(listOf(device), makeLastActive = true)
        return true
    }

    fun connectToDevice(device: UsbDevice) {
        deniedDeviceIds.remove(device.deviceId)
        val existing = synchronized(transferLock) { rootSessions[device.deviceId] }
        if (existing != null) {
            activateSession(existing)
            return
        }
        connectAllViaRootHidraw(listOf(device), makeLastActive = true)
    }

    private fun publishConnectedSessions() {
        val map = synchronized(transferLock) {
            rootSessions.values
                .mapNotNull { s -> s.summary.matchedDriver?.profile?.id?.let { it to s.connectedState } }
                .toMap()
        }
        _connectedSessions.value = map
    }

    private fun activateSession(session: RootDeviceSession) {
        synchronized(transferLock) {
            releaseSecondaryInterfaceInternal()
            activeDevice = session.device
            rootActiveDeviceId = session.mainNodeId
            rootActiveInterfaceId = session.activeInterfaceId
            rootNodesByInterface = session.nodesByInterface
            _connectionState.value = session.connectedState
        }
        publishConnectedSessions()
    }

    fun <T> withSession(driverId: String, block: () -> T): T {
        synchronized(transferLock) {
            val target = rootSessions.values.firstOrNull { it.summary.matchedDriver?.profile?.id == driverId }
                ?: return block()
            val prevDevice = activeDevice
            val prevMain = rootActiveDeviceId
            val prevSec = rootSecondaryDeviceId
            val prevIf = rootActiveInterfaceId
            val prevNodes = rootNodesByInterface
            return try {
                activeDevice = target.device
                rootActiveDeviceId = target.mainNodeId
                rootSecondaryDeviceId = null
                rootActiveInterfaceId = target.activeInterfaceId
                rootNodesByInterface = target.nodesByInterface
                block()
            } finally {
                activeDevice = prevDevice
                rootActiveDeviceId = prevMain
                rootSecondaryDeviceId = prevSec
                rootActiveInterfaceId = prevIf
                rootNodesByInterface = prevNodes
            }
        }
    }

    private fun connectAllViaRootHidraw(devices: List<UsbDevice>, makeLastActive: Boolean = false) {
        if (devices.isEmpty()) return
        rootConnectJob?.cancel()
        rootConnectJob = rootScope.launch {
            val nodes = rootHidService.enumerateDevices().getOrElse { err ->
                val hint = (err as? RootLaunchException)?.code?.takeIf {
                    it == RootErrorCode.ROOT_BINARY_NOT_FOUND || it == RootErrorCode.ROOT_PERMISSION_DENIED
                }?.let { " (cần cấp quyền Root: $it)" } ?: ""
                log(LogLevel.ERROR, "Root HIDRAW lỗi$hint: ${err.message}")
                val firstSummary = buildDeviceSummary(devices.first())
                if (!restoreFallbackIfPresent()) {
                    _connectionState.value = UsbConnectionState.Failed(firstSummary, "Root HIDRAW failed$hint: ${err.message}")
                }
                return@launch
            }

            var lastOpened: RootDeviceSession? = null
            for (device in devices) {
                val summary = buildDeviceSummary(device)
                val matchingNodes = nodes.filter { it.vendorId == device.vendorId && it.productId == device.productId }
                val byIface = matchingNodes.mapNotNull { n -> n.interfaceNumber?.let { it to n } }.toMap()
                val bestIdx = resolveBestInterfaceIndex(summary)
                val bestIfaceId = summary.interfaces.getOrNull(bestIdx)?.id ?: bestIdx
                val targetNode = matchingNodes.firstOrNull { node ->
                    val desc = node.parsedDescriptor ?: return@firstOrNull false
                    val prefPage = summary.matchedUsbRule?.preferredUsagePage
                    val matchesPrefPage = prefPage != null && desc.collections.any { it.usagePage == prefPage }
                    val matchesRuleRole = when {
                        device.vendorId == 0x0C45 && device.productId == 0x800A ->
                            desc.expectedReportBytes(HidReportType.FEATURE, 0) == 64
                        device.vendorId == 0x05AC || (device.vendorId == 0x0C45 && device.productId == 0xFEFE) ->
                            desc.expectedReportBytes(HidReportType.OUTPUT, 0) == 32 &&
                                desc.expectedReportBytes(HidReportType.INPUT, 0) == 32
                        device.vendorId == 0x320F ->
                            desc.collections.any { it.usagePage == 0xFF1C && it.usage == 0x0092 } ||
                                desc.hasReportId(HidReportType.OUTPUT, 0x04)
                        else -> false
                    }
                    matchesPrefPage || matchesRuleRole
                }
                    ?: byIface[bestIfaceId]
                    ?: byIface[bestIdx]
                    ?: matchingNodes.firstOrNull()

                if (targetNode == null) {
                    log(LogLevel.ERROR, "Không tìm thấy /dev/hidraw* cho ${summary.vidHex}:${summary.pidHex}.")
                    continue
                }
                val openRes = rootHidService.open(targetNode.deviceId)
                if (openRes.isFailure) {
                    log(LogLevel.ERROR, "Root mở ${targetNode.nodePath} thất bại: ${openRes.exceptionOrNull()?.message}")
                    continue
                }
                val ifaceInfo = summary.interfaces.getOrNull(bestIdx) ?: continue
                val connState = UsbConnectionState.Connected(
                    device = summary,
                    activeInterfaceIndex = bestIdx,
                    activeInterface = ifaceInfo,
                    hasOutEndpoint = true,
                    hasInEndpoint = true
                )
                val session = RootDeviceSession(
                    device = device,
                    summary = summary,
                    mainNodeId = targetNode.deviceId,
                    activeInterfaceIndex = bestIdx,
                    activeInterfaceId = targetNode.interfaceNumber ?: ifaceInfo.id,
                    nodesByInterface = byIface,
                    connectedState = connState
                )
                synchronized(transferLock) {
                    // Replace older dongle session if same driver upgrades to wired USB
                    val drvId = summary.matchedDriver?.profile?.id
                    if (drvId != null) {
                        val oldKeys = rootSessions.values
                            .filter { it.summary.matchedDriver?.profile?.id == drvId && it.device.deviceId != device.deviceId }
                            .map { it.device.deviceId to it.mainNodeId }
                        oldKeys.forEach { (oldId, oldNode) ->
                            rootSessions.remove(oldId)
                            rootScope.launch { rootHidService.close(oldNode) }
                        }
                    }
                    rootSessions[device.deviceId] = session
                }
                lastOpened = session
                log(
                    LogLevel.INFO,
                    "Root HIDRAW: Đã mở ${targetNode.nodePath} (${summary.vidHex}:${summary.pidHex} if${session.activeInterfaceId}) — giữ nguyên con trỏ/bàn phím."
                )
            }
            publishConnectedSessions()
            val targetActive = when {
                makeLastActive && lastOpened != null -> lastOpened
                activeDevice == null && lastOpened != null -> synchronized(transferLock) { rootSessions.values.firstOrNull() }
                else -> null
            }
            if (targetActive != null) {
                activateSession(targetActive)
            }
        }
    }

    private fun resolveBestInterfaceIndex(summary: UsbDeviceSummary): Int {
        val preferredId = summary.matchedUsbRule?.preferredInterface
        return when {
            preferredId != null -> {
                val byId = summary.interfaces.indexOfFirst { it.id == preferredId || it.index == preferredId }
                if (byId >= 0) byId else summary.interfaces.indexOfFirst { it.isLikelyConfigInterface }.coerceAtLeast(0)
            }
            else -> {
                summary.interfaces.indexOfFirst { it.isLikelyConfigInterface }.let { if (it >= 0) it else 0 }
            }
        }
    }

    fun selectInterface(interfaceListIndex: Int): Boolean {
        synchronized(transferLock) {
            val device = activeDevice ?: run {
                log(LogLevel.WARN, "Chưa có thiết bị nào đang mở.")
                return false
            }
            if (interfaceListIndex !in 0 until device.interfaceCount) {
                log(LogLevel.ERROR, "Interface index $interfaceListIndex không hợp lệ.")
                return false
            }
            val currentRootId = rootActiveDeviceId
            if (currentRootId != null) {
                val summary = buildDeviceSummary(device)
                val ifaceInfo = summary.interfaces[interfaceListIndex]
                val nextNode = rootNodesByInterface[ifaceInfo.id] ?: rootNodesByInterface[interfaceListIndex]
                if (nextNode == null) {
                    log(LogLevel.ERROR, "Không có node /dev/hidraw* cho Interface #${ifaceInfo.id}.")
                    return false
                }
                val openOk = runBlocking { rootHidService.open(nextNode.deviceId).isSuccess }
                if (!openOk) {
                    log(LogLevel.ERROR, "Root mở ${nextNode.nodePath} thất bại.")
                    return false
                }
                if (currentRootId != nextNode.deviceId) {
                    rootScope.launch { rootHidService.close(currentRootId) }
                }
                rootActiveDeviceId = nextNode.deviceId
                rootActiveInterfaceId = nextNode.interfaceNumber ?: ifaceInfo.id
                _connectionState.value = UsbConnectionState.Connected(
                    device = summary,
                    activeInterfaceIndex = interfaceListIndex,
                    activeInterface = ifaceInfo,
                    hasOutEndpoint = true,
                    hasInEndpoint = true
                )
                log(LogLevel.INFO, "Root HIDRAW: Chuyển sang ${nextNode.nodePath} (if$rootActiveInterfaceId)")
                return true
            }
            log(LogLevel.WARN, "Chưa kết nối Root HIDRAW.")
            return false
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

    fun shutdown() {
        disconnect()
        rootConnectJob?.cancel()
        rootHidService.shutdown()
    }

    private fun closeInternal() {
        releaseSecondaryInterfaceInternal()
        val prevSessions = rootSessions.values.map { it.mainNodeId }.toSet()
        rootSessions.clear()
        val prevRoot = rootActiveDeviceId
        rootActiveDeviceId = null
        rootActiveInterfaceId = -1
        rootNodesByInterface = emptyMap()
        val toClose = (prevSessions + listOfNotNull(prevRoot))
        if (toClose.isNotEmpty()) {
            rootScope.launch { toClose.forEach { rootHidService.close(it) } }
        }
        activeDevice = null
        _connectedSessions.value = emptyMap()
    }

    private fun releaseSecondaryInterfaceInternal() {
        val prevSecRoot = rootSecondaryDeviceId
        rootSecondaryDeviceId = null
        if (prevSecRoot != null) {
            rootScope.launch { rootHidService.close(prevSecRoot) }
        }
    }

    /**
     * Claims a secondary HID interface (separate from main MI_00) that exposes both OUT and IN
     * endpoints for 4096-byte TFT screen transfers, excluding Boot Keyboard/Mouse interfaces.
     */
    fun acquireSecondaryOutInInterface(): SecondaryInterfaceHandle? {
        synchronized(transferLock) {
            val rootMain = rootActiveDeviceId
            if (rootMain != null) {
                releaseSecondaryInterfaceInternal()
                val secNode = rootNodesByInterface.values
                    .filter { it.deviceId != rootMain }
                    .sortedWith(
                        compareByDescending<HidrawDeviceInfo> {
                            it.parsedDescriptor?.collections?.any { c -> c.usagePage == 0x1001 || c.usagePage == 0xFF68 } == true
                        }.thenByDescending { it.parsedDescriptor?.maxReportBytes(HidReportType.OUTPUT) ?: 0 }
                    )
                    .firstOrNull()
                if (secNode == null) {
                    log(LogLevel.ERROR, "Root: Không tìm thấy node /dev/hidraw* phụ cho màn hình.")
                    return null
                }
                val opened = runBlocking { rootHidService.open(secNode.deviceId).isSuccess }
                if (!opened) {
                    log(LogLevel.ERROR, "Root: Không mở được ${secNode.nodePath}.")
                    return null
                }
                rootSecondaryDeviceId = secNode.deviceId
                val ifNum = secNode.interfaceNumber ?: 0
                log(LogLevel.INFO, "Root screen interface acquired: ${secNode.nodePath} (if$ifNum)")
                return SecondaryInterfaceHandle(ifNum, ifNum, 0, 0)
            }
            log(LogLevel.ERROR, "Root: Chưa kết nối thiết bị.")
            return null
        }
    }

    fun releaseSecondaryInterface() {
        synchronized(transferLock) {
            val hadSec = rootSecondaryDeviceId != null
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
            val secRootId = rootSecondaryDeviceId
            if (secRootId != null) {
                return runBlocking {
                    val waiter = async {
                        withTimeoutOrNull(ackTimeoutMs.toLong()) {
                            rootHidService.observeInputReports(secRootId).firstOrNull()
                        }
                    }
                    val t0 = System.nanoTime()
                    val sentRes = rootHidService.sendReport(secRootId, 0, outData)
                    if (sentRes.isFailure) {
                        waiter.cancel()
                        return@runBlocking SecondaryTransferResult.Failure(
                            "Root screen write failed: ${sentRes.exceptionOrNull()?.message}"
                        )
                    }
                    val ack = waiter.await()
                    val latencyMs = (System.nanoTime() - t0) / 1_000_000L
                    if (ack == null) {
                        SecondaryTransferResult.Failure("Screen chunk ACK timeout (${ackTimeoutMs}ms)", timedOut = true)
                    } else {
                        SecondaryTransferResult.Success(sentRes.getOrDefault(outData.size), ack.data, latencyMs)
                    }
                }
            }
            return SecondaryTransferResult.Failure("Root screen interface chưa được mở", disconnected = true)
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
            val rootId = rootActiveDeviceId
            if (rootId != null) {
                val res = runBlocking { rootHidService.sendFeatureReport(rootId, reportId and 0xFF, payload) }
                val ret = res.getOrElse { err ->
                    if (!quiet) log(LogLevel.ERROR, "[ROOT FEAT SET rId=0x%02X] Lỗi: %s".format(reportId and 0xFF, err.message))
                    return -1
                }
                if (!quiet) {
                    log(LogLevel.TX, "[ROOT FEAT SET rId=0x%02X ret=%d] %s".format(reportId and 0xFF, ret, toHexString(payload)))
                }
                return ret
            }
            if (!quiet) log(LogLevel.ERROR, "sendFeatureReport: Chưa kết nối Root HIDRAW.")
            return -1
        }
    }

    fun receiveFeatureReport(
        reportId: Int,
        size: Int = 64,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        quiet: Boolean = false
    ): ByteArray? {
        synchronized(transferLock) {
            val rootId = rootActiveDeviceId
            if (rootId != null) {
                val res = runBlocking { rootHidService.receiveFeatureReport(rootId, reportId and 0xFF) }
                val bytes = res.getOrElse { err ->
                    if (!quiet) log(LogLevel.ERROR, "[ROOT FEAT GET rId=0x%02X] Lỗi: %s".format(reportId and 0xFF, err.message))
                    return null
                }
                if (!quiet) {
                    log(LogLevel.RX, "[ROOT FEAT GET rId=0x%02X len=%d] %s".format(reportId and 0xFF, bytes.size, toHexString(bytes)))
                }
                return bytes
            }
            if (!quiet) log(LogLevel.ERROR, "receiveFeatureReport: Chưa kết nối Root HIDRAW.")
            return null
        }
    }

    fun sendOutputReportControl(
        reportId: Int,
        payload: ByteArray,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        quiet: Boolean = false
    ): Int {
        synchronized(transferLock) {
            val rootId = rootActiveDeviceId
            if (rootId != null) {
                val rId = reportId and 0xFF
                val data = if (rId != 0 && payload.isNotEmpty() && (payload[0].toInt() and 0xFF) == rId) {
                    payload.copyOfRange(1, payload.size)
                } else {
                    payload
                }
                val res = runBlocking { rootHidService.sendReport(rootId, rId, data) }
                val ret = res.getOrElse { err ->
                    if (!quiet) log(LogLevel.ERROR, "[ROOT OUT rId=0x%02X] Lỗi: %s".format(rId, err.message))
                    return -1
                }
                if (!quiet) {
                    log(LogLevel.TX, "[ROOT OUT rId=0x%02X ret=%d] %s".format(rId, ret, toHexString(data)))
                }
                return ret
            }
            return -1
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
            val rootId = rootActiveDeviceId
            if (rootId != null) {
                val rId = reportIdFallback and 0xFF
                val payload = if (rId != 0 && outData.isNotEmpty() && (outData[0].toInt() and 0xFF) == rId) {
                    outData.copyOfRange(1, outData.size)
                } else {
                    outData
                }
                return runBlocking {
                    val waiter = if (readResponse) {
                        async {
                            withTimeoutOrNull(timeoutMs.toLong()) {
                                rootHidService.observeInputReports(rootId)
                                    .firstOrNull { rId == 0 || it.reportId == rId }
                            }
                        }
                    } else null

                    val sendRes = rootHidService.sendReport(rootId, rId, payload)
                    if (sendRes.isFailure) {
                        waiter?.cancel()
                        if (!quiet) {
                            log(LogLevel.ERROR, "[ROOT INT OUT rId=0x%02X] Lỗi: %s".format(rId, sendRes.exceptionOrNull()?.message))
                        }
                        return@runBlocking null
                    }
                    if (!quiet) {
                        log(LogLevel.TX, "[ROOT INT OUT rId=0x%02X] %s".format(rId, toHexString(payload)))
                    }
                    if (!readResponse) return@runBlocking null
                    val event = waiter?.await()
                    if (event == null) {
                        if (!quiet) log(LogLevel.WARN, "[ROOT INT IN rId=0x%02X] Timeout (${timeoutMs}ms)".format(rId))
                        return@runBlocking null
                    }
                    if (!quiet) {
                        log(LogLevel.RX, "[ROOT INT IN rId=0x%02X len=%d] %s".format(event.reportId, event.data.size, toHexString(event.data)))
                    }
                    event.data
                }
            }
            if (!quiet) log(LogLevel.ERROR, "transferInterrupt: Chưa kết nối Root HIDRAW.")
            return null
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

        return UsbDeviceSummary(
            device = device,
            deviceName = device.deviceName,
            productName = device.productName?.takeIf { it.isNotBlank() } ?: "USB Device",
            manufacturerName = device.manufacturerName?.takeIf { it.isNotBlank() } ?: "Unknown",
            vendorId = device.vendorId,
            productId = device.productId,
            interfaces = interfaces,
            matchedDriver = bestMatch?.first,
            matchedUsbRule = bestMatch?.second
        )
    }

    private fun isLikelyVendorConfigInterface(
        index: Int,
        iface: UsbInterface,
        endpoints: List<UsbEndpointInfo>
    ): Boolean {
        if (iface.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC) return true
        if (iface.interfaceClass != UsbConstants.USB_CLASS_HID) return false
        val isBootKeyboard = iface.interfaceSubclass == 1 && iface.interfaceProtocol == 1
        if (isBootKeyboard) return false
        val hasOut = endpoints.any { it.direction == UsbConstants.USB_DIR_OUT }
        return index >= 1 || hasOut || (iface.interfaceSubclass == 0 && iface.interfaceProtocol == 0)
    }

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
