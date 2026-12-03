# PHASE 2B.1 — USB Descriptor Collection Implementation & Environment Status

- **Date**: 2026-12-03
- **Branch**: `docs/readme-release-preparation` (base `c5b8834`, uncommitted working tree)
- **Status**: `STEP_1_IMPLEMENTED_AND_JVM_VERIFIED` · `APK_BUILD_AND_DEVICE_VALIDATION_BLOCKED_ON_TERMUX`

---

## 1. Implemented Changes (Step 1)

1. **`app/src/main/java/io/github/hoadev69/aulaandroid/usb/UsbSelectionPolicy.kt`**
   - Added pure-Kotlin descriptor snapshot models: `UsbEndpointSnapshot`, `UsbInterfaceSnapshot`, `UsbDeviceDescriptorSnapshot`, and `HID_REPORT_DESCRIPTOR_NOT_AVAILABLE = "NOT_AVAILABLE"`.
   - Added `classifyUsbInterface(interfaceClass, interfaceSubclass, interfaceProtocol)` returning `BOOT_KEYBOARD (3/1/1)`, `BOOT_MOUSE (3/1/2)`, `HID_NON_BOOT`, `VENDOR_SPECIFIC`, or `OTHER_CLASS_<id>`.
   - Added `interfaceConfigSelectionStatus(isLikelyConfig, isClaimed)` returning `SELECTED_CONFIG`, `ELIGIBLE_CONFIG`, or `EXCLUDED_FROM_CONFIG`.
   - Added `buildUsbDescriptorsJson(devices)` to serialize collected device, interface, and endpoint descriptors with `hidReportDescriptor: "NOT_AVAILABLE"` and without claiming any USB interface.

2. **`app/src/main/java/io/github/hoadev69/aulaandroid/usb/UsbHostManager.kt`**
   - Added `UsbDeviceSummary.toDescriptorSnapshot(claimedInterfaceIndex: Int?)` reusing existing `buildDeviceSummary()` enumeration (`discoveredDevices`) without calling `claimInterface()`.
   - Preserved `c5b8834` USB interface safety policy (`isLikelyVendorConfigInterface` / `selectConfigInterfaceIndex`).

3. **`app/src/main/java/io/github/hoadev69/aulaandroid/ui/components/MouseShell.kt`**
   - Updated `MouseShell` and `DeviceHardwareSection` to accept `discoveredDevices: List<UsbDeviceSummary>` and `onExportDescriptorsJson: ((String) -> Unit)?`.
   - Updated `Device → USB HID Interfaces` to display all discovered USB devices (including unverified/unconnected devices such as V9 Pro+), showing:
     - `HID Report Descriptor: NOT_AVAILABLE`
     - Interface index, ID, alternate setting, classification (`BOOT_KEYBOARD (3/1/1)`, `BOOT_MOUSE (3/1/2)`, `HID_NON_BOOT`, `VENDOR_SPECIFIC`)
     - Selection policy status (`SELECTED_CONFIG`, `ELIGIBLE_CONFIG`, `EXCLUDED_FROM_CONFIG`), disabling click-to-claim on excluded interfaces
     - All endpoints (`addressHex`, `direction`, `type`, `maxPacketSize`, `interval`)
     - `Export JSON` button (copies formatted JSON to clipboard and triggers file export).

4. **`app/src/main/java/io/github/hoadev69/aulaandroid/ui/components/KeyboardShell.kt` & `app/src/main/java/io/github/hoadev69/aulaandroid/ui/MainActivity.kt`**
   - Wired `discoveredDevices` and `triggerExportDescriptorsJson` (writes `aula_usb_descriptors.json` in `cacheDir` and launches `exportBackupLauncher` SAF save) into both `MouseShell` and `KeyboardShell`.

---

## 2. Verification Performed

| Check | Result | Scope / Notes |
| --- | --- | --- |
| Kotlin 2.0.20 PSI syntax check (`KtSyntaxCheck`) | **PASSED** (`KOTLIN_2_0_20_PSI_CHECKED_FILES=5 ERRORS=0`) | `UsbSelectionPolicy.kt`, `UsbHostManager.kt`, `MouseShell.kt`, `KeyboardShell.kt`, `MainActivity.kt` |
| `TestUsbSelectionPolicy` (tests 1–25) | **PASSED** (`USB_SELECTION_POLICY_TESTS_PASSED`) | Compiled against `LinkRoleStub.kt`; verified Boot Mouse/Keyboard exclusion + new classification, status, and JSON export tests |
| `TestLiveApplyKt` | **PASSED** (all 9 suite markers printed) | Existing pure-JVM protocol & sync suites |

---

## 3. APK Build & Device Validation Blockers (Steps 2–5)

| Step | Status | Observed Blocker |
| --- | --- | --- |
| `./gradlew assembleDebug --stacktrace` | **BLOCKED (exit code 1)** | `sdk.dir=/data/data/com.termux/files/home/.android/sdk` does not exist on this Termux host (`SDK location not found`) |
| `adb install` / device launch | **BLOCKED** | `adb` is not installed (`NO_ADB`) and no debug APK could be built locally |
| Samsung Galaxy Z Fold4 + V9 Pro+ hardware check | **NOT RUN** | Requires building APK in an environment with Android SDK (or GitHub Actions `Android Debug APK Build` after commit/push) and installing on device |

---

## 4. Next Action Required

1. Build the debug APK using Android Studio / an environment with Android SDK (or commit & push to trigger GitHub Actions `Android Debug APK Build` once approved).
2. Install and open the APK on Samsung Galaxy Z Fold4, plug in V9 Pro+, open `Device → USB HID Interfaces`, and export the JSON descriptor snapshot.
