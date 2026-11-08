# Checks and CI

Run the commands for each platform your change affects. Changes to common code require Android, desktop and iOS verification.

## Platform checks

```bash
# Android
./gradlew :androidApp:assembleDebug :androidApp:lintDebug :androidApp:testDebugUnitTest :shared:testAndroidHostTest :androidApp:ktlintCheck

# Desktop and shared
./gradlew :desktopApp:build :shared:desktopTest :shared:ktlintCheck :listenTogetherProto:ktlintCheck

# Shared iOS tests, on macOS with Xcode
./gradlew :shared:iosSimulatorArm64Test
```

Run debug verification separately from release packaging. Shared `BuildConfig.DEBUG` depends on requested task names, so adding a release task disables logging that some backend tests expect.

`:desktopApp:build` includes desktop ktlint and backend tests, but not shared tests. `:shared:desktopTest` also runs `:shared:testServerWithoutReflection`; that task owns three embedded-server suites and removes them from the general test filter to avoid duplicate runs. To select one of those suites, use `:shared:testServerWithoutReflection --tests <suite>`.

Android unit tests include the generated shared Compose catalog on their runtime classpath so backend viewmodel tests can resolve localized messages.

For current-song rows, check playlists, albums, queue, search and wide artist tracklists in light, dark and dynamic color themes. The current row must have a full pill shape, scalloped artwork and readable title, metadata and overflow icon. Check metadata links on hover and keyboard focus. Pause, resume and change tracks, including duplicate queue entries. Check that current-row colors fade in and out, artwork has no dark playback scrim or moving bars, and screen readers announce the current playing or paused state. Repeat rapid track changes and disabled system animations. Check the first, middle and last collection rows, missing and video artwork, selection, reordering, large fonts and RTL. Album artwork must use the number slot without shifting the title. Queue spacing, handles and controls must retain their layout. The maintainer runs Android device checks; shared iOS rendering needs CI and manual verification.

For player metadata, start a search top result with unlinked artist names and a non-English content language. Check the title and artist through rapid Next and Previous, queue edits, audio/video switching and reopening the full player. If audio and metadata differ, export the Devtools playback log. The shared full player records differing media and displayed metadata IDs. Android also records backend mismatches with their queue request and playback instance. Record the build, app and content languages, starting source and button sequence. The maintainer runs device checks.

After Activity, Lifecycle, Navigation3 or Adaptive updates, verify cold starts, deep links, process recreation and predictive Back on Android. Check MainActivity and crash recovery in light and dark themes, with gesture and three-button navigation. MainActivity keeps transparent system bars; crash recovery retains navigation-bar contrast. Check pane resizing and destination restoration on desktop and iOS too. The maintainer runs device checks.

Android lint uses `androidApp/lint-baseline.xml`. Translation and resource checks cannot see all shared Compose accessors, so lint disables `MissingTranslation`, `MissingQuantity`, `PluralsCandidate` and `UnusedResources`.

Android media-session buttons and notification, widget and shortcut glyphs use Material Symbols at weight 400. Transport uses Rounded filled symbols, matching the player; hearts use Outlined filled and unfilled symbols. `MediaButtonIconsTest` checks that custom Previous and Next replace the default skip actions in Media3's platform state and notification button list on API 32 and 33. Check HyperOS and Pixel media controls, the lock screen, Android Auto, picture-in-picture and each widget. Confirm one Previous and one Next, working transport actions, system play/pause, Like and Repeat in their secondary slots, Shuffle in overflow, and distinct liked, repeat and shuffle states. Widget sizes, colors and layouts must stay unchanged. The maintainer runs device checks.

For Android's Original app icon, compare Appearance's picker preview and the launcher with the README icon in release, debug and benchmark builds. Check the black background and white glyph on API 23 to 30, wallpaper colors in light and dark mode on API 31+, different launcher masks and the monochrome glyph with themed icons enabled. Other icon choices and the default selection must retain their behavior.

