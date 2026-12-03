# Phase 2B.0.2 — USB Interface Safety Fix (`PHASE_2B0_2_INTERFACE_SAFETY_FIX.md`)

**Date:** 2026-12-03 | **Branch:** `docs/readme-release-preparation` (uncommitted working tree changes)

---

## 1. Nguyên nhân & Vị trí lỗi
1. **`UsbHostManager.isLikelyVendorConfigInterface()` (`L955-966`):** Trước đây chỉ loại trừ Boot Keyboard (`3/1/1`), không loại trừ Boot Mouse (`3/1/2`), nên các interface Boot Mouse ở `index >= 1` bị đánh dấu `isLikelyConfigInterface = true`.
2. **`UsbHostManager.openAndClaimBestInterface()` (`L422-431`):** Khi `preferredId` không tìm thấy hoặc `preferredId == null` và không có interface `isLikelyConfigInterface`, nhánh `.coerceAtLeast(0)` / `else 0` tự động fallback về interface `#0` (thường là Boot Keyboard/Mouse).

## 2. Các file đã sửa
- `app/src/main/java/io/github/hoadev69/aulaandroid/usb/UsbSelectionPolicy.kt`:
  - Thêm `isLikelyConfigInterfaceDescriptor(...)`: giữ nguyên `Vendor (255)` và `HID (3)` non-boot (`index >= 1 || hasOut || (3/0/0)`), loại trừ tuyệt đối cả `Boot Keyboard (3/1/1)` và `Boot Mouse (3/1/2)`.
  - Thêm `selectConfigInterfaceIndex(...)`: trả về `-1` khi không có `preferredId` khớp và không có ứng viên `isLikelyConfig` hợp lệ (không fallback về `#0`).
- `app/src/main/java/io/github/hoadev69/aulaandroid/usb/UsbHostManager.kt`:
  - `isLikelyVendorConfigInterface()` ủy quyền sang `isLikelyConfigInterfaceDescriptor(...)`.
  - `openAndClaimBestInterface()` dùng `selectConfigInterfaceIndex(...)`: nếu `bestIdx < 0`, không gọi `selectInterface()`, đóng kết nối, khôi phục fallback (nếu có) hoặc chuyển trạng thái `UsbConnectionState.Failed(..., "No valid vendor/HID config interface found")`.

## 3. Kiểm thử & Kết quả
- **Kotlin 2.0.20 PSI AST check (`KtSyntaxCheck`):** `KOTLIN_2_0_20_PSI_CHECKED_FILES=29 ERRORS=0`.
- **12 JVM test suites (`TestLiveApplyKt`):** **12/12 PASSED**, trong đó `USB_SELECTION_POLICY_TESTS_PASSED` kiểm thử trực tiếp:
  1. Loại trừ Boot Keyboard (`3/1/1`) ở `index = 0` và `index >= 1` có `OUT`.
  2. Loại trừ Boot Mouse (`3/1/2`) ở `index = 0` và `index >= 1` có `OUT`.
  3. Giữ lại `Vendor (255)` và `HID non-boot (3/0/0)`.
  4. Thiết bị composite có Boot Mouse ở `#0`, Keyboard ở `#1`, Vendor HID ở `#2` → chọn `#2`.
  5. Thiết bị chỉ có Boot Mouse / Boot Keyboard (`preferredId == null` hoặc `preferredId = 5` không tồn tại) → trả `-1`, không fallback về `#0`.
  6. `preferredId` hợp lệ (`3`) trên S75 Pro → vẫn chọn `#3`.
- **Ảnh hưởng thiết bị hiện có:** S75 Pro USB Wired (`preferredInterface = 3`) và 2.4G Dongle (`preferredInterface = 3`) vẫn khớp trực tiếp `byId == 3`, không thay đổi hành vi.

## 4. Giới hạn chưa kiểm chứng
- Chưa chạy `./gradlew assembleDebug` (thiếu Android SDK trên Termux) và chưa kiểm thử trên phần cứng V9 Pro+ thật.
