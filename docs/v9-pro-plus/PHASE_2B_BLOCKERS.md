# Phase 2B Blockers (`PHASE_2B_BLOCKERS.md`)

Before moving to **Phase 2B (USB Transport & Physical Hardware Diagnostics)** or enabling `verified = true` in `DeviceRegistry`:

1. **Physical USB Interface Descriptors (`0x320F:0x22B7`, `0x22BA`, `0x22A0`):**
   - Need a screenshot or log from AULA Android **Device → USB HID Interfaces** with physical V9 Pro+ connected (Wired and 2.4G/8K Dongle) to confirm:
     - Which interface index belongs to `UsagePage 0xFF1C / Usage 146` vs Boot Mouse (`HID 3/1/2`).
     - Whether that interface exposes Interrupt OUT + IN endpoints or IN + `SET_REPORT` (`0x0204`) only.
     - Whether Interrupt OUT/IN expects byte `0 = 0x04` (`64`B / `32`B) or raw `63`B / `31`B.
2. **Boot Mouse Guard in `UsbHostManager.isLikelyVendorConfigInterface`:**
   - Currently skips `3/1/1` (Boot Keyboard), not `3/1/2` (Boot Mouse). Must add a `3/1/2` guard before auto-connecting to mouse hardware so native Android cursor input is never detached.
3. **Sibling Model Disambiguation (`configId`):**
   - Verify `getBaseInfo` (`cmd=0x03, len=10`, `resp[7]`) on physical `V9 Pro+` vs sibling `0x320F:0x22B7/22BA` models.
4. **UI DPI Step Decision (`50` vs `100`):**
   - Confirm whether `MouseShell` should allow SDK `step = 50` or desktop UI `step = 100`.
