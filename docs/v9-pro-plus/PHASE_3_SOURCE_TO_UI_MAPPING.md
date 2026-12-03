# PHASE 3 — Source-to-UI Feature Traceability (`PHASE_3_SOURCE_TO_UI_MAPPING.md`)

| Feature | Original SDK Method | Command | Existing UI Component | Read | Write | Readback | Hardware Status |
|---|---|---|---|---|---|---|---|
| Online Check | `isOnline()` | `0xAA` | `MouseOverviewSection` / `DeviceHardwareSection` | Yes | No | N/A | `PENDING_HARDWARE_TEST` |
| Battery | `getBatteryStatus()` | `0x1A` | `MouseOverviewSection` (`BatteryIndicator`) | Yes | No | N/A | `PENDING_HARDWARE_TEST` |
| Mouse FW / `configId` | `deviceFirmwareVersion()`, `getBaseInfo()` | `0x03` (`22`B / `10`B) | `DeviceHardwareSection` | Yes | No | N/A | `PENDING_HARDWARE_TEST` |
| Receiver FW | `receiverFirmwareVersion()` | `0xB3` | `DeviceHardwareSection` | Yes (Dongle) | No | N/A | `PENDING_HARDWARE_TEST` |
| DPI Stages (`100..42000`, step `50`) | `getAllDPIInfo()`, `setDPI()` | `0x05` / `0x06` | `MouseDpiSection` | Yes | Yes | Yes (`0x05`) | `PENDING_HARDWARE_TEST` |
| Active DPI Rank & LED | `setDPIRank()`, `setDPIEffects()` | `0x05` / `0x06` | `MouseDpiSection` | Yes | Yes | Yes (`0x05`) | `PENDING_HARDWARE_TEST` |
| Polling Rate (`125..8000 Hz`) | `setReport()` | `0x05` / `0x06` | `MousePerformanceSection` | Yes | Yes | Yes (`0x05`) | `PENDING_HARDWARE_TEST` |
| LOD / Deep Sleep / Debounce / Motion Sync / Linear Cal | `setLiftHeight()`, `setDeepSleepTime()`, `setKeyPressDelay()`, `setMobileSync()`, `setLinearCalibration()` | `0x05` / `0x06` | `MousePerformanceSection` | Yes | Yes | Yes (`0x05`) | `PENDING_HARDWARE_TEST` |
| Key Matrix (`11` buttons, `33`B) | `p()`, `Q()`, `setKeyCode()` | `0x07` / `0x08` / `0x09` | `MouseButtonsSection` | Yes | Yes | Yes (`0x08`) | `PENDING_HARDWARE_TEST` |
| Macros (`5` slots, `3072`B) | `C()`, `setMacroData()` | `0x15` | `MacrosWorkspacePanel` | No | Yes | No (`SentUnconfirmed`) | `PENDING_HARDWARE_TEST` |
| One-Click Pairing | `oneClickPairing()` | `0xB2` | `V9ProPlusDriver.oneClickPairing` | No | Yes | No | `PENDING_HARDWARE_TEST` |
| Sensor Mode / Receiver LED / Ripple / Global Rapid Fire | N/A | None | `MousePerformanceSection` | No | No | No | `UNSUPPORTED` |
| Factory Reset / FW Upgrade | `factoryDataReset (0x0D)`, `upgradeFirmware` | Excluded | Excluded | No | No | No | `EXCLUDED_SAFETY` |
