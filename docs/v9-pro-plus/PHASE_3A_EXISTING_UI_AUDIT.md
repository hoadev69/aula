# PHASE 3A — Existing Mouse UI Audit (`PHASE_3A_EXISTING_UI_AUDIT.md`)

- **Date**: 2026-12-03
- **Branch**: `docs/readme-release-preparation`
- **Scope**: Read-only audit of existing AULA Android Mouse UI (`MouseShell.kt`, `StudioState.kt`, `FoundationWidgets.kt`, `TopActionBar.kt`, `KeysMacroPanel.kt`, `MainActivity.kt`, `HomeScreen.kt`, `Sidebar.kt`).

---

## 1. Existing Mouse UI Component Inventory

| Existing UI Component | File / Location | Current Purpose | Current Callback / State | Integration Status |
|---|---|---|---|---|
| `MouseShell` | `ui/components/MouseShell.kt:82-210` | Top-level 6-tab Mouse workspace (`OVERVIEW`, `DPI`, `BUTTONS`, `PERFORMANCE`, `MACROS`, `DEVICE`) | Local `draft: MouseUiDraftState`, `liveApplyEngine.featureStates`, `onSelectProfile`, `onImportJson`, `onExportJson`, `onReadDeviceInfo`, `onDumpSnapshot`, `onSelectUsbInterface`, `onOpenHexConsole`, `onUpdateMacros` | **Partial**: `LiveApplyEngine` wired only on DPI tab; `draft` is local UI-only state (`L107`) |
| `ProfileToolbar` | `ui/components/TopActionBar.kt:51` (`MouseShell.kt:126-138`) | Profile selector (`Profile 1..3`), Import/Export JSON, Quick Backup; `onApplyToDevice = null` for mouse | `onSelectProfile`, `onImportJson`, `onExportJson`, `onQuickBackup`, `isOnline`, `isVerifiedDriver` | **Needs protocol/state**: `onApplyToDevice` is `null`; profiles not synced to `0x05`/`0x06` |
| `TabNavigation` | `ui/components/FoundationWidgets.kt:285` (`MouseShell.kt:140-144`) | Switches between `MouseTab.entries` | `onSelectTab: (MouseTab) -> Unit` | **Ready** |
| `MouseOverviewSection` | `ui/components/MouseShell.kt:214-347` | Hero card (brand, name, tagline, `ConnectionBadge`, `BatteryIndicator`, `UnintegratedBadge`), `Read Device Info` button, 3 `MetricMiniCard`s (DPI, Polling, Protocol), Specs card, Last Probe notes | `onReadDeviceInfo` | **Callback ready** (`V9ProPlusDriver.readDeviceInfo` needed) |
| `MouseDpiSection` | `ui/components/MouseShell.kt:375-554` | 6 DPI stage cards (`NumericInput` + `StudioSlider` `50..26000` step `50` + quick presets `400..6400` + clickable stage circle with RGB color), Active Stages slider (`1..6`), DPI LED mode (`0=Off, 1=Steady, 2=Breathing`), Sensor card | `onUpdateDraft(next, feature, value, debounceMs)` -> `liveApplyEngine.submit(...)` (`MOUSE_DPI` / `MOUSE_DPI_STAGES`) | **Integration gap**: range is `50..26000` (V9 Pro+ is `100..42000`), missing `xyLock` / per-stage RGB picker / `dpiBrightness` & `dpiSpeed` |
| `MouseButtonsSection` | `ui/components/MouseShell.kt:557-731` | Interactive mouse hotspot map (`DEFAULT_BUTTON_SLOTS`: Left/Right/Middle/Back/Forward/DPI), Reset Defaults, right-hand action list (`default`, `lmb..dpi`, `play/vol+/vol-`, `macro:<id>`, `disable`) | `onUpdateDraft(draft)` only (local state) | **Integration gap**: no `LiveApplyEngine` or `33`B key matrix (`0x07`/`0x08`/`0x09`) codec binding; missing Fire/Group keys |
| `MousePerformanceSection` | `ui/components/MouseShell.kt:735-889` | Polling Rate chips (`125..8000 Hz`), Sensor Mode (`LP/HP/Corded`), Click Debounce (`0..30 ms`), Sleep Timeout (`30s..30m`), Receiver LED Mode, LOD (`0.7/1.0/2.0 mm`), Motion Sync, Angle Snapping, Ripple Control, Rapid Fire | `onUpdateDraft(draft)` only (local state) | **Integration gap**: no `LiveApplyEngine` or `128`B profile binding; some controls differ from V9 Pro+ offsets (`sensorMode`, `receiverLedMode`, `rapidFire` vs `sensorRotation`, `linearCalibration`, `mobileSync`, `keyPressDelay`) |
| `MacrosWorkspacePanel` | `ui/components/KeysMacroPanel.kt:331` (`MouseShell.kt:189-193`) | Macro list + step editor (`KEY_DOWN`, `KEY_UP`, `DELAY`, `playMode`), shared between Keyboard and Mouse | `macros: List<UserMacro>`, `onUpdateMacros` | **Integration gap**: local list only; not bound to `EvisonPacketCodec.encodeMacroSlot` (`0x15`) |
| `DeviceHardwareSection` | `ui/components/MouseShell.kt:897-1154` | Hardware info (`modelId`, `ConnectionBadge`, `firmware`, `battery`, `usbIds`), `Read Info` / `Dump Backup` buttons, **USB HID Interfaces** card (all `discoveredDevices`, classifications, `SELECTED_CONFIG`/`ELIGIBLE_CONFIG`/`EXCLUDED_FROM_CONFIG`, endpoints, click-to-select `onSelectUsbInterface`, `Export JSON`), `Open Hex Console` | `onReadDeviceInfo`, `onDumpSnapshot`, `onSelectUsbInterface`, `onOpenHexConsole`, `onExportDescriptorsJson` | **USB Interface Selection Ready** (preserve as-is; pass selected interface to transport) |
| `HomeScreen` (Otg Bus + Candidate) | `ui/components/HomeScreen.kt:64-390` | Shows connected devices, supported USB OTG devices (`onConnectSpecificUsb`), and `UNVERIFIED CANDIDATE` devices (`onInspectCandidateUsb`) | `onConfigureDevice`, `onConnectSpecificUsb`, `onInspectCandidateUsb` | **Ready** (candidate opens `MouseTab.DEVICE` read-only) |
| `Sidebar` | `ui/components/Sidebar.kt:66-175` | Lists `DeviceRegistry.allDrivers()` (verified only) | `onSelectDevice` | **Ready** (gated by `profile.verified`) |

---

## 2. State Holders & Control Infrastructure in `MainActivity.kt` & `StudioState.kt`

- **`MouseUiDraftState`** (`ui/model/StudioState.kt:144-181`): holds local draft for 6 DPI stages, 6 DPI colors, `activeDpiStage`, `dpiStageCount`, `dpiLedMode`, `selectedButtonSlot`, `buttonAssignments`, `pollingRateHz`, `sensorMode`, `liftOffMm`, `motionSync`, `angleSnapping`, `rippleControl`, `clickDebounceMs`, `sleepSeconds`, `receiverLedMode`, `rapidFireTimes`, `rapidFireIntervalMs`.
- **`LiveApplyEngine`** (`protocol/LiveApplyEngine.kt`): already injected into `MouseShell`; currently only called by `MouseDpiSection`.
- **`DeviceStateSyncCoordinator`** (`protocol/DeviceStateSyncCoordinator.kt`): calls `driver.readDeviceInfo()` and `driver.readFeature()` for verified features on connect, gated by `driver.profile.verified`.
- **`UsbHostManager.selectInterface(interfaceListIndex)`** (`usb/UsbHostManager.kt:487`): already claims the user-selected `UsbInterface` (`claimedInterface`, `inEndpoint`, `outEndpoint`).
