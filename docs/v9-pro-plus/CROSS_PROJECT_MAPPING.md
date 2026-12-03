# Cross-Project Mapping (`CROSS_PROJECT_MAPPING.md`)

**Source:** `AULA-REL` (`info-KZTAsXUu.deobf.js`, `devices.json`, `dpi-s5AT9NEK.js`)
**Target:** `AULA Android` (`io.github.hoadev69.aulaandroid`)

---

## 1. Platform & Transport Differences

| Layer | AULA-REL (Desktop / Electron WebHID) | AULA Android (Native Kotlin / USB Host) | Action Required |
|---|---|---|---|
| Device Discovery | `navigator.hid.getDevices()` filtering `usagePage: 0xFF1C`, `usage: 146` | `UsbManager.deviceList` + `DeviceRegistry.matchDevice(vid, pid, productName)` + `UsbInterface` descriptor | **Reuse** `DeviceRegistry` + `UsbHostManager`; add `0x320F` rules & interface selection |
| HID Output Report (`reportId = 4`) | `device.sendReport(4, buf)` (`63`B wired / `31`B wireless payload) | Android `UsbDeviceConnection`: either Interrupt OUT endpoint (`[0x04, ...buf]` 64B/32B) OR `SET_REPORT` (`0x21`, `0x09`, `0x0204`, `wIndex`) | **Rewrite** in Kotlin inside `UsbHostManager` / `EvisonTransport`; **needs hardware verification** which endpoint/transfer type `0x320F` exposes on Android |
| HID Input Report (`reportId === 4`) | `inputreport` event listener (`event.reportId === 4`, `Uint8Array`) | Interrupt IN endpoint `bulkTransfer` (`epIn`) reading 64B/32B packets starting with `0x04` (or offset shift) | **Rewrite** in Kotlin; **needs hardware verification** of Report ID byte inclusion |
| Session & Chunk Protocol (`q0`) | `startSession (cmd=1)`, `endSession (cmd=2)`, chunk R/W (`63`B/`31`B, `chunkSize=56`/`24`) | Native Kotlin `EvisonProtocol` | **Rewrite** in Kotlin |
| Payload Encryption (`_0`, `X0[0]`) | JS `Uint8Array` XOR helper | Native Kotlin `EvisonCrypto` | **Rewrite** in Kotlin + unit test |
| Profile / Matrix / Macro State (`Q1`) | JS cache + `AULAV9ProPlus` schema | `EvisonProfileCodec` + `V9ProPlusDriver` + `LiveApplyEngine` | **Rewrite** in Kotlin |
| UI | Vue 3 + Element Plus + Three.js (`dpi-s5AT9NEK.js`, `vision-CoRXZL2t.js`) | Jetpack Compose (`MouseShell.kt`) | **Reuse** `MouseShell.kt`, bind to `DeviceDriver` capabilities & `LiveApplyEngine` |

---

## 2. What Can Be Reused vs. Rewritten

- **Reusable (AULA Android):** `DeviceRegistry`, `DeviceDriver`, `UsbHostManager` (USB lifecycle/permissions/logs), `UsbSelectionPolicy`, `LiveApplyEngine`, `DeviceStateSyncCoordinator`, `MouseShell.kt`.
- **Reusable (Knowledge from AULA-REL):** `0x320F` VID/PIDs, `AULAV9ProPlus` 128B profile offsets, `33`B key matrix layout, `0x15` macro binary format, `X0[0]` 64B XOR key, `cmd` opcodes (`0x01, 0x02, 0x03, 0x05, 0x06, 0x07, 0x08, 0x09, 0x15, 0x1A, 0xAA, 0xB3`).
- **Must Be Rewritten in Kotlin:** `EvisonTransport` (Report ID `4` framing over Android `UsbDeviceConnection`), `EvisonProtocol`, `EvisonCrypto`, `EvisonProfileCodec`, `V9ProPlusDriver` (replacing `V9ProPlusStubDriver`).
