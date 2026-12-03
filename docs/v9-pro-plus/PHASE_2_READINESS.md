# Phase 2 Readiness Assessment (`PHASE_2_READINESS.md`)

**Assessment Date:** 2026-12-03
**Overall Readiness:** **PARTIALLY READY** (Ready for pure-Kotlin `EvisonPacketCodec` + unit/mock tests; **blocked from hardware enablement** until physical V9 Pro+ USB descriptors are captured)

---

## 1. What Is Resolved (`SOURCE_VERIFIED`)
- **Evison XOR Question Resolved:** `_0()` / `X0[0]` is called **only** inside `upgradeFirmware()` (`info-KZTAsXUu.deobf.js` offsets `499791`, `499816`). Normal `q0` commands (`0x01, 0x02, 0x03, 0x05, 0x06, 0x07, 0x08, 0x09, 0x15, 0x1A, 0xAA, 0xB3`) are **unencrypted**.
- **Exact Byte-Level Spec Resolved:** `128`B profile offsets, `33`B key matrix, `0x15` macro binary format, `63`B/`31`B framing, and DPI `step: 50` vs UI `step: 100` conflict documented.
- **Android USB Infrastructure Audited:** `UsbHostManager` supports `controlTransfer(0x0204)` and `transferInterrupt()`, and needs a `isBootMouse (3/1/2)` guard in `isLikelyVendorConfigInterface`.

---

## 2. Remaining Blockers Before Enabling `V9ProPlusDriver` (`verified = true`)
1. **Physical USB Interface Descriptor Capture (`0x320F:0x22B7` / `0x22BA` / `0x22A0`):** Must plug V9 Pro+ into Android (`Device → USB HID Interfaces`) to identify the exact interface index for `UsagePage 0xFF1C / Usage 146` and verify whether Report ID `0x04` is prepended in Interrupt OUT/IN or passed via `SET_REPORT`.
2. **DPI Step Decision:** Confirm whether Android UI exposes `step = 50` (hardware/SDK max precision) or `step = 100` (desktop `dpi-s5AT9NEK.js` UI).

---

## 3. Recommended Phase 2 Action
- **Safe to build next (without touching `DeviceRegistry` / `verified = false`):** Pure-Kotlin `EvisonPacketCodec` + unit/fixture/mock-transport tests (`Layer 1–4`), plus capturing V9 Pro+ USB descriptors from physical hardware.
