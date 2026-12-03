# Phase 2A Test Report (`PHASE_2A_TEST_REPORT.md`)

**Test Date:** 2026-12-03
**Test Runner:** `K2JVMCompiler` (Kotlin `2.0.20`) + `io.github.hoadev69.aulaandroid.protocol.TestLiveApplyKt`

---

## 1. Automated Checks Executed

- **Kotlin 2.0.20 PSI AST Check (`KtSyntaxCheck`):** `KOTLIN_2_0_20_PSI_CHECKED_FILES=29 ERRORS=0` (including `V9ProPlusProfile.kt` and `EvisonPacketCodec.kt`).
- **Offline Unit & Fixture Tests (`TestEvisonPacketCodec.kt`):** `EVISON_PACKET_CODEC_TESTS_PASSED`
  - Report ID `4` prefixing (`withReportId` -> 64B) and `decodeChunkResponse` rejection when `reportId != 4`.
  - Wired (`63`B, `chunkSize=56`, 3 chunks for `128`B) and Wireless (`31`B, `chunkSize=24`, 6 chunks for `128`B) framing + `addrLo/addrHi` + `reassembleChunks`.
  - Rejection of unsafe (`0x0D` factory reset) and unknown (`0xFF`) commands.
  - Synthetic `128`B profile fixture (grounded in `AULAV9ProPlus` offsets in `info-KZTAsXUu.deobf.js`) round-trip: DPI `xDpi=3200 / yDpi=1600 / xyLock=true`, `deepSleepSeconds=300`, `reportRate1=6`, `dpiRank=2`, preserved unknown byte `0x7E`, disabled `0` DPI stages preserved.
  - `33`B key matrix round-trip + malformed `32`B rejection.
  - Macro buffer (`0xAA 0x55 0x82 0x00 0x05 0x00` header) + rejection when `> 3072`B.
  - Single-packet parsers: battery (`0x1A`), online (`0xAA`), receiver FW (`0xB3`), `configId` (`0x03/10`), device FW (`0x03/22`).
- **Existing Regression Suites:** All 11 existing suites passed (`KB_LIVE_APPLY_MIGRATION_TESTS_PASSED` through `INTERFACE_3_EXPERIMENT_TESTS_PASSED`, `ALL_10_LIVE_APPLY_TESTS_PASSED`).

---

## 2. Not Tested Locally

- Android Gradle `assembleDebug` (blocked locally on Termux because `sdk.dir` is absent) and physical hardware tests (deferred to Phase 2B+).
