# PHASE 3 — Hardware Test Matrix (Samsung Galaxy Z Fold4) (`PHASE_3_HARDWARE_TEST_MATRIX.md`)

Test on Wired (`0x320F:0x22B7`), 2.4G Dongle (`0x320F:0x22BA`), and 8K Dongle (`0x320F:0x22A0`) across `IF #1` and `IF #2` (never `IF #0`).

| Test | Procedure | Expected Result | Status |
|---|---|---|---|
| Device discovery | Plug V9 Pro+ into Fold4, open Home | Detected as `AULA V9 Pro Plus (0x320F:0x22BA/B7/A0)` `[UNVERIFIED CANDIDATE]`; no auto-connect | `PENDING` |
| Manual interface selection | Tap card -> `Device` -> `Connect USB` -> grant permission -> toggle `IF #1` / `IF #2` | `IF #0` stays `EXCLUDED_FROM_CONFIG`; `IF #1`/`IF #2` claims cleanly and logs active index | `PENDING` |
| Device info | Tap `Read Device Info` on `IF #1`, then `IF #2` | One interface returns `IS_ONLINE`, `configId`, `DEVICE_FW`, `RECEIVER_FW` (dongle) | `PENDING` |
| Battery | Check `Overview` / `Device` after `Read Info` | Actual battery % (`0x1A`) displayed | `PENDING` |
| Profile read | Inspect `DPI` and `Performance` tabs after `Read Info` | Sliders/controls populate from real `128`B profile (`0x05`) | `PENDING` |
| DPI read/write | Change stage DPI (e.g. `1600` -> `2000`), switch stage, tap `Read Info` | `LiveApplyStatusBadge` shows `CONFIRMED` (`0x06` + `0x05` readback) and persists | `PENDING` |
| Performance | Change Polling Rate (`1000 Hz` -> `500 Hz`), LOD, Motion Sync | `CONFIRMED` via `0x05` readback; unsupported cards stay `UNSUPPORTED` | `PENDING` |
| Button mapping | Reassign Side Back/Forward on `Buttons` tab, test physical click | `CONFIRMED` via `0x08` readback; physical button reflects mapping | `PENDING` |
| Macro | Create macro in `Macros`, assign to button, save | `SentUnconfirmed` on `0x15` + `CONFIRMED` on matrix `0x09`; macro executes | `PENDING` |
| Disconnect | Unplug USB OTG while on Mouse tab | Safe disconnect state, no crash, pending jobs cancelled | `PENDING` |
| S75 Pro | Connect AULA S75 Pro keyboard | Existing detection, lighting, keymap, TFT, and clock sync unchanged | `PENDING` |