For the Android mini player, dismiss it slowly and restore it with the bottom navigation visible. The player must pass behind the bar throughout both animations, and the tab icons must stay visible. Check Modern and Vintage styles, gesture and three-button system navigation, hidden app navigation and rail layouts. Resting spacing and full-screen player expansion must stay unchanged. On the shared mobile host, check that mini-player transitions stay within the content area above bottom navigation. With Expressive selected, scroll Home, Search, Library and detail lists behind the pill and check that content stays visible at its rounded ends. The last items, selection controls and floating actions must remain reachable above the pill and navigation. Check visible and hidden navigation, rails, safe areas, RTL and a cleared queue. Modern and Vintage must keep their existing layouts.

For full-player transitions on Android and the shared iOS host, expand and collapse by tapping, Back and dragging in Modern, Vintage and Expressive mini-player styles. Reverse each motion before it finishes, release short drags in both directions and interrupt settling with another drag. The mini player must keep its measured size, insets and corners while moving and fading as one unit. The full player must slide at its final layout size without a stretched teal surface, an empty artwork gradient or a final jump. Test the first opening after a track change with slow artwork loading, then repeat with cached artwork and offline. A loaded mini-player cover must remain available until the matching full-size cover arrives. No previous track's artwork may appear after a skip. Record frame times around opening and closing, especially the first frame and settling, and compare against the supplied recording's 200 ms gaps. Sheet progress must not recompose the player or remeasure its content each frame; static backgrounds must retain their renderer across collapse and reopening. Check background, title, artwork and now-playing-row fades, fullscreen artwork transitions, lyrics retention and completed and cancelled queue predictive Back. Tap Close, Play/Pause, the title and overflow during motion and a held drag. These actions must stay blocked until an anchor settles, while vertical dragging remains interactive. Check hidden and visible navigation, rails, safe areas, rotation, large fonts and disabled system animations. Mini-player progress, marquee and animated backgrounds must stop while hidden. The maintainer runs device checks.

For Android mini-player progress, compare Modern and Vintage during playback, pause, seeking while paused, track changes, crossfades and Cast playback at different speed settings. Expand and collapse the player, background and resume the app, switch to Expressive and play a live stream. Progress must refresh on collapse and resume. Check recomposition counts and CPU samples during equal collapsed, expanded and Expressive playback intervals. Position updates must stay in drawing, and the mini-player frame loop must stop while expanded, paused, loading, backgrounded or displaying Expressive or live content. The maintainer runs these device checks.

With Expressive and Braccato word lyrics active, collapse the retained player, background the app and reopen it in a floating window. Check that hidden lyrics request no animation frames, visible lyrics resume at the current position, and visible word waves and Braccato line exits retain their animation. Repeat with paused playback, settings previews, desktop minimize/restore and the shared iOS host. Record frame timing and a playback log if the window still fails to draw or background playback stops.

