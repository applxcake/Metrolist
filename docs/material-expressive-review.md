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
- Replace indeterminate circular spinners and plain loading text with `LoadingIndicator` or the shared `ContainedLoadingIndicator`. The shared indicator supplies a localized accessibility description. Player controls retain their loading description without repeating it as visible text.
- Use wavy progress for active downloads, playlist imports, cache clearing and backup/restore. The desktop download badge uses a 24 dp wavy ring; its download popup and summary pill use wavy bars. Storage meters and saved episode-listening fractions keep flat indicators. Update downloads already use wavy bars.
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
- Page titles and section headings on Home, Library, Search, Artist, Album, Playlist and settings use emphasized typography roles. These roles supply their own weight, which can be lighter than the previous bold overrides. Collapsing settings app bars retain their inherited sizing and use the emphasized title weight.

Native buttons with custom resting shapes also use the Expressive shapes APIs. Filter chips reuse the shared shelf chip's toggle-button implementation for pressed and checked shapes, including import destinations and lyrics sharing. Connected player and library groups use `animateWidth` with the button's interaction source. The existing static-corner safeguards remain in connected controls because spring interpolation can produce negative corners during rapid toggles and resizing.

## Dialog and typography consistency

Desktop now retains the shared typography roles' letter spacing while applying the selected desktop font. Android error details use the shared body-small metrics with a monospace font instead of a 12 sp line height.

The desktop song and playlist pickers use the shared alert-dialog wrapper, theme small shapes and spacing tokens. Song results use title-medium and body-medium text, thumbnail shapes and surface colors from the theme. Canceling a duplicate-song prompt returns to the search results, so its action says **Cancel** instead of **Skip**.

The shared cast picker uses the density-aware basic dialog and Material dialog shape, container color and elevation. Its device content and size limits remain unchanged. The shared Android, desktop and iOS sleep timer uses numeric duration fields, theme colors, scrollable content and single checkbox targets in its animated Advanced options group. An active timer has separate **Close** and **Cancel timer** actions; closing leaves the timer running.

The shared collection-cover dialog says **Choose image** for the native image picker and **Close** for dismissal. Save failures use the theme error color. The new action has its own base key with explicit untranslated entries; existing library actions keep their wording.

This source pass leaves these findings for the owning lanes or a later focused change:

- Shared media cards, mini-players and badges still use custom corner radii and font sizes. Some follow player styles or compact artwork geometry; compare those variants before replacing their values.
- Settings, account/token login, lyrics, seek sliders, artwork overflow buttons and menu implementations were excluded from this pass. The connected-device content still has a custom grouped-row shape and dropdown.
- The unused `useDarkTheme` overload in `shared/.../ui/theme/Theme.kt` supplies default typography and shapes. Current app roots use the configured overload in `CommonTheme.kt`.

Check the changed dialogs at large font and display scales, with long translations and RTL. Verify duplicate-song cancellation, active-timer dismissal, fade-option keyboard and screen-reader behavior, and the cast picker's width and scrolling. Source and build checks do not establish rendered conformance on Android, desktop or iOS.

Check the emphasized headings with the selected system or app font, long titles and large text. Press connected controls repeatedly while resizing the player, then check selected and disabled chips in import and lyrics dialogs. During loading, verify the localized accessibility descriptions and transitions back to content. Check download badges in compact rows and the download popup, cache clearing, and backup/restore progress. Device verification belongs to the maintainer.

## Motion and loading

Speed Dial's dice tumbles with the theme's fast spatial spring, squash and stretch, and a morph from a square with 12dp corners to Cookie4Sided. Rolling keeps the current pager page or landscape scroll position, including when it selects an item outside the viewport. A visible selected tile pulses with the fast effects spring before its action runs. A rolled playlist starts a mix from one of its songs, picked at random, and the dice keeps rolling while the playlist loads; an empty playlist opens instead. Other items keep their tap action. The animation specs total about 498 ms with the Expressive scheme at normal system speed. With system animations disabled, the dice face uses only a crossfade and the system duration scale makes the transition immediate. Leaving Home or selecting another tile cancels a pending roll. Check repeated rolls, results on other pages, portrait and landscape grids, keyboard and context-menu actions, and system animations off on Android and desktop.

