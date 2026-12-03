# Phase 2B.0.2.2 — Fix Preferred Boot HID Bypass (`PHASE_2B0_2_2_PREFERRED_INTERFACE_FIX.md`)

**Date:** 2026-12-03 | **Resolves:** `INCORRECT` Cases #1 & #2 and `INCOMPLETE` Case #5 from `PHASE_2B0_2_1_SAFETY_REVIEW.md`

---

## 1. Nguyên nhân lỗi
Trong `UsbSelectionPolicy.selectConfigInterfaceIndex()` (`L129-132`), nhánh `byId` trước đây chỉ kiểm tra `it.id == preferredInterfaceId || it.index == preferredInterfaceId` mà không kiểm tra `it.isLikelyConfig`. Nếu `preferredInterfaceId` trỏ nhầm vào Boot Mouse (`3/1/2`) hoặc Boot Keyboard (`3/1/1`), hàm vẫn trả về index của Boot HID đó.

## 2. Thay đổi đã thực hiện
- **`app/src/main/java/io/github/hoadev69/aulaandroid/usb/UsbSelectionPolicy.kt` (`L129-133`):**
  ```kotlin
  val byId = interfaces.indexOfFirst {
      (it.id == preferredInterfaceId || it.index == preferredInterfaceId) && it.isLikelyConfig
  }
  ```
  - Khi `preferredInterfaceId` trỏ vào Boot Keyboard (`3/1/1`) hoặc Boot Mouse (`3/1/2`) (`isLikelyConfig == false`), `byId` bỏ qua và rơi xuống `interfaces.indexOfFirst { it.isLikelyConfig }` (chọn Vendor interface hợp lệ khác nếu có, hoặc trả `-1` nếu không có).

## 3. Kết quả Regression Tests & Tổng thể
- **Kotlin 2.0.20 PSI AST check (`KtSyntaxCheck`):** `KOTLIN_2_0_20_PSI_CHECKED_FILES=29 ERRORS=0`.
- **12 JVM test suites (`TestLiveApplyKt`):** **12/12 PASSED** (`USB_SELECTION_POLICY_TESTS_PASSED` và toàn bộ 11 suite còn lại):
  - Preferred ID trỏ Boot Mouse (`3/1/2`) trên thiết bị boot-only → trả `-1` (`PASSED`).
  - Preferred ID trỏ Boot Keyboard (`3/1/1`) trên thiết bị boot-only → trả `-1` (`PASSED`).
  - Preferred ID trỏ Boot Mouse/Keyboard trên thiết bị composite có Vendor `#2` → bỏ qua Boot HID và chọn `#2` (`PASSED`).
  - Preferred ID trỏ Vendor interface (`preferredInterfaceId = 3` trên S75 Pro Wired & 2.4G) → vẫn chọn `#3` (`PASSED`).
  - Preferred ID không tồn tại trên boot-only / chỉ có Boot HID → trả `-1` (`PASSED`).
  - Composite `#0 = Boot Mouse`, `#2 = Vendor` → chọn `#2` (`PASSED`).

## 4. Giới hạn chưa xác minh
- Chưa chạy `./gradlew assembleDebug` (thiếu Android SDK trên Termux) và chưa kiểm thử trên phần cứng thật.