Live YouTube tests are opt-in and never run in CI. See [InnerTube live tests](innertube.md#live-tests).

For mobile Equalizer, open it from the player menu and check that the menu finishes closing before the equalizer sheet opens. Check one scrim and drag handle, outside-tap and Close dismissal, drag dismissal, completed and cancelled predictive Back, and repeated opening. Open Tempo and pitch from Equalizer, then return with its Back button, Done and system Back. Check both page transitions, scrolling, large text, RTL, disabled animations, varispeed, Listen Together restrictions and iOS pitch unavailability. Check the Android menu's direct Tempo and pitch entry in both directions. Equalizer presets, live edits, imports and saved profiles must retain their behavior. The maintainer verifies devices; iOS compilation and rendering need macOS.

For the desktop YouTube channel picker, check Portuguese, long translated labels and large font scales with two channels and a long channel list. Cancel and Continue must remain visible while the channel list scrolls. Check the validation-error prompt's Close button too. Android's channel picker uses the standard alert dialog; verify its Continue label with the same locales and font scales.

For the shared About header, check narrow and wide widths, Portuguese and RTL locales, and large font scales on Android, desktop and iOS. Version, architecture and build-type badges wrap onto centered rows and keep single-line labels. A label wider than the card ellipsizes instead of growing vertically. Check that the community buttons below the header still fit and open their links.

For the desktop three-column player bar, resize through 800, 880, 960 and 1280 dp with long song and artist names. The transport group stays centered between equal-width side slots; metadata remains bounded and secondary actions move into their existing overflow menu. Check every player style, RTL, display scaling, action overflow and the separate seek row. The swapped-controls setting retains transport at the start, and the compact layout below 600 dp retains its existing arrangement.

For desktop track rows, check artist Top tracks, albums, playlists and search at narrow and wide widths, including both sides of the artist's 960 dp content breakpoint. Mix downloaded and undownloaded songs, explicit and clean songs, long titles, artist names, counts and albums. The artist's columns must start at the same position in every row, and the explicit badge must follow the title on the same line even when it ellipsizes. Repeat with RTL and large fonts; verify artist links, playback, selection, reorder handles and row menus.

For video shelves, compare Videos, Live performances and From your library with their section headers at narrow and wide widths. Scroll both directions with long titles, large fonts and RTL text; captions must fit their visible cards and fade on small items. Check Home and Search shelves, About Artist photos, desktop Shift+wheel and horizontal trackpad input. Open each shelf's expanded page, scroll past the initial items and verify continuation loading and retry, playback and item menus on Android, desktop and iOS.

For artwork carousels on Android and desktop, check Home's Keep listening, mixes, new releases and recommended albums/playlists, plus artist albums, singles/EPs, playlists and related artists. Check square cropping, narrow and wide windows, large fonts, RTL, touch swipes, mouse drag and Shift+wheel. During dragging, flinging and at both scroll limits, check that artwork and captions stay inside the viewport's rounded corners at both ends. Compare the artist library, Albums and Singles/EPs shelves for the same Material carousel behavior. Repeat the edge checks on video shelves in Home, Search and artist pages. Open and return from full and compressed album, playlist and artist cards to check shared transitions. Check see-all arrows, long-press and right-click menus, album play buttons and artist continuation/retry. Speed Dial, song rows, chips and desktop Home's library filtering must retain their behavior.

For artist pages, resize narrow, wide and short windows in light and dark themes. The hero artwork must end above the artist name, with the name, controls and releases on an opaque theme surface. Scroll the latest release completely into view and back to the hero, including with animated artwork and large text. The image must stay inside its header while scrolling. Repeat on Android and the shared iOS host.

On desktop, open an artist page during playback, then open Queue and fully expand the Lyrics drawer. Open and close both drawers, reverse their animations and drag their resize handles. The artist actions must stay within their slot without a layout exception. Check Subscribe, Radio, Shuffle and Play after resizing, including their press animations, large text and RTL. Repeat artist navigation and window resizing on Android and the shared iOS host.

For desktop Settings and Keyboard shortcuts, open and dismiss each dialog over a page and the expanded player. Check the opening and closing motion, outside clicks, Escape, settings text fields and nested dialogs. The scrim must cover the title bar, navigation rail and player bar throughout the animation and after resizing. Repeat with both desktop layouts, custom window frames, display scaling and reduced motion. Check Integrations, Add to playlist and settings confirmation dialogs through the shared dialog host too.

For About Artist on Android and desktop, sign out of Last.fm and open the artist's About card with cached and uncached photos, then return. Check the photo morph in both directions with normal and reduced animations. Open the hero and a peeking neighbor, swipe several viewer pages, zoom, and close with the button and Back. The return morph must land on the displayed photo without moving the gallery underneath it. Repeat mouse drag, Shift+wheel, narrow/wide resizing, slow images, missing Last.fm data, sharing, downloads and failed detail requests. Confirm Last.fm metadata and separate YouTube text remain visible. On the shared iOS host, check that gallery scrolling and the About details still work. Carousel captions on other screens must remain inside their masks.

For artwork menus, manually check Home shelves (including Keep listening and New releases), expanded Home sections, artist album/single/EP cards, expanded release pages and Statistics on Android, desktop and iOS. Artwork cards have no overflow overlay. Touch long-press, desktop right-click, the Menu key or Shift+F10, and the More options accessibility action must open the same item menu without playing or navigating. Check keyboard access after moving focus between cards, including after dismissing another card’s menu. List rows retain their overflow buttons. The artist latest-release card uses the same artwork-menu gestures and accessibility action without an overflow button; check it on iOS even when no Play button is supplied. Check immediate Subscribe/Subscribed changes on a slow connection, repeated taps, failed requests and refreshes during a request. Only a successful subscribe should produce confetti; repeat with the animator duration scale set to zero.

For settings in Android desktop mode and on tablets, check both sides of the 840 dp content-width breakpoint with playback active and dismissed. In the two-pane layout, scroll the left navigation list to Info/About and search results to their last row. Check the last control in a standard detail page and the equalizer. Both panes must keep their final item above the player bar and system navigation area. Integrations always use full pages: check the back button, the first main switch, disabled controls, settings search, keyboard focus and TV D-pad activation. Toggle each integration off and on: the off state shows only its description below the pill; the on state expands Account, Settings and Advanced in that order, omitting empty sections. Check signed-out account controls, status subtitles and Device Connect permission denial, retry, pairing, forgetting and direct-address connections. Check desktop settings at narrow and wide widths and shared mobile settings on an iPad. On desktop, verify Backup & import, Updates and Devtools show one page heading and their enabled rows match Content on hover, press and keyboard focus. Disabled and informational rows must stay inactive. On native desktop and Android expanded layouts, open every settings category, including Storage, Backup/import, Updates, About, Android Auto and unlocked Devtools where available. Open Fonts, Update details and the playback benchmark, then use Back and settings search. Each settings destination must stay in the detail pane, including after resizing across 840 dp. Verify compact Back navigation still returns through each parent and that Android supported links still opens system settings.

Settings detail rows use `surfaceContainerHigh` at rest and `surfaceContainerHighest` while pressed, without idle outlines. When pure black collapses those tokens to the background, rows use the theme's `surfaceColorAtElevation` at 6 dp and 12 dp respectively. Check light, dark and pure-black themes, including custom controls, lyrics-provider drag rows and unchecked integration switches. Keep the category list unchanged, retain the primary focus ring and animated pressed corners, and verify desktop hover adds no animation. Backup & import, Updates and Devtools must use the same row fills as Content.

For the Android playback benchmark, start a run and cancel it, pause through the player or media session, start another song, navigate back, background the app and dismiss the media session. Each action must stop benchmark audio and release its player and wake lock. Restart a benchmark after cancellation and check that only one player is audible. The maintainer verifies this on a device.

For Devtools, fill the playback log with large diagnostics, then open and reopen the page during playback. Check scrolling, client selection and clear, plus copy and export through the existing platform actions. The latest 300 events render lazily with a 4,096-character preview per event; copy and export retain their existing limits. Open Crash logs with 50 large reports, scroll a report, copy/share it and clear the list. Confirm opening, scrolling and clearing remain responsive on Android, desktop and iOS. The maintainer runs device checks.

For Backup & import, Storage, Updates, Devtools, Android Auto and the playback benchmark, scroll to the last control and back on Android below and above 840 dp. The compact page title should collapse while the content continues scrolling. Repeat with large text and an active mini-player. On desktop, check Backup & import, Storage, Updates and Devtools with wheel, trackpad and mouse dragging at narrow and wide widths.

For integration descriptions, check Polish and large text at narrow Android and desktop widths. The full description must wrap below the main switch when it is off.

For the Android large-window player, check landscape windows above and below 600 dp in height, including a tablet or Android desktop window. The Standard seek bar must retain its stock Material 3 thumb and track, with timestamps below it. Check the close and audio/video controls near the artwork, Cast in the top bar, Queue and Lyrics at the bottom, like/share, player volume and the bounded queue side panel. Mouse drags on the bottom row must not open the queue. Resize with the queue open, dismiss it with Back, the toolbar and downward drags, and check queue selection, reordering and navigation. Confirm compact phone portrait keeps its existing layout and touch swipe to open the queue. Repeat with lyrics, long titles, large fonts, RTL, and Classic and Vintage player styles.

For playlist headers on Android, desktop and iOS, tap or click a truncated title to expand it, then collapse it again. Check public user playlists, YouTube Music playlists, own playlists and local playlists. The header must show the creator, then views, song count and total runtime, followed by the description. Creator links must open the supplied channel, and an available avatar must fit the creator row. During pagination, retain the server count and duration, or show a partial count without a computed total. After loading completes, include hidden tracks in totals and keep the hidden-count label. Search must not change header totals. At content widths of at least 960 dp, the artwork and metadata pane scrolls independently of the song list. In a short window, expand a long title and scroll to its final line and the metadata below it. Check touch scrolling, desktop mouse dragging, wheel and trackpad input, large fonts, RTL, resizing across the layout breakpoints, and playlists with descriptions or no songs.

For Android and iOS full players, check Standard, Classic and Vintage in portrait, landscape and tablet layouts. Check larger play/pause text or icons while playing and paused, including short screens, large fonts and long translations. Button bounds and touch targets must stay unchanged; content must fit while pressing adjacent controls. Queue and Lyrics must stay at the bottom above system insets. Cast must appear in the top bar on supported platforms when enabled, with its connected state and dialog intact. Resize to a short height and increase font size; scroll the player content and confirm the bottom row stays visible. Check with lyrics, video, an active sleep timer and Listen Together guest playback. Use Sleep timer, Shuffle and Repeat from the main player. Standard and Vintage use the connected bottom group; Classic keeps Repeat, Previous, Play/Pause, Next and Like in its main row, Sleep timer in the bottom row and Shuffle in the queue. Tablet layouts and the player pane beside an open landscape queue use the connected group, with Shuffle omitted for Classic. Open the timer dialog from both the player and queue. Start, cancel and restart the timer with a different duration; check the active countdown and end-of-song timer. Toggle shuffle and repeat from each location and confirm the other shows the same state. Check connected-group overflow at narrow widths and large fonts. Confirm Cast never appears in the bottom row and hides when casting is unavailable, its visibility setting is off or Listen Together guest playback is active. The iOS host currently disables casting. The queue keeps Sleep timer, Shuffle and Repeat, and the shared iOS player menu keeps Sleep timer. Check the fullscreen video player timer and queue timer too. Standard must retain the stock Material 3 Slider.

For labeled play/pause controls, toggle playback repeatedly in the desktop bottom bar, fullscreen players and mobile players. Check that the label crossfades and its width changes smoothly, including French, long translations, large fonts and RTL. Repeat with fixed-width controls, rounded-rectangle play buttons, loading and disabled system animations. Screen readers must announce only the current action during the transition. Icon-only controls must retain their descriptions.

For the landscape queue on Android and the shared iOS host, open the queue in Standard, Classic and Vintage on a small phone and a tablet. Check that artwork, metadata and playback controls remain visible and usable beside the bounded queue. Scroll the player in short windows, toggle lyrics, and check video, large text and RTL. Close with Back, the toolbar and a downward drag, then rotate with the queue open and closed. Portrait must retain its existing layout and gestures. The queue header shows a loading indicator while loading, then track count and duration; artist names belong to the song rows. In locked and unlocked states, confirm the queue retains Sleep timer, Shuffle, Repeat, lock and collapse. Open the timer dialog and change playback modes from both the queue and player. Repeat on desktop, which shares the queue content; both locations must use the same timer and playback state.

For player Back navigation on Android, start predictive Back with the portrait, landscape or fullscreen queue open. The expanded queue must shrink with the gesture, restore on cancellation and slide closed on commit while the player stays open. Its collapsed controls must retain their size. Repeat with a selected queue row, TV movement and an open track menu; Back must clear the active interaction or close the menu first. Open player and lyrics menus and a nested dialog, then verify each Back closes only the topmost overlay. From normal and expanded lyrics, Back must collapse the player and reopening must retain lyrics mode. Check artwork fullscreen still exits fullscreen first, the offset editor and lyrics selection still close first, and three-button navigation still dismisses one layer at a time. Repeat the applicable flows on iOS. The maintainer runs device checks.

For queue dismissal on Android and the shared mobile host, drag down from the sheet handle and from the list at its top. Scroll a long list to the top and continue the same drag. Repeat with the queue locked and unlocked in Standard, Classic and Vintage, and confirm a short drag returns to the expanded sheet. List scrolling, reorder handles, selection and horizontal swipe removal must still work. Check that closing the queue blocks further actions and that landscape and tablet queue panels retain their controls. The maintainer runs device checks.

For shared queue spacing, compare the header, current, selected, normal and suggested rows on desktop and the mobile portrait sheet and landscape side panel. The header and rows share a 12 dp horizontal inset and 12 dp corners, except the desktop header's 16 dp top corners; song rows have 4 dp gaps. Check locked and unlocked states, selecting and clearing rows, pointer hover and presses. Unlocked rows without handles must align artwork and text with rows that have handles. Drag single and selected rows, swipe an unselected row to remove it, undo removal and relock the queue. Check narrow widths, large fonts and RTL. Device verification belongs to the maintainer.

For the desktop queue panel, check regular, expanded and video fullscreen players in French and RTL. The header's top corners match the panel, and its title, count, duration and lock remain visible without a close button or second Queue heading above the list. Close and reopen with the floating toolbar chevron and the player's Queue button. The chevron points right in LTR and left in RTL. Check opening at the current track, scrolling through suggested tracks, narrow widths and large fonts. Mobile queue sheets retain their headings, corners and downward collapse arrows.

For Android TV player controls, open the mini-player with D-pad OK and confirm Play/Pause receives visible focus. Traverse and activate playback, like, share/menu, the audio/video switch, Queue, Lyrics and Cast when available in each style. Activate Sleep timer, Shuffle and Repeat from both the main player and queue menu, using the queue for Classic Shuffle. Confirm both locations control the same playback state and open the timer dialog. Repeat in portrait, landscape and tablet layouts, with playback paused, playing and loading; check focus when returning from menus and collapsing/reopening the player. The maintainer runs device checks.

`.editorconfig` changes run Android and desktop ktlint checks. Flatpak manifest and Makefile changes run manifest parsing and packaging-target dry runs in repository checks.

`make ios-test` parses all Swift host sources with the iOS Simulator SDK on macOS; it requires Xcode command-line tools.

For lyrics settings on Android and desktop, open the preview before opening the player’s lyrics. Check a song with lyrics, pause/resume, seek, a saved timing offset, track changes, a song without lyrics and a dismissed player. Drag provider handles with touch and mouse, including the first and last rows and disabled providers. Reopen settings to check persistence, and check the handle’s move menu with keyboard or TV D-pad.

On Android and the shared iOS host, open Search lyrics from the lyrics actions. The source button must stay visible. Search lyrics and Choose lyrics use standard centered Material dialogs with window margins. Check the keyboard, landscape, large text and RTL, including Cancel, Back and outside-tap dismissal. Provider results use the shared segmented menu rows. Check initial loading, more providers arriving, empty results and selection. Loading must show a full-size indicator and its label, without a tiny ring under the title. The maintainer runs device checks.

For playlist import progress, start an import and leave Backup & import settings. Check both desktop title bars, Android phone and large-window layouts, and the shared iOS shell. The card must reserve space above Android content. Cancel during matching and saving, dismiss failures and partial results, and confirm completed imports disappear after six seconds. Repeat with long titles and large text.

For button-opened containers, check the desktop account menu opens on the first click and closes on outside click, Escape, its close button and item selection. On Android and iOS, check outside taps, Back and item selection. The account container must grow from the avatar and return to it with absolute corner radii, without a circular menu clip or a translucent copy. Confirm the avatar reappears after closing and rapid taps cannot trigger actions during either transition. Check the Android and shared mobile account avatar, player overflow, song/album/playlist sheets, queue, sleep timer, tempo controls, Speed Dial sheets and Add song/Create playlist FABs. Bottom sheets must slide vertically without a button morph or content fade, and their opening button must remain visible. On Android 14 and later, slowly swipe Back from either edge: modal sheets must scale with gesture progress while the scrim stays visible, slide out on completion and restore their size on cancellation. Check partial and expanded sheets, repeated open/close, menu-action dismissal, outside taps, accessibility dismissal and three-button Back. The sheet must stay opaque and move as one surface, with no extra rows at the bottom. Older Android, desktop and iOS retain normal sheet slides. Dialogs, account menus and FAB popups must morph back to their source on dismissal, including after an action closes them. Library page navigation uses only the lean transition. Standard sort and overflow dropdowns retain Material's appearance and animation; desktop cursor-positioned menus use stock Material dropdown motion. Button-anchored desktop media and lyrics menus leave an 8 dp gap, flip above when needed and scroll within the available window space. Repeat with keyboard activation, Back and cancelled predictive Back, reduced motion, RTL, display scaling, parent-window resizing and a second monitor. Closing containers must block further actions. Dialogs opened by backend events retain their existing fallback. Device verification belongs to the maintainer.

## Repository scripts

Run the relevant tests when changing scripts, translations, hooks or packaging:

```bash
node --test .github/scripts/*.test.cjs
actionlint
python3 scripts/check_compose_resource_escapes.py
python3 scripts/test_compose_resource_escapes.py
python3 scripts/check_translation_mechanics.py
python3 scripts/test_translation_mechanics.py
python3 scripts/test_hooks.py
python3 scripts/test_deps.py
python3 scripts/test_build_ios.py
python3 scripts/test_deps.py
python3 scripts/test_build_appimage.py
python3 scripts/test_dmg_packaging.py
python3 scripts/test_distribution.py
python3 .github/actions/upload-desktop-sentry/test_verify_metadata.py
python3 .github/tests/test_desktop_launcher.py
python3 .github/tests/test_release_workflows.py
python3 .github/tests/test_macos_packaging.py
python3 .github/tests/test_repository_checks.py
python3 scripts/test_metromem.py
python3 -m unittest discover -s scripts -p 'test_collect_android_apks.py'
python3 scripts/test_generate_android_strings.py

# Not run in CI
python3 scripts/test_find_unused_strings.py
python3 -m unittest scripts/test_tester_release_version.py
```

Repository checks run for shared catalog and translation-validator changes, iOS version-script changes, and profiler changes. The workflow-trigger test ensures every Python check can trigger its own workflow and covers these script inputs.

`test_generate_android_strings.py` compiles the production task and source filters in an isolated Gradle build, then checks scanning, missing keys, XML escaping and stale output removal. It runs in Android debug CI. Set `GRADLE` to a wrapper executable when builds need a shared lock.

`test_dmg_packaging.py` runs the production DMG task in an isolated Gradle build with mocked macOS tools. It checks both artwork updates, a single conversion cycle, and cleanup after tool and detach failures. It also checks target selection and trimming of release JARs for native arm64 and x64 builds on a simulated Apple Silicon host. Set `GRADLE` to a wrapper executable when builds need a shared lock. Verify the real Finder layout and volume icon on macOS before release.

The escape check rejects Android-only `\'` and `%%`, which Compose renders literally. The Weblate workflow and pruning are described in [strings.md](strings.md). Dictionary verification commands are in [japanese-romanization.md](japanese-romanization.md#verification).

## Pre-commit hook

Enable both hooks with `./scripts/setup-hooks.sh` in each checkout. Python 3 must be on `PATH`.

`pre-commit` runs `git diff --cached --check`, then validates changed `shared/src/commonMain/composeResources/values*/strings.xml` files from the Git index. It rejects malformed XML and Android-only `\'` or `%%` escapes. Unstaged edits do not affect the result; deleted files are skipped. It never formats, stages, stashes or discards work. Builds and formatting checks remain separate.

## Commit-message hook

`commit-msg` requires a Conventional Commit subject in the form `<type>[optional scope][!]: <description>`, with a nonempty description and no trailing period or whitespace. Allowed types are `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`, `chore` and `revert`. Bodies and footers are allowed.

The check is strict. Git-generated `fixup!`, `squash!`, `amend!` and plain merge/revert subjects are rejected too. The hook reports an error without rewriting the message.

`scripts/test_hooks.py` exercises both hooks in a temporary repository, including partial staging and alternate indexes, without committing or touching the real worktree.

## Packaging failures

Normal build tasks run their integrity checks automatically. If one fails, inspect its diagnostic rather than bypassing it:

- Android string generation rejects referenced keys missing from the shared catalog. APK verification requires the Compose `strings.commonMain.cvr` asset.
- Desktop checks require compiled application classes, readable JARs, the correct platform's natives and the Java 25 runtime with its CDS archive and launcher options. They reject removed QuickJS, reflection and pinyin dependencies. See [desktop.md](desktop.md) and [kotlin-reflect.md](kotlin-reflect.md).
- Kuromoji checks reject bundled dictionary payloads or changed vendored engine assets. See [japanese-romanization.md](japanese-romanization.md).

The platform workflow YAML files under `.github/workflows/` define triggers and the full check lists.

macOS runners cost far more than Linux runners. Pull requests therefore compile the iOS Kotlin targets on Linux, and the macOS simulator job runs on a pull request only when it touches iOS sources, iOS build scripts or workflows, or shared Gradle configuration. Pushes to `main`, manual runs and releases always run the macOS job. Pull requests verify desktop on Linux x64 only; pushes to `main` also verify Linux arm64. Verification jobs use Ubuntu 26.04 runners, while Linux AppImage packaging stays on Ubuntu 24.04 so the AppImages keep its older glibc baseline. Documentation-only changes do not trigger every platform build.

## CI cache rules

Preserve these rules when changing workflows:

- Verification builds use `-Pmetrolist.sourceRevision=` to avoid invalidating Kotlin compilation on every commit. Published packages retain the real revision. On iOS, clear it only for backend tests, not the Xcode archive.
- Give each distinct task graph its own `prepare-ci-gradle` cache scope. Android debug and release, and iOS tests and packaging, must not overwrite each other's caches.
- Do not persist the configuration cache for builds that read credentials during configuration, including Android debug and iOS jobs. Release Android and desktop packaging use `--no-configuration-cache` to avoid serializing secrets into a cache entry.
- Pull requests may restore caches but must not save them. Keep native cache keys specific to runner architecture, OS and toolchain. iOS caches `~/.konan` separately for tests and packaging, with a dependency fingerprint so changed dependencies can save an updated cache. Fallback restores must retain the full OS, architecture, Kotlin, Xcode and task-graph prefix. Test and packaging jobs must both pass. Windows caches NuGet packages by SDK and project dependencies, without caching build outputs.
- Release Android skips `lintVitalRelease` with `-x` because debug verification already runs lint. Do not replace this with `checkReleaseBuilds = false`, which unregisters the task.

Measure cache changes on hosted runners with cold and repeated warm runs. Local timings do not establish CI speedups.

Arch verification restores the unprivileged builder's Gradle caches and wrapper from a separate OS, architecture and dependency-scoped cache. Only successful pushes to main save it. It does not persist the project configuration cache.

Repository checks always validate translations. Flatpak validation runs for changes to `flatpak/`, `Makefile`, workflows or its changed-path script. A failed changed-path check runs Flatpak validation too.

## Automated issue and PR triage

[LLM triage](../.github/workflows/llm-triage.yml) runs when an issue or PR opens or reopens. It skips bots and PRs from owners, members and collaborators. It reads only the default branch's script and AGENTS.md, never PR code. The repository secret `OPENROUTER_API_KEY` enables the OpenRouter request; missing credentials, failed reads or requests, and invalid responses leave the item unchanged.

The script posts to [OpenRouter's Decisions API](https://openrouter.ai/docs/api/api-reference/alphadecisions/submit-a-decisions-request) with model `perplexity/pplx-decider-flash-v1.2`. The JSON `state` contains the title, up to 12,000 body characters, author association, repository label descriptions, rejected-feature policy and rules, and up to ten same-repository duplicate candidates. The questions treat item metadata as untrusted data. They ask for a verdict, a candidate number or `none`, a zero-based rule index or `none`, and one `noul` probability for each existing allowlisted label.

The script adds a label only when its `noul` probability is at least 0.7 and never removes labels. Closure requires both the selected verdict probability and the selected evidence probability to be at least 0.85. Evidence must identify a supplied duplicate candidate or an exact rejected-feature rule. PRs can close only for a rejected feature. The script uses the selected entries in `probabilities`, not the response's separate `confidence` values. Missing or invalid answers and request timeouts leave the item unchanged.

The `keep` verdict posts no comment. Other verdicts use fixed English templates. `needs_info` asks for the app version, device and OS, reproduction steps and a Devtools playback log. Duplicate comments link the candidate, and rejected-feature comments quote the rule with mentions and markup neutralized. Each comment includes the reopening note and hidden bot marker. The marker prevents the same verdict from commenting or closing again after reopening.

For verdicts with a comment, the script records it before adding labels or closing. If a later write fails, the job fails and a maintainer must apply any missing action; reruns preserve the marker instead of repeating it. A `keep` verdict can reapply labels on reruns without posting a comment. Run the Node tests above, `actionlint`, and `python3 -m unittest discover -s .github/tests` when changing triage. Tests mock the Decisions response and never call the live API.
