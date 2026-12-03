package io.github.hoadev69.aulaandroid.usb

import io.github.hoadev69.aulaandroid.protocol.LinkRole

data class UsbCandidate(
    val deviceId: Int,
    val driverId: String?,
    val linkRole: LinkRole
)

sealed class UsbScanPlan {
    data object None : UsbScanPlan()
    data object DisconnectStale : UsbScanPlan()
    data class Connect(val targetDeviceId: Int, val isUpgradeFromDongle: Boolean) : UsbScanPlan()
}

fun linkRolePriority(role: LinkRole): Int = when (role) {
    LinkRole.USB -> 0
    LinkRole.DONGLE -> 1
}

/**
 * Pure connection-selection policy:
 * 1. Explicit priority: LinkRole.USB > LinkRole.DONGLE.
 * 2. Allows controlled Dongle -> USB upgrade for the same driver.
 * 3. Never downgrades active USB to Dongle or duplicates an active/awaiting device.
 */
fun planUsbScan(
    activeConnected: UsbCandidate?,
    activeAwaiting: UsbCandidate?,
    candidates: List<UsbCandidate>,
    preferredDeviceId: Int?,
    deniedDeviceIds: Set<Int>,
    userInitiated: Boolean
): UsbScanPlan {
    if (activeConnected != null && candidates.none { it.deviceId == activeConnected.deviceId }) {
        return UsbScanPlan.DisconnectStale
    }

    val supported = candidates
        .filter { it.driverId != null }
        .sortedWith(compareBy<UsbCandidate> { linkRolePriority(it.linkRole) }.thenBy { it.deviceId })

    if (preferredDeviceId != null) {
        val attached = supported.firstOrNull { it.deviceId == preferredDeviceId } ?: return UsbScanPlan.None
        if (activeConnected != null) {
            if (attached.deviceId == activeConnected.deviceId) return UsbScanPlan.None
            val canUpgrade = activeConnected.linkRole == LinkRole.DONGLE &&
                attached.linkRole == LinkRole.USB &&
                attached.driverId == activeConnected.driverId
            if (!canUpgrade) return UsbScanPlan.None
            if (!userInitiated && attached.deviceId in deniedDeviceIds) return UsbScanPlan.None
            return UsbScanPlan.Connect(attached.deviceId, isUpgradeFromDongle = true)
        }
        if (activeAwaiting != null) {
            if (attached.deviceId == activeAwaiting.deviceId) return UsbScanPlan.None
            val canUpgradePending = activeAwaiting.linkRole == LinkRole.DONGLE &&
                attached.linkRole == LinkRole.USB &&
                attached.driverId == activeAwaiting.driverId
            if (!canUpgradePending) return UsbScanPlan.None
            if (!userInitiated && attached.deviceId in deniedDeviceIds) return UsbScanPlan.None
            return UsbScanPlan.Connect(attached.deviceId, isUpgradeFromDongle = false)
        }
        if (!userInitiated && attached.deviceId in deniedDeviceIds) return UsbScanPlan.None
        return UsbScanPlan.Connect(attached.deviceId, isUpgradeFromDongle = false)
    }

    val eligible = supported.filter { userInitiated || it.deviceId !in deniedDeviceIds }
    val best = eligible.firstOrNull() ?: return UsbScanPlan.None

    if (activeConnected != null) {
        val canUpgrade = activeConnected.linkRole == LinkRole.DONGLE &&
            best.linkRole == LinkRole.USB &&
            best.driverId == activeConnected.driverId
        return if (canUpgrade) UsbScanPlan.Connect(best.deviceId, isUpgradeFromDongle = true) else UsbScanPlan.None
    }
    if (activeAwaiting != null) {
        if (!userInitiated &&
            !(activeAwaiting.linkRole == LinkRole.DONGLE &&
                best.linkRole == LinkRole.USB &&
                best.driverId == activeAwaiting.driverId)
        ) {
            return UsbScanPlan.None
        }
        if (best.deviceId == activeAwaiting.deviceId && !userInitiated) return UsbScanPlan.None
    }
    return UsbScanPlan.Connect(best.deviceId, isUpgradeFromDongle = false)
}

/**
 * Sidebar selection helper:
 * - If [activeDriverId] already matches [clickedDriverId], returns null (keep current active transport!).
 * - Otherwise picks the highest-priority discovered candidate (USB > Dongle) for [clickedDriverId].
 */
