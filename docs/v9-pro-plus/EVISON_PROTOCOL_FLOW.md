# Evison Protocol Flow & XOR Resolution (`EVISON_PROTOCOL_FLOW.md`)

**Primary Source:** `AULA-REL/workspace/analysis/pretty/info-KZTAsXUu.deobf.js`
**Status:** `SOURCE_VERIFIED`

---

## 1. Resolution of `_0()` and `X0[0]` XOR Encryption

### Exact Definition (`info-KZTAsXUu.deobf.js`, offset `13251`)
- `X0` contains 1 entry: `X0[0]` = `Uint8Array(64)`:
  `11 94 98 48 41 41 44 16 54 58 41 79 81 44 65 16 54 16 54 98 41 45 45 16 51 65 48 46 51 65 46 15 8f 9e 5e 84 b1 e9 84 14 19 84 e4 fd f9 8b 49 84 e8 f4 98 4b 98 43 98 e4 f1 21 31 45 e4 61 54 1e`
- `_0(N, n = 0)` encodes `N` to `Uint8Array` (if not already `Uint8Array`), validates `0 <= n < X0.length` and `X0[n].length === 64`, and computes `W[a] = c[a] ^ X0[n][a % 64]`.

### All Call Sites of `_0()` in `info-KZTAsXUu.deobf.js`
A full-file regex scan (`\b_0\b` across `511,471` bytes) found **only 2 call sites**, both at offsets `499791` and `499816` inside `upgradeFirmware()`:
- `p = await _0(u)` (firmware/header slice)
- `Q = await _0(f)` (firmware payload slice)

### Conclusion (Corrects `aula-v9-pro-plus.md` Section 3)
- **Normal configuration, DPI, polling rate, lighting, key matrix, macro, battery, firmware version, and online checks do NOT use XOR encryption.**
- `q0.communicateWithDevice()` and `q0.transferData()` send and receive **unencrypted** `Uint8Array` frames on Report ID `4` in both Wired (`1`) and Wireless 2.4G (`2`) modes.
- Only `upgradeFirmware()` (explicitly **excluded** from Android implementation) uses `_0()` / `X0[0]`.

---

## 2. Execution Flow Diagrams

### A. Single-Packet Command (`communicateWithDevice(cmd, retries = 3)`)
Used by: `isOnline (0xAA)`, `getBatteryStatus (0x1A)`, `receiverFirmwareVersion (0xB3)`, `startSession (0x01)`, `endSession (0x02)`.

```mermaid
sequenceDiagram
    participant SDK as Evison SDK
    participant HID as WebHID (Report ID 4)
    Note over SDK: Frame: [0x00, 0x01, cmd, lengthIndex(56|24), 0x00, 0x00, ...]
    SDK->>HID: sendReport(4, frame[63|31])
    alt inputreport within 2000ms
        HID-->>SDK: response Uint8Array (0x1A/0xAA -> resp[7]; 0xB3 -> hex(resp[7..8]))
    else timeout / error
        SDK->>HID: retry up to 3x (delay ~200ms)
    end
```

### B. Multi-Chunk Read/Write (`transferData(cmd, totalLen, hexArray?, startChunk = 0)`)
Used by: `getBaseInfo (0x03, 10)`, `deviceFirmwareVersion (0x03, 22)`, `readProfile (0x05, 128)`, `writeProfile (0x06, 128)`, `readDefaultMatrix (0x07, 33)`, `readCurrentMatrix (0x08, 33)`, `writeMatrix (0x09, 33)`, `writeMacro (0x15, len)`.

```mermaid
sequenceDiagram
    participant SDK as Evison SDK
    participant HID as WebHID (Report ID 4)
    SDK->>HID: startSession: communicateWithDevice(0x01)
    HID-->>SDK: ACK
    loop chunk q = 0 .. ceil(totalLen / chunkSize) - 1
        Note over SDK: addr = q * chunkSize (+ startChunk * totalLen if write)
        Note over SDK: hdr = [0x00, 0x00, cmd, lenOrIndex, addr&0xFF, (addr>>8)&0xFF, 0x00, payload...]
        SDK->>HID: sendReport(4, hdr[63|31])
        HID-->>SDK: inputreport (reportId === 4), slice(7, 7 + data[3])
    end
    SDK->>HID: endSession: communicateWithDevice(0x02) (always in finally)
    HID-->>SDK: ACK
```
