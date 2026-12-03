# Phase 2B.0.2.1 — Independent Safety Regression Review (`PHASE_2B0_2_1_SAFETY_REVIEW.md`)

**Review Date:** 2026-12-03 | **Mode:** Read-Only Review (no source/test/build changes)
**Reviewed Code:** `UsbSelectionPolicy.kt:L97-134`, `UsbHostManager.kt:L400-445, L955-966`, `TestUsbSelectionPolicy.kt:L168-206`

---

## 1. Bảng kiểm tra 7 trường hợp bắt buộc

| # | Trường hợp | Kết quả hiện tại trong code | Vị trí code & Test | Phân loại |
|---|---|---|---|---|
| 1 | `preferredId` trỏ đến Boot Mouse (`3/1/2`) | `selectConfigInterfaceIndex()` (`L130-131`) chỉ kiểm tra `it.id == preferredInterfaceId || it.index == preferredInterfaceId` mà **không kiểm tra `it.isLikelyConfig`**, nên vẫn trả về index của Boot Mouse và sẽ gọi `selectInterface()` | `UsbSelectionPolicy.kt:L130-131`; chưa có test case này | **INCORRECT** |
| 2 | `preferredId` trỏ đến Boot Keyboard (`3/1/1`) | Tương tự mục 1: nếu `preferredId` trỏ vào `3/1/1`, nhánh `byId >= 0` vẫn trả về index của Boot Keyboard | `UsbSelectionPolicy.kt:L130-131`; chưa có test case này | **INCORRECT** |
| 3 | `preferredId` trỏ đến Vendor interface hợp lệ | `byId >= 0` trả về đúng index của Vendor interface | `UsbSelectionPolicy.kt:L130-131`; `TestUsbSelectionPolicy.kt:L199-205` | **CORRECT** |
| 4 | `preferredId` không tồn tại (chỉ có Boot HID) | `byId == -1`, rơi xuống `interfaces.indexOfFirst { it.isLikelyConfig }` → trả `-1`, không fallback về `#0` | `UsbSelectionPolicy.kt:L133`; `TestUsbSelectionPolicy.kt:L190-196` | **CORRECT** |
| 5 | `preferredId` trỏ vào Boot HID nhưng có Vendor interface khác | Hiện tại trả về Boot HID (`byId >= 0`); **nếu** lọc `it.isLikelyConfig` ở nhánh `byId`, `byId` sẽ bỏ qua Boot HID và fallback sang Vendor interface hợp lệ (hoặc trả `-1` nếu muốn strict reject `preferredId` không hợp lệ) | `UsbSelectionPolicy.kt:L130-133`; chưa có test | **INCOMPLETE** |
| 6 | Interface `#0` là Boot Mouse (`3/1/2`), `#2` là Vendor (`3/0/0`) | Khi `preferredId == null`, `#0` có `isLikelyConfig=false`, `#2` có `isLikelyConfig=true` → chọn `#2` | `UsbSelectionPolicy.kt:L113-121, 133`; `TestUsbSelectionPolicy.kt:L182-188` | **CORRECT** |
| 7 | Chỉ có Boot Mouse (`3/1/2`) và Boot Keyboard (`3/1/1`) | Cả hai có `isLikelyConfig=false` → trả `-1` khi `preferredId == null` hoặc `preferredId` không tồn tại | `UsbSelectionPolicy.kt:L133`; `TestUsbSelectionPolicy.kt:L190-196` | **CORRECT** |

---

## 2. Kiểm tra vòng đời `openAndClaimBestInterface()` (`UsbHostManager.kt`)

| Hạng mục kiểm tra | Kết quả | Vị trí code | Phân loại |
|---|---|---|---|
| Mọi caller có ngăn claim khi `bestIdx < 0`? | `if (bestIdx >= 0 && selectInterface(bestIdx))` — toán tử `&&` đảm bảo không bao giờ gọi `selectInterface()` khi `bestIdx < 0` | `UsbHostManager.kt:L429` | **CORRECT** |
| Khi thất bại (`bestIdx < 0` hoặc `selectInterface` fail), `UsbDeviceConnection` có đóng đúng? | `synchronized(transferLock) { closeInternal() }` đóng `conn.close()`, giải phóng `claimedInterface`/`secondaryInterface`, xóa `connection`/`activeDevice` | `UsbHostManager.kt:L434, L501-512` | **CORRECT** |
| Fallback connection (Dongle) có được khôi phục an toàn? | `restoreFallbackIfPresent()` xóa `fallbackDeviceId` trước để tránh vòng lặp, kiểm tra `deviceList` & `hasPermission()`, rồi mới mở lại Dongle | `UsbHostManager.kt:L374-382, L435` | **CORRECT** |
| Có interface nào bị claim trước khi xác định `bestIdx`? | Không: `openDevice()` chỉ mở handle, `claimInterface()` chỉ gọi bên trong `selectInterface(bestIdx)` | `UsbHostManager.kt:L404-429` | **CORRECT** |
| S75 Pro Wired & 2.4G có giữ nguyên hành vi? | S75 Pro Wired (`preferredInterface = 3`, `3/0/0`) và 2.4G (`preferredInterface = 3`, `3/0/0`) đều có `isLikelyConfig = true` và `byId == 3` | `S75ProProfile.kt:L35-39` | **CORRECT** |

---

## 3. Khuyến nghị sửa Defect trước Phase 2B
Trong `selectConfigInterfaceIndex()` (`UsbSelectionPolicy.kt:L129-132`), nhánh `byId` phải kiểm tra thêm `it.isLikelyConfig`:
```kotlin
val byId = interfaces.indexOfFirst {
    (it.id == preferredInterfaceId || it.index == preferredInterfaceId) && it.isLikelyConfig
}
```
Với sửa đổi 1 dòng này, `preferredId` trỏ nhầm vào Boot Mouse (`3/1/2`) hoặc Boot Keyboard (`3/1/1`) sẽ không bao giờ được chọn (bỏ qua để tìm `isLikelyConfig` hợp lệ khác, hoặc trả `-1` nếu không có).
