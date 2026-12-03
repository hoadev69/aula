# Risks and Unverified Items (`RISKS_AND_UNVERIFIED_ITEMS.md`)

**Audit Date:** 2026-12-03 | **Status:** Must resolve before claiming `HARDWARE_VERIFIED`

---

## 1. Technical & Protocol Unknowns (Require Source/Hardware Verification)

1. **USB Interface Index & Transfer Mode on Android (`0x320F:0x22B7` / `0x22BA` / `0x22A0`):**
   - `AULA-REL` uses WebHID (`usagePage: 0xFF1C`, `usage: 146`, `sendReport(4, buf)`), which abstracts the USB interface number.
   - Android USB Host (`UsbDeviceConnection`) does **not** expose HID Usage Page directly; we must inspect the physical V9 Pro+ USB descriptors via AULA Android's **Device → USB HID Interfaces** tab to determine the exact `preferredInterface`, endpoint directions (`Interrupt OUT` vs `Control SET_REPORT`), and whether Report ID `4` is prepended in `bulkTransfer` / `controlTransfer`.
2. **Mouse Native Input Preservation on Android:**
   - Just like S75 Pro Interface `#0` Boot Keyboard, V9 Pro+ likely has a Boot Mouse interface (`HID 3/1/2`). Claiming the Boot Mouse interface with `force = true` would break mouse cursor movement on Android; `preferredInterface` must target the vendor/collection interface (`HID 3/0/0` or equivalent) rather than `3/1/2`.
3. **Actual Call Sites of XOR Encryption (`_0` / `X0[0]`):**
   - `X0[0]` (64-byte XOR table) and `_0()` are defined in `info-KZTAsXUu.deobf.js`, while `q0.transferData()` sends raw hex bytes directly without calling `_0()`. Before implementing `EvisonCrypto`, verify in `info-KZTAsXUu.deobf.js` where `_0()` is actually called (e.g., `upgradeFirmware`, `setMacroData`, or profile encryption) so we do not double-XOR or skip required XOR.
4. **Shared PID Disambiguation (`0x22B7`, `0x22BA`):**
   - `0x320F:0x22B7` and `0x22BA` are shared across `V9`, `V9+`, `V9Pro`, `V9Pro+`, `V9Max+`, `V9Ultra+`, `X9`, `X9Pro`. Relying on VID/PID alone can misidentify sibling models; `getBaseInfo` (`cmd=3, len=10`, `configId` byte `7`) + `productName` must be checked.

---

## 2. Contradictions Found Between `aula-v9-pro-plus.md` and `AULA-REL` JS Source

1. **DPI Step Size:** `aula-v9-pro-plus.md` (`L23`) cites `dpi-s5AT9NEK.js` (`step 100`), whereas `AULAV9ProPlus.dpi.range` in `info-KZTAsXUu.deobf.js` specifies `step: 50` (`L84` of the MD also says `50`).
2. **Stale Bundle Hash Filenames in MD:** `aula-v9-pro-plus.md` (`L24-28`) lists `key-Cp_PeeEO.js`, `perf-Dy_RC1Lc.js`, `version-BFz3ZYcs.js`, whereas actual files in `AULA-REL/workspace/analysis/pretty/` are `key-DofLpYpK.js`, `perf-Bdv6WCr5.js`, `version-CtnHUfh2.js`.
3. **UI Controller Alignment:** `perf-Bdv6WCr5.js` calls `getGameMode()`/`setGameMode()` (non-Evison mouse SDK), whereas `info-KZTAsXUu.deobf.js` uses `setReport`, `setLiftHeight`, `setDeepSleepTime`, `setKeyPressDelay`, `setMobileSync`, `setLinearCalibration`, `setSensorRotation`.

---

## 3. Safety Exclusions

- `factoryDataReset (0x0D)` and `upgradeFirmware` are **blocked** from implementation until independently verified and guarded.
- Existing **AULA S75 Pro** USB Wired (`Interface #3`), 2.4G Dongle, and TFT (`Interface #2`) implementations must not be altered.
