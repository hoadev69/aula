# Phase 2A.2 — Macro Delay Endianness Fix (`PHASE_2A2_MACRO_ENDIANNESS_FIX.md`)

**Date:** 2026-12-03 | **Defect Fixed:** Defect #1 from `PHASE_2A1_CODE_REVIEW.md`

---

## 1. Nguyên nhân lỗi
Trong `AULA-REL/workspace/analysis/pretty/info-KZTAsXUu.deobf.js` (hàm `s()` tại `idx=414000`), mỗi macro action ghi 4 byte theo thứ tự `F.push(H, E, j, J.code)` với `H = lowBits` (`delayMs & 0xFF`) đứng trước `E = highBits` (`(delayMs >> 8) & 0xFF`) — tức **Little-Endian**. Bản Kotlin Phase 2A ban đầu đã ghi Big-Endian.

## 2. File & Thay đổi Trước / Sau
- **File sửa:** `app/src/main/java/io/github/hoadev69/aulaandroid/protocol/v9proplus/EvisonPacketCodec.kt` (`L295-296` trong `encodeMacroBuffer()`)
- **Trước:**
  ```kotlin
  out[pos++] = ((d shr 8) and 0xFF).toByte()
  out[pos++] = (d and 0xFF).toByte()
  ```
- **Sau:**
  ```kotlin
  out[pos++] = (d and 0xFF).toByte()
  out[pos++] = ((d shr 8) and 0xFF).toByte()
  ```

## 3. Regression Tests & Kết quả thực tế
- **Test bổ sung (`TestEvisonPacketCodec.kt:L98-115`):**
  - `delayMs = 25` → kiểm tra trực tiếp `macroBytes[30..31]` == `19 00`
  - `delayMs = 256` → kiểm tra trực tiếp `macroBytes[34..35]` == `00 01`
  - `delayMs = 500` → kiểm tra trực tiếp `macroBytes[38..39]` == `F4 01`
  - *(Không có decoder macro trong `EvisonPacketCodec` vì upstream cũng chỉ ghi macro bằng `C()`/`setMacroData`; không tạo thêm decoder phục vụ test.)*
- **Kotlin 2.0.20 PSI check (`KtSyntaxCheck`):** `KOTLIN_2_0_20_PSI_CHECKED_FILES=29 ERRORS=0`.
- **12 JVM test suites (`TestLiveApplyKt`):** `command exited with code 0` — `EVISON_PACKET_CODEC_TESTS_PASSED` cùng toàn bộ 11 suite hồi quy đều **PASSED**.

## 4. Giới hạn chưa kiểm chứng
- Chưa chạy `./gradlew assembleDebug` (thiếu Android SDK trên Termux) và chưa kiểm thử trên phần cứng V9 Pro+ thật.
