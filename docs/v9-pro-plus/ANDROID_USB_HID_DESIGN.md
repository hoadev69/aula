# Android USB / HID Design for V9 Pro+ (`ANDROID_USB_HID_DESIGN.md`)

**Target:** `io.github.hoadev69.aulaandroid.usb.UsbHostManager`
**Status:** `SOURCE_VERIFIED` (Android side inspected; V9 Pro+ physical descriptors `UNVERIFIED`)

---

## 1. Current Android USB Infrastructure Capabilities

1. **Interface Discovery (`UsbHostManager.buildDeviceSummary`, `L910-953`):**
   - Enumerates `device.interfaceCount`, extracting `id`, `alternateSetting`, `interfaceClass`, `interfaceSubclass`, `interfaceProtocol`, and `endpoints` (`address`, `direction`, `type`, `maxPacketSize`, `interval`).
   - **Limitation:** Android's `UsbInterface` API does **not** parse HID Report Descriptors (`UsagePage: 0xFF1C`, `Usage: 146`) automatically; selection relies on `UsbDeviceMatch.preferredInterface` or `isLikelyVendorConfigInterface`.
2. **Report ID 4 & Transfer Support (`UsbHostManager`, `L740-854`):**
   - **Control Output Report:** `sendOutputReportControl(reportId = 4, ...)` sends `0x21 / 0x09 / 0x0204` (`wValue = HID_REPORT_TYPE_OUTPUT | 4`, `wIndex = iface.id`).
   - **Interrupt OUT/IN:** `transferInterrupt(...)` sends `txBuf` on `epOut` (`bulkTransfer`) or falls back to `sendOutputReportControl(reportIdFallback = 4, ...)`, then reads one response packet on `epIn` (`bulkTransfer`).
   - **Reusable:** S75 Pro's `UsbHostManager` already provides locking (`transferLock`), permission flow, `Dongle -> USB` upgrade, `USB -> Dongle` fallback, and console logging.

---

## 2. Preserving Native Mouse Input on Android

- Look at `UsbHostManager.isLikelyVendorConfigInterface` (`L955-966`): currently skips `isBootKeyboard` (`class=3, subclass=1, protocol=1`), **not** `isBootMouse` (`class=3, subclass=1, protocol=2`).
- **Rule for V9 Pro+:**
  - Never `claimInterface(iface, true)` on a Boot Mouse interface (`HID 3/1/2`), as `force=true` detaches kernel `usbhid` and freezes Android mouse cursor/clicks.
  - Set explicit `preferredInterface` in `V9ProPlusProfile` once physical USB descriptors are inspected, and guard `isLikelyVendorConfigInterface` against `interfaceSubclass == 1 && (interfaceProtocol == 1 || interfaceProtocol == 2)` when `preferredInterface` is unknown.

---

## 3. Items Requiring Physical V9 Pro+ Descriptor Verification

Before enabling `verified = true` in Phase 4:
1. Exact `UsbInterface` list for `0x320F:0x22B7` (Wired), `0x22BA` (2.4G), and `0x22A0` (8K Dongle) in **Device → USB HID Interfaces**.
2. Which interface index owns the `0xFF1C / 0x92` collection (`epOut`/`epIn` Interrupt vs Control-only).
3. Whether Interrupt OUT/IN packets include Report ID `0x04` as byte `0` (`64`B / `32`B) or omit it (`63`B / `31`B).
4. Whether `SET_REPORT (0x0204)` + `epIn` works if no `epOut` exists.
