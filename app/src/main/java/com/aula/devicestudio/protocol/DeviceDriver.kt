package com.aula.devicestudio.protocol

import com.aula.devicestudio.usb.UsbHostManager

enum class DeviceKind(val label: String) {
    KEYBOARD("Bàn phím"),
    MOUSE("Chuột")
}

enum class LinkRole(val label: String) {
    USB("USB Wired"),
    DONGLE("2.4G Dongle")
}

enum class TransferMode(val label: String) {
    FEATURE_REPORT("Feature Report (0x0300)"),
    INTERRUPT_OUT_IN("Interrupt OUT / IN")
}

data class UsbDeviceMatch(
    val vendorId: Int,
    val productId: Int,
    val role: LinkRole,
    val preferredInterface: Int? = null,
    val preferredUsagePage: Int? = null,
    val reportSize: Int = 64
) {
    val vidHex: String get() = "0x%04X".format(vendorId)
    val pidHex: String get() = "0x%04X".format(productId)
}

data class DeviceProfile(
    val id: String,
    val brand: String,
    val name: String,
    val kind: DeviceKind,
    val protocolName: String,
    val usbIds: List<UsbDeviceMatch>,
    val verified: Boolean,
    val tagline: String,
    val specs: Map<String, String>,
    val features: Set<String>,
    val productMatchRegex: String? = null
)

data class DeviceInfoResult(
    val modelId: String,
    val linkRole: LinkRole,
    val firmware: String? = null,
    val batteryPercent: Int? = null,
    val charging: Boolean = false,
    val notes: List<String> = emptyList(),
    val rawPackets: List<ByteArray> = emptyList()
)

data class OnboardConfigSnapshot(
    val modelId: String,
    val protocolName: String,
    val timestampIso: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val linkRole: LinkRole,
    val rawBlocks: Map<String, ByteArray>,
    val parsedJson: Map<String, Any?>,
    val notes: List<String> = emptyList()
)

data class PacketParseResult(
    val summary: String,
    val fields: Map<String, String> = emptyMap()
)

data class DriverPresetAction(
    val id: String,
    val title: String,
    val description: String,
    val transferMode: TransferMode,
    val reportId: Int = 0,
    val sampleHex: String
)

/**
 * Interface chung cho mọi driver thiết bị AULA trong AulaDeviceStudio.
 * Để thêm thiết bị mới (ví dụ AULA F75, L99, SC900, V9 Pro Plus...), chỉ cần tạo class
 * kế thừa [DeviceDriver] và đăng ký trong [DeviceRegistry].
 */
interface DeviceDriver {
    val profile: DeviceProfile

    /** Đọc thông tin thiết bị (pin qua dongle, trạng thái LED/kết nối qua USB, firmware nếu hỗ trợ). */
    fun readDeviceInfo(transport: UsbHostManager, linkRole: LinkRole): DeviceInfoResult

    /** Đọc / dump cấu hình onboard hiện tại để sao lưu trước khi chỉnh sửa. */
    fun dumpOnboardConfig(transport: UsbHostManager, linkRole: LinkRole): OnboardConfigSnapshot

    /** Ghi / khôi phục cấu hình onboard từ bản snapshot hoặc backup đã lưu. */
    fun writeConfig(
        transport: UsbHostManager,
        linkRole: LinkRole,
        snapshot: OnboardConfigSnapshot
    ): Boolean

    /** Khôi phục cấu hình mặc định của thiết bị. */
    fun restoreDefaults(
        transport: UsbHostManager,
        linkRole: LinkRole,
        fullFactory: Boolean = false
    ): Boolean

    /** Giải mã gói tin TX hoặc RX sang dạng dễ đọc phục vụ debug giao thức. */
    fun parsePacket(packet: ByteArray, isRx: Boolean): PacketParseResult

    /** Danh sách gói tin mẫu / thao tác nhanh hiển thị trên màn hình Raw Test. */
    fun getPresetActions(): List<DriverPresetAction>

    /** Khai báo khả năng đọc/ghi thực tế của từng tính năng trên driver này. */
    fun capabilities(): Map<DeviceFeature, FeatureCapability> = emptyMap()

