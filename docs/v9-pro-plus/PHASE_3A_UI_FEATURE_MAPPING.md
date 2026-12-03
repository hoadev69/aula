# PHASE 3A — V9 Pro+ UI-to-Feature Mapping (`PHASE_3A_UI_FEATURE_MAPPING.md`)

- **Date**: 2026-12-03
- **Sources**:
  - AULA Hub (`AULA-REL`): `knowledge/aula-v9-pro-plus.md`, `pretty/info-KZTAsXUu.deobf.js`, `pretty/dpi-s5AT9NEK.js`, `pretty/macro-C6S9n9WE.js`, `pretty/vision-CoRXZL2t.js`
  - AULA Android: `MouseShell.kt`, `StudioState.kt`, `TopActionBar.kt`, `KeysMacroPanel.kt`, `V9ProPlusProfile.kt`, `EvisonPacketCodec.kt`

---

## 1. V9 Pro+ Feature Mapping Table

Status legend:
- `INTEGRATION_GAP`: Existing Android UI component exists; needs state/codec/protocol wiring.
- `UI_GAP`: Confirmed V9 Pro+ feature in AULA Hub with no matching control in `MouseShell.kt`.
- `UNSUPPORTED`: Control exists in `MouseShell.kt` but V9 Pro+ (`AULAV9ProPlus`) has no confirmed protocol support.
- `UNKNOWN`: Insufficient evidence in extracted AULA Hub files.

