# AULA Android

An independent, unofficial **Android companion app for AULA devices**, allowing inspection and configuration of supported AULA peripherals over **Android USB Host (OTG)**.

> **Unofficial Community Project**: AULA Android is not affiliated with, endorsed by, or sponsored by AULA. All product names, trademarks, and hardware identifiers belong to their respective owners.
>
> **Repository Notice**: Currently hosted at `hoadev69/aula` and planned to be renamed to `hoadev69/aula-android` in a future step.

---

## Table of Contents

- [Project Overview](#project-overview)
- [Sources and References](#sources-and-references)
- [Technology Stack](#technology-stack)
- [Device Compatibility Matrix](#device-compatibility-matrix)
- [Tested Hardware](#tested-hardware)
- [Feature Support Matrix](#feature-support-matrix)
- [Architecture](#architecture)
- [Installation and Usage](#installation-and-usage)
- [Release Signing and CI/CD](#release-signing-and-cicd)
- [Roadmap](#roadmap)
- [Disclaimer and Licensing](#disclaimer-and-licensing)

---

## Project Overview

AULA Android brings peripheral configuration to Android phones, foldables, and tablets using the Android USB Host API—eliminating the need for a Windows PC when adjusting lighting, keymaps, macros, device settings, or the TFT screen on supported hardware.

### How It Differs from Desktop AULA Toolkit

- **Platform & USB Stack**: Desktop [AulaToolkit](https://github.com/livvaa/AulaToolkit) runs on Electron/Node.js using `node-hid` (`nonExclusive: true` over OS HID APIs). Android does not expose raw `/dev/hidraw*` to unprivileged apps; AULA Android is independently built in Kotlin + Jetpack Compose over `android.hardware.usb` (`UsbManager` / `UsbDeviceConnection`).
- **Interface Ownership on Android**: Because Android's Linux kernel `usbhid` driver binds to HID Boot Keyboard (`Interface #0`), force-claiming `Interface #0` via `usbfs` detaches Android keyboard input. For the AULA S75 Pro USB Wired mode (`0x0C45:0x800A`), AULA Android routes Feature Reports through **HID Interface #3** (`wIndex = 3`) so Android's native keyboard input remains active.
- **Mobile-First UX**: Includes Live Apply debouncing, automatic transport priority (`USB Wired > 2.4 GHz Dongle`), automatic clock synchronization, onboard state readback where supported, and Android Storage Access Framework (SAF) image/GIF picking for TFT screens.

---

## Sources and References

| Source | URL | Purpose | License | Relationship |
|---|---|---|---|---|
| **AulaToolkit** | https://github.com/livvaa/AulaToolkit | Primary protocol research reference (`aula04` packet structure, S75 Pro layout, keycodes, lighting modes, TFT RGB565 framing, mouse driver notes) | **GPL-3.0** (verified in `ref-aulatoolkit/LICENSE`) | Unofficial desktop reference only; Android app is an independent Kotlin implementation |

### Local Reference Material (`ref-aulatoolkit/`)

The `ref-aulatoolkit/` directory is used locally as an upstream protocol reference from [livvaa/AulaToolkit](https://github.com/livvaa/AulaToolkit) (`Copyright (C) 2026 Livvaa`, **GPL-3.0-or-later**). Both `ref-aulatoolkit/` and private local agent tooling (`.agent/`) are excluded from the public GitHub repository via `.gitignore` and are not distributed in the public tree.

Reference modules consulted during development:

- `src/shared/protocols/aula04.ts` — `aula04` command opcodes, packet encoding, and 2.4 GHz dongle framing.
- `src/shared/models/s75pro.ts` & `src/shared/models/s75pro.layout.ts` — S75 Pro VID/PID rules, 80-key matrix, lighting modes, side bar modes, settings, and TFT dimensions (`135×240`).
- `src/main/hid/drivers/aula04Driver.ts` & `src/main/hid/transport.ts` — Command sequencing (`BEGIN` → `OP` → `DATA` → `END` → `APPLY`), `0xF5` live per-key readback, and secondary screen interface chunk/ACK flow.
- `src/shared/screenFrames.ts`, `src/shared/keycodes.ts`, `src/shared/effectTracker.ts` — RGB565 image framing, HID keycodes, and effect tracking semantics.
- `src/shared/models/sc900.ts`, `src/shared/models/sc390.ts` — Referenced only as documentation notes inside `V9ProPlusStubDriver`.

### Code Provenance (Original Android vs. Upstream-Derived)

- **Independently Implemented in Android**:
  - Jetpack Compose Material 3 UI (`MainActivity`, `HomeScreen`, `Sidebar`, `KeyboardShell`, `KeyboardView`, `KeysMacroPanel`, `ScreenPanel`, `SettingsBackupPanel`, `MouseShell`, `FoundationWidgets`, `TopActionBar`, `AppI18n`, `StudioState`, `Theme`).
  - Android USB Host transport (`UsbHostManager`), transport selection policy (`UsbSelectionPolicy`), `DeviceRegistry`, `DeviceDriver`, `LiveApplyEngine`, `AutoClockSyncCoordinator`, `DeviceStateSyncCoordinator`, `ConfigBackupManager`, and `V9ProPlusStubDriver`.
- **Adapted / Derived from `ref-aulatoolkit/` (GPL-3.0-or-later)**:
  - `S75ProDriver.kt` — Protocol sequencing, retry handling, `0xF5` readback, and TFT chunk/ACK flow adapted from `aula04Driver.ts`.
  - `S75ProProfile.kt` — Packet encoders, S75 Pro 80-key layout geometry, HID keycode tables, lighting/bar modes, and RGB565 frame header/data builders derived from `s75pro.ts`, `s75pro.layout.ts`, `aula04.ts`, `keycodes.ts`, and `screenFrames.ts`.
  - `TftImageProcessor.kt` (`computeTftScaledRect`) and `LightingPanel.kt` (`LIGHTING_SWATCHES`, `CAP` bitmask) — Scaling math and UI preset/capability constants matching `media.ts`, `ui.tsx`, and `LightingPanel.tsx`.

---

## Technology Stack

Verified from [`gradle/libs.versions.toml`](gradle/libs.versions.toml), [`app/build.gradle.kts`](app/build.gradle.kts), and [`.github/workflows/android-build.yml`](.github/workflows/android-build.yml):

- **Language**: Kotlin `2.0.20` (JVM target `17`)
- **UI**: Jetpack Compose (BOM `2024.09.03`), Material 3, Material Icons Extended
- **Android SDK**: `minSdk 24` (Android 7.0), `compileSdk 34`, `targetSdk 34`
- **AndroidX**: `core-ktx 1.13.1`, `lifecycle-runtime-ktx 2.8.6`, `activity-compose 1.9.2`
- **Hardware / USB**: Android USB Host API (`android.hardware.usb.UsbManager`, `UsbDeviceConnection`, `controlTransfer`, `bulkTransfer`)
- **Build System**: Android Gradle Plugin `8.5.2` (Kotlin DSL)
- **CI/CD**: GitHub Actions (`ubuntu-latest`, Temurin JDK 17)

---

## Device Compatibility Matrix

Status definitions:
- **Verified**: Physically tested on hardware and confirmed working.
- **Implemented / Untested**: Driver/protocol code exists in the repository, but hardware verification is incomplete or missing.
- **Experimental**: Incomplete or requires further hardware/protocol investigation.
- **Not Supported**: Protocol not implemented or unavailable.
- **Unknown**: Insufficient evidence.

| Device | USB Wired | 2.4 GHz Dongle | Bluetooth | Tested Host | Status |
|---|---|---|---|---|---|
| **AULA S75 Pro** (Keyboard) | `0x0C45:0x800A` (Interface `#3`, 64B Feature Reports; TFT secondary `#2`) | `0x0C45:0xFEFE` / `0x05AC:0x024F` (Interface `#3`, 32B Interrupt) | Not Supported | Samsung Galaxy Z Fold4 (Android 15 / One UI 7) | **Partially Verified** (USB Wired Interface `#3` + native keyboard input + USB↔2.4G switching verified; see feature matrix below) |
| **AULA V9 Pro Plus** (Mouse) | Placeholder `0x0000:0x0000` (Stub) | Placeholder `0x0000:0x0001` (Stub) | Not Supported | None | **Not Supported** (`V9ProPlusStubDriver`, `verified = false`, excluded from `DeviceRegistry`) |

---

## Tested Hardware

| Component | Configuration |
|---|---|
| **Keyboard** | AULA S75 Pro (`0x0C45:0x800A`) |
| **Host Device** | Samsung Galaxy Z Fold4 |
| **OS** | Android 15 |
| **Vendor UI** | One UI 7 |
| **Connection** | USB Wired (and 2.4 GHz Dongle fallback/upgrade checks) |
| **USB Interface** | Interface `#3` (`HID 3/0/0`, `IN 0x86`) |

### Confirmed Physical Observations

- **USB Wired Connection**: Connects and enumerates `0x0C45:0x800A` over Android USB Host OTG.
- **Interface #3 Ownership**: Claiming Interface `#3` leaves Interface `#0` (`HID 3/1/1` Boot Keyboard) unclaimed by the app.
- **Android Keyboard Input Preserved**: Typing into Android applications works normally while USB Wired is active.
- **AULA Functionality Unaffected**: User physically confirmed that AULA device functions were not adversely affected when using Interface `#3`.
- **USB ↔ 2.4 GHz Switching**:
  - `2.4G Dongle` connects normally.
  - Plugging USB Wired automatically upgrades `2.4G → USB`.
  - Clicking S75 Pro in the Sidebar preserves the active `USB` transport.
  - Unplugging USB Wired falls back to `2.4G` when the dongle is present.

---

## Feature Support Matrix

> Automated Kotlin/JVM tests verify protocol packet encoding, state coordinators, and USB selection logic—they **do not** prove physical hardware compatibility.

| Feature | Implemented? | Automated Tests? | Physically Tested? | Classification | Known Limitations |
|---|---|---|---|---|---|
| **Device Detection & USB Descriptors** | Yes (`UsbHostManager`, `MouseShell` Device tab) | Yes (`UsbSelectionPolicy`) | Yes (S75 Pro USB & 2.4G) | **Supported** | Requires Android USB Host OTG support |
| **USB Wired (`0x0C45:0x800A`)** | Yes (`Interface #3`, 64B Feature Reports) | Yes (`INTERFACE_3_EXPERIMENT_TESTS`) | Yes (Interface `#3` + input preserved) | **Supported** | Individual protocol commands beyond tested flow still rely on firmware behavior |
| **2.4 GHz Dongle (`0x0C45:0xFEFE` / `0x05AC:0x024F`)** | Yes (`Interface #3`, 32B Interrupt + checksum) | Yes (`UsbSelectionPolicy`) | Yes (connect, upgrade, fallback, battery/controls) | **Supported** | Per-key RGB readback (`0xF5`) and TFT upload are USB Wired only |
| **Bluetooth** | No | No | No | **Not Supported** | Android app communicates over USB Host only |
| **Device Information** | Yes (`readDeviceInfo`, battery via 2.4G) | Partial (`StateSync`) | Partial (USB & 2.4G basic info) | **Experimental / Partially Verified** | Battery readback is implemented for 2.4G Dongle only |
| **Lighting & Effects + Side Bar** | Yes (19 effects + Off + 5 Side Bar modes) | Yes (`LightingProtocol`, `LiveApply`) | Partial | **Experimental / Partially Verified** | Write-only (`SentUnconfirmed` on device) |
| **Per-Key RGB (Paint & `0xF5` Readback)** | Yes (`LightingPanel`, `S75ProDriver`) | Yes (`PerKeyUx`, `PerKeyEffectSync`, `StateSync`) | Partial | **Experimental / Partially Verified** | Live `0xF5` readback available over USB Wired only |
| **Key Mapping (Base & Fn Layer)** | Yes (`KeysMacroPanel`, `S75ProDriver`) | No | No | **Experimental / Partially Verified** | Implemented for S75 Pro; needs dedicated hardware pass per keycode |
| **Macro** | Yes (`KeysMacroPanel`, `S75ProDriver`) | No | No | **Experimental / Partially Verified** | Implemented (`MACRO_BEGIN` / `MACRO`); needs dedicated hardware pass |
| **TFT / Screen (`135×240` RGB565)** | Yes (`ScreenPanel`, `TftImageProcessor`, secondary `#2` ACK) | Yes (`TftScreen`, `TftUploadFix`) | Partial (previous TFT phase; re-test recommended alongside `#3`) | **Experimental / Partially Verified** | Uses secondary interface (`#2` `OUT 0x03` / `IN 0x84`) with per-chunk 300 ms IN ACK |
| **Live Apply** | Yes (`LiveApplyEngine`) | Yes (`TestLiveApply`) | Partial | **Experimental / Partially Verified** | Debounced writes (`150 ms` sliders, `0 ms` discrete) |
| **Device State Sync** | Yes (`DeviceStateSyncCoordinator`) | Yes (`TestStateSync`) | Partial | **Experimental / Partially Verified** | Syncs supported readable features (`KB_PER_KEY_RGB` on USB) |
| **Auto Clock Sync** | Yes (`AutoClockSyncCoordinator`) | Yes (`TestClockSync`) | Partial | **Experimental / Partially Verified** | Syncs device clock on USB/2.4G session connect |
| **Mouse Configuration / DPI / Polling Rate** | Stub only (`V9ProPlusStubDriver`) | No | No | **Not Supported** | `V9ProPlusStubDriver` has placeholder VID/PID and `verified = false` |
| **Firmware Updates** | No | No | No | **Not Supported** | Not implemented for safety |
| **Profiles & Import / Export** | Yes (`ConfigBackupManager`, JSON/BIN) | No | No | **Experimental / Partially Verified** | Saves to app external/internal `backups/` directory |

---

## Architecture

```mermaid
flowchart TB
    UI["Compose UI\nMainActivity · HomeScreen · Sidebar\nKeyboardShell · LightingPanel · KeysMacroPanel · ScreenPanel · SettingsBackupPanel · MouseShell"]
    State["Coordinators & State\nLiveApplyEngine · AutoClockSyncCoordinator\nDeviceStateSyncCoordinator · ConfigBackupManager"]
    Registry["Protocol & Drivers\nDeviceRegistry · DeviceDriver\nS75ProDriver · S75ProProfile · TftImageProcessor\nV9ProPlusStubDriver (disabled)"]
    USB["USB Host Transport\nUsbHostManager · UsbSelectionPolicy"]
    Android["Android USB Host API\nUsbManager · UsbDeviceConnection\nEP0 Control (Interface #3) · Secondary Bulk/Int (#2)"]

    UI --> State
    UI --> Registry
    UI --> USB
    State --> Registry
    Registry --> USB
    USB --> Android
```

- **Entry Point**: `MainActivity` (`io.github.hoadev69.aulaandroid.ui.MainActivity`) initializes `UsbHostManager`, `LiveApplyEngine`, `AutoClockSyncCoordinator`, `DeviceStateSyncCoordinator`, and `ConfigBackupManager`.
- **Device Identification**: `DeviceRegistry` exposes verified drivers (`S75ProDriver`; `V9ProPlusStubDriver` has `verified = false` and is filtered out) and matches USB VID/PID rules.
- **USB Transport & Policy**: `UsbHostManager` handles USB attach/detach/permission broadcasts, `UsbSelectionPolicy` enforces `USB > 2.4G` priority and Sidebar transport preservation, and `sendFeatureReport` / `receiveFeatureReport` / `transferSecondaryOutAndAck` execute transfers.
- **Testing Architecture**: Pure-Kotlin JVM unit/regression suites validate `LiveApplyEngine`, `AutoClockSyncCoordinator`, `DeviceStateSyncCoordinator`, `S75ProProfile` encoding/decoding, `TftImageProcessor` rules, `UsbSelectionPolicy`, and Interface `#3` selection alongside Kotlin 2.0.20 PSI AST syntax checking.

---

## Installation and Usage

### Requirements

- **Android Version**: Android 7.0+ (`minSdk 24`, tested on Android 15 / One UI 7)
- **Hardware**: Android device with **USB Host (OTG)** support (`android.hardware.usb.host` required in `AndroidManifest.xml`)
- **Application ID & Namespace**: `io.github.hoadev69.aulaandroid` (`versionName 1.0.0`, `versionCode 1`)

### Downloading the APK

No formal GitHub Release has been published yet. Until release signing is configured and a version tag release is published, download the latest **Debug APK** (`AULA-Android-debug-apk`) from the **Android Debug APK Build** workflow artifacts in the repository's **GitHub Actions** tab.

### Building from Source

```bash
./gradlew assembleDebug --stacktrace
```

### Connecting Your Device

1. Connect the **AULA S75 Pro** via USB-C OTG cable (or plug in the **2.4 GHz Dongle**).
2. Grant the Android **USB Host permission** prompt when asked.
3. If both the 2.4 GHz Dongle and USB Wired are connected, AULA Android automatically prioritizes **USB Wired**.
4. Unplugging the USB cable automatically falls back to the **2.4 GHz Dongle** if connected.

---

## Release Signing and CI/CD

- **Debug Builds** (`.github/workflows/android-build.yml`): Runs `./gradlew assembleDebug --stacktrace` on pushes/PRs to `main` and manual dispatch, uploading `AULA-Android-debug-apk`.
- **Release Builds** (`.github/workflows/android-release.yml`): Separates **signed APK build + `apksigner` verification** (`build` job) from **GitHub Release publishing** (`publish` job, bound to the `release` GitHub Environment). Triggered on `v*` SemVer tags on `main` or manual dispatch on `main` (which defaults to build-only unless `publish_release` is explicitly enabled with a valid `v*` SemVer tag). Requires four GitHub Actions Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`). Builds fail immediately if secrets are missing and never fall back to debug signing. The repository owner must configure **Required reviewers** on the `release` environment in GitHub **Settings → Environments** to enforce manual approval.

---

## Roadmap

- **Completed**
  - AULA S75 Pro USB Wired (`0x0C45:0x800A`) moved to HID Interface `#3`, preserving Android native keyboard input.
  - USB Auto Connect priority (`USB > 2.4G`), `2.4G → USB` upgrade, `USB → 2.4G` detach fallback, and Sidebar active transport preservation.
  - Live Apply engine, Auto Clock Sync, Device State Sync, Per-Key RGB painting + Effect Mode synchronization, and TFT `135×240` RGB565 secondary interface upload with per-chunk ACK.
  - USB HID Interface descriptor diagnostics UI (`interfaceSubclass`, `interfaceProtocol`).
- **In Progress**
  - Repository documentation, secure Android release signing setup, and release workflow preparation.
- **Planned**
  - Signed `v1.0.0` GitHub Release after owner keystore configuration.
  - Full end-to-end physical verification pass across Key Mapping, Macros, and TFT upload alongside Interface `#3`.
- **Under Investigation**
  - AULA V9 Pro Plus mouse VID/PID and HID protocol capture (`V9ProPlusStubDriver`).

---

## Disclaimer and Licensing

- AULA Android is an independent, unofficial community project and is not affiliated with or endorsed by AULA without explicit authorization or brand endorsement.
- Hardware compatibility varies by device model, firmware revision, USB OTG adapter, and connection mode. Use at your own risk.

### License

- **License**: **GNU General Public License v3.0 or later (`GPL-3.0-or-later`)** — see [`LICENSE`](LICENSE) for the full license text.
- **Commercial Use & Redistribution**: Both individuals and organizations may use and commercialize this project under the terms of `GPL-3.0-or-later`. Any distribution of modified versions or derivative works covered by the GPL must provide the corresponding source code under the same license and preserve upstream copyright and modification notices.
- **Attribution & Third-Party Notices**: Upstream attributions (`Livvaa / AulaToolkit`) and dependency notice statuses are documented in [`NOTICE`](NOTICE) and [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
