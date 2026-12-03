package io.github.hoadev69.aulaandroid.protocol.v9proplus

import io.github.hoadev69.aulaandroid.protocol.DeviceDriver
import io.github.hoadev69.aulaandroid.protocol.DeviceFeature
import io.github.hoadev69.aulaandroid.protocol.DeviceInfoResult
import io.github.hoadev69.aulaandroid.protocol.DeviceKind
import io.github.hoadev69.aulaandroid.protocol.DeviceProfile
import io.github.hoadev69.aulaandroid.protocol.DriverPresetAction
import io.github.hoadev69.aulaandroid.protocol.FeatureCapability
import io.github.hoadev69.aulaandroid.protocol.FeatureSupport
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.OnboardConfigSnapshot
import io.github.hoadev69.aulaandroid.protocol.PacketParseResult
import io.github.hoadev69.aulaandroid.protocol.TransferMode
import io.github.hoadev69.aulaandroid.protocol.UsbDeviceMatch
import io.github.hoadev69.aulaandroid.usb.LogLevel
import io.github.hoadev69.aulaandroid.usb.UsbConnectionState
import io.github.hoadev69.aulaandroid.usb.UsbHostManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Khung Driver Placeholder (Stub) cho chuột gaming AULA V9 Pro Plus.
 *
 * HƯỚNG DẪN HOÀN THIỆN KHI CÓ PHẦN CỨNG THẬT:
 * 1. Cắm chuột V9 Pro Plus (dây USB & đầu thu 2.4G) qua cổng OTG vào ứng dụng để ghi nhận
 *    VID/PID thực tế và danh sách UsbInterface/Endpoint.
 * 2. Điền VID/PID thật vào `PROFILE.usbIds` bên dưới (tham khảo các chuột AULA khác trong
 *    `ref-aulatoolkit/src/shared/models/sc900.ts` & `sc390.ts`, thường dùng chipset PixArt/CX/Realtek
 *    với Usage Page vendor `0xFF05` / `0xFF00` hoặc 9/17/64-byte Feature/Interrupt Reports).
 * 3. Bắt gói tin bằng Wireshark (USBPcap) từ phần mềm Windows của AULA V9 Pro Plus để điền
 *    các opcode DPI, Polling Rate, Debounce, LOD, Button Mapping và Battery vào driver này.
 */
class V9ProPlusStubDriver : DeviceDriver {

    override val profile: DeviceProfile = DeviceProfile(
        id = "v9proplus",
        brand = "AULA",
        name = "V9 Pro Plus (Stub)",
        kind = DeviceKind.MOUSE,
        protocolName = "v9-stub",
        usbIds = listOf(
            UsbDeviceMatch(
                vendorId = V9ProPlusProfile.VENDOR_ID,
                productId = V9ProPlusProfile.PID_WIRED,
                role = LinkRole.USB,
                preferredInterface = null,
                reportSize = 64
            ),
            UsbDeviceMatch(
                vendorId = V9ProPlusProfile.VENDOR_ID,
                productId = V9ProPlusProfile.PID_WIRELESS_24G,
                role = LinkRole.DONGLE,
                preferredInterface = null,
                reportSize = 64
            ),
            UsbDeviceMatch(
                vendorId = V9ProPlusProfile.VENDOR_ID,
                productId = V9ProPlusProfile.PID_DONGLE_8K,
                role = LinkRole.DONGLE,
                preferredInterface = null,
                reportSize = 64
            )
        ),
        verified = false,
        tagline = "Placeholder driver cho chuột AULA V9 Pro Plus — sẵn sàng nạp VID/PID & packet",
        specs = mapOf(
            "Loại" to "Gaming Mouse (Stub)",
            "Trạng thái" to "Chưa xác thực VID/PID & opcode",
            "Tham chiếu mẫu" to "Xem SC900 / SC390 trong ref-aulatoolkit"
        ),
        features = setOf("dpi", "buttons", "polling", "battery"),
        productMatchRegex = "V9"
    )