    /** Áp dụng một tính năng đã được xác minh xuống thiết bị. */
    fun applyFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature,
        value: Any
    ): FeatureApplyOutcome = FeatureApplyOutcome.Unsupported

    /** Đọc giá trị thực tế của một tính năng nếu giao thức hỗ trợ đọc ngược. */
    fun readFeature(
        transport: UsbHostManager,
        linkRole: LinkRole,
        feature: DeviceFeature
    ): FeatureReadOutcome = FeatureReadOutcome.Unsupported
}

enum class FeatureSupport {
    UNSUPPORTED,
    UNKNOWN,
    READ_SUPPORTED,
    WRITE_SUPPORTED,
    READ_WRITE_SUPPORTED;

    val canRead: Boolean get() = this == READ_SUPPORTED || this == READ_WRITE_SUPPORTED
    val canWrite: Boolean get() = this == WRITE_SUPPORTED || this == READ_WRITE_SUPPORTED
}

enum class DeviceFeature(val key: String, val kind: DeviceKind) {
    MOUSE_DPI("dpi", DeviceKind.MOUSE),
    MOUSE_DPI_STAGES("dpi_stages", DeviceKind.MOUSE),
    MOUSE_POLLING_RATE("polling", DeviceKind.MOUSE),
    MOUSE_BUTTONS("buttons", DeviceKind.MOUSE),
    MOUSE_PERFORMANCE("mouse_performance", DeviceKind.MOUSE),
    MOUSE_BATTERY("mouse_battery", DeviceKind.MOUSE),
    KB_LIGHTING("lighting", DeviceKind.KEYBOARD),
    KB_SIDE_BAR("bar_light", DeviceKind.KEYBOARD),
    KB_PER_KEY_RGB("per_key_rgb", DeviceKind.KEYBOARD),
    KB_LIVE_LIGHT("live_light", DeviceKind.KEYBOARD),
    KB_KEYMAP("keymap", DeviceKind.KEYBOARD),
    KB_MACROS("macros", DeviceKind.KEYBOARD),
    KB_SETTINGS("kb_settings", DeviceKind.KEYBOARD),
    KB_SCREEN("screen", DeviceKind.KEYBOARD),
    KB_CLOCK_SYNC("clock_sync", DeviceKind.KEYBOARD)
}

data class FeatureCapability(
    val feature: DeviceFeature,
    val support: FeatureSupport,
    val verified: Boolean,
    val confirmsWrite: Boolean = false
)

sealed class FeatureApplyOutcome {
    data object Confirmed : FeatureApplyOutcome()
    data object SentUnconfirmed : FeatureApplyOutcome()
    data class Failed(val reason: String) : FeatureApplyOutcome()
    data object Unsupported : FeatureApplyOutcome()
}

sealed class FeatureReadOutcome {
    data class Value(val value: Any) : FeatureReadOutcome()
    data class Failed(val reason: String) : FeatureReadOutcome()
    data object Unsupported : FeatureReadOutcome()
}

data class KbLightingConfig(
    val mode: Int,
    val r: Int,
    val g: Int,
    val b: Int,
    val colorful: Boolean,
    val brightness: Int,
    val speed: Int,
    val direction: Int
)

data class KbPerKeyConfig(
    val colors: Map<Int, Triple<Int, Int, Int>>,
    val brightness: Int
)

data class KbKeymapConfig(
    val isFnLayer: Boolean,
    val actions: Map<Int, Any>
)

data class MouseDpiStagesConfig(
    val dpiStages: List<Int>,
    val dpiColors: List<Triple<Int, Int, Int>>,
    val activeStage: Int,
    val stageCount: Int
)

data class MousePerformanceConfig(
    val liftOffMm: Int,
    val motionSync: Boolean,
    val angleSnapping: Boolean,
    val rippleControl: Boolean,
    val clickDebounceMs: Int,
    val sleepSeconds: Int
)

data class MouseButtonsConfig(
    val assignments: Map<Int, String>
)
