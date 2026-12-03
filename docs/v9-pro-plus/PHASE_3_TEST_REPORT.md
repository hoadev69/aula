# PHASE 3 — Automated Test Report (`PHASE_3_TEST_REPORT.md`)

- **Date**: 2026-12-03
- **`git diff --check`**: PASSED (exit 0)
- **Kotlin 2.0.20 PSI Syntax Check (`KtSyntaxCheck`)**: `KOTLIN_2_0_20_PSI_CHECKED_FILES=10 ERRORS=0`

| Suite | Result | Coverage |
|---|---|---|
| `TestEvisonTransportAndDriver` | **PASSED** (`EVISON_TRANSPORT_AND_DRIVER_TESTS_PASSED`) | `V9ValueMaps` roundtrips, `SESSION_START`/`SESSION_END` lifecycle, chunked `128`B read with leading `0x04`, timeout/disconnect cleanup, 63B RX normalization |
| `TestEvisonPacketCodec` | **PASSED** (`EVISON_PACKET_CODEC_TESTS_PASSED`) | Profile `128`B, DPI stages, key matrix `33`B, macro `0x15` delay endianness & `3072`B limit, `0xAA`/`0x1A`/`0x03`/`0xB3` parsers |
| `TestCandidateRegistration` | **PASSED** (`CANDIDATE_REGISTRATION_TESTS_PASSED`) | `0x22B7`, `0x22BA`, `0x22A0` candidate-only matching; `S75Pro` verified unaffected |
| `TestUsbSelectionPolicy` | **PASSED** (`USB_SELECTION_POLICY_TESTS_PASSED`) | 25 assertions: Boot Mouse/Keyboard exclusion, preferred interface bypass fix, descriptor classification, JSON export |
| `TestLiveApplyKt` | **PASSED** (all 9 suite markers) | `LiveApplyEngine`, `AutoClockSyncCoordinator`, `DeviceStateSyncCoordinator`, `S75Pro` lighting/per-key/TFT regression suites |