    override fun capabilities(): Map<DeviceFeature, FeatureCapability> = mapOf(
        DeviceFeature.MOUSE_DPI to FeatureCapability(DeviceFeature.MOUSE_DPI, FeatureSupport.UNSUPPORTED, verified = false),
        DeviceFeature.MOUSE_DPI_STAGES to FeatureCapability(DeviceFeature.MOUSE_DPI_STAGES, FeatureSupport.UNSUPPORTED, verified = false),
        DeviceFeature.MOUSE_POLLING_RATE to FeatureCapability(DeviceFeature.MOUSE_POLLING_RATE, FeatureSupport.UNSUPPORTED, verified = false),
        DeviceFeature.MOUSE_BUTTONS to FeatureCapability(DeviceFeature.MOUSE_BUTTONS, FeatureSupport.UNSUPPORTED, verified = false)
    )

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)

    override fun readDeviceInfo(transport: UsbHostManager, linkRole: LinkRole): DeviceInfoResult {
        transport.log(
            LogLevel.WARN,
            "V9ProPlusStubDriver: Chưa có opcode chính thức. Đang chạy thăm dò Feature Report 0x00 / 0x09 (không ghi dữ liệu)."
        )
        val probe00 = transport.receiveFeatureReport(reportId = 0x00, size = 64, timeoutMs = 400)
        val probe09 = transport.receiveFeatureReport(reportId = 0x09, size = 9, timeoutMs = 400)
        return DeviceInfoResult(
            modelId = profile.id,
            linkRole = linkRole,
            notes = listOf(
                "Driver V9 Pro Plus đang ở chế độ Stub (placeholder).",
                "Kết quả thăm dò GET_REPORT(0x00): ${probe00?.let { UsbHostManager.toHexString(it) } ?: "không phản hồi"}",
                "Kết quả thăm dò GET_REPORT(0x09, 9B): ${probe09?.let { UsbHostManager.toHexString(it) } ?: "không phản hồi"}"
            ),
            rawPackets = listOfNotNull(probe00, probe09)
        )
    }

    override fun dumpOnboardConfig(transport: UsbHostManager, linkRole: LinkRole): OnboardConfigSnapshot {
        val connected = transport.connectionState.value as? UsbConnectionState.Connected
        val rawBlocks = linkedMapOf<String, ByteArray>()
        transport.receiveFeatureReport(reportId = 0x00, size = 64, timeoutMs = 400)?.let {
            rawBlocks["probeFeature_0x00"] = it
        }
        transport.receiveFeatureReport(reportId = 0x09, size = 9, timeoutMs = 400)?.let {
            rawBlocks["probeFeature_0x09"] = it
        }
        return OnboardConfigSnapshot(
            modelId = profile.id,
            protocolName = profile.protocolName,
            timestampIso = isoFormat.format(Date()),
            vendorIdHex = connected?.device?.vidHex ?: "0x0000",
            productIdHex = connected?.device?.pidHex ?: "0x0000",
            linkRole = linkRole,
            rawBlocks = rawBlocks,
            parsedJson = mapOf(
                "stub" to true,
                "message" to "Thay bằng cấu trúc DPI/Buttons/Polling thực tế sau khi capture USBPcap."
            ),
            notes = listOf("Stub snapshot: chỉ ghi nhận phản hồi thăm dò an toàn (GET_REPORT).")
        )
    }

    override fun writeConfig(
        transport: UsbHostManager,
        linkRole: LinkRole,
        snapshot: OnboardConfigSnapshot
    ): Boolean {
        transport.log(
            LogLevel.WARN,
            "V9ProPlusStubDriver.writeConfig: Đã chặn ghi tự động vì chưa xác thực giao thức V9 Pro Plus. " +
                "Hãy dùng khung Raw Hex Test để thử nghiệm từng gói tin an toàn."
        )
        return false
    }

    override fun restoreDefaults(
        transport: UsbHostManager,
        linkRole: LinkRole,
        fullFactory: Boolean
    ): Boolean {
        transport.log(
            LogLevel.WARN,
            "V9ProPlusStubDriver.restoreDefaults: Chưa có lệnh Reset mặc định xác thực cho V9 Pro Plus."
        )
        return false
    }

    override fun parsePacket(packet: ByteArray, isRx: Boolean): PacketParseResult {
        return PacketParseResult(
            summary = "V9 Pro Plus Raw ${if (isRx) "RX" else "TX"} (${packet.size} bytes)",
            fields = mapOf(
                "hexPreview" to UsbHostManager.toHexString(packet.copyOf(packet.size.coerceAtMost(16)))
            )
        )
    }

    override fun getPresetActions(): List<DriverPresetAction> {
        return listOf(
            DriverPresetAction(
                id = "v9_probe_zero",
                title = "Thăm dò gói 64B rỗng (Stub)",
                description = "Gửi thử gói 64B toàn 0x00 (hoặc dùng nút Đọc thông tin để GET_REPORT an toàn)",
                transferMode = TransferMode.FEATURE_REPORT,
                reportId = 0,
                sampleHex = UsbHostManager.toHexString(ByteArray(64))
            ),
            DriverPresetAction(
                id = "v9_probe_incott_like",
                title = "Mẫu 9B giống SC900/Incott (rId 0x09)",
                description = "Khung 9-byte tham khảo từ SC900 (09 <cmd> ...) để đối chiếu khi dò chuột PixArt",
                transferMode = TransferMode.FEATURE_REPORT,
                reportId = 0x09,
                sampleHex = "09 01 00 00 00 00 00 00 00"
            )
        )
    }
}