private const val USB_CLASS_HID_CONST = 3
private const val USB_CLASS_VENDOR_SPEC_CONST = 255

data class UsbInterfaceCandidate(
    val index: Int,
    val id: Int,
    val isLikelyConfig: Boolean
)

/**
 * Identifies vendor/HID config interfaces while excluding Boot Keyboard (3/1/1) and Boot Mouse (3/1/2).
 */
fun isLikelyConfigInterfaceDescriptor(
    index: Int,
    interfaceClass: Int,
    interfaceSubclass: Int,
    interfaceProtocol: Int,
    hasOutEndpoint: Boolean
): Boolean {
    if (interfaceClass == USB_CLASS_VENDOR_SPEC_CONST) return true
    if (interfaceClass != USB_CLASS_HID_CONST) return false
    val isBootHid = interfaceSubclass == 1 && (interfaceProtocol == 1 || interfaceProtocol == 2)
    if (isBootHid) return false
    return index >= 1 || hasOutEndpoint || (interfaceSubclass == 0 && interfaceProtocol == 0)
}

/**
 * Selects the best config interface index, or -1 if none is valid (never falls back to #0 blindly).
 */
fun selectConfigInterfaceIndex(
    interfaces: List<UsbInterfaceCandidate>,
    preferredInterfaceId: Int?
): Int {
    if (preferredInterfaceId != null) {
        val byId = interfaces.indexOfFirst {
            (it.id == preferredInterfaceId || it.index == preferredInterfaceId) && it.isLikelyConfig
        }
        if (byId >= 0) return byId
    }
    return interfaces.indexOfFirst { it.isLikelyConfig }
}

fun selectSidebarTargetDeviceId(
    activeDriverId: String?,
    clickedDriverId: String,
    candidates: List<UsbCandidate>
): Int? {
    if (activeDriverId == clickedDriverId) return null
    return candidates
        .filter { it.driverId == clickedDriverId }
        .sortedWith(compareBy<UsbCandidate> { linkRolePriority(it.linkRole) }.thenBy { it.deviceId })
        .firstOrNull()
        ?.deviceId
}

const val HID_REPORT_DESCRIPTOR_NOT_AVAILABLE = "NOT_AVAILABLE"

data class UsbEndpointSnapshot(
    val address: Int,
    val addressHex: String,
    val direction: String,
    val type: String,
    val maxPacketSize: Int,
    val interval: Int
)

data class UsbInterfaceSnapshot(
    val index: Int,
    val id: Int,
    val alternateSetting: Int,
    val interfaceClass: Int,
    val interfaceSubclass: Int,
    val interfaceProtocol: Int,
    val classification: String,
    val isLikelyConfigInterface: Boolean,
    val configSelectionStatus: String,
    val endpoints: List<UsbEndpointSnapshot>
)

data class UsbDeviceDescriptorSnapshot(
    val deviceId: Int,
    val deviceName: String,
    val vidHex: String,
    val pidHex: String,
    val productName: String,
    val manufacturerName: String?,
    val matchedDriverId: String?,
    val hidReportDescriptorStatus: String = HID_REPORT_DESCRIPTOR_NOT_AVAILABLE,
    val interfaces: List<UsbInterfaceSnapshot>
)

/** Classifies a USB interface into Boot Keyboard, Boot Mouse, HID Non-Boot, Vendor-Specific, or Other. */
fun classifyUsbInterface(
    interfaceClass: Int,
    interfaceSubclass: Int,
    interfaceProtocol: Int
): String = when {
    interfaceClass == USB_CLASS_HID_CONST && interfaceSubclass == 1 && interfaceProtocol == 1 -> "BOOT_KEYBOARD (3/1/1)"
    interfaceClass == USB_CLASS_HID_CONST && interfaceSubclass == 1 && interfaceProtocol == 2 -> "BOOT_MOUSE (3/1/2)"
    interfaceClass == USB_CLASS_HID_CONST -> "HID_NON_BOOT"
    interfaceClass == USB_CLASS_VENDOR_SPEC_CONST -> "VENDOR_SPECIFIC"
    else -> "OTHER_CLASS_$interfaceClass"
}

/** Returns whether an interface is claimed, eligible, or excluded from config selection. */
fun interfaceConfigSelectionStatus(isLikelyConfig: Boolean, isClaimed: Boolean): String = when {
    isClaimed -> "SELECTED_CONFIG"
    isLikelyConfig -> "ELIGIBLE_CONFIG"
    else -> "EXCLUDED_FROM_CONFIG"
}

