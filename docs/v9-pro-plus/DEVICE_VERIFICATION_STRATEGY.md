# Device Verification Strategy (`DEVICE_VERIFICATION_STRATEGY.md`)

Because physical V9 Pro+ hardware is limited/not yet attached during design, verification is split into **5 isolated layers**:

| Layer | Scope | Can Run Without Hardware? | What It Proves |
|---|---|---|---|
| 1. **Unit Tests** | `EvisonPacketCodec` (128B profile encode/decode, 6 DPI stages, LE `deepSleep`, `keyPressDelay` hex, 33B matrix `w0`, `0x15` macro binary, `configId` & FW version parsers) | **Yes** | Byte-exact encoding/decoding matching `info-KZTAsXUu.deobf.js` |
| 2. **Protocol Fixture Tests** | Golden byte arrays captured/derived from `info-KZTAsXUu.deobf.js` (`startSession`, `endSession`, chunk headers `addrLo/Hi`, `chunkLen` vs `lengthIndex`) | **Yes** | Multi-chunk splitting (`56`B wired / `24`B wireless) & boundary alignment |
| 3. **Mock Transport Tests** | Fake `EvisonTransport` simulating `0x01`/`0x05`/`0x06`/`0x02` sequences, retries (3x), timeouts, and `endSession` in `finally` | **Yes** | Session safety, error handling, `LiveApplyEngine` integration |
| 4. **USB Descriptor Tests** | Mock `UsbDeviceSummary` with Boot Mouse (`3/1/2`) + Vendor (`3/0/0` or `0xFF`) interfaces | **Yes** | Guarantees Boot Mouse `3/1/2` is never force-claimed |
| 5. **Physical Hardware Tests** | Samsung Galaxy Z Fold4 + physical AULA V9 Pro+ (USB Wired `0x22B7`, 2.4G `0x22BA`, 8K Dongle `0x22A0`) | **No (requires physical V9 Pro+)** | Proves actual `preferredInterface`, Report ID `4` wire format, mouse cursor preservation, and real device read/write |
