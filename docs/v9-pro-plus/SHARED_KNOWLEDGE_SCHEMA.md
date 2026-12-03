# Shared Knowledge Schema (`SHARED_KNOWLEDGE_SCHEMA.md`)

**Status:** `SOURCE_VERIFIED` (Design specification)
**Runtime Coupling:** Zero — `AULA Android` must **never** depend on `AULA-REL` at build time or runtime.

---

## 1. Canonical Device Knowledge Directory (`docs/knowledge/`)

```text
docs/knowledge/
├── DEVICE_REGISTRY.md          # Master table: deviceId, model, SDK family, VID/PIDs, state
├── SOURCE_INDEX.md             # Upstream AULA-REL / AulaToolkit file inventory & hashes
├── MODULE_MAPPING.md           # Upstream JS/TS modules -> Kotlin package/class targets
└── devices/
    └── <device-slug>/
        ├── DEVICE_SPEC.md          # Identification, USB/HID descriptors, disambiguation rules
        ├── PROTOCOL.md             # Framing, Report IDs, session handshake, crypto, retries
        ├── COMMANDS.md             # Exact opcodes, request/response formats, timeouts
        ├── MEMORY_MAP.md           # Profile buffer, key matrix, macro binary offsets
        ├── FEATURES.md             # Capabilities, UI ranges, step sizes, safety exclusions
        ├── SOURCE_TRACEABILITY.md  # Function-by-function upstream trace
        └── TEST_RESULTS.md         # Unit, fixture, mock transport, and hardware evidence
```

---

## 2. Canonical Schemas

### A. Device Identification Schema
- `deviceId` (e.g. `"v9proplus"`), `brand` (`"AULA"`), `name`, `kind` (`KEYBOARD` | `MOUSE`), `sdkFamily` (`"evison-hidsdk"` | `"aula04"` | ...).
- `usbMatches[]`: `{ vendorId, productId, linkRole (USB | DONGLE), usagePage?, usage?, preferredInterface?, reportSize, disambiguationRule }`.
- `disambiguationRule`: `productMatchRegex` + optional runtime readback ID (e.g., Evison `getBaseInfo` `cmd=0x03` byte `7` `configId`).

### B. Protocol & Command Schema
- `transport`: `REPORT_ID` (e.g. `4`), `wiredPacketBytes` (`63` payload / `64` with rId), `wirelessPacketBytes` (`31` payload / `32` with rId), `chunkSize` (`56` / `24`).
- `command`: `{ name, opcodeHex, transferKind (SESSION_CHUNK | SINGLE_PACKET), requestBytes, responseParser, timeoutMs, retryCount, safetyLevel (READ_ONLY | CONFIG_WRITE | DESTRUCTIVE_EXCLUDED) }`.

### C. Memory / Profile Layout Schema
- `bufferName`, `totalBytes`, `readCmd`, `writeCmd`, `fields[]`: `{ key, byteOffset, bitMask?, byteLength, endianness (LE | BE), min, max, step, mappingTable? }`.

### D. Verification States & Versioning
- **States:** `UNVERIFIED` → `SOURCE_VERIFIED` → `PROTOCOL_VERIFIED` → `IMPLEMENTED` → `TESTED` → `HARDWARE_VERIFIED`.
- **Evidence Rule:** A feature may be marked `HARDWARE_VERIFIED` **only** when backed by a recorded physical device test log in `TEST_RESULTS.md`.
- **Versioning:** Each device folder tracks `specVersion` (`1.0.0`), `upstreamSource` (e.g., `Aula Hub Setup 1.1.22.exe`, `app.asar` SHA-256), and a `Changelog` section.
