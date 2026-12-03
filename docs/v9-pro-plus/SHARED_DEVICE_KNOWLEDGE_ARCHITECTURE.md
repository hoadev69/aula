# Shared Device Knowledge Architecture (`SHARED_DEVICE_KNOWLEDGE_ARCHITECTURE.md`)

## 1. Design Goal (Single Source of Truth, Zero Duplication)

- **`AULA-REL`** remains the **research & extraction lab** (ASAR extraction, JS deobfuscation, raw protocol analysis).
- **`AULA Android/docs/knowledge/`** (proposed for Phase 1) serves as the **normalized, verified device specification store** consumed by Android driver implementations without duplicating `DeviceRegistry` or `UsbHostManager` in code.

---

## 2. Proposed Multi-Device Knowledge Layout (`docs/knowledge/`)

Supporting multiple SDK families (`aula04` Sonix, `evison-hidsdk`, future `hfd` / `0x3554`):

```text
docs/knowledge/
├── DEVICE_REGISTRY.md          # Master index of devices, VID/PIDs, SDK families, verification state
├── SOURCE_INDEX.md             # Exact AULA-REL / AulaToolkit source file paths & hashes
├── MODULE_MAPPING.md           # SDK module -> Android Kotlin class mapping
└── devices/
    └── v9-pro-plus/
        ├── DEVICE_SPEC.md          # USB IDs, disambiguation, hardware specs
        ├── PROTOCOL.md             # Framing, Report ID 4, session handshake, XOR
        ├── COMMANDS.md             # Command opcodes, read/write sequences
        ├── MEMORY_MAP.md           # 128B profile offsets, 33B key matrix, macro binary
        ├── FEATURES.md             # Capabilities & UI ranges
        ├── SOURCE_TRACEABILITY.md  # Function-by-function trace to info-KZTAsXUu.deobf.js
        └── TEST_RESULTS.md         # Unit, mock transport, and physical hardware test log
```

---

## 3. Verification State Machine

Every specification entry must carry one explicit state (never conflating source with hardware):
1. `SOURCE_VERIFIED` — Confirmed in extracted/deobfuscated upstream JS (`AULA-REL`).
2. `PROTOCOL_VERIFIED` — Byte-level packet/offset/crypto logic verified by unit tests against captured/known fixtures.
3. `HARDWARE_VERIFIED` — Confirmed working on physical V9 Pro+ via Android USB Host.
4. `IMPLEMENTED` — Written in Kotlin in `io.github.hoadev69.aulaandroid`.
5. `TESTED` — Covered by automated JVM unit/mock-transport tests.
6. `UNVERIFIED` — Documented only in initial notes or inferred; blocked from release claims.
