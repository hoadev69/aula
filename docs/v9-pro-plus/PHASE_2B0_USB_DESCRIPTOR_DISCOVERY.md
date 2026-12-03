# Phase 2B.0 — USB Descriptor Discovery Plan (`PHASE_2B0_USB_DESCRIPTOR_DISCOVERY.md`)

**Date:** 2026-12-03 | **Mode:** Read-Only Audit & Planning (no transport/driver changes)

---

## 1. Khả năng đọc Descriptor hiện có của AULA Android

Kiểm tra từ `UsbHostManager.kt` (`buildDeviceSummary`, `L910-953`) và UI chẩn đoán (`MouseShell.kt`, `AppI18n.kt:L987`):
- **Đọc được mà KHÔNG cần `claimInterface`:**
  - `vendorId`, `productId`, `productName`, `manufacturerName`, `deviceName`
  - Danh sách `UsbInterfaceInfo`: `index`, `id`, `alternateSetting`, `interfaceClass` (`HID=3`, `Vendor=255`), `interfaceSubclass`, `interfaceProtocol` (`1`=Keyboard, `2`=Mouse, `0`=None)
  - Danh sách `UsbEndpointInfo`: `address` (`0x81`, `0x02`...), `direction` (`IN`/`OUT`), `type` (`INT`/`BULK`/`CTRL`), `maxPacketSize`, `interval`
- **KHÔNG đọc được từ `UsbDevice`/`UsbInterface` chuẩn:**
  - HID Report Descriptor (`UsagePage = 0xFF1C`, `Usage = 146`, danh sách `Report ID = 4` và độ dài `63`/`31` byte) không được Android `UsbInterface` tự parse.
  - Khả năng phân biệt Boot Mouse (`3/1/2`): `UsbHostManager.isLikelyVendorConfigInterface` (`L955-966`) hiện **chỉ chặn `3/1/1` (Boot Keyboard)** và **chưa chặn `3/1/2` (Boot Mouse)**.

---

## 2. Bảng Descriptor cần thu thập từ phần cứng thật

| Chế độ kết nối | VID:PID | Interface `#` | Class / Sub / Proto | Endpoints (`Addr / Dir / Type / MPS`) | Cần xác nhận cho Phase 2B |
|---|---|---|---|---|---|
| **USB Wired** | `0x320F:0x22B7` | `TBD` | `TBD` | `TBD` | Interface nào không phải `3/1/2` (Boot Mouse) & không phải `3/1/1`, có `epOut`+`epIn` hoặc `SET_REPORT` |
| **2.4G Wireless** | `0x320F:0x22BA` | `TBD` | `TBD` | `TBD` | Interface vendor/collection & kích thước packet (`32`B vs `31`B) |
| **8K Dongle** | `0x320F:0x22A0` | `TBD` | `TBD` | `TBD` | Interface vendor/collection & độ dài packet tối đa |

---

## 3. Phương pháp thu thập an toàn trên Android (Read-Only)

1. Mở AULA Android (hiện `V9ProPlusStubDriver` có `verified = false` nên app sẽ **không tự claim** `0x320F`).
2. Cắm lần lượt V9 Pro+ qua OTG ở 3 chế độ (`Wired 0x22B7`, `2.4G 0x22BA`, `8K Dongle 0x22A0`).
3. Mở tab **Device → USB HID Interfaces** (hoặc **Logs**) để ghi nhận đầy đủ `id`, `interfaceClass/Subclass/Protocol`, và `endpoints` của mọi interface.
4. Tuyệt đối không bấm claim interface `3/1/2` với `force=true` trong lúc thử nghiệm.

---

## 4. Rủi ro khi Claim USB Interface

1. **Mất điều khiển chuột Android:** Nếu `claimInterface(iface, true)` nhầm vào interface Boot Mouse (`HID 3/1/2`), kernel `usbhid` sẽ bị tách và con trỏ chuột trên Android sẽ ngừng hoạt động.
2. **Nhận nhầm model cùng PID:** `0x320F:0x22B7` và `0x22BA` dùng chung cho `V9`, `V9+`, `V9Pro`, `V9Pro+`, `V9Max+`, `V9Ultra+`, `X9`; cần đối chiếu `productName` và `getBaseInfo` (`cmd=0x03`, `configId` byte `7`).
3. **Sai định dạng Report ID `4`:** Cần biết `bulkTransfer` (Interrupt OUT) có bắt buộc byte `0 = 0x04` (`64`B/`32`B) hay dùng `controlTransfer SET_REPORT (0x0204)` (`63`B/`31`B).

---

## 5. Tiêu chí đủ điều kiện bắt đầu Phase 2B

1. Có bảng descriptor thực tế đầy đủ cho ít nhất `0x320F:0x22B7` (Wired) và `0x22BA` hoặc `0x22A0` (2.4G/8K).
2. Xác định rõ `preferredInterface` không trùng `3/1/2` (Boot Mouse) hoặc `3/1/1` (Boot Keyboard).
3. Bổ sung guard chặn `isBootMouse (3/1/2)` trong `UsbHostManager.isLikelyVendorConfigInterface` trước khi cho phép `DeviceRegistry` khớp `0x320F`.
