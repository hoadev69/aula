# V9 Pro+ Native Android Implementation Plan (`V9_PRO_PLUS_IMPLEMENTATION_PLAN.md`)

**Target Package:** `io.github.hoadev69.aulaandroid.protocol.v9proplus`
**Prerequisite:** Phase 0 Audit review & Phase 1 Shared Knowledge normalization approved.

---

## 1. Planned Kotlin Components (Reusing Existing Infrastructure)

- **Reuse without duplication:** `DeviceRegistry`, `DeviceDriver`, `UsbHostManager`, `UsbSelectionPolicy`, `LiveApplyEngine`, `DeviceStateSyncCoordinator`, `MouseShell.kt`.
- **New / Upgraded Kotlin Modules:**
  1. `V9ProPlusProfile.kt` — `DeviceProfile` (`verified = true` only after Phase 4 hardware/transport readiness), USB IDs (`0x320F:0x22B7`, `0x22BA`, `0x22A0`), `productMatchRegex`, DPI/Polling/Sleep/Lighting ranges.
  2. `EvisonCrypto.kt` — `X0[0]` 64-byte XOR cipher + unit tests.
  3. `EvisonProtocol.kt` — Report ID `4` session start (`0x01`), end (`0x02`), chunk R/W (`63`B wired / `31`B wireless), `128`B profile codec, `33`B key matrix codec, `0x15` macro encoder.
  4. `V9ProPlusDriver.kt` (replaces `V9ProPlusStubDriver.kt` once verified) + focused controllers (`DpiController`, `PerformanceController`, `KeyController`, `MacroController`).

---

## 2. Ordered Implementation Phases (Phase 4 Sequence)

1. **Device Identification:** Update `device_filter.xml` + `V9ProPlusProfile` (`0x320F` VID/PIDs + `getBaseInfo` `configId` disambiguation).
2. **USB Connection & Interface Diagnostics:** Verify actual Android USB interface descriptors on physical V9 Pro+ (Wired + 2.4G + 8K Dongle) — specifically which interface owns `UsagePage 0xFF1C` (`Usage 146`) and whether Report ID `4` uses Interrupt OUT/IN or `SET_REPORT`.
3. **Protocol Engine (`EvisonProtocol` + `EvisonCrypto`):** Pure-Kotlin packet builders/parsers + unit & mock-transport tests.
4. **Read-Only Commands:** `isOnline (0xAA)`, `getBatteryStatus (0x1A)`, `getBaseInfo (0x03/10)`, `deviceFirmwareVersion (0x03/22)`, `receiverFirmwareVersion (0xB3)`, `readProfile (0x05/128)`, `readMatrix (0x07, 0x08/33)`.
5. **DPI Controls:** 6 stages (`14 + i*9`), `xyLock`, RGB per stage, `dpiRank` (`offset 12`).
6. **Performance Controls:** Polling rate (`offset 10/11`), `liftHeight (13)`, `deepSleep (68..69)`, `keyPressDelay (70)`, `mobileSync (71)`, `linearCalibration (72)`, `sensorRotation (74)`.
7. **Lighting:** `ledIndex (1)`, `brightness (2)`, `speed (3)`, `direction (4)`, `isColorful (5)`, `RGB (6..8)`, DPI lighting (`76..78`).
8. **Button Mapping:** `33`B matrix writes (`0x09`), `Fire Key (8000)`, `Group Key (9000)`.
9. **Macro:** `0x15` binary upload + `70`/`71` matrix slot binding.
10. **Excluded Risky Commands:** `factoryDataReset (0x0D)` and `upgradeFirmware` remain **disabled** until safety & checksum verification are independently proven.
