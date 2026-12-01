# Localization startup audit (commit 4c9d193)

Branch: `fix/localization-startup-investigation` (from `backup/localization-4c9d193`). Working tree was clean.

## Source re-read
| Item | Finding |
|---|---|
| `MainActivity.onCreate` | Unchanged startup order: managers → `registerReceivers()` → `handleUsbIntent` → `setContent`. Identical to the launching build `de4b6f2`. |
| `AppLanguageStore.load/save` | Safe. `getString(.., null)`, `fromCode(null)` returns null, Locale fallback. No `valueOf`. |
| `AppLanguage.fromCode` | `entries.firstOrNull`, no throw. |
| `LocalAppStrings` | `compositionLocalOf { EnStrings }` has a default, no missing-provider crash. |
| `stringsForLanguage` | Exhaustive `when`. |
| `.format` in strings | `"Hover: %s [0x%02X]".format(name, code)` is safe for names like `%5`. |
| **`data class AppStrings(...)`** | **392 primary-constructor parameters.** JVM limit is 255 method arguments. |
| `I18n.S` / `trDynamic` users | All referenced properties exist (checked by script). |

## Build
CI run for 4c9d193 on `main` finished **success**
(https://github.com/hoadev69/aula/actions/runs/46571325764), so there is no compile or packaging error.
The crash is therefore a runtime problem, which matches the 392-parameter class.