Podcast pages use the panel's surface color for both the page and its pinned app bar. Episode cards use the shared segmented-list corners, including the first, last and single-item cases. Playback progress changes the tint and indicator without enlarging the corners. Check these states in light, dark and pure-black themes on desktop, Android and iOS.

DEFAULT (Standard) must remain the stock Material 3 horizontal `Slider` in shared player controls and settings previews on Android, desktop and iOS. Do not replace or restyle its thumb or track or change its dimensions; only the player palette is passed through `colors`, and TV focus draws a ring around the whole slider. Custom thickness applies only to the other selectable styles.

Player slider style previews show the playing state with wave motion unless system animations are disabled. The thickness dialog is disabled for Standard and previews the other styles using its draft thickness; Cancel discards the draft and Done saves it. Verify dragging from 2 to 10 dp, dismissing without saving, reopening after Done, and disabling system animations on Android, desktop and iOS.

Screen transitions use `NavigationMotion` (`rememberNavigationMotion()`), which combines a scale and fade driven by the theme's Expressive motion scheme. Android desktop mode (an expanded window with a mouse or touchpad) instead uses fade-only transitions for forward navigation, back and predictive back to avoid scaling the whole page; destination content remains centered with a 1200 dp width cap.

Loading states show the content's shape instead of a spinner. `HomeLoadingPlaceholder` is the shared Home skeleton for Android, desktop and iOS when no cached page exists, and the first real page then rises in with `expressiveEntrance`. `HomeUiState.isRevalidating` marks a background fetch over a restored or in-memory page; Home shows a wavy progress bar under the app bar while it runs. Shelves animate insertion, removal and reordering through `animateItem`, and a shelf whose item IDs change crossfades with a spring scale, while metadata-only updates keep the shelf and its scroll position. Lyrics show shimmering placeholder lines at the active-line anchor, matching the configured text size and alignment, and the loaded lyrics rise in. `loadingShimmer` pauses while the screen is not resumed, hidden or obscured.

Statistics uses theme colors and typography for its overview carousels, grouped detail lists and shared image on Android, desktop and iOS. Carousel tiles reserve a square artwork slot and one line each for title and subtitle. A horizontally scrolling connected ToggleButton group selects the period, with the range-mode dropdown before it. Pull-to-refresh uses the shared contained indicator. An extended Share FAB sits above the host-provided bottom inset and collapses while scrolling down. Artist thumbnails cycle through Cookie9Sided, Circle and Cookie12Sided Material shapes by rank. Detail rows use the shared animated segmented shape, and Play and tonal Shuffle reuse the header ButtonGroup with press resizing. Statistics keeps its existing content and scroll position during range changes and refreshes. A wavy linear progress bar appears above the content in reserved space while the content gently dims, then fades back when loading completes or fails. Initial loading still uses the centered indicator until the first snapshot is available. The page and export summary both count total plays from the loaded snapshot; carousel headings count distinct tracks, albums and artists. The exported PNG uses theme color and typography roles, grouped cards, top-three artwork and emphasized ranks. The preview dialog keeps text Cancel and filled Share or Save image actions.

Button-opened account menus, dialogs and FAB menus use the navigation container transform. Bottom sheets retain vertical slide motion without a button morph or content fade, with Material predictive-back scaling on Android 14 and later. Queue containers retain their sheet or drawer animation without shared bounds. Standard dropdowns use Material's appearance and animation; desktop cursor-positioned media menus use the same stock Material dropdown motion. Sources record their bounds before opening. Separate dialog and popup windows reserve transparent space across the parent window and interpolate screen bounds and corner radii. Unanchored dialogs retain their fade, and disabled system animations remove the bounds transform. The account profile hero morphs the avatar into a cookie shape and carries the close button only in the desktop popup; rows keep primary-tinted icons with connected-row press shapes. Account menus use one opaque container with absolute corner radii and a fade-through between the captured button and menu content. Every dismiss path retains the window until the return transform finishes; selected actions run afterward.

Standard Material 3 controls and compact progress indicators are not inherently violations. Existing custom player styles, artwork, user palette choices, dynamic colors and density preferences are preserved. Decorative icons remain unnamed when their parent already supplies the label.

## Verification

