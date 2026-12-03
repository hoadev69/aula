# PHASE 3A — V9 Pro+ Integration Gaps & Concrete Plan (`PHASE_3A_INTEGRATION_GAPS.md`)

- **Date**: 2026-12-03
- **Constraint Check**: Preserves `MouseShell.kt`, `FoundationWidgets.kt`, `S75ProDriver` / `KeyboardShell.kt`, and manual USB interface selection (`DeviceHardwareSection` -> `UsbHostManager.selectInterface()`).

---

## 1. Work Categorization (A / B / C / D)

### Category A — Existing UI Components That Only Need Callbacks
1. **`MouseOverviewSection` (`Read Device Info` button)** — `onReadDeviceInfo` already exists; implement `V9ProPlusDriver.readDeviceInfo()` (`0xAA`, `0x1A`, `0x03`, `0xB3`).
2. **`DeviceHardwareSection` (`Read Info`, `Dump Snapshot`, `USB HID Interfaces` selector)** — `onReadDeviceInfo`, `onDumpSnapshot`, and `onSelectUsbInterface` already exist; pass `UsbHostManager`'s currently claimed `UsbInterface` (`claimedInterface`, `inEndpoint`, `outEndpoint`) into `EvisonTransport`.
3. **`ProfileToolbar` (`Apply to Device` optional hook)** — currently `onApplyToDevice = null` for Mouse (`MouseShell.kt:133`); can be wired if batch apply is desired alongside `LiveApplyEngine`.

### Category B — Existing UI Components That Need State / Model Integration
1. **`MouseUiDraftState` (`StudioState.kt:144-181`) & `MouseShell` (`L107`)**
   - Hydrate `MouseUiDraftState` from `DeviceStateSyncCoordinator` / `128`B profile (`0x05`) and `33`B matrix (`0x08`) on connect instead of staying static defaults.
   - Align ranges/options for V9 Pro+ (`AULAV9ProPlus`):
     - DPI range: `100..42000` (SDK step `50`, currently `50..26000` in `MouseShell.kt:170, 456, 470, 474`).
     - LOD options: `2` levels (`0..1`) vs existing `7/10/20`.
     - Deep Sleep options: `0..5` (`3m/4m/5m/10m/15m/20m`).
     - Click Debounce (`keyPressDelay`): `0..5` (`1/2/4/6/8/10 ms`) vs existing `0..30 ms`.
     - Unsupported cards on V9 Pro+ (`Sensor Mode LP/HP/Corded`, `Receiver LED`, `Ripple Control`, global `Rapid Fire`): gate/hide or mark `UNSUPPORTED` via `driver.capabilities()` so no fake working controls are shown.
2. **`MouseButtonsSection` (`MouseShell.kt:557-731`)**
   - Bind `buttonAssignments` to `LiveApplyEngine` (`DeviceFeature.MOUSE_BUTTONS`) and `EvisonPacketCodec` `33`B key matrix (`0x07`/`0x08`/`0x09`).
3. **`MousePerformanceSection` (`MouseShell.kt:735-889`)**
   - Route `pollingRateHz`, `liftOffMm`, `clickDebounceMs`, `sleepSeconds`, `motionSync`, and `linearCalibration` through `LiveApplyEngine` (`MOUSE_POLLING_RATE`, etc.) instead of mutating local `draft` only.
4. **`MacrosWorkspacePanel` (`KeysMacroPanel.kt:331`)**
   - Bind macro save/assign to `EvisonPacketCodec.encodeMacroSlot` (`0x15`) + matrix macro binding (`70`/`71`).

### Category C — Existing UI Components That Need Protocol Integration (`EvisonTransport` + `V9ProPlusDriver`)
1. **`EvisonTransport`** (over `UsbHostManager`): Report ID `4` framing (`63`B/`31`B or `64`B/`32`B via selected `UsbInterface`), `SESSION_START (0x01)` / `SESSION_END (0x02)`, chunked `0x05`/`0x06`/`0x07`/`0x08`/`0x09`/`0x15`, single-packet `0xAA`/`0x1A`/`0x03`/`0xB3`.
2. **`V9ProPlusDriver`** (replacing `V9ProPlusStubDriver` once verified):
   - Holds cached `128`B profile + `33`B matrix (`Q1` equivalent) so partial UI edits patch exact offsets cleanly and write via `0x06` / `0x09`.
   - Exposes accurate `capabilities()` (`FeatureSupport` per feature).

