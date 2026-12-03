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