The earlier review's combined Gradle run passed Android debug assembly, Android lint, Android app/shared host tests, desktop build/tests, shared desktop/server tests, the Android/shared/protobuf ktlint checks, and Kotlin compilation for both iOS ARM64 targets. Desktop build includes its ktlint checks. Test reports recorded 4,138 passed and 6 skipped, with no failures. Android lint reported 34 warnings and 5 hints after baseline filtering.

The earlier Expressive component pass was verified with the same Gradle run plus Kotlin compilation for both iOS ARM64 targets; it passed with the same lint counts and no test failures. It was not rendered on a device.

Changed Kotlin was formatted with `ktlint --format`. The Compose resource escape check, documentation relative-link check and `git diff --check` passed.

The desktop app was launched with an isolated temporary profile. Its existing onboarding was visually inspected, and the user confirmed the relaunched preview looked good. This does not verify every desktop screen or native Android/iOS behavior. Onboarding source files were not changed, and the pre-existing shared `ui/theme/Theme.kt` edit was preserved.

## Guidance and limits

[Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) documents meaningful icon descriptions and minimum touch targets. [Switch guidance](https://developer.android.com/develop/ui/compose/components/switch) documents thumb content and component colors.

The requested [Material UX-writing guide](https://m3.material.io/foundations/content-design/style-guide/ux-writing-best-practices) could not be read directly because it requires JavaScript. Action-specific wording is an improvement, not a claim that the complete guide was verified. [Android's button guide](https://developer.android.com/develop/ui/compose/quick-guides/content/create-button) provides action-label examples.

Before calling the application fully conformant, manually check:

- Light, dark, pure-black, wallpaper and artwork palettes, including disabled switches and Samsung accessibility contrast.
- Large font/display scales, long translations and RTL layouts, especially collection action rows and connected buttons.
- TalkBack/VoiceOver names, focus order, selected states and keyboard/D-pad access to menus, search-history removal and player controls.
- Android TV rail: Up from the first visible item keeps focus in place. With a track loaded and the player collapsed, Down from the last visible rail item focuses the mini-player metadata; OK expands the player. Repeat with both mini-player styles. With the mini-player dismissed or hidden by the keyboard, Down keeps focus on the last rail item. Right enters content in LTR (Left in RTL), and the opposite direction stays blocked. Repeat with navigation items hidden in settings, including a single visible item.

- About contributor-sheet handle: no hover highlight or tooltip; dragging, click-to-expand/dismiss and accessibility actions still work.
- Compact and expanded layouts, iOS safe areas, reduced-motion settings, and loading/error/empty states.
- Desktop sign-in windows on Linux, Windows and macOS, plus native iOS rendering on a Mac/device.

Use the platform commands in [checks.md](checks.md) for compile, lint and backend verification. Those checks do not replace the manual UI checks above; no coded UI tests are added.

## Expressive mini player options

Appearance > Mini player shows separate Expressive controls on Android and the shared iOS host. Previous, Play/pause and Next default to visible. Subscribe, Add to playlist and Like default to hidden and use the existing library actions and playlist picker. Subscribe is disabled without an artist ID. These actions support local library changes while signed out and mirror changes to YouTube when available.

The artwork progress circle is opt-in so existing artwork keeps its appearance. It uses the shared Material 3 wavy circular indicator over a dark scrim with a white ring. Live streams and unknown durations omit the ring. Progress is read through a lambda inside the indicator; Android retains lifecycle gating and pixel-stepped progress sampling. Wave motion stops while paused, loading or inactive.

Tap artwork to play or pause is also opt-in. Its accessible action follows the playback state and uses the host's haptics and playback restrictions. The rest of the pill still opens the player. Narrow layouts scroll the button row horizontally, preserving space for the song metadata and the existing pill height. Modern and Vintage settings remain independent.

Check each button alone, all buttons hidden and all buttons enabled. Check the scrollable controls with touch and D-pad focus, large text and RTL. Verify artwork contrast on light and dark covers, seeking, track changes, pause, loading, live playback, backgrounding and reopening the player. Verify artist subscription failures, missing artist IDs, playlist dismissal, Like/Unlike and signed-out local actions. Compare Modern and Vintage before and after changing Expressive options. The maintainer runs Android device checks; the shared iOS host also needs a device look.
