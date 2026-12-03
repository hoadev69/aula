# PHASE 3 — Master Implementation Summary (`PHASE_3_MASTER_IMPLEMENTATION.md`)

- **Date**: 2026-12-03
- **Branch**: `docs/readme-release-preparation`
- **Status**: `IMPLEMENTED_AND_CI_BUILT` · `PENDING_Z_FOLD4_HARDWARE_TEST`

## 1. Delivered Components
1. **`EvisonTransport.kt`** — Report ID `4` session (`0x01`/`0x02`) and chunked read/write (`56`B wired / `24`B wireless) over `UsbHostManager`'s currently claimed user-selected `UsbInterface`.
2. **`V9ProPlusDriver.kt`** — Implements `readDeviceInfo` (`0xAA`, `0x1A`, `0x03/10`, `0x03/22`, `0xB3`), `dumpOnboardConfig` (`0x05`, `0x07`, `0x08`), `readFeature`, `applyFeature` with byte-for-byte readback confirmation (`0x06` -> `0x05`, `0x09` -> `0x08`), `WRITE_MACRO` (`0x15`, `SentUnconfirmed`), and `oneClickPairing` (`0xB2`). Keeps `profile.verified = false` until Fold4 hardware validation passes.
3. **`V9ProPlusProfile.kt` & `DeviceDriver.kt`** — Added `MOUSE_PERFORMANCE`, `MOUSE_LIGHTING`, `MOUSE_MACRO`, `ONE_CLICK_PAIRING = 0xB2`, `V9DpiUpdate`, `V9DpiStagesUpdate`, `V9PerfUpdate`, `V9MouseLightingUpdate`, `V9ValueMaps`.
4. **Manual Candidate Connection & UI Wiring** — `DeviceRegistry` keeps `verified`-only auto-connect (`S75ProDriver` untouched); `LiveApplyEngine` and `DeviceStateSyncCoordinator` allow `allowConnectedCandidate = true` when the user explicitly connects V9 Pro+ via `"Connect USB (Manual Interface Test)"` in `DeviceHardwareSection`. `MouseShell.kt` hydrates `MouseUiDraftState` from `0x05` readback and routes DPI (`100..42000`, step `50`), Polling Rate, Performance, Buttons (`33`B matrix), and Macros (`0x15`) through `LiveApplyEngine`.