private fun escapeJson(value: String): String = buildString(value.length + 4) {
    for (ch in value) {
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
        }
    }
}

/** Serializes collected USB device, interface, and endpoint descriptors to formatted JSON. */
fun buildUsbDescriptorsJson(devices: List<UsbDeviceDescriptorSnapshot>): String {
    val sb = StringBuilder()
    sb.append("{\n")
    sb.append("  \"hidReportDescriptor\": \"").append(HID_REPORT_DESCRIPTOR_NOT_AVAILABLE).append("\",\n")
    sb.append("  \"deviceCount\": ").append(devices.size).append(",\n")
    sb.append("  \"devices\": [")
    if (devices.isNotEmpty()) sb.append('\n')
    devices.forEachIndexed { dIdx, dev ->
        sb.append("    {\n")
        sb.append("      \"deviceId\": ").append(dev.deviceId).append(",\n")
        sb.append("      \"deviceName\": \"").append(escapeJson(dev.deviceName)).append("\",\n")
        sb.append("      \"vidHex\": \"").append(escapeJson(dev.vidHex)).append("\",\n")
        sb.append("      \"pidHex\": \"").append(escapeJson(dev.pidHex)).append("\",\n")
        sb.append("      \"productName\": \"").append(escapeJson(dev.productName)).append("\",\n")
        sb.append("      \"manufacturerName\": ").append(dev.manufacturerName?.let { "\"${escapeJson(it)}\"" } ?: "null").append(",\n")
        sb.append("      \"matchedDriverId\": ").append(dev.matchedDriverId?.let { "\"${escapeJson(it)}\"" } ?: "null").append(",\n")
        sb.append("      \"hidReportDescriptor\": \"").append(escapeJson(dev.hidReportDescriptorStatus)).append("\",\n")
        sb.append("      \"interfaces\": [")
        if (dev.interfaces.isNotEmpty()) sb.append('\n')
        dev.interfaces.forEachIndexed { iIdx, iface ->
            sb.append("        {\n")
            sb.append("          \"index\": ").append(iface.index).append(",\n")
            sb.append("          \"id\": ").append(iface.id).append(",\n")
            sb.append("          \"alternateSetting\": ").append(iface.alternateSetting).append(",\n")
            sb.append("          \"class\": ").append(iface.interfaceClass).append(",\n")
            sb.append("          \"subclass\": ").append(iface.interfaceSubclass).append(",\n")
            sb.append("          \"protocol\": ").append(iface.interfaceProtocol).append(",\n")
            sb.append("          \"classification\": \"").append(escapeJson(iface.classification)).append("\",\n")
            sb.append("          \"isLikelyConfigInterface\": ").append(iface.isLikelyConfigInterface).append(",\n")
            sb.append("          \"configSelectionStatus\": \"").append(escapeJson(iface.configSelectionStatus)).append("\",\n")
            sb.append("          \"endpoints\": [")
            if (iface.endpoints.isNotEmpty()) sb.append('\n')
            iface.endpoints.forEachIndexed { eIdx, ep ->
                sb.append("            {\n")
                sb.append("              \"address\": ").append(ep.address).append(",\n")
                sb.append("              \"addressHex\": \"").append(escapeJson(ep.addressHex)).append("\",\n")
                sb.append("              \"direction\": \"").append(escapeJson(ep.direction)).append("\",\n")
                sb.append("              \"type\": \"").append(escapeJson(ep.type)).append("\",\n")
                sb.append("              \"maxPacketSize\": ").append(ep.maxPacketSize).append(",\n")
                sb.append("              \"interval\": ").append(ep.interval).append("\n")
                sb.append("            }")
                if (eIdx < iface.endpoints.lastIndex) sb.append(',')
                sb.append('\n')
            }
            if (iface.endpoints.isNotEmpty()) sb.append("          ")
            sb.append("]\n")
            sb.append("        }")
            if (iIdx < dev.interfaces.lastIndex) sb.append(',')
            sb.append('\n')
        }
        if (dev.interfaces.isNotEmpty()) sb.append("      ")
        sb.append("]\n")
        sb.append("    }")
        if (dIdx < devices.lastIndex) sb.append(',')
        sb.append('\n')
    }
    if (devices.isNotEmpty()) sb.append("  ")
    sb.append("]\n")
    sb.append("}\n")
    return sb.toString()
}
