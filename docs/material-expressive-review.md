# Material 3 Expressive review

## Assessment

The application uses Material 3 Expressive, but source inspection alone does not establish full visual or accessibility conformance. Android, desktop and the shared iOS UI have Expressive root themes. The shared adaptive scaffold uses `ShortNavigationBar` and `WideNavigationRail`; player and settings controls also use connected buttons, toggle buttons, split buttons and Expressive loading indicators.

The [Compose Styles update](https://developer.android.com/develop/ui/compose/styles/styles-update) describes an experimental API undergoing redesign, not a required replacement for `MaterialExpressiveTheme`. This review does not adopt that API or change dependencies.

## Scope

The source review covered theme entry points and overrides, font selection, navigation, shared screen/component usage, settings switches, player actions, search, collection headers, media menus, account/about dialogs, onboarding and login. Cross-platform searches checked Material imports, loading components, literal UI text and icon-button labels. This is not a claim that every screen, locale or interaction was rendered and inspected.

## Corrections

- Supply the selected font through Material's `Typography(fontFamily = ...)` constructor on Android, desktop and shared UI. Previously only the regular roles were customized, leaving Expressive emphasized roles with the default font.
- Let `Switch` provide thumb-icon colors for checked, unchecked and disabled states instead of overriding its state-aware colors.
- Label previously unnamed back, close, clear-search, overflow, menu-header, sort-direction and guest mute controls using existing localized resources or the action's existing label.
- Keep shared modal-sheet drag handles free of hover and press indication while retaining click actions, dragging and accessibility semantics. This includes the contributor sheet in About.
- Give the account close and search-history removal buttons explicit 48 dp targets instead of 36 dp and 24 dp bounds.
- Use “Play” and “Not now” for the Android/iOS continue-playback prompt instead of “Yes” and “No”. Existing translated resources supply these labels; no locale catalog is rewritten.
- Reuse the shared Expressive `ContainedLoadingIndicator` for desktop sign-in, iOS playlist pagination, the Android auto-playlist loading state and the lyrics share preview, matching their existing counterparts.

- Give Material buttons and icon buttons that set no custom shape the Expressive press morph through `ButtonDefaults.shapes()` and `IconButtonDefaults.shapes()`.
- Replace indeterminate `CircularProgressIndicator` with `LoadingIndicator` and `LinearProgressIndicator` with `LinearWavyProgressIndicator`. Storage meters and the 10 dp desktop download ring keep their flat indicators, and the player seek bar keeps the user's slider style.
- Use `PullToRefreshDefaults.LoadingIndicator` in the shared `RefreshIndicator`.
- Use `LargeFlexibleTopAppBar` for collapsing large app bars.
- Render simple overflow and sort menus with `DropdownMenuPopup` and `DropdownMenuGroup`, matching `ExpressiveSelectionMenu`. Search-history dropdowns and the context media menu keep their custom containers.
- Round every corner of a pressed connected-group row through the shared `segmentedGroupShape`, matching Expressive segmented list items. Android, desktop and Listen Together settings rows and podcast episode rows use it; Android sub-screen rows now pass their interaction source so the press state is observed.
- Shared queue rows apply an 8% content-color tint on pointer hover, preserving selected and current-track backgrounds. Check pointer entry and exit on ordinary, selected and current tracks in desktop Up Next, including fullscreen, in light and dark themes.
- Give the favorite and sheet-menu icon toggles `IconButtonDefaults.toggleableShapes()`.
- Keep Home metadata links out of the TV D-pad path, show primary-color focus outlines on TV media-menu actions, and dismiss TV dialogs with Back before root navigation handles it.
- Use the play/pause content color and selected Like's `onPrimary` color for TV focus rings so they contrast with primary-filled controls. The primary-filled lyrics-menu button uses a 3 dp `onPrimary` focus ring for keyboard and TV navigation. D-pad traversal still needs an Android TV retest.
- Show offline state in the Home app bar's `subtitle` slot instead of appending it to the title.
- Hide Android's floating recognition button while a search query is submitted so it cannot cover result-row menus above the mini player. Recognition remains available from the main search screen and Home.
- Emphasized type roles are not adopted: the app's baseline display and headline roles are already bold, so the default Emphasized weights would render lighter.

## Motion and loading

Player slider style previews show the playing state with wave motion unless system animations are disabled. The thickness dialog previews the selected style using its draft thickness, including Standard; Cancel discards the draft and Done saves it. Verify dragging from 2 to 10 dp, dismissing without saving, reopening after Done, and disabling system animations on Android, desktop and iOS.

Screen transitions use `NavigationMotion` (`rememberNavigationMotion()`), which combines a scale and fade driven by the theme's Expressive motion scheme. Android desktop mode (an expanded window with a mouse or touchpad) instead uses fade-only transitions for forward navigation, back and predictive back to avoid scaling the whole page; destination content remains centered with a 1200 dp width cap.

Loading states show the content's shape instead of a spinner. `HomeLoadingPlaceholder` is the shared Home skeleton for Android, desktop and iOS when no cached page exists, and the first real page then rises in with `expressiveEntrance`. `HomeUiState.isRevalidating` marks a background fetch over a restored or in-memory page; Home shows a wavy progress bar under the app bar while it runs. Shelves animate insertion, removal and reordering through `animateItem`, and a shelf whose item IDs change crossfades with a spring scale, while metadata-only updates keep the shelf and its scroll position. Lyrics show shimmering placeholder lines at the active-line anchor, matching the configured text size and alignment, and the loaded lyrics rise in. `loadingShimmer` pauses while the screen is not resumed, hidden or obscured.

Statistics keeps its existing content and scroll position during range changes and refreshes on Android, desktop and iOS. A wavy linear progress bar appears above the content in reserved space while the content gently dims, then fades back when loading completes or fails. Initial loading still uses the centered indicator until the first snapshot is available.

The account menu opens with a spring scale from its anchor corner (centered when modal, from the top edge in the mobile dialog). Its profile hero morphs the avatar into a cookie shape and carries the close button only in the desktop popup; rows keep primary-tinted icons with connected-row press shapes, and groups enter with a stagger.

Standard Material 3 controls and compact progress indicators are not inherently violations. Existing custom player styles, artwork, user palette choices, dynamic colors and density preferences are preserved. Decorative icons remain unnamed when their parent already supplies the label.

## Verification

The combined Gradle run passed Android debug assembly, Android lint, Android app/shared host tests, desktop build/tests, shared desktop/server tests, the Android/shared/protobuf ktlint checks, and Kotlin compilation for both iOS ARM64 targets. Desktop build includes its ktlint checks. Test reports recorded 4,138 passed and 6 skipped, with no failures. Android lint reported 34 warnings and 5 hints after baseline filtering.

The Expressive component pass was verified with the same Gradle run plus Kotlin compilation for both iOS ARM64 targets; it passed with the same lint counts and no test failures. It was not rendered on a device.

Changed Kotlin was formatted with `ktlint --format`. The Compose resource escape check, documentation relative-link check and `git diff --check` passed.

The desktop app was launched with an isolated temporary profile. Its existing onboarding was visually inspected, and the user confirmed the relaunched preview looked good. This does not verify every desktop screen or native Android/iOS behavior. Onboarding source files were not changed, and the pre-existing shared `ui/theme/Theme.kt` edit was preserved.

## Guidance and limits

[Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) documents meaningful icon descriptions and minimum touch targets. [Switch guidance](https://developer.android.com/develop/ui/compose/components/switch) documents thumb content and component colors.

The requested [Material UX-writing guide](https://m3.material.io/foundations/content-design/style-guide/ux-writing-best-practices) could not be read directly because it requires JavaScript. Action-specific wording is an improvement, not a claim that the complete guide was verified. [Android's button guide](https://developer.android.com/develop/ui/compose/quick-guides/content/create-button) provides action-label examples.

Before calling the application fully conformant, manually check:

- Light, dark, pure-black, wallpaper and artwork palettes, including disabled switches and Samsung accessibility contrast.
- Large font/display scales, long translations and RTL layouts, especially collection action rows and connected buttons.
- TalkBack/VoiceOver names, focus order, selected states and keyboard/D-pad access to menus, search-history removal and player controls.
- Android TV rail: Up from the first visible item and Down from the last visible item keep focus in place, with the mini-player both visible and hidden. Right enters content in LTR (Left in RTL); repeat with navigation items hidden in settings.

- About contributor-sheet handle: no hover highlight or tooltip; dragging, click-to-expand/dismiss and accessibility actions still work.
- Compact and expanded layouts, iOS safe areas, reduced-motion settings, and loading/error/empty states.
- Desktop sign-in windows on Linux, Windows and macOS, plus native iOS rendering on a Mac/device.

Use the platform commands in [checks.md](checks.md) for compile, lint and backend verification. Those checks do not replace the manual UI checks above; no coded UI tests are added.
