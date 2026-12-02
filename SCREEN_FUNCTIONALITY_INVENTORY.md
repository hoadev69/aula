# Screen functionality inventory

## Home

| Area | Source | Behavior |
|---|---|---|
| Device cards | `connectedDrivers` in `HomeScreen.kt` | Only drivers whose `profile.id` equals the connected device's `matchedDriver` (state `Connected`). |
| Empty state | `SettingsCard` + `homeNoDeviceHint` (VI/EN) | Shown when no supported device is connected. |
| USB OTG bus list | `supportedDiscovered` | Plugged devices whose VID/PID matches an implemented driver. Click claims it. Unsupported USB devices are not listed. |
| Banner / counter | `connectedSummary` + `matchedDriver != null` | Counts and names only supported connected devices. |

### Driver support rule
`DeviceRegistry.allDrivers()` / `matchDevice()` expose only drivers with `profile.verified == true` (implemented protocol).
`V9ProPlusStubDriver` stays in `knownDrivers` (code kept for future work) but is not exposed, not matched to USB IDs, and not shown in Home, Sidebar or Settings.

Filter: `Detected (USB list) AND Connected (state Connected) AND matchedDriver != null AND profile.verified`.

### Limits
- One device can be claimed at a time (existing `UsbConnectionState`), so Home shows at most one card.
- Supporting a new model means `verified = true` in its profile. The flag is the only "implemented" signal.