| V9 Pro+ Feature | Existing Android UI Component | Original AULA Hub Method | Protocol Operation | Read | Write | Status / Evidence |
|---|---|---|---|---|---|---|
| **USB Interface Selection (Manual)** | `DeviceHardwareSection` (`MouseShell.kt:1011-1126`) | N/A (WebHID filters `0xFF1C/0x92`) | `UsbHostManager.selectInterface(idx)` | Descriptor only | Claim selected `IF` | **READY** — preserve as-is; pass claimed interface to Evison transport |
| **Online Status (2.4G)** | `MouseOverviewSection` (`ConnectionBadge`), `DeviceHardwareSection` | `isOnline()` | `cmd=0xAA` (`170`) | `communicateWithDevice(0xAA)` -> Boolean | N/A | **INTEGRATION_GAP** (`info-KZTAsXUu.deobf.js`, `V9ProPlusProfile.Op.IS_ONLINE`) |
| **Battery Percent** | `MouseOverviewSection` (`BatteryIndicator`), `DeviceHardwareSection` | `getBatteryStatus()` | `cmd=0x1A` (`26`) | `resp[7]` (`0..100`) | N/A | **INTEGRATION_GAP** (`info-KZTAsXUu.deobf.js`, `V9ProPlusProfile.Op.READ_BATTERY`) |
| **Mouse Firmware Version** | `DeviceHardwareSection` (`devFirmwareLabel`) | `deviceFirmwareVersion()` | `cmd=0x03`, len `22` | `resp[20] + resp[21]` | N/A | **INTEGRATION_GAP** (`info-KZTAsXUu.deobf.js`, `Op.READ_BASE_OR_FW`) |
| **Receiver Firmware Version** | `DeviceHardwareSection` (note/label) | `receiverFirmwareVersion()` | `cmd=0xB3` (`179`) | `resp[7] + resp[8]` | N/A | **INTEGRATION_GAP** (`info-KZTAsXUu.deobf.js`, `Op.READ_RECEIVER_FW`) |
| **Base Info (`configId`)** | `DeviceHardwareSection` (`deviceInfo.notes`) | `getBaseInfo()` | `cmd=0x03`, len `10` | `resp[7]` (`configId`) | N/A | **INTEGRATION_GAP** (`info-KZTAsXUu.deobf.js`, `Op.READ_BASE_OR_FW`) |
| **DPI Stages (`1..6`, `100..42000`)** | `MouseDpiSection` (`NumericInput`, `StudioSlider`, quick presets) | `getAllDPIInfo()`, `setDPI(idx, cfg)` | `cmd=0x05` / `0x06` (`128`B profile, `offset 14 + i*9`) | `0x05` | `0x06` | **INTEGRATION_GAP** (`dpi-s5AT9NEK.js`; UI range currently `50..26000`, needs `100..42000`) |
| **Active DPI Stage (`dpiRank`)** | `MouseDpiSection` (clickable stage circles) | `getDPIRank()`, `setDPIRank(rank)` | `cmd=0x05` / `0x06` (`offset 12`, `0..5`) | `0x05` | `0x06` | **INTEGRATION_GAP** (`dpi-s5AT9NEK.js`, `V9ProPlusProfile.Offset.DPI_RANK`) |
| **DPI X/Y Lock & Independent Y-DPI** | `MouseDpiSection` (no `xyLock` toggle or Y slider) | `setDPI` (`xyLock`, `xValue`, `yValue`) | `offset 14 + i*9 + 1..5` | `0x05` | `0x06` | **UI_GAP** (`dpi-s5AT9NEK.js:42, 85-90`, `EvisonPacketCodec`) |
| **DPI Stage RGB Color Picker** | `MouseDpiSection` (displays circle color, no picker) | `setDPI` (`colorR/G/B`) | `offset 14 + i*9 + 6..8` | `0x05` | `0x06` | **UI_GAP** (`dpi-s5AT9NEK.js:54, 92`) |
| **DPI LED Effect (`dipEffectsIndex`, Brightness, Speed)** | `MouseDpiSection` (`dpiLedTitle`: `SegmentedControl 0/1/2` only) | `getDPIEffects()`, `setDPIEffects()` | `offset 76..78` | `0x05` | `0x06` | **INTEGRATION_GAP** (`offset 76`) + **UI_GAP** (`dpiBrightness`/`dpiSpeed` at `77..78`) |
| **Polling Rate (`125..8000 Hz`)** | `MousePerformanceSection` (`pollingRates` chips `125..8000`) | `setReport(val)` | `offset 10` (`reportRate1`), `11` (`reportRate`, `0..6`) | `0x05` | `0x06` | **INTEGRATION_GAP** (`info-KZTAsXUu.deobf.js`, `V9ProPlusProfile.Offset.REPORT_RATE`) |
| **Lift-Off Distance (LOD)** | `MousePerformanceSection` (`SegmentedControl 7/10/20`) | `setLiftHeight(val)` | `offset 13` (`0..1`) | `0x05` | `0x06` | **INTEGRATION_GAP** (V9 Pro+ has `0..1` = 2 levels, UI currently has 3 options `7/10/20`) |
| **Deep Sleep Timeout** | `MousePerformanceSection` (`perfSleepTimeoutLabel` dropdown) | `getDeepSleepTime()`, `setDeepSleepTime()` | `offset 68..69` (`0..5`: `3m/4m/5m/10m/15m/20m`) | `0x05` | `0x06` | **INTEGRATION_GAP** (UI options `30s..30m` need mapping to V9 Pro+ `3m..20m`) |
| **Click Debounce (`keyPressDelay`)** | `MousePerformanceSection` (`perfClickDebounceLabel` slider `0..30`) | `setKeyPressDelay(code)` | `offset 70` (`0..5` -> `1/2/4/6/8/10 ms`) | `0x05` | `0x06` | **INTEGRATION_GAP** (`V9ProPlusProfile.Offset.KEY_PRESS_DELAY`) |
| **Motion Sync (`mobileSync`)** | `MousePerformanceSection` (`perfMotionSyncLabel` toggle) | `setMobileSync(on)` | `offset 71` (`0..1`) | `0x05` | `0x06` | **INTEGRATION_GAP** (`V9ProPlusProfile.Offset.MOBILE_SYNC`) |
| **Linear Calibration / Angle** | `MousePerformanceSection` (`perfAngleSnapLabel` / `perfRippleLabel`) | `setLinearCalibration(on)` | `offset 72` (`0..1`) | `0x05` | `0x06` | **INTEGRATION_GAP** (map `linearCalibration` to Angle/Linear toggle; Ripple unverified -> **UNSUPPORTED**) |
| **Sensor Rotation** | None in `MousePerformanceSection` | `getSensorRotation()`, `setSensorRotation()` | `offset 74` | `0x05` | `0x06` | **UI_GAP** (`info-KZTAsXUu.deobf.js`, `V9ProPlusProfile.Offset.SENSOR_ROTATION`) |
| **Mouse Lighting Effects (`0..5`)** | None in `MouseShell.kt` (`MouseTab` has no Lighting tab) | `getLightingInfo()`, `setLightingEffect()`, `getLightingEffectList()` | `offset 1..8` (`ledIndex`, `brightness 0..4`, `speed 0..4`, `direction 1..2`, `isColorful`, `RGB`) | `0x05` | `0x06` | **UI_GAP** (`info-KZTAsXUu.deobf.js`, `Offset 1..8`) |
| **Button Mapping (`11` buttons, `33`B matrix)** | `MouseButtonsSection` (currently `6` hotspots in `DEFAULT_BUTTON_SLOTS`) | `p()`, `Q()`, `setKeyCode()` | `cmd=0x07` (default), `0x08` (current), `0x09` (write `33`B) | `0x07`/`0x08` | `0x09` | **INTEGRATION_GAP** (core 6 buttons fit existing slots; 11-slot matrix & `Fire Key 8000` / `Group Key 9000` -> **UI_GAP**) |
| **Macros (`5` slots, max `3072`B)** | `MacrosWorkspacePanel` (`KeysMacroPanel.kt:331`) | `C()`, `setMacroData()`, `setMacroMode()` | `cmd=0x15` (`WRITE_MACRO`) + matrix bind `70`/`71` | Matrix bind (`0x08`) | `0x15` + `0x09` | **INTEGRATION_GAP** (`EvisonPacketCodec.encodeMacroSlot` already implemented) |
| **Profile Index (`0..5`)** | `ProfileToolbar` (`TopActionBar.kt`) | `profileIndex` (`offset 0`) | `offset 0` (`0..5`) | `0x05` | `0x06` | **INTEGRATION_GAP** (local `Profile 1..3` vs hardware `0..5`) |
| **One-Click 2.4G Pairing** | None | `oneClickPairing()`, `onlineJudgment()` | SDK pairing command | `0xAA` | Pairing cmd | **UI_GAP** (`info-KZTAsXUu.deobf.js`) |
| **Sensor Mode (`LP/HP/Corded`), Receiver LED, Rapid Fire (UI)** | `MousePerformanceSection` (`L788`, `L822`, `L868`) | Not present in `AULAV9ProPlus` schema | None | N/A | N/A | **UNSUPPORTED** on V9 Pro+ (note: `Fire Key 8000` is per-button via `setFireSetting`, not global Rapid Fire card) |
| **Factory Reset / FW Upgrade** | Excluded (`onRestoreDefaults = null` in `MouseShell.kt:203`) | `factoryDataReset (0x0D)`, `upgradeFirmware` | Excluded per safety rules | N/A | Excluded | **UNSUPPORTED / EXCLUDED** |
