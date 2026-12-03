# Phase 2B.0.1 — Boot Mouse Safety Audit (`PHASE_2B0_1_MOUSE_INTERFACE_SAFETY.md`)

**Date:** 2026-12-03 | **Mode:** Read-Only Audit & Test Plan (no source code modified)

---

## 1. Truy vết `isLikelyVendorConfigInterface()` trong `UsbHostManager.kt`

| Vị trí | Vai trò | Tác động đến lựa chọn interface |
|---|---|---|
| `UsbHostManager.kt:L49` | `UsbInterfaceInfo.isLikelyConfigInterface: Boolean` | Cờ đánh dấu interface ứng viên cấu hình |
| `UsbHostManager.kt:L935` | `buildDeviceSummary()` | Gán `isLikelyConfigInterface = isLikelyVendorConfigInterface(idx, iface, endpoints)` cho từng interface |
| `UsbHostManager.kt:L955-966` | `isLikelyVendorConfigInterface()` | **Lỗ hổng:** chỉ chặn `isBootKeyboard (3/1/1)`, **không chặn Boot Mouse (`3/1/2`)**; nếu `index >= 1` trên `3/1/2` vẫn trả `true` |
| `UsbHostManager.kt:L426` | `openAndClaimBestInterface()` (fallback khi `preferredId` không khớp) | Chọn `indexOfFirst { it.isLikelyConfigInterface }.coerceAtLeast(0)` |
| `UsbHostManager.kt:L429` | `openAndClaimBestInterface()` (khi `preferredId == null`) | Chọn `indexOfFirst { it.isLikelyConfigInterface }.let { if (it >= 0) it else 0 }` |

*(Tham chiếu đối chiếu: `acquireSecondaryOutInInterface()` tại `UsbHostManager.kt:L538-541` đã chặn cả `protocol == 1 || protocol == 2` khi `subclass == 1`, nhưng `isLikelyVendorConfigInterface()` chưa có.)*

---

## 2. Quy tắc nhận diện chuẩn cho thiết bị Composite

1. **Boot Keyboard (`class = 3, subclass = 1, protocol = 1`):** `false` — không bao giờ tự chọn làm vendor config interface.
2. **Boot Mouse (`class = 3, subclass = 1, protocol = 2`):** `false` — không bao giờ tự chọn làm vendor config interface (tránh `claimInterface(..., true)` làm đơ con trỏ chuột Android).
3. **Vendor-Specific Config Interface (giữ nguyên hợp lệ trên composite):**
   - `interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC (255)` → `true`
   - `interfaceClass == UsbConstants.USB_CLASS_HID (3)` với `!(subclass == 1 && (protocol == 1 || protocol == 2))` và (`(subclass == 0 && protocol == 0)` hoặc `hasOut` hoặc `index >= 1`) → `true`.
4. **Rủi ro fallback `0` (`L426, L429`):** Nếu thiết bị không khớp `preferredId` và không có interface nào `isLikelyConfigInterface == true`, `.coerceAtLeast(0)` / `else 0` vẫn rơi về interface `#0` (thường là Boot Keyboard/Mouse). Khi triển khai fix ở Phase 2B, nếu `bestIdx < 0` cần fail an toàn thay vì claim `#0`.

---

## 3. Kế hoạch Unit Test đề xuất (Pure-Kotlin, chạy ở Phase 2B)

Tách logic đánh giá interface ra pure-Kotlin (ví dụ trong `UsbSelectionPolicy.kt`) và kiểm thử các ca:
1. `#0: HID 3/1/1` (Boot Keyboard), `#1: HID 3/1/2` (Boot Mouse), `#2: HID 3/0/0` → **chọn `#2`**, cả `#0` và `#1` đều `isLikelyConfigInterface == false`.
2. Chuột composite `#0: HID 3/1/2` (Boot Mouse), `#1: HID 3/1/1` (Keyboard/Macro), `#2: HID 3/0/0 IN+OUT` → **chọn `#2`**, bỏ qua `#0` và `#1`.
3. Thiết bị chỉ có `#0: HID 3/1/2` (Boot Mouse, không có vendor interface) với `preferredInterface = null` → **trả `-1` / từ chối claim**, không fallback về `#0`.
4. S75 Pro USB Wired (`0x0C45:0x800A`, `preferredInterface = 3`) → vẫn chọn `#3`, không ảnh hưởng S75 Pro.
5. Thiết bị có `USB_CLASS_VENDOR_SPEC (255)` ở `#0` hoặc `#2` → vẫn được nhận diện hợp lệ (`true`).
