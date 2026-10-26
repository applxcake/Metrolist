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
- Give the account close and search-history removal buttons explicit 48 dp targets instead of 36 dp and 24 dp bounds.
- Use “Play” and “Not now” for the Android/iOS continue-playback prompt instead of “Yes” and “No”. Existing translated resources supply these labels; no locale catalog is rewritten.
- Reuse the shared Expressive `ContainedLoadingIndicator` for desktop sign-in, iOS playlist pagination, the Android auto-playlist loading state and the lyrics share preview, matching their existing counterparts.

Standard Material 3 controls and compact progress indicators are not inherently violations. Existing custom player styles, artwork, user palette choices, dynamic colors and density preferences are preserved. Decorative icons remain unnamed when their parent already supplies the label.

## Verification

The combined Gradle run passed Android debug assembly, Android lint, Android app/shared host tests, desktop build/tests, shared desktop/server tests, the Android/shared/protobuf ktlint checks, and Kotlin compilation for both iOS ARM64 targets. Desktop build includes its ktlint checks. Test reports recorded 4,138 passed and 6 skipped, with no failures. Android lint reported 34 warnings and 5 hints after baseline filtering.

Changed Kotlin was formatted with `ktlint --format`. The Compose resource escape check, documentation relative-link check and `git diff --check` passed.

The desktop app was launched with an isolated temporary profile. Its existing onboarding was visually inspected, and the user confirmed the relaunched preview looked good. This does not verify every desktop screen or native Android/iOS behavior. Onboarding source files were not changed, and the pre-existing shared `ui/theme/Theme.kt` edit was preserved.

## Guidance and limits

[Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) documents meaningful icon descriptions and minimum touch targets. [Switch guidance](https://developer.android.com/develop/ui/compose/components/switch) documents thumb content and component colors.

The requested [Material UX-writing guide](https://m3.material.io/foundations/content-design/style-guide/ux-writing-best-practices) could not be read directly because it requires JavaScript. Action-specific wording is an improvement, not a claim that the complete guide was verified. [Android's button guide](https://developer.android.com/develop/ui/compose/quick-guides/content/create-button) provides action-label examples.

Before calling the application fully conformant, manually check:

- Light, dark, pure-black, wallpaper and artwork palettes, including disabled switches and Samsung accessibility contrast.
- Large font/display scales, long translations and RTL layouts, especially collection action rows and connected buttons.
- TalkBack/VoiceOver names, focus order, selected states and keyboard/D-pad access to menus, search-history removal and player controls.
- Compact and expanded layouts, iOS safe areas, reduced-motion settings, and loading/error/empty states.
- Desktop sign-in windows on Linux, Windows and macOS, plus native iOS rendering on a Mac/device.

Use the platform commands in [checks.md](checks.md) for compile, lint and backend verification. Those checks do not replace the manual UI checks above; no coded UI tests are added.
