# AULA Device Studio — UX/UI & Animation Specification

Tài liệu đặc tả chuẩn UX/UI và hệ thống chuyển động (Motion & Animation) cho **AULA Device Studio** (Android / Samsung DeX Jetpack Compose), đã được kiểm chứng qua bản giả lập phần cứng tương tác cho **AULA S75 Pro** và **AULA V9 Pro Plus**.

---

## 1. Hệ thống Màu sắc & Bề mặt (Design Tokens)

| Token | Hex | Vai trò |
|---|---|---|
| `Background` | `#0B0D12` | Nền chính toàn ứng dụng |
| `SidebarBg` | `#0D1016` | Nền `AppHeader` (44dp) & `Sidebar` |
| `InputBg` | `#10131A` | Vùng nhập liệu, canvas bàn phím/chuột, nền sub-item |
| `Panel` | `#151922` | Bề mặt `SettingsCard` mặc định |
| `PanelVariant` | `#1B202B` | Bề mặt nổi (active item, chip, tooltip) |
| `PanelHover` | `#222836` | Trạng thái hover trên desktop/DeX |
| `Border` / `BorderLight` | `#282F3B` / `#364050` | Viền 1dp phân tách bề mặt |
| `Primary` / `PrimaryLight` | `#FF5A1F` / `#FF8A4C` | **AULA Orange** — chỉ dùng cho active nav, selected state, primary CTA, focus, progress |
| `AccentGreen` / `AccentAmber` / `AccentRed` | `#22C55E` / `#F59E0B` / `#EF4444` | Trạng thái `APPLIED`/Online, `APPLYING`/Sleep, `FAILED`/Error |

---

## 2. Nguyên tắc Bố cục & Trải nghiệm (UX)

1. **Desktop / DeX First**:
   - `AppHeader` cố định `44.dp` với logo `AULA`, trạng thái bận, nút Rescan, Packet Log và Settings.
   - `Sidebar` bên trái có thể thu gọn mượt (`248.dp` ↔ `68.dp`), sắp xếp thiết bị đang online lên đầu, hiển thị % pin & loại kết nối (`USB` / `2.4G`).
   - `ContentGrid` tự động chia 2 cột khi chiều rộng `>= 820.dp` và gộp 1 cột trên màn hình hẹp.
2. **Trung thực phần cứng (Hardware Honesty)**:
   - Không hiển thị thiết bị chưa verified hoặc tính năng không được firmware hỗ trợ.
   - Mọi thao tác ghi cấu hình đi qua `LiveApplyEngine` với badge trạng thái thời gian thực (`SELECTED` → `PENDING` → `APPLYING` → `APPLIED` / `SENT_UNCONFIRMED` / `READBACK` / `FAILED`).
3. **Khắc phục lỗi bố cục đã phát hiện khi giả lập**:
   - Đảm bảo khung canvas `KeyboardView` có padding an toàn hai bên để các phím mép phải (`Home`, `End`, `→`) không chạm viền.
   - Dùng `maxLines = 1` + `TextOverflow.Ellipsis` cho nhãn pin/VID:PID trên `Sidebar` để tránh rớt dòng `(92%)`.

---

## 3. Hệ thống Chuyển động (Motion & Animation Tokens)

### 3.1. Timing & Easing (`StudioMotion`)
- **Micro (`120 ms`)**: Phản hồi nhấn phím, hover nút nhỏ, chuyển màu viền.
- **Standard (`200 ms`)**: Chuyển tab, đổi màu nền card/option, chuyển trạng thái badge.
- **Layout (`240 ms`)**: Thu gọn/mở rộng `Sidebar`, chuyển đổi giữa các màn hình/tab (`AnimatedContent`).
- **Easing**: `CubicBezierEasing(0.22f, 1f, 0.36f, 1f)` (*EaseOutExpo* — vào nhanh, dừng êm, cảm giác cơ khí chính xác như phần cứng gaming).

### 3.2. Đặc tả Animation từng Thành phần

| Thành phần | Cơ chế Compose | Thông số | Mục đích UX |
|---|---|---|---|
| **Sidebar Collapse** | `animateDpAsState` + `AnimatedVisibility` | `248.dp` ↔ `68.dp`, `240ms` EaseOutExpo | Thu gọn/mở rộng mượt, không giật layout |
| **Sidebar Item & Active Bar** | `animateColorAsState` + `animateFloatAsState` | `160ms` cho nền/viền; thanh cam `3.dp` bên trái | Làm rõ thiết bị đang chọn |
| **Online Status Dot** | `rememberInfiniteTransition` | Alpha `1.0f` ↔ `0.4f`, `1600ms` RepeatMode.Reverse | Báo hiệu thiết bị đang sống/kết nối thực |
| **TabNavigation** | `animateColorAsState` + `animateFloatAsState` | `160ms` màu icon/text; thanh gạch chân cam `scaleX` `0f → 1f` (`200ms`) | Dẫn hướng mắt khi đổi tab |
| **LiveApplyStatusBadge** | `animateColorAsState` + pulse khi `APPLYING` | `200ms` đổi màu; pulse alpha `1.0f ↔ 0.5f` khi đang gửi USB | Phản hồi trực quan tiến trình ghi flash/HID |
| **Screen / Tab Switch** | `AnimatedContent` | `fadeIn(180ms) + slideInVertically { it / 40 }` vs `fadeOut(120ms)` | Chuyển cảnh giữa Home / Device / Tab mượt mà |
| **MouseShell DPI LED** | `animateColorAsState` | `220ms` EaseOutExpo | Phản ánh ngay màu LED DPI đang chọn trên thân chuột |
| **KeyboardView** | Hover border glow + Press feedback | `120ms` highlight keycap & hiển thị mã HID ở header | Trực quan khi vẽ Per-Key RGB hoặc gán phím |
