# PHASE 2B.1.3 — V9 Pro+ Unverified Device Candidate Registration

- **Date**: 2026-12-03
- **Branch**: `docs/readme-release-preparation`
- **Status**: `IMPLEMENTED_AND_JVM_VERIFIED`

---

## 1. Implementation Summary

1. **`app/src/main/java/io/github/hoadev69/aulaandroid/protocol/v9proplus/V9ProPlusStubDriver.kt`**
   - Kept `verified = false` and all feature capabilities `FeatureSupport.UNSUPPORTED, verified = false`.
   - Registered the three known V9 Pro+ USB IDs (`0x320F:0x22B7` Wired, `0x320F:0x22BA` 2.4G Dongle, `0x320F:0x22A0` 8K Dongle) with `preferredInterface = null` (does not pre-select `IF #1` or `IF #2`).

2. **`app/src/main/java/io/github/hoadev69/aulaandroid/protocol/DeviceRegistry.kt`**
   - Preserved `drivers = knownDrivers.filter { it.profile.verified }` so `allDrivers()`, `findById()`, and `matchDevice()` continue returning only verified drivers (`S75ProDriver`).
   - Added `unverifiedDrivers = knownDrivers.filter { !it.profile.verified }` and `matchCandidate(vendorId, productId, productName)` sharing `matchInDrivers(...)`.

3. **`app/src/main/java/io/github/hoadev69/aulaandroid/usb/UsbHostManager.kt`**
   - Added `candidateDriver` and `candidateUsbRule` to `UsbDeviceSummary` while keeping `matchedDriver = null` and `matchedUsbRule = null` for unverified candidates.
   - `scanAndConnect()` still connects only `matchedDriver != null`, so unverified candidates never open `UsbDeviceConnection`, never claim `IF #0`/`IF #1`/`IF #2`, and never send any protocol command.

4. **`app/src/main/java/io/github/hoadev69/aulaandroid/ui/components/HomeScreen.kt` & `MouseShell.kt`**
   - `HomeScreen` displays detected unverified candidates in the Live USB OTG Bus Summary as non-clickable cards with `UNVERIFIED CANDIDATE` amber badge.
   - `MouseShell` (`Device → USB HID Interfaces`) annotates the device header with `[UNVERIFIED CANDIDATE: <name>]` while keeping all descriptor inspection and `Export JSON` read-only.

---

## 2. Verification

| Check | Result | Notes |
| --- | --- | --- |
| `git diff --check` | **PASSED** (exit 0) | No whitespace or conflict issues |
| Kotlin 2.0.20 PSI syntax check | **PASSED** (`KOTLIN_2_0_20_PSI_CHECKED_FILES=5 ERRORS=0`) | `DeviceRegistry.kt`, `V9ProPlusStubDriver.kt`, `UsbHostManager.kt`, `HomeScreen.kt`, `MouseShell.kt` |
| `TestCandidateRegistration` | **PASSED** (`CANDIDATE_REGISTRATION_TESTS_PASSED`) | `0x22B7`, `0x22BA`, `0x22A0` match unverified candidate only; unknown VID/PID unsupported; `S75Pro` verified unaffected |
| `TestUsbSelectionPolicy` | **PASSED** (`USB_SELECTION_POLICY_TESTS_PASSED`) | All 25 assertions including Boot Mouse/Keyboard exclusion & JSON export |
| `TestLiveApplyKt` | **PASSED** (all 9 suite markers) | Existing pure-JVM protocol & sync suites |

---

## 3. Remaining Limitations

- `V9ProPlusStubDriver` remains `verified = false`; read/write protocol features are disabled.
- `IF #1` vs `IF #2` on `0x320F:0x22BA` is not yet disambiguated (requires read-only `0xAA` / `0x03` probe in a future transport-probe phase).
- Android APK build verification is run via GitHub Actions (`Android Debug APK Build`) rather than Termux (no local Android SDK).
