# Third-Party and Upstream Notices

This document separates (1) upstream GPL-3.0-or-later material from `livvaa/AulaToolkit` and (2) third-party build/runtime dependencies resolved by Gradle (`./gradlew :app:dependencies --configuration releaseRuntimeClasspath`).

---

## 1. Upstream Material (`livvaa/AulaToolkit` — `GPL-3.0-or-later`)

- **Upstream Repository**: https://github.com/livvaa/AulaToolkit
- **Copyright Notice**: `Copyright (C) 2026 Livvaa`
- **Upstream License**: GNU General Public License v3.0 or later (`GPL-3.0-or-later`)

### A. Verbatim Copied Assets
The following PNG files in `app/src/main/assets/devices/` are byte-for-byte identical (verified by SHA-256) to files in `ref-aulatoolkit/src/renderer/src/assets/devices/`:

- `app/src/main/assets/devices/s75pro.png`
- `app/src/main/assets/devices/s75pro-top.png`
- `app/src/main/assets/devices/sc900.png`

### B. Adapted / Derived Kotlin Modules & Protocol Constants
- `app/src/main/java/io/github/hoadev69/aulaandroid/protocol/s75pro/S75ProDriver.kt` — Adapted from `src/main/hid/drivers/aula04Driver.ts`.
- `app/src/main/java/io/github/hoadev69/aulaandroid/protocol/s75pro/S75ProProfile.kt` — Packet builders, layout coordinates, keycode tables, lighting/bar modes, and screen frame encoders derived from `s75pro.ts`, `s75pro.layout.ts`, `aula04.ts`, `keycodes.ts`, `screenFrames.ts`, and `effectTracker.ts`.
- `app/src/main/java/io/github/hoadev69/aulaandroid/protocol/s75pro/TftImageProcessor.kt` — `computeTftScaledRect` scaling math matching `src/renderer/src/media.ts` (`drawInto`).
- `app/src/main/java/io/github/hoadev69/aulaandroid/ui/components/LightingPanel.kt` — `LIGHTING_SWATCHES` and `CAP` bitmask constants matching `ui.tsx` and `LightingPanel.tsx` (status: `NEEDS REVIEW` for data vs. code expression).
- Protocol/behavior reference notes only (Android code independently implemented): `UsbHostManager.kt` (`nextInput(300)` ACK timing), `ScreenPanel.kt`, `V9ProPlusStubDriver.kt`.

---

## 2. Third-Party Dependencies (Gradle Resolved — `Apache-2.0` Compatible)

All dependencies below were resolved via `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` and verified directly from their Maven `.pom` `<licenses>` metadata in the local Gradle cache.

### A. Runtime Dependencies (Packaged in APK)

| Dependency | Resolved Version | Source | Verified License | Status |
|---|---|---|---|---|
| `org.jetbrains.kotlin:kotlin-stdlib` (+ `kotlin-stdlib-common`) | `2.0.20` | Maven Central | Apache License 2.0 | **VERIFIED** |
| `androidx.core:core-ktx` (+ `core`) | `1.13.1` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.lifecycle:lifecycle-runtime-ktx` (+ `lifecycle-common`, `lifecycle-common-java8`) | `2.8.6` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.activity:activity-compose` | `1.9.2` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.compose.ui:ui` (+ `ui-graphics`, `ui-text`, `ui-unit`, `ui-util`, `ui-geometry`) | `1.7.3` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.compose.foundation:foundation` (+ `foundation-layout`) | `1.7.3` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.compose.animation:animation` (+ `animation-core`) | `1.7.3` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.compose.runtime:runtime` | `1.7.3` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.compose.material3:material3` | `1.3.0` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.compose.material:material-icons-core` (+ `material-icons-extended`, `material-ripple`) | `1.7.3` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.annotation:annotation` / `annotation-experimental` | `1.8.1` / `1.4.1` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.collection:collection` | `1.4.4` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `androidx.emoji2:emoji2` | `1.3.0` | Google Maven | Apache Software License 2.0 | **VERIFIED** |

### B. BOM / Version Alignment Platform (Not Packaged as Code)

| Platform | Version | Source | Verified License | Status |
|---|---|---|---|---|
| `androidx.compose:compose-bom` | `2024.09.03` | Google Maven | Apache Software License 2.0 | **VERIFIED** |

### C. Build-Only Tools & Plugins (Not Packaged in APK)

| Tool / Plugin | Version | Source | Verified License | Status |
|---|---|---|---|---|
| `com.android.tools.build:gradle` (Android Gradle Plugin) | `8.5.2` | Google Maven | Apache Software License 2.0 | **VERIFIED** |
| `org.jetbrains.kotlin.android` / `org.jetbrains.kotlin.plugin.compose` | `2.0.20` | Maven Central / Gradle Plugin Portal | Apache License 2.0 | **VERIFIED** |
