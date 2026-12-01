# Localization startup fix report

1. **Branch:** `fix/localization-startup-investigation`
2. **SHA before:** `4c9d1936a8af6f70cae3f07d21edabc9cce59f29`
3. **SHA after:** see `git log -1` on the branch (the fix commit)
4. **Build result:** 4c9d193 built OK on CI (run 46571325764). The fix commit has **NOT been built yet**. Run the workflow on this branch.
5. **Crash log:** none. ADB is unavailable and no logcat exists. The crash on the device is not confirmed by a stack trace.
6. **Root cause (mechanism reproduced):** `data class AppStrings` had 392 constructor parameters. The JVM allows at most 255. Kotlin 2.0.20 compiles it without error, but the class file is invalid.
   Reproduced locally with a 391-String data class: it compiles, then `java.lang.ClassFormatError: Too many arguments in method signature in class file Big` on load.
   `EnStrings` is the default of `LocalAppStrings`, so this class loads in the first composition.
7. **Certainty:** the defect is confirmed on JVM. That ART fails the same way at launch is NOT confirmed on the device. Medium-high confidence. The device test decides it.
8. **File changed:** only `ui/i18n/AppI18n.kt`.
9. **Change:** `data class AppStrings(val x: T, ...)` became `class AppStrings { lateinit var x: T ... }`. `EnStrings` and `ViStrings` became `AppStrings().apply { x = ... }`. Same property names, same translations, `trDynamic` untouched. No translation text was edited.
10. **Localization kept:** all 391 translated properties plus `lang`, VI/EN selector, SharedPreferences persistence, non-static `compositionLocalOf` live switching. No caller changed.
11. **Tests done:**
    - Both instances compiled with kotlinc 2.0.20 and run on the JVM. Reflection read all 392 properties on `EnStrings` and `ViStrings`: none uninitialized.
    - `trDynamic` and the `%5` hover format work.
    - PSI parse of 22 files: 0 errors.
    - Git diff touches 1 file. No USB, protocol, backup or manifest change.
12. **Tests not done:** Gradle/APK build, install, startup, language switch, persistence, tab/UI regression on the device.
13. **APK artifact:** none yet. After the workflow runs, find it in the run page as `AulaDeviceStudio-debug-apk`.
14. **Next:** push is done. In GitHub: Actions → *Android Debug APK Build* → Run workflow → branch `fix/localization-startup-investigation`. Install the APK and report. If it still crashes, send the logcat (`FATAL EXCEPTION`) or tell me, and the next step is to investigate the other startup components.
