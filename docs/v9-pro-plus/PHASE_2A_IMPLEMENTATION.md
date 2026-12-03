# Phase 2A Implementation Report (`PHASE_2A_IMPLEMENTATION.md`)

**Branch / HEAD:** `docs/readme-release-preparation` @ `b1c66f3` (uncommitted Phase 2A additions)
**Scope:** Pure-Kotlin Evison protocol foundation (offline only; `UsbHostManager`, `DeviceRegistry`, `V9ProPlusStubDriver`, Gradle, and `S75Pro*` untouched).

---

## 1. Files Created

1. `app/src/main/java/io/github/hoadev69/aulaandroid/protocol/v9proplus/V9ProPlusProfile.kt`
   - USB IDs (`0x320F:0x22B7` Wired, `0x22BA` 2.4G, `0x22A0` 8K Dongle, UsagePage `0xFF1C`), `verified = false`.
   - `EvisonLinkMode` (`WIRED`: `chunkSize=56, packetSize=63`; `WIRELESS_24G`: `chunkSize=24, packetSize=31`).
   - Safe opcodes (`0x01, 0x02, 0x03, 0x05, 0x06, 0x07, 0x08, 0x09, 0x15, 0x1A, 0xAA, 0xB3`), `Offset` constants (`128`B profile), `V9DpiStage`, `V9ProfileSnapshot`, `V9MacroAction`, `V9MacroSlot`.
2. `app/src/main/java/io/github/hoadev69/aulaandroid/protocol/v9proplus/EvisonPacketCodec.kt`
   - `encodeSessionCommand()` & `withReportId(..., reportId = 4)` (raw unencrypted frames; `_0()` XOR excluded).
   - `encodeChunkFrames()`, `decodeChunkResponse()`, `reassembleChunks()`.
   - `parseProfile()` / `serializeProfile()` (`128`B, preserving unknown raw bytes and disabled `0` DPI stages).
   - `parseKeyMatrix()` / `serializeKeyMatrix()` (`33`B = 11 × 3-byte entries).
   - `encodeMacroBuffer()` (`<= 3072`B, `0xAA 0x55 0x82 0x00 0x05 0x00` header).
   - Single-packet parsers (`parseBatteryResponse`, `parseOnlineResponse`, `parseReceiverFwResponse`, `parseBaseInfoConfigId`, `parseDeviceFwVersion`).

---

## 2. Verification of Restrictions

- `DeviceRegistry.kt`: untouched (`V9ProPlusStubDriver` remains `verified = false`).
- `UsbHostManager.kt`: untouched.
- `build.gradle.kts` / dependencies: untouched.
- No XOR encryption in normal config commands, no `0x0D` factory reset, no firmware upgrade.
