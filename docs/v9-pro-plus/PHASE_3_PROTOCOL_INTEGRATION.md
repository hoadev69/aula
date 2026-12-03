# PHASE 3 — Evison Protocol Integration (`PHASE_3_PROTOCOL_INTEGRATION.md`)

- **Transport**: `EvisonTransport` wraps `UsbHostManager.sendInterruptAndWait(...)` using whichever `UsbInterface` (`IF #1` or `IF #2`) the user manually selected in `DeviceHardwareSection`. `IF #0` (`BOOT_MOUSE 3/1/2`) remains excluded by `UsbSelectionPolicy`.
- **Framing**: Report ID `0x04` prepended via `EvisonPacketCodec.withReportId(...)` (`64`B wired / `32`B wireless); RX normalizer handles both `64`B/`32`B (leading `0x04`) and `63`B/`31`B (Report ID stripped) responses.
- **Session Lifecycle**: `transferRead` and `transferWrite` always bracket chunk exchanges with `SESSION_START (0x01)` and `SESSION_END (0x02)` in `finally`.
- **DPI Step Resolution**: `info-KZTAsXUu.deobf.js` schema defines `100..42000` with SDK `step = 50`; `dpi-s5AT9NEK.js` UI used `step = 100`. `V9ProPlusDriver` and `MouseDpiSection` use `100..42000` with `step = 50` (valid for all `100`-step and `50`-step values).
- **Readback Policy**: Every `128`B profile write (`0x06`) reads back `0x05` and requires byte-for-byte equality for `FeatureApplyOutcome.Confirmed`; `33`B matrix write (`0x09`) reads back `0x08`; `0x15` macro write returns `FeatureApplyOutcome.SentUnconfirmed`.
