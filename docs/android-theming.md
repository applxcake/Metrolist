# Android system colors

`androidApp/.../ui/theme/SystemDynamicColorScheme.kt` supplies the app-wide Material You scheme. Custom seed and song-artwork themes use a separate path, with the same system accessibility contrast on Android 14+. A lifecycle-scoped contrast listener regenerates their roles when contrast changes, even when the seed is unchanged. Android 12–13 use standard contrast. Pure-black surfaces are applied after scheme generation.

On Android 12–13, use Compose's dynamic color scheme. On Android 14+, read the platform's resolved color roles to retain its selected scheme and contrast, except on Samsung.

Samsung's resolved roles can disagree with its selected wallpaper palette, producing default-blue accents and flat gray surfaces. Compose's Android 14+ dynamic scheme reads those same roles, so returning the Compose scheme does not fix this. Reports cover One UI 6, 7, 8, 8.5 and 9; do not gate this path on an assumed fixed One UI release.

For Samsung on Android 14+, feed all five `system_accent{1,2,3}_500` and `system_neutral{1,2}_500` palette colors into the existing MaterialKolor generator. These are palette inputs, not final UI colors. Use `SPEC_2025`, matching the custom/artwork palette generators on Android, desktop and iOS, with `UiModeManager.contrast` for accessibility. Never regenerate from just the primary seed: that discards the user's secondary, tertiary and neutral palettes. Configuration changes refresh wallpaper colors; a lifecycle-scoped contrast listener refreshes accessibility changes.

## Verification

`SystemDynamicColorSchemeTest` exercises role generation without rendering UI: all five palettes, light/dark surfaces, foreground contrast, fixed roles, palette changes, high contrast, non-Samsung system roles, and Android 12–13 behavior.

```bash
./gradlew :androidApp:testDebugUnitTest --tests com.metrolist.android.ui.theme.SystemDynamicColorSchemeTest
```

On an affected Samsung phone, enable Material You with song-artwork colors disabled. Check light and dark themes, switch the system color palette, and change accessibility contrast. Check account/settings dialogs as well as the main screen. Repeat with pure black enabled. JVM tests cannot validate Samsung's actual resource overlays.