### Category D — Confirmed V9 Pro+ Features With No Existing UI Component (`UI_GAP`)
Only add minimal controls inside existing tabs/cards when protocol integration for that feature is ready:
1. **DPI X/Y Lock & Independent Y-DPI** (`dpi-s5AT9NEK.js`, `offset 14+i*9+1..5`) — add `xyLock` toggle + Y `NumericInput` inside each stage card in `MouseDpiSection`.
2. **DPI Stage RGB Color Picker & DPI LED Brightness/Speed** (`dpi-s5AT9NEK.js`, `offset 14+i*9+6..8`, `77..78`) — make existing stage color circle or row open a compact RGB picker; add brightness/speed sliders in `dpiLedTitle` card.
3. **Mouse Lighting Effects (`0..5`)** (`offset 1..8`) — small card in `MouseOverviewSection` or `MouseDpiSection` (or reuse `Lighting` controls) without replacing `MouseShell`.
4. **Sensor Rotation** (`offset 74`) — single `StudioSlider` / `SettingRow` inside `MousePerformanceSection` calibration card.
5. **11-Button Matrix + Fire Key (`8000`) / Group Key (`9000`)** (`vision-CoRXZL2t.js`) — extend `DEFAULT_BUTTON_SLOTS` / `assignmentCategories` in `MouseButtonsSection`.
6. **One-Click 2.4G Pairing** (`oneClickPairing`) — action button in `DeviceHardwareSection`.

---

## 2. USB Interface Selection Preservation

- **No hardcoded interface**: `V9ProPlusProfile.usbIds` keeps `preferredInterface = null`.
- **Manual testing flow**: User selects `IF #1` or `IF #2` in `DeviceHardwareSection` (`MouseShell.kt:1011-1126`) -> `UsbHostManager.selectInterface(idx)` claims that exact interface -> `EvisonTransport` sends/receives strictly on `UsbHostManager`'s currently claimed `claimedInterface` / `inEndpoint` / `outEndpoint`.

---

## 3. Priority-Ordered Integration Plan

1. **Priority 1 — Read-Only Transport & Interface Verification (`EvisonTransport` + `0xAA`/`0x03`/`0x1A`/`0xB3`)**:
   - Implement `EvisonTransport` using user-selected `UsbInterface` in `UsbHostManager`.
   - Test read-only `IS_ONLINE (0xAA)`, `READ_BASE_OR_FW (0x03)`, `READ_BATTERY (0x1A)`, `READ_RECEIVER_FW (0xB3)` on `IF #1` vs `IF #2` on Z Fold4 to confirm which interface handles Evison Report ID `4`.
2. **Priority 2 — Profile Read (`0x05`) & Hydrate `MouseUiDraftState`**:
   - Read `128`B profile (`0x05`) on connect and populate `MouseOverviewSection`, `MouseDpiSection`, and `MousePerformanceSection` from real hardware bytes.
3. **Priority 3 — DPI & Performance Live Apply (`0x06`)**:
   - Wire `MouseDpiSection` (`100..42000`, `dpiRank`, `dpiLedMode`, plus `xyLock` / RGB) and `MousePerformanceSection` (`reportRate`, `liftHeight`, `deepSleep`, `keyPressDelay`, `mobileSync`, `linearCalibration`, `sensorRotation`) through `LiveApplyEngine` -> `0x06`; mark unsupported mouse UI cards (`sensorMode`, `receiverLedMode`, `rippleControl`, global `rapidFire`) as `UNSUPPORTED`.
4. **Priority 4 — Button Matrix (`0x07`/`0x08`/`0x09`) & Macros (`0x15`)**:
   - Wire `MouseButtonsSection` (`33`B matrix) and `MacrosWorkspacePanel` (`0x15`), then add `Fire Key` / `Group Key` / `Lighting` / `One-Click Pairing` UI gaps as needed.
