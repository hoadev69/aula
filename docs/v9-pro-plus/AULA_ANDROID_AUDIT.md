# AULA Android Audit (`AULA_ANDROID_AUDIT.md`)

**Project B Path:** `/data/data/com.termux/files/home/project/aulahub`
**Branch / HEAD:** `docs/readme-release-preparation` @ `b1c66f3`
**Audit Date:** 2026-12-03 | **Mode:** Read-Only

---

## 1. Current Identity & Architecture

- **Application ID & Namespace:** `io.github.hoadev69.aulaandroid` (`versionCode = 1`, `versionName = "1.0.0"`)
- **UI Stack:** Kotlin `2.0.20`, Jetpack Compose (BOM `2024.09.03`, Material 3), `minSdk 24`, `targetSdk 34`
- **Entry Point:** `ui/MainActivity.kt` (`AulaDeviceStudioAppShell`) wires `UsbHostManager`, `LiveApplyEngine`, `AutoClockSyncCoordinator`, `DeviceStateSyncCoordinator`, `ConfigBackupManager`, and Compose panels.

---

## 2. USB / HID & Device Infrastructure (Reusable)

| Component | Path (`app/src/main/java/io/github/hoadev69/aulaandroid/`) | Capabilities & Status |
|---|---|---|
| `DeviceRegistry` | `protocol/DeviceRegistry.kt` | Central registry (`knownDrivers` filtered by `profile.verified`). Supports `matchDevice(vid, pid, productName)` with regex disambiguation. |
| `DeviceDriver` & Models | `protocol/DeviceDriver.kt` | `DeviceProfile`, `UsbDeviceMatch`, `DeviceFeature` (`MOUSE_DPI`, `MOUSE_DPI_STAGES`, `MOUSE_POLLING_RATE`, `MOUSE_BUTTONS`), `FeatureCapability`, `FeatureApplyOutcome`, `FeatureReadOutcome`. |
| `UsbHostManager` | `usb/UsbHostManager.kt` | USB Host broadcast lifecycle, permission flow, `claimInterface`, `controlTransfer` (Feature/Output), `transferInterrupt` (Interrupt OUT→IN / bulk fallback), `acquireSecondaryOutInInterface` (TFT). |
| `UsbSelectionPolicy` | `usb/UsbSelectionPolicy.kt` | Pure-Kotlin transport priority (`USB > DONGLE`), `Dongle -> USB` upgrade, `USB -> Dongle` detach fallback, Sidebar active transport preservation. |
| Coordinators | `protocol/{LiveApplyEngine,AutoClockSyncCoordinator,DeviceStateSyncCoordinator}.kt` | Debounced live writes (`150 ms` / `0 ms`), session connect sync. |
| `ConfigBackupManager` | `backup/ConfigBackupManager.kt` | JSON/BIN export & import. |

---

## 3. Existing Devices & Integration Points

1. **AULA S75 Pro (`protocol/s75pro/S75ProDriver.kt`, `S75ProProfile.kt`):**
   - `verified = true`, `0x0C45:0x800A` (USB Wired Interface `#3`, 64B Feature Reports; TFT secondary `#2`), `0x0C45:0xFEFE` / `0x05AC:0x024F` (2.4G Dongle Interface `#3`, 32B Interrupt).
   - **Must remain untouched** during V9 Pro+ integration.
2. **AULA V9 Pro Plus Stub (`protocol/v9proplus/V9ProPlusStubDriver.kt`):**
   - `verified = false` (filtered out by `DeviceRegistry.drivers`), placeholder VID/PID `0x0000:0x0000` / `0x0000:0x0001`, all `MOUSE_*` capabilities set to `FeatureSupport.UNSUPPORTED`.
3. **Mouse UI (`ui/components/MouseShell.kt`):**
   - Already exists as UI shell + USB HID Interface descriptor diagnostics tab (`Device → USB HID Interfaces`).
4. **USB Filter (`app/src/main/res/xml/device_filter.xml`):**
   - Must add `0x320F` (`12815`) PIDs `0x22B7`, `0x22BA`, `0x22A0` when V9 Pro+ enters implementation phase.
