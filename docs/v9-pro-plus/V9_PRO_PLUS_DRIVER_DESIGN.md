# V9 Pro+ Driver Design (`V9_PRO_PLUS_DRIVER_DESIGN.md`)

**Target Package:** `io.github.hoadev69.aulaandroid.protocol.v9proplus`
**Infrastructure Reused:** `DeviceRegistry`, `DeviceDriver`, `UsbHostManager`, `UsbSelectionPolicy`, `LiveApplyEngine`, `DeviceStateSyncCoordinator`, `MouseShell.kt`.

---

## 1. Component Responsibilities (Proposed Kotlin Architecture)

| Component | Responsibility | Upstream Equivalent |
|---|---|---|
| `V9ProPlusProfile` | `DeviceProfile` (`0x320F:0x22B7`, `0x22BA`, `0x22A0`), ranges (`DPI 100–42000`, `reportRate 0..6`, `deepSleep 0..5`, `keyPressDelay 0..5`), `configId` disambiguation | `AULAV9ProPlus` schema in `info-KZTAsXUu.deobf.js` |
| `EvisonTransport` | Thin adapter over `UsbHostManager` for Report ID `4` (`63`/`31` or `64`/`32` framing), `startSession(0x01)` / `endSession(0x02)`, chunk loop + 2s timeout + 3x retry | `q0` in `info-KZTAsXUu.deobf.js` |
| `EvisonPacketCodec` | Pure-Kotlin builders/parsers for `128`B profile buffer, `33`B key matrix, `0x15` macro binary, `0x03/10` `configId`, `0x03/22` & `0xB3` FW versions, `0x1A` battery, `0xAA` online | `q()`, `i()`, `p()`, `Q()`, `f()`, `C()`, `w0()`, `Y0()` |
| `EvisonCrypto` | **Deferred / Not needed for normal config** (`_0()` / `X0[0]` is only called in excluded `upgradeFirmware()`) | `X0[0]` & `_0()` |
| `EvisonCommandRepository` | Holds cached `128`B profile + `33`B default/current key matrix state (`Q1` equivalent) so partial updates patch exact offsets cleanly | `Q1` cache |
| `V9ProPlusDriver` | Implements `DeviceDriver` (`capabilities()`, `readDeviceInfo()`, `readFeature()`, `applyFeature()`), delegating DPI, Performance, Lighting, Key Mapping, and Macro updates to focused helpers (`DpiController`, `PerformanceController`, `LightingController`, `KeyController`, `MacroController`) | `Info_Class` + UI controllers (`dpi-s5AT9NEK.js`, etc.) |

---

## 2. Safety Boundaries

- `DeviceRegistry` continues gating visibility via `profile.verified`.
- `factoryDataReset (0x0D)` and `upgradeFirmware` are **not** exposed in `V9ProPlusDriver`.
- `S75ProDriver` and `S75ProProfile` remain completely untouched.
