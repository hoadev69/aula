package io.github.hoadev69.aulaandroid.protocol

import io.github.hoadev69.aulaandroid.protocol.s75pro.S75ProDriver
import io.github.hoadev69.aulaandroid.protocol.v9proplus.V9ProPlusStubDriver

/**
 * Sổ đăng ký trung tâm cho tất cả thiết bị được AulaDeviceStudio hỗ trợ.
 *
 * Muốn thêm model mới (ví dụ F75, L99, SC900, hoặc hoàn thiện V9 Pro Plus), chỉ cần:
 * 1. Tạo Profile & Driver cài đặt interface [DeviceDriver].
 * 2. Thêm instance của driver đó vào danh sách [drivers] bên dưới.
 */
object DeviceRegistry {

    // Known drivers, including stubs that are not implemented yet (kept for future work).
    private val knownDrivers: List<DeviceDriver> = listOf(
        S75ProDriver(),
        V9ProPlusStubDriver()
    )

    // Only drivers with an implemented protocol (profile.verified) are exposed to the UI and to USB matching.
    private val drivers: List<DeviceDriver> = knownDrivers.filter { it.profile.verified }

    fun allDrivers(): List<DeviceDriver> = drivers

    fun findById(modelId: String): DeviceDriver? =
        drivers.firstOrNull { it.profile.id.equals(modelId, ignoreCase = true) }

    /**
     * Tìm các driver và rule USB khớp với VID/PID (và tùy chọn productName để phân biệt các model dùng chung dongle).
     */
    fun matchDevice(
        vendorId: Int,
        productId: Int,
        productName: String? = null
    ): List<Pair<DeviceDriver, UsbDeviceMatch>> {
        val exact = mutableListOf<Pair<DeviceDriver, UsbDeviceMatch>>()
        for (driver in drivers) {
            for (rule in driver.profile.usbIds) {
                if (rule.vendorId == vendorId && rule.productId == productId) {
                    exact.add(driver to rule)
                }
            }
        }
        if (exact.size <= 1 || productName.isNullOrBlank()) return exact

        val named = exact.filter { (driver, _) ->
            val pattern = driver.profile.productMatchRegex ?: return@filter false
            Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(productName)
        }
        return named.ifEmpty { exact }
    }
}
