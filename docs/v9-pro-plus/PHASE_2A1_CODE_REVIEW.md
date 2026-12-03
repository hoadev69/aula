# Phase 2A.1 — Independent Protocol Code Review (`PHASE_2A1_CODE_REVIEW.md`)

**Review Date:** 2026-12-03
**Reviewed Targets:** `V9ProPlusProfile.kt`, `EvisonPacketCodec.kt`, `TestEvisonPacketCodec.kt`, `TestLiveApply.kt`, `PHASE_2A_IMPLEMENTATION.md`, `PHASE_2A_TEST_REPORT.md`
**Upstream Reference:** `AULA-REL/workspace/analysis/pretty/info-KZTAsXUu.deobf.js`

---

## 1. Protocol Field & Implementation Verification Matrix

| Field / Behavior | Source File & Location | Expected Behavior | Kotlin Location | Test Coverage | Status |
|---|---|---|---|---|---|
| Report ID & Wired/Wireless lengths | `info-KZTAsXUu.deobf.js` (`q0`, `L1`) | `sendReport(4, buf)`, Wired `63`B (`chunk=56`, `lenIdx=56`), Wireless `31`B (`chunk=24`, `lenIdx=24`) | `V9ProPlusProfile.kt:L20-25, L129-145`; `EvisonPacketCodec.kt:L31-36` | `TestEvisonPacketCodec.kt:L13-22` | **CORRECT** |
| Session headers (`0x01`, `0x02`) | `info-KZTAsXUu.deobf.js` (`y()`, `L1`) | `[0x00, 0x01, cmd, lengthIndex, 0x00, 0x00, ...]` | `EvisonPacketCodec.kt:L20-29` | `TestEvisonPacketCodec.kt:L14-22` | **CORRECT** |
| Chunk framing, `addr` LE & ordering | `info-KZTAsXUu.deobf.js` (`K()`, `L1`) | `[0x00, 0x00, cmd, lenOrIndex, addr&0xFF, (addr>>8)&0xFF, 0x00, payload...]` | `EvisonPacketCodec.kt:L38-73` | `TestEvisonPacketCodec.kt:L31-42` | **CORRECT** |
| Chunk RX decoding & reassembly | `info-KZTAsXUu.deobf.js` (`A()`, `L1`) | `reportId === 4`, `len = data[3]`, slice `7..7+len` | `EvisonPacketCodec.kt:L75-91` | `TestEvisonPacketCodec.kt:L70-79` | **CORRECT** (Kotlin enforces `frame.size >= mode.packetSize` vs JS `>= 7`, stricter & safe) |
| Profile `128`B & unknown byte preservation | `info-KZTAsXUu.deobf.js` (`q()`, `i()`, `AULAV9ProPlus`) | `profileSize=128`, preserves untouched raw bytes | `EvisonPacketCodec.kt:L112-227` | `TestEvisonPacketCodec.kt:L68, 84` | **CORRECT** |
| DPI stages (`6 × 9`B at `14 + i*9`) | `info-KZTAsXUu.deobf.js` (`AULAV9ProPlus.dpi`) | `enabled(0)`, `xyLock(1)`, `xLo/Hi(2..3)`, `yLo/Hi(4..5)`, `RGB(6..8)` | `EvisonPacketCodec.kt:L117-129, 209-227` | `TestEvisonPacketCodec.kt:L61-64, 81-84` | **CORRECT** |
| DPI step discrepancy (`50` vs `100`) | `info-KZTAsXUu.deobf.js` (`step:50`) vs `dpi-s5AT9NEK.js` (`dpiStep:100`) | SDK allows `step=50`, UI uses `100` | `V9ProPlusProfile.kt:L34` (`DPI_SDK_STEP = 50`) | `EvisonPacketCodec.kt:L215` | **INCOMPLETE** (documented; UI step choice deferred to Phase 2B/3) |
| Key Matrix (`33`B = `11 × 3`B) | `info-KZTAsXUu.deobf.js` (`p()`, `Q()`, `f()`, `matrixSize:33`) | `33`B array (`3` bytes per button) | `EvisonPacketCodec.kt:L231-251` | `TestEvisonPacketCodec.kt:L91-95` | **CORRECT** |
| Macro header & slot offsets | `info-KZTAsXUu.deobf.js` (`C()`, `idx=414700`) | `aa 55 82 00 05 00` + `10x 00` + 5 slot offsets (`start=26`) + 4B count `[lo, hi, 0, 0]` | `EvisonPacketCodec.kt:L257-281` | `TestEvisonPacketCodec.kt:L97-111` | **CORRECT** (note: upstream `C()` also only writes 1 byte for slot offset if `> 255`) |
| Macro action `delayMs` endianness | `info-KZTAsXUu.deobf.js` (`s()`, `idx=414000`) | `const {highBits:E, lowBits:H} = Y0(delay); F.push(H, E, j, code)` (**Little-Endian**: `lowBits` first, `highBits` second) | `EvisonPacketCodec.kt:L295-296` (fixed to Little-Endian in Phase 2A.2) | `TestEvisonPacketCodec.kt:L98-115` (`25`, `256`, `500` byte-exact assertions) | **CORRECT** *(Fixed in Phase 2A.2)* |
| Single-packet parsers (`0x1A`, `0xAA`, `0xB3`, `0x03`) | `info-KZTAsXUu.deobf.js` (`idx=426827..427850`) | `resp[7]`, `resp[7]!=0`, `R(resp[7])+R(resp[8])`, `d[7]`, `d[20]+d[21]` | `EvisonPacketCodec.kt:L93-110` | `TestEvisonPacketCodec.kt:L113-118` | **CORRECT** |
| Malformed packets & boundary checks | `TestEvisonPacketCodec.kt` | Rejects `0x0D`/`0xFF`, `reportId != 4`, short frames, `127`B profile, `32`B matrix, `> 3072`B macro | `EvisonPacketCodec.kt` | `TestEvisonPacketCodec.kt:L24-30, 86-89, 95, 104-111` | **CORRECT** |
| `TestLiveApply.kt` & 12 suites execution | `la_test/TestLiveApply.kt:L465-476` | Only 1 line added calling `runEvisonPacketCodecTests()`; all 12 suites run sequentially with zero skips | `TestLiveApply.kt:L475` | `task-2439.log` (all 12 `PASSED` banners printed) | **CORRECT** |

---

## 2. Defects Found (Wait for Approval Before Fixing)

1. **[FIXED in Phase 2A.2 — Defect #1] `EvisonPacketCodec.encodeMacroBuffer` (`L295-296`) `delayMs` endianness:**
   - **Evidence (`info-KZTAsXUu.deobf.js`, `s()` at `idx=414000`):** `const {highBits: E, lowBits: H} = Y0(J.delay); ... F.push(H, E, j, J.code);` — `H` (`lowBits = delay & 0xFF`) is pushed **before** `E` (`highBits = (delay >> 8) & 0xFF`).
   - **Resolution:** Fixed in Phase 2A.2 (`PHASE_2A2_MACRO_ENDIANNESS_FIX.md`) and verified with `delayMs = 25, 256, 500` (`19 00`, `00 01`, `F4 01`).
2. **[INCOMPLETE — Note #2] DPI Step (`50` vs `100`):**
   - `AULAV9ProPlus.dpi.range.step` is `50`, while `dpi-s5AT9NEK.js` UI enforces `100`. Kept `DPI_SDK_STEP = 50` in `V9ProPlusProfile.kt`; UI step decision remains open for Phase 2B/3.
