# Development

## Set up a checkout

Use Eclipse Temurin 25, including for the IDE's Gradle JVM. The build requires the `ADOPTIUM` vendor. Java and Kotlin bytecode target 21; the desktop runtime is Java 25. For a custom JDK location, set Gradle's `org.gradle.java.installations.paths`.

`gradle.properties` caps the Gradle daemon at 4 GB of heap and 1 GB of metaspace, runs Kotlin in that daemon, limits builds to 4 parallel workers and stops idle daemons after 30 minutes. Android lint and Kotlin/Native compilation run inside the Gradle daemon, so a full Android, desktop and iOS check run with more workers or less heap can fail with `GC overhead limit exceeded` even when the machine has free memory. Override these values in `~/.gradle/gradle.properties` rather than editing the shared file for one machine.

Kotlin and the Compose compiler share the catalog's `kotlin` version, currently 2.4.21. AGP uses 9.5.0. `gradle.properties` enables `kotlin.internal.incremental.enableUnsafeOptimizationsForMultiplatform` so edits to common sources can compile incrementally. Fresh CI checkouts compile non-incrementally. If a local build misbehaves after changing an expect/actual pair, clean `:shared`. KSP stays at 2.3.13 and Room at 3.0.3. If combined checks exhaust the 4 GB heap, increase `org.gradle.jvmargs` for that invocation and use `--no-parallel`.

The Kotlin 2.5 migration at `9b0b4bcc0` made common-source edit builds slower. Its replacement incremental option passed a body edit but failed a common ABI edit with `EXPECT_ACTUAL_IR_MISMATCH` on desktop. The build returns to Kotlin 2.4.21 and the old opt-in for [issue #571](https://github.com/MetrolistGroup/Metrolist-KMP/issues/571). See [the regression measurements](build-performance.md#local-edit-regression-in-kotlin-25) before changing compiler or heap settings. A no-op build does not measure performance after a source edit.

For a report about slow builds, include the full Gradle command, RAM, whether it followed a clean or a source edit, and which file changed. Add `--profile --no-scan -Pkotlin.build.report.output=file` to collect task times and Kotlin rebuild reasons. Compare an unchanged second invocation with an edit to common sources.

From the repository root:

```bash
git submodule update --init --recursive
./scripts/setup-hooks.sh
```

`metroproto` supplies the shared protocol definitions; coordinate schema changes in its upstream repository. `opusDecoder` needs its `libopus` submodule for native builds.

Install the Android SDK required by `androidApp/build.gradle.kts`, accept its licenses and set `sdk.dir` in the untracked `local.properties`. `./scripts/deps.sh` can provision Temurin 25 and an Android SDK on Linux and macOS. On Windows, install both manually; the script rejects Windows before installing anything. With SDK command-line tools available, `buildOpusJni` installs its pinned NDK and CMake when missing.

## Build and run

### Android

```bash
./gradlew :androidApp:assembleDebug
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

Use a connected device or booted emulator running Android 7 or later. Open Metrolist from its launcher after installing. Releases use one universal APK; ABI splits are unsupported.

Debug APKs include unshrunk code and debugging dependencies. Compare release APKs when measuring shipped size. Incremental ZIP packaging can retain unused bytes, so delete the APK output directory and package again before comparing sizes.

### Desktop

```bash
./gradlew :desktopApp:run
./gradlew :desktopApp:build
```

The second command runs desktop checks but does not run shared tests. Linux login needs system WebKitGTK libraries. See [desktop.md](desktop.md) for platform prerequisites, packaging and troubleshooting. Audio decoding uses the bundled FFmpeg libraries.

### iOS

Use macOS with Xcode, its command-line tools and an installed iOS Simulator runtime. Boot a simulator before using `--run`.

```bash
./scripts/build_ios.sh --sim --run
```

The script builds the shared Kotlin framework through the Xcode project and copies the simulator app to `dist/Metrolist.app`. Open `iosApp/iosApp.xcodeproj` to debug the Swift host or configure signing for device development. Both direct Xcode builds and the wrapper derive bundle version metadata from `appVersion` through `scripts/ios_version.sh`; the wrapper fails if Xcode is unavailable.

```bash
./scripts/build_ios.sh --ipa
```

This produces `dist/Metrolist.ipa` without signing. It needs signing or a suitable sideloading tool before device installation. Linux can compile shared iOS sources, but it cannot build or run the Xcode app.

iOS playback uses AVPlayer time observers and KVO for readiness, rate, buffering and output-volume changes. Progress samples run every 100 ms of media time while the mobile UI is resumed and every second otherwise; paused or stalled players do not need a coroutine polling loop. Media-time boundaries trigger preparation, silence skips, crossfade entry and corrected endings independently of that cadence. Only active audio gain ramps retain fine updates (20 ms of media time for crossfade, 100 ms for end-of-song sleep fades), without publishing progress to the whole UI. Volume and sleep-timer gain changes also read the native position so they preserve crossfade progress between UI samples. Sync, seeks and persistence read the native position on demand. The small `playbackObservation` cinterop protocol exposes the Objective-C KVO callback to Kotlin; observers belong to each player/item and are removed on replacement or release.

iOS screen privacy covers app content while the app is inactive and during screen recording or mirroring, including when a login token is revealed. It cannot prevent ordinary screenshots; the iOS setting describes this limit.

iOS lyrics support long-press selection and the shared customizable image editor. Images are shared as temporary PNG files through the native share sheet and removed when sharing finishes. Canceling the share sheet keeps the editor open for retry.

## Find the code for a change

See [AGENTS.md](../AGENTS.md#modules) for modules and source sets. Put reusable logic in `shared`; keep platform APIs and native lifecycle handling in their platform source sets.

The maintainer-supplied Gradient app icon sources live in `assets/app-icons/gradient/`. Its foreground, monochrome and full SVGs center the glyph in a 52dp box on the 108dp adaptive canvas, matching the visual size of Android's Original glyph. Render `foreground.svg` and `full.svg` with `rsvg-convert -w 512 -h 512`, then encode them as lossless WebP for Android's `drawable-nodpi` resources. Keep the Android monochrome vector's transform in sync with `monochrome.svg`. Render `full.svg` at 1024px and convert it to an RGB PNG for iOS's `GRADIENT.appiconset/AppIcon.png`. Gradient is an optional Android and iOS icon; desktop has no alternate-icon selector. The default icon and Kayé's existing alternates are unchanged.

Android's Original icon matches the README icon (`fastlane/metadata/android/en-US/images/icon.png`). The picker, the adaptive icon and the legacy launcher icon share `ic_launcher_foreground.xml` and `app_icon_original_background.xml`, and themed icons use `ic_launcher_monochrome.xml`. Below API 31 it is a white glyph on black. On API 31+ `values-v31/colors.xml` takes the wallpaper's primary container and on-primary-container colors, like the About screen logo. Desktop's `logo.*` files and iOS's `AppIcon.appiconset` use separate artwork.

Shared UI glyphs in `shared/src/commonMain/kotlin/com/metrolist/shared/ui/icons/` come from Google's [Material Symbols SVGs](https://github.com/google/material-design-icons/tree/10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7/symbols/web), under the [Apache 2.0 license](https://github.com/google/material-design-icons/blob/10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7/LICENSE). `scripts/generate_material_symbols.py` pins that revision and maps property names to SVG names. It uses weight 400, grade 0 and optical size 24. Filled uses the Outlined family with `fill1`; Rounded preserves each entry's existing fill. `FavoriteBorder` always stays hollow. The compatibility names `Movie` and `PictureInPicture` map to `smart_display` and `picture_in_picture_alt`, preserving the video-screen and bottom-right inset glyphs. The script includes auto-mirrored entries and the Explicit, Saved, Liked and Downloaded status badges, preserving their mirroring, sizes and colors.

Run `python3 scripts/generate_material_symbols.py regen`, then `verify`. To refresh upstream, pass `--revision <full-commit-sha>`, update `UPSTREAM_REVISION` and record that SHA in the commit body. Paths use the 960-unit grid and `materialSymbol` translates them down by 960. The script normalizes Google's remaining 24-unit SVGs with fontTools. Run `python3 scripts/test_generate_material_symbols.py` and the shared desktop icon test after changing the generator.

The `taskbar` command refreshes Windows' four 75px ICO glyphs under `desktopApp/src/jvmMain/resources/`, using `rsvg-convert` and Pillow. It preserves their black outlines, white interiors and PNG encoding. Windows title-bar glyphs in `WindowsWindowFrame.kt` retain their platform-native artwork. Tray and launcher logos, the eight `MetrolistIconsBrand` marks and iOS app-icon assets have no Material Symbols replacement and remain separate artwork. The upstream license is included at `assets/material-symbols/LICENSE`. Android notification and widget drawables are maintained separately.

| Change | Start here |
| --- | --- |
| Screens and components | `androidApp/src/main/kotlin/com/metrolist/android/ui/`, `desktopApp/src/jvmMain/kotlin/com/metrolist/desktop/ui/`, and `shared/src/commonMain/kotlin/com/metrolist/shared/ui/` |
| Screen state and loading | `shared/src/commonMain/kotlin/com/metrolist/shared/viewmodels/`; Android also has wrappers under `androidApp/.../viewmodels/` |
| YouTube requests and parsing | `shared/src/commonMain/kotlin/com/metrolist/shared/api/YouTubeRepository.kt` and the adjacent API operations; stream extraction is under `shared/.../youtube/` |
| Database entities and queries | `shared/src/commonMain/kotlin/com/metrolist/shared/db/`, starting with `MusicDatabase.kt` |
| Preferences | `shared/.../constants/PreferenceKeys.kt` and `shared/.../settings/Settings.kt` |
| Playback | Shared `ui/playback/PlaybackController.kt`, Android `playback/PlayerConnection.kt`, desktop `state/playback/`, and shared `iosMain/.../playback/` |

For example, Android's `ui/screens/HomeScreen.kt` uses the Android `HomeViewModel`, which wraps the shared `HomeViewModel`. The shared class loads API data through `YouTubeRepository` and reads local state through `MusicDatabase`. Follow a screen's imports rather than assuming every platform uses the same wrapper. Koin registrations are in the platform `di/` directories and shared `youtube/di/SharedModule.kt`.

Android's standard and retained-root navigation hosts scope Playlist, Album, Artist, Browse and About Artist ViewModels to their entries. The built-in history playlist also scopes its HistoryViewModel to the entry. Back retains their stores and saved UI state for Forward. New navigation discards forward history and clears abandoned stores after outgoing content leaves composition. Root and player ViewModels keep their activity scope. Forward history saves each route's source tab across recreation. Discarding a detail entry cancels loading and collectors. Playlist and history edits, artist subscriptions and automatic download preparation continue in the application scope; result callbacks stop when the ViewModel clears. Clearing a playlist entry also commits its pending drag reorder. Queued downloads belong to the download manager. Desktop uses the same navigator with a separate page host. Neither desktop nor iOS calls `toEntries`. iOS artist, album and browse loaders belong to live back-stack entries, so Back reuses loaded pages. Popping an entry cancels its work; session and content-locale changes replace retained detail state. Desktop reuses a retained album only when its ID and session match. Explicit refresh still reloads it.

Each artist name in the shared Now Playing line opens that artist directly. Portrait, landscape, tablet and expanded desktop layouts keep their existing text style and marquee timing. Names and their tap targets move together; separators and names without a usable artist ID are not clickable. Each linked name has its own screen-reader action and keyboard focus target. Desktop artist selection closes the expanded player and opens the selected artist page. Media menus retain the artist picker.

Queue song rows on Android, desktop and iOS show the title, artist and duration without source subtitles. Queue source metadata still controls recommendations, auto-mix and the separate suggested section.

The shared queue header and song rows use a 12 dp horizontal inset and 12 dp corners, with 4 dp gaps between rows. The desktop header's top corners match the panel's 16 dp radius. Current, selected and normal rows retain this geometry. When unlocked, rows without a reorder handle reserve the same handle space so artwork and text align.

Player and audio settings offer Legacy shuffle, enabled by default. It puts the current occurrence first and randomizes every other queue occurrence, including played songs and generated recommendations. This matches the traversal order in legacy Metrolist's `MusicService.applyShuffleOrder` at [e6fea3b](https://github.com/MetrolistGroup/Metrolist/blob/e6fea3b36c68841bad21daa6252e1d69ecd3afbe/app/src/main/kotlin/com/metrolist/music/playback/MusicService.kt#L2876). Legacy uses a Media3 shuffle permutation; KMP displays the reordered queue directly. Turning Legacy shuffle off preserves KMP's current occurrence and played history, randomizes only upcoming explicit entries, and keeps generated recommendations and auto-mix entries afterward in their existing order. Both modes preserve duplicate occurrences and active playback. Disabling shuffle keeps played history and restores the canonical order of unplayed entries. Changing the setting applies the next time shuffle is enabled.

Tapping a search result inside a playlist, album or stored song collection queues the whole collection in its current sort order and starts at the tapped occurrence. Search only filters the visible rows. Downloaded-playlist filters still limit the collection.

Album Play all, Shuffle, selection controls and album menus use the same queue initialization as tapping an album track. On iOS, this retains a radio seed so playback can continue into recommendations after the album. Auto-load more and repeat settings control continuation.

Player and audio settings offer **Keep paused when changing songs**, off by default. When enabled, local skips and song selections keep an existing pause. A first song still starts playing. End-of-track transitions, Cast and received remote commands retain their existing behavior.

Desktop manual Next can promote an already prepared successor with the chosen play/pause intent. Active crossfades and podcasts retain ordinary advancement so cancellation and episode resume positions still apply.

Queue rows fill missing durations from the song database and refresh when stored durations become available. This includes Cache and Downloaded items and incomplete restored or transferred queues. Known durations on incoming items are preserved; songs without a positive duration in either source remain unknown.

On Android TV, long-press a queue track and choose **Move**. Up/Down moves the grabbed queue occurrence; OK places it, and OK on another row picks it up without leaving movement mode. Back places a grabbed track, then exits movement mode. **Multi-select** enables row selection; Right or a long press opens a side menu with playlist, remove, download and like actions. Sleep timer, shuffle and repeat remain available in the queue menu as well as the main player. Classic uses the queue for shuffle. Both locations control the same playback session. The queue menu retains its track options. TV uses these menus instead of the touch queue lock and floating toolbars. Validate long queues, duplicate songs, the first/last rows, switching grabbed tracks, returning from menus and all bulk actions with a TV remote.

On Android TV, the lyrics **Sources** search dialog opens the keyboard only when a field is activated with OK. Up/Down moves through the title, artist, online search and Search controls. The keyboard's Search action submits the same validated query as the Search button. Check this flow with a TV remote, including dismissing the keyboard with Back and returning to each field.

The TV queue takes D-pad focus after its opening animation settles and returns focus to Play/Pause after closing. Check opening, navigating and closing it with a remote in portrait and landscape, including an empty queue. Touch layouts keep their existing focus behavior.

Android YouTube sign-in keeps trusted HTTPS redirects and popup handoffs inside its login WebView. Untrusted hosts and external schemes, including `intent://` and `market://`, are blocked instead of launching a browser or another app. Verify sign-in and channel switching with Chrome and YouTube Music installed.

Switch Channel waits for an explicit choice before saving credentials. When account discovery returns multiple channels, use the app's channel picker. If it returns zero or one channel, including after a discovery failure, Android, iOS and the desktop embedded browser stay open: choose the account or channel in YouTube Music, then press **Complete sign-in**. Canceling leaves the stored session unchanged. Check an existing browser session, a single-channel account, multiple channels, a failed discovery request and cancellation on each platform.

The shared account popup opens Switch Channel from the profile picture. The account chip contains the logout button and retains its confirmation dialog. A smaller token-login row connects directly below the chip. Android, desktop and iOS share one plain-text token editor. The Show token switch starts off each time the screen opens and hides the editor and Save changes button. Turning it on reveals the combined token in a single multiline text box. The sensitive-data warning can be dismissed permanently. Save changes parses the text with the existing token parser and verifies the session before replacing stored credentials. Validation errors appear below the text box. The editor and full-width Save changes button scroll above the keyboard and navigation area. Check avatar keyboard and screen-reader actions, logout cancel/confirm, and token editing at narrow widths and large text sizes. Check warning dismissal after restart, hidden tokens after reopening, and D-pad access to the switch, text box and Save changes button.

Android Home's top app bar includes a listening-history shortcut to the existing History screen; History also remains available from the account menu.

History keeps its search field visible while a query is active on Android, desktop and iOS, including when no songs match or a search is loading or fails. An empty search result uses the no-results message; the no-playback-history state is reserved for an empty history without a query. Verify that an unmatched query can be edited and cleared without leaving History.

History displays the latest eligible play per song. Select all uses those displayed rows across pages. Single and selected-row deletion remove only those plays, so an older play of the same song can appear after deletion. Verify this on Android, desktop and iOS, including search and optional YouTube deletion.

Song and artwork carousels omit previous/next buttons, horizontal scrollbars and their reserved space on every platform. Desktop rows support Shift+wheel, horizontal touchpad scrolling, mouse dragging and keyboard navigation. Unmodified vertical wheel and touchpad input scrolls the page. See [desktop scrolling verification](desktop.md#horizontal-scrolling) for platform checks; also verify touch paging on Android and iOS. Vertical page scrollbars remain available.

Android Auto lists **Shuffle** before the songs in playlists, albums, Liked songs and Downloads. Selecting it starts the collection at a random song with shuffle enabled and every other occurrence upcoming. Turning shuffle off keeps the current song and restores collection order for the upcoming songs. The action occupies the first browse row; song IDs retain their collection positions. Verify selection and pagination on an Android Auto head unit or Desktop Head Unit.

Android system media controls place Like beside Previous and Repeat beside Next. Repeat cycles off, all and one with a matching icon. Shuffle remains after Repeat in overflow and Android Auto actions. Verify the lock screen, notification controls on Android 12 and earlier, and Android Auto on a device or Desktop Head Unit.

Android Auto settings include a **Quick-add playlist** selected from editable saved playlists. The now-playing **Add to playlist** button adds the current song through the shared playlist mutation path, including YouTube sync and duplicate checks. Select the destination on the phone before driving; an unset or deleted destination prompts for configuration. Android Auto settings are available on phones as well as automotive devices. Verify the button in the head unit overflow, local and synced additions, duplicate taps, missing destinations and network failures.

Android Auto exposes **Add to queue** on songs in Home, History, Library and playlists when the host supports browse actions. It appends the selected song through the existing queue handler, preserves active playback, filters unavailable offline content and respects Listen Together guest playback locks. Verify the button and queue behavior on an Android Auto head unit or Desktop Head Unit.

Browse actions require a positive `ControllerInfo.maxCommandsForMediaItems`, supplied by a legacy host through `BROWSER_ROOT_HINTS_KEY_CUSTOM_BROWSER_ACTION_LIMIT`. Media3 publishes the action definitions on the root and the supported action IDs on song rows. The app does not gate them by Android Auto version. A host reporting zero does not support row actions; tapping or holding a row still starts playback. Each root request records `browsableOnly` and `maxCommandsForMediaItems` in `PlaybackEventLog`, including release Devtools exports. The existing action is Add to queue; Play next is not advertised. See [custom browse actions](https://developer.android.com/training/cars/media/create-media-browser/custom-browse-actions) and [Media3 item commands](https://developer.android.com/media/media3/session/serve-content#command-buttons-for-media-items).

Auto playback requests retain their resolved song metadata until the session applies them, even if browsing or searching evicts the metadata cache. Indexed queue selections cancel pending Auto requests so a late result cannot override the selection. Queue selection accepts occurrence-specific media IDs as well as indexed seeks. Transport-only controllers can select an existing queue entry by media ID, but cannot replace the queue or browse the library. Verify switching from Search and History to Home, Liked songs and driving playlists, plus selecting duplicate songs from Wear OS controls.

Android and the shared iOS host keep the mini player and full player in one persistent `BottomSheet`. Both use the theme's default spatial spring for expansion, collapse and drag settling. The iOS scaffold reserves the mini player's measured slot, including navigation and safe-area spacing, while the sheet renders both presentations. Expressive transfers its player clearance from outer route padding into scroll content padding so content remains visible around the pill. Android already draws its mini player over content and reports clearance through list padding. The sheet draws one opaque container using the mini player surface's measured bounds, color, border and shape, including Expressive corner smoothing. Bounds and corners interpolate with sheet progress; contents use a fade-through sampled from the theme's fast effects spring. Expanded content is not placed while transparent. The hidden mini player retains layout for container measurement inside an empty clip that excludes drawing and pointer hits, and its focus and accessibility entry are disabled. Hidden full-player work remains gated by the existing content activity state.

Android and iOS full players keep Cast in the top bar when available and Queue and Lyrics at the bottom in Standard, Classic and Vintage. Standard and Vintage have Sleep timer, Shuffle and Repeat in their connected bottom buttons. Classic keeps Repeat, Previous, Play/Pause, Next and Like in its main row, Sleep timer between Queue and Lyrics, and Shuffle in the queue. Tablet layouts and the narrow player pane beside an open landscape queue use the connected buttons, with Shuffle omitted for Classic. The queue toolbar and TV queue menu keep Sleep timer, Shuffle and Repeat. The shared iOS player menu also keeps Sleep timer. Player and queue buttons open the existing timer dialog and control the same session state, including an active timer. The fullscreen video player retains its playback modes and has a timer button that opens the same dialog as its queue.

Landscape and tablet layouts reserve the bottom row outside the scrolling player content. Connected buttons use overflow when the row is too narrow. Classic measures its text labels and keeps an active countdown within the space left by the other buttons. Cast retains the platform, visibility-setting and Listen Together guest restrictions; the iOS host currently disables casting. Rotation resets layout-dependent visibility offsets, and cancelled sheet drags return to the current anchor dimensions. Desktop keeps its existing main player and queue controls, backed by the same timer and playback state.

Android Auto playlist song selections use the same persistent-shuffle policy as phone playback. With **Persistent shuffle** enabled, selecting a song in a new queue keeps active shuffle and starts that selected occurrence. Verify this on an Android Auto head unit or Desktop Head Unit with the setting enabled and disabled.

Android playlist and album **Shuffle** actions put the randomly selected song first and shuffle every other occurrence into the upcoming queue, including when controlling playback through Device Connect. Toggling shuffle during playback follows the Legacy shuffle setting. Verify both styles from a song near the end of a collection, including duplicate tracks, recommendations and switching shuffle off after advancing.

Landscape queues use the same sheet state and vertical motion as portrait, docked to the end side at up to 480 dp and half the window width. The player stays visible and interactive in the remaining space, using the existing scrolling column layout. Narrow panes show lyrics above the controls instead of beside them. Rotation preserves the queue anchor and session.

Standard full-player play/pause labels use titleLarge and shrink to fit longer translations. Classic and Vintage use larger icon glyphs. Button dimensions, shapes and hit targets stay unchanged.

The shared mobile Vintage player keeps previous, play/pause and next in its main control row. Full-player primary-control heights match across Standard, Classic and Vintage in each layout. Android's Vintage mini-player uses 8 dp artwork corners and playback-control spacing, with a filled secondary-container Next button. Loading, queue-end availability and Listen Together guest behavior are retained.

Shared Speed Dial tiles resolve song titles through `SongMetadataState`, like other song cards. Both pinned and recommended songs reflect metadata edits while Home remains loaded, without waiting for a pin or recommendation refresh.

Forgotten favorites uses the same single-row artwork cards as other Home carousels, including its Archive Mix playlist. Quick picks keeps its compact song grid. Check mixed song and playlist shelves, narrow and wide windows, and horizontal scrolling on Android, desktop and iOS.

Android uses a desktop player bar when the existing adaptive layout selects desktop mode (an expanded window with a pointer device). The bar provides seeking, centered playback controls, shuffle, repeat and volume; narrower touch layouts keep the selected mobile mini-player. Verify resizing across the breakpoint, video artwork, library actions and Listen Together guest controls on an Android desktop device.

Start radio for the current song keeps its audio, position and paused or playing state while replacing the queue with recommendations. A different seed starts from the beginning.

On Android, Start radio turns repeat off before starting the seed so recommendations can populate the queue. Ordinary queue playback retains its repeat mode.

Android built-in collections, including Downloaded, start finite queues from song rows, Play all, Shuffle and selection actions, matching their collection menus. With automatic loading disabled, these actions keep playback within the selected collection instead of adding a mix. Verify each action from Downloaded with automatic loading disabled.

Android 15+ windows with a mouse or touchpad place search and the existing account menu in the transparent system caption bar at every window width. Narrow captions use a search icon. Touch-only floating windows keep the account menu in the app bar and place content below the system caption. Home and Library count the caption inset once. The layout reserves the system-reported app-menu and window-control bounds; only interactive app controls exclude caption drag gestures. Check resize, light/dark themes, native minimize/maximize/close, caption dragging, search and account actions on Android desktop, plus Home and Library spacing in a phone's floating window.

Android media menus follow the invoking input independently of the navigation layout: mouse and trackpad presses open cursor-positioned menus, while touch presses keep sheets. Library search songs use the same song actions and retain Hide from library. Check right-click and touch long-press behavior while resizing across the expanded breakpoint.

The shared secondary-click detector reads unconsumed pointer-down events directly: Compose's desktop `awaitFirstDown` filters for the primary mouse button. On desktop, verify cursor-positioned menus by right-clicking Library items in grid and list views and playlist song rows, including under XWayland. Overflow buttons and touch long-press keep their existing actions.

Casting on Android and desktop uses the shared JVM sessions under `shared/src/jvmSharedMain/kotlin/com/metrolist/shared/cast/`. Connecting and replacing media preserve receiver volume for Google Cast, DLNA/Sonos and FCast; volume commands belong to explicit adjustments, not media loading. Receiver reports supply remote volume state. Verify connection, track changes and volume controls on receivers after changing these sessions.

Android and desktop queue checkpoints use receiver progress during Cast playback while the receiver still owns the current queue occurrence. Remote pause and seek transitions checkpoint immediately. Selecting another occurrence, including a duplicate song, prevents stale receiver progress from replacing its saved offset.

Android requires a second completed Back gesture or button press within two seconds to exit from the start destination. In-app navigation and overlay dismissal still take one Back action. Leaving the start destination, expanding the player or pausing the activity clears a pending exit confirmation. Manually verify root exit, expired confirmation, cancelled predictive gestures, nested settings, search, library filters and player/menu dismissal.

Player-driven keyboard suppression in Android search uses actual expansion; transient sheet progress during keyboard resizing must not dismiss it. TV navigation focus remains blocked while the player is expanding. Verify opening search and typing with a mini-player present, then expanding and collapsing the player.

Desktop Kotlin is under `desktopApp/src/jvmMain/kotlin/`, but its resources belong in `desktopApp/src/desktopMain/resources/`. The iOS Swift host is under `iosApp/`; its shared Compose entry point is `shared/src/iosMain/kotlin/com/metrolist/shared/MainViewController.kt`.

Artist Top tracks shows the first five songs from the YouTube Music songs shelf in one transparent column on Android, desktop and iOS. The header arrow opens the full list. Desktop retains its wider song-row metadata. The library shelf uses a single Material 3 gallery carousel. Videos and live performances use a Material 3 carousel of masked 16:9 cards with titles and artist/duration metadata. Home, browse pages (including Explore, moods, charts and podcast discovery), and search summary shelves share this carousel when every item is a video. Mixed shelves retain their existing layout. Classification uses item metadata, with the artist page retaining its section hints for untyped videos. Shelves retain their header links, continuation loading and desktop wheel/trackpad scrolling without arrows or scrollbars.

The shared artist header shows the subscriber count under the artist name. Subscribe sits on the left, separated by a flexible gap from the connected Radio, Shuffle and Play all buttons on the right. Radio hides its label when space is tight; Shuffle and Play all use accessible icons, with Play all the largest button. The row budgets whole pixels within the space left by the menu button. Long Subscribe labels ellipsize; the separation, button widths and spacing shrink when needed to fit narrow windows. All four actions retain Material 3 ButtonGroup press resizing. Subscribe immediately changes its checked style, ignores taps during the request and restores its previous state with error feedback if the request fails. A server-confirmed subscription triggers a one-second theme-colored confetti burst; unsubscribe and failed requests do not. The burst skips animation when the motion duration scale is zero. Verify narrow windows, long translations, large text, RTL, blocked artists and subscription counts on Android, desktop and iOS.

About Artist shares `AboutArtistContent`, `AboutArtistViewModel` and `LastFmArtistCache`. Android and desktop supply `ArtistPhotoActions` for the full-screen viewer; the shared iOS host retains gallery-only behavior. The navigation hosts provide the shared-transition and destination visibility scopes for the About card morph. See [Rendering](rendering.md) for gallery bounds, requests and caching.

Song edits on Android and desktop keep the editor open until metadata persistence succeeds. While saving, dismissal and repeat submissions are disabled; failures retain the entered title and artist for retry.

Android and iOS share the add-to-playlist sheet. Select destination playlists, then tap **Add** to submit the same song batch to each. Completed destinations stay marked while failed destinations retain their progress for retry. Duplicate prompts apply to one song occurrence in one destination; **Skip** continues the batch without adding that occurrence.

The shared mobile player shows only the song/video toggle spinner during a visible video-mode transition; the play button remains disabled while playback loads. When the toggle is hidden, loading stays on the playback controls or the existing overlay. Verify portrait, landscape and tablet layouts with each player style.

The song Save action in search's top result opens the existing playlist picker on Android, desktop and iOS. The three-dot action opens the song menu. Verify both actions in compact and wide layouts.

Search album rows keep their browse destination when the thumbnail also provides a song playback endpoint. Check that tapping an Albums result opens the album on Android, desktop and iOS.

Android album pages reserve keyboard space so the existing search-field relocation can bring the input above the IME. Check album search with a tall cover, long description, large fonts and both keyboard orientations.

Deleting a synced search-history entry refreshes the visible history so older entries appear without reopening search. The current session ignores stale copies of deleted queries until the server omits them or the user records the query again. Remote deletion still waits for YouTube confirmation and retains the entry if the request fails.

In the stacked search Top results card, the artist row uses the same 8 dp row padding, 56 dp thumbnail and 16 dp text gap as the related songs. The artist keeps its configured artwork shape on Android, desktop and iOS.

Statistics summaries use the selected period as a label, including Lifetime and custom dates. The page and exported image share the same wording, play count and listening duration.

The shared Library screen offers a Tracks category for saved local and synced library songs. It excludes podcast episodes and collection shortcuts, remembers its selection and sorting, and uses the existing song playback and menu actions. The unfiltered library continues to show collections; library search can also return matching songs. Tapping a track or song search result queues the displayed songs in their current order on Android, desktop and iOS. List and grid views show the current song with the existing artwork playback indicator. Playlist subtitles show the known song count before the author, including zero for empty playlists. They use available metadata without making extra requests and omit unknown counts.

Downloaded collections place queue status and the playlist filter above the sort/search row, so Search aligns with sorting. These controls retain their fade when search opens, and the field keeps its expand/shrink transition. Check playlist filtering, active downloads, empty results, search, selection and wide layouts on Android, shared mobile and desktop.

Library measures its list/grid switcher before the flexible sort-and-search controls. Long sort labels ellipsize instead of forcing a view action into overflow when both icons fit. Check French labels, small windows, large fonts, RTL, search, sorting and view changes; connected-button press motion and the list/grid crossfade remain.

Library Custom sort uses a drag handle over grid artwork or at the end of list content. Hold the handle with touch or the primary mouse button, then drag to move items with live placement and edge scrolling. Holding the rest of an item still opens its context menu. Tapping the handle opens movement commands for keyboard, TV and screen-reader access. The saved order preserves hidden items and other categories; search results and automatic collection shortcuts cannot be reordered. Verify both views, RTL, filtered categories, dragging across several rows and beyond the viewport, context menus, and the saved order after reopening on Android, desktop and iOS.

Desktop artist subscription changes update the label immediately and roll back on failure. Artist browse requests that overlap a subscription change cannot replace that state; refreshes started after the change completes can reconcile it with the server.

In shared playlist reorder mode, dragging the handle moves a song without a long press, while holding the song row starts a drag. Tapping the handle opens movement commands, also available on TV. Verify these gestures on an editable playlist and Liked Songs, including dragging across several positions and checking the saved order after reopening.

Keep playlist scrolling enabled throughout a reorder gesture: the reorder handler consumes movement. On desktop, disabling scrolling when a drag starts removes the mouse-scroll pointer node and cancels the child drag before it can move a song. Verify both the wide two-panel and narrow single-column layouts, including a short playlist that does not scroll, dragging in both directions, and wheel scrolling between drags.

## Settings structure

To unlock Devtools, open Settings, About and tap the Metrolist logo three times. Devtools then appears in Settings and the Android account menu. Turning Devtools off hides those entries; repeat the logo taps to unlock it again.

The shared playback log retains the latest 500 events in a ring buffer. Recording assigns an ID and timestamp without copying the log or formatting exception diagnostics. Export reads an immediate snapshot; the visible log receives background snapshots at most four times per second. Clearing the log preserves increasing event IDs so live rows cannot reuse an earlier ID.

Android, desktop and iOS use the shared settings registry. Appearance keeps theme controls near the top, followed by player styling, display scaling and desktop window behavior, with navigation and gestures on a subpage. The theme colour picker appears only while Material You is off; with Material You on, artwork colours apply when enabled, then wallpaper colours on Android 12 and later, otherwise the default seed. Desktop uses the shared Player style page, including its desktop-only artwork cropping and control placement options.

Slim bottom navigation hides every tab label, including the selected tab, and uses a 56 dp content height above system insets. Screen readers retain each tab's name and selected state. Check compact and wider bottom layouts, gesture and three-button navigation, tab changes and the mini-player. Wide navigation rails keep their labels.

Playback keeps audio quality, speed, pitch and seeking under General, normalization, MetroEQ and crossfade under Sound, and queue options on their own page. The equalizer is also available from settings home. Content keeps language, filters and artwork sources on the main page and moves section visibility and automatic playlist shortcuts into Home and library. Lyrics keeps every display, timing and alignment control on its main page. Its text color choice uses the theme by default or neutral white/black text for the current surface. Pinching the lyrics view changes the saved text size within the same 10 to 40 range as the settings slider. Sliders that sit directly in a card provide an icon button that restores the preference default.

The settings shell owns navigation for registered pages, including platform-rendered pages. At 840 dp and wider, category selection and search replace the detail pane, and nested pages keep a Back action inside that pane. Search and reopening a nested page restore its registered parent path; top-level pages keep no Back button in the expanded header. Hosts mark external actions explicitly, such as Android's system supported-links settings. Platform pages rendered inside the shell reuse its title and Back action. Their scroll containers remain active, but only a visible collapsing toolbar attaches its own nested-scroll connection.

The organization step moves existing registrations, including their callbacks and prerequisites, into registered subpages. Search indexes those pages and opens the matching control directly. Preference keys and values are unchanged. Verify navigation and Back, search for a moved control, disabled prerequisites, large text and window resizing on each platform.

## Make and check a change

Lyprio fetches remove a leading title-and-artist header only when the entire line matches the requested metadata, separated by a spaced hyphen, en dash or em dash (in either order). Matching ignores case and repeated whitespace, preserves punctuation, and requires another nonblank lyric line. Word-timed or background vocals and ambiguous legacy translation alignment are retained. Cleanup applies to both Lyprio protocols and all returned formats; other providers and previously saved lyrics are unchanged until refreshed.

Shared lyrics HTTP reads retry a 503 response twice with 500 ms and 1 s backoff. They honor Retry-After within a five-second total wait budget and preserve cancellation. Lyprio keeps its protocol polling budget; exhausted 503 admission responses are expected service failures.

The shared lyrics view keeps original lyrics visible when AI language detection or translation fails. It distinguishes empty model output, invalid or misaligned output, token-limit truncation and timeouts, with a localized action to retry or choose another model. Other failures retain the translation-unavailable message. The message follows the current request's failure state and clears on a successful retry or song change. Playback exports record the detection or translation stage, provider and configured model, output lengths, finish reason and reasoning presence without lyrics, reasoning text or credentials. HTTP 200 alone does not establish a usable translation. Gemini thought parts are excluded from translation text. A failed completion is not repeated automatically or cached as a negative language decision. Verify this on desktop and mobile with both synced and plain lyrics; provider success still requires a live account check.

Manual translation enriches the displayed lyrics without fetching providers again. It retains the selected source, per-song offset and any video-retimed line and word boundaries on Android, desktop and iOS.

The shared player keeps empty lyrics results loading until the request releases its deduplication key. A retry can start as soon as loading ends; successful requests remain deduplicated.

Lyrics Refetch bypasses the saved result on Android, desktop and iOS. Progress stays visible during the lookup while the current lyrics continue scrolling. Empty or failed refreshes preserve the displayed lyrics, their timing and the saved result.

- Follow the surrounding implementation. For a preference, define its key in `PreferenceKeys.kt`, expose it through `Settings` and read it through `Settings.shared`.
- Add UI text to the shared catalog and follow [strings.md](strings.md). Derive content locale from settings or the system, never a hardcoded language fallback.
- Update tests for changed backend behavior. Shared tests live under `shared/src/commonTest/` and `shared/src/desktopTest/`; Android and desktop app tests are under their respective `src/test/` and `src/jvmTest/` directories. Do not add UI tests.
- Run the affected platform's [checks](checks.md). Format changed Kotlin with `ktlint --format` or the module's `ktlintFormat` task, then review the result.
- Use Conventional Commits and descriptive `<type>/<short-kebab-case-description>` branch names. Do not bump `appVersion` in a feature or fix; it triggers releases.

Dragging a selected queue or playlist row moves the selected occurrences together in their existing order. Playlist reorder mode retains selection, including Liked songs. Playlist database and YouTube edits commit the final order at drag end; queue edits retain the current playing occurrence. TV playlist and queue menu moves, including queue D-pad move mode, scroll to the moved occurrence after its order updates. Other platforms retain the fixed viewport for menu moves.

When changing persistence, preserve duplicate queue occurrences and revision-bound checkpoints. Queue Undo belongs to the queue session that produced it; in-memory snapshots preserve that identity, while replacement queues and persisted restores invalidate old Undo actions. Desktop checkpoints map counterpart video positions back to the queued audio timeline. Commit the full queue before its checkpoint so interrupted writes cannot combine different queues. Backup restore must roll back to the exact prior settings, and exports must reject destinations pointing at the live database or its SQLite sidecars. Keep migrations compatible with existing installs. Local playlist Date Added sorting uses the membership row ID as its insertion sequence; manual position updates must preserve that ID. After a failed Android legacy migration, onboarding can create an empty library while preserving the original database and SQLite sidecars under the app's private `files/legacy-library-recovery/` directory; backup restore remains available after setup. Restores stage `song.db-wal` beside the backup database and checkpoint it before validation or conversion, preserving committed rows from legacy backups. The uncompressed database and each sidecar remain limited to 512 MiB, with 600 MiB across archive entries; the checkpointed database must also fit the database limit. On iOS, restore journals the prior settings and database before installation and recovers an interrupted restore before initializing app services.

Playlist sorting controls share the persisted song sort and direction across ordinary local and remote playlists. Their former per-playlist overrides are ignored in favor of the existing global playlist preferences (authored order, ascending by default). Liked songs keep their independent saved sorting and default to newest first; downloaded and cached collections retain their independent preferences. Re-liking a song moves it to the top of Date Added order. Remote refreshes update like recency from YouTube Music while preserving likes made during the refresh and keeping manual order separate.

Android playlist removals publish the remaining song occurrences before clearing the operation state and refreshing remote contents. Queued removal actions revalidate occurrence membership after acquiring the mutation lock, so a deleted row cannot send its old playlist item ID again.

Android and iOS **Pause when media is muted** responds only to a device media-volume transition from unmuted to muted while playback is active. Starting or manually resuming playback at zero volume is allowed and remains playing until a new mute transition. Unmuting resumes playback that this setting auto-paused, as promised by its description; disabling the setting cancels that pending resume. Enabling the setting while already muted does not pause playback. Desktop does not implement this setting.

Playback resume checkpoints run every 30 seconds during active playback, with immediate saves on pause, seek, queue/track changes, completion and lifecycle background/exit events. Disabled queue persistence has no periodic timer; iOS clears stale queue data once. Podcast progress on Android, desktop and iOS uses ordered position-only updates between metadata changes. Android and desktop drain final writes on shutdown; iOS drains them during background and termination checkpoints. The queue snapshot still commits before its revision-bound position checkpoint, and desktop positions remain on the queued audio timeline. An abrupt process kill can lose up to one checkpoint interval of progress; clean transitions flush without waiting for that interval. Podcast playback reads the local episode checkpoint before starting audio, or uses YouTube's resume point or progress percentage when no local checkpoint exists. Library sync imports account progress only when no local checkpoint exists. A local zero or completed checkpoint overrides stale account progress. Episodes restart when fewer than 30 seconds remain; reaching 95% alone does not mark a long episode complete. Explicit seeks, restored positions and stream renewals retain their requested position. Episodes with saved progress use the normal playback request instead of preload promotion, so seeking finishes before audio starts.

Pending desktop track changes publish the new position before the song. Live-position reads use that pending position until a local playback instance is attached, so the closing track cannot overwrite a podcast's resume checkpoint. Device Connect controller playback continues to use its remote clock.

Android's Library keeps its main filter chips available while Podcasts is selected. Episodes, Channels and Downloaded remain separate podcast subfilters; choosing another Library filter switches directly and saves that selection.

Library observes local database changes only while Library or a history playlist is visible and the host lifecycle is started on Android, desktop and iOS. Returning to Library reloads saved items and current aggregates. Account sync and mutation commands run independently. Opening or playing a history playlist refreshes its period before reading its songs, including widget, Android Auto and playlist-menu playback.

Android and desktop offer an opt-in **SponsorBlock (podcasts)** switch under Player settings. Only items explicitly typed as podcast episodes qualify; songs, music videos, uploads and local files never request segments or skip. It skips `sponsor`, `selfpromo` and `interaction` segments, with a brief localized notice. Casting and remotely controlled guest playback do not perform local automatic skips. iOS has no SponsorBlock playback integration or toggle.

The shared playback observer uses the [SponsorBlock hash-prefix API](https://wiki.sponsor.ajay.app/w/API_Docs#GET_/api/skipSegments/:sha256HashPrefix) through the existing HTTP client, sending only the first four SHA-256 characters and matching the full video ID locally. Segment results are kept in a bounded in-memory cache for one hour (empty results and failures for five minutes); network failures never interrupt playback. Invalid ranges and non-skip actions are discarded, overlapping ranges are merged, and ranges beyond the known playback duration are ignored. Uses [SponsorBlock data](https://sponsor.ajay.app/) under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/).

Debug and release builds use the same TLS-only Android network security configuration.

Android authentication and session secrets use an Android Keystore key. If that key is permanently invalidated, secure settings replaces it and treats values that can no longer be decrypted as absent; ordinary settings and secrets written with the replacement key remain available.

Sentry reports keep exception messages, request methods, URL hosts and paths, breadcrumbs and extras so failures can be diagnosed. Every platform passes them through `redactDiagnosticText`/`redactDiagnosticUrl` in `beforeSend` and `beforeBreadcrumb`, which removes credentials, tokens, cookies, query strings, long opaque path segments and IP addresses. Playback reports attach the last 200 playback events, scrubbed the same way. Android and desktop report a playback failure only after recovery is exhausted or a track cannot start. iOS releases are named `com.metrolist.ios@<appVersion>`, because sideloaded builds are re-signed with random bundle IDs, and release workflows upload the archive's dSYMs.

iOS Sentry automatically reports HTTP 500 through 599 only for HTTPS requests to `metrolist.cc`, its subdomains and the default Listen Together host, `metroserverx.meowery.eu`, on port 443. Third-party lyrics, artwork and other provider responses still produce redacted network breadcrumbs. Native crash reporting and explicitly captured app errors retain their existing handling. The target and status filters use [Sentry's HTTP client error options](https://docs.sentry.io/platforms/apple/configuration/http-client-errors/).

Android account imports from Deezer, Tidal and Amazon Music select one playlist or liked-songs collection at a time, preserving its destination. Back from Android import destination selection returns to the preceding review, account playlist selection, CSV column mapping or source input. CSV rows and confirmed mapping choices remain available until import starts or is dismissed; account sessions remain open until their preparation flow is discarded. Import batches exceeding `PlaylistImportManager.MAX_PLAYLIST_TRACKS` fail explicitly instead of silently truncating resolution; Spotify preparation applies the same limit and reports skipped playlists.

Privacy settings can hide the **From recent searches** section on Android, desktop and iOS. This preference hides existing and newly played search results without deleting saved entries; query history still has its separate pause and clear controls.

Playlist file imports preserve explicitly supplied track titles as local custom metadata while retaining the canonical YouTube title. Bare URLs and filenames do not become custom titles, and existing local title edits take precedence on reimport. This applies to local and synced playlists and Favorites through the shared importer.

Android shows the existing loading indicator while an empty liked-song collection syncs automatically, including after login. Cached songs remain visible during background sync, and manual refresh uses the pull-to-refresh indicator. The loading indicator clears when sync completes, fails or is cancelled.

Custom settings pages register localized action labels in `SettingsPageRegistration.searchTerms`, so search can route those actions to their containing page.

Search song rows on Android, desktop and iOS, including the main song in the Top result card, use the existing swipe actions: left to add to queue and right to play next. These actions require the song swipe setting; Android and desktop also disable them for locked Listen Together guests.

Discord initialization on Android and desktop waits until the integration is enabled or integration settings are opened. Android OAuth callbacks also initialize it after process recreation. Clearing playback presence starts a 30-second gateway idle grace period; resuming playback cancels the timer, and integration settings keep an enabled connection available. After the grace period, the shared manager closes the socket and heartbeat while retaining credentials. Playback reconnects and publishes the latest activity. Known offline state suspends gateway and token-refresh retries until the existing playback network monitor reports connectivity; coming online after the idle deadline does not reopen an unused gateway. iOS retains its additional background lifecycle shutdown.

Gateway handshakes time out after 15 seconds, cancel the pending socket and retry with the existing capped backoff while a connection is allowed. Recovery publishes the queued presence without requiring another playback transition or login. Deliberate cancellation and gateway suspension do not start retries.

Automatic AI lyrics translation checks each main and background vocal for a meaningful passage outside the selected target language, including minority phrases within mixed-language lines. The detector returns a source passage rather than a dominant-language flag; invalid passages fail detection without caching a negative decision. Only vocals with a foreign passage are sent to the translator, and each result appears beneath its vocal in the shared lyrics view. The translation cache includes both vocal sources and distinguishes forced requests from automatic decisions. Older automatic results remain available offline and are rechecked when remote translation is allowed because they may have skipped mixed lines. Keyless and DeepL providers retain their existing translation behavior; unchanged results are hidden.

Lyrics loading on Android, iOS and desktop uses the first usable source in the configured provider order, even when a later source has richer timing. Cached automatic results remain available offline only while their provider is enabled and cannot outrank an earlier provider. Explicit per-song selections and local edits remain available regardless of enabled providers. Changing the source order reloads visible lyrics for the current song. Each candidate includes cached translations and dictionary-free local romanization before display. When enrichment needs Japanese dictionary preparation and no lyrics are displayed, plain lyrics are published first so downloading or initializing the dictionary cannot hide them. Existing lyrics, including their translations and video timing, stay visible while a replacement prepares its dictionary. Enrichment then replaces only the displayed entries, preserving source timestamps and the current request's metadata; cancelled requests cannot publish late results, and late enrichment of the same candidate cannot overwrite its video timeline or provider. The final result is cached; missing remote translations and video retiming follow the completed search. Songwriter lookups run independently and cannot delay enrichment. Changing tracks or selecting lyrics manually cancels automatic updates.

The active lyrics line on the player reads previously saved lyrics from the local database. Enabling it or changing tracks does not request providers or prefetch the next track. Opening the lyrics view, fullscreen video lyrics or subtitles still allows provider requests.

Lyrics settings include a persistent global offset, added to each song or video’s saved adjustment on every playback surface. Positive values advance lyrics and negative values delay them. Highlighting, scrolling, captions and lyric-tap seeking use the combined offset; the player’s offset editor still changes only the current song or video. Resetting either offset leaves the other intact.

Lyrics activation and completion follow source timestamps on Android and desktop; scroll animation lead does not advance vocal boundaries. Lyprio JSON line timing without an end uses the next line start, or the song duration for the final line when available. Legacy LRC offsets shift source timestamps with the same sign as Lyprio's converter, independently of saved song/global playback adjustments. Enhanced LRC uses the next line for a missing final-word end and preserves explicit word ends. Position interpolation uses elapsed monotonic time, including delayed ticks, and resets immediately on backward seeks. Neither platform adds a fixed output-latency offset: Android reads Media3's playback position, with PCM output anchored to AudioTrack presentation timestamps when available, and desktop reads played audio frames. Verify perceived sync on speakers and Bluetooth, at changed speeds and after seek, pause and resume.

The Add to playlist pickers on Android, iOS and desktop share a saved sort preference independent of library sorting. They offer name, date added, last updated and song count in either direction, and reapply the selected order after database or remote refreshes. Playlists with unavailable date or count metadata sort last in either direction.

Android voice playlist requests skip unavailable or blocked songs and continue through pages until a playable occurrence is found or the cursor ends. The queue retains duplicate occurrences and the unfiltered continuation cursor.

Android Auto's YouTube playlists folder reads saved remote playlists without a network request while offline. If an online listing fails before returning any playlists, it falls back to those stored playlists; a successful empty listing stays empty. Stored entries keep their remote browse IDs so opening them uses saved song membership offline.

The Android/iOS Add-to-playlist chooser shades and labels playlists containing all selected songs. It checks stored membership first, then remote membership when the cache is incomplete. Lookup failures leave the playlist selectable, and tapping a marked playlist still uses the duplicate-confirmation flow.

Playlist membership lookups and complete unfiltered playlist loads share an account-bound cache for five minutes. Chooser scans run in the background and share their result with additions, so a fresh destination needs only its edit request. A cold destination still needs a membership lookup before adding without duplicate approval. Acknowledged adds update cached membership without extending its expiry. Removals, copies and failed edits invalidate it; offline or incomplete results cannot establish that a song is absent.

Android and desktop **Add to queue** and **Play next** respect **Prevent duplicate tracks in queue** when starting an empty or dismissed queue. With prevention enabled, the first occurrence of each track is retained in batch order; otherwise repeated tracks are preserved. The first track is prepared paused.

The shared Last.fm and ListenBrainz login dialogs offer a **Create account** action that opens the provider’s registration flow in the browser. ListenBrainz also links to its user-token settings page.

Statistics shares one overview and ranked detail layout on Android, desktop and iOS. The overview shows track, album and artist carousels above the summary grid, activity heatmap and listening habits. Section arrows open grouped detail lists with Play, Shuffle and item menus. Playback uses the period's ranked tracks.

The period dropdown selects Continuous windows of 7, 30, 90, 180 or 365 local days, or Calendar periods starting with the current week, month, quarter, half year or year. Calendar weeks use the system locale's first weekday. All covers the full history in either mode. Custom range opens the existing inclusive date picker, including past calendar months, years and Monday or Friday weeks. Choosing custom dates clears the preset highlight; choosing a preset restores the selected mode. Queries use local boundaries across daylight-saving transitions, and the activity chart uses the same dates.

Statistics can export a PNG preview with the selected period, listening totals, and the top three tracks, albums and artists from local history. Desktop saves the image through the file chooser; Android and iOS open the system share sheet. Export is unavailable while statistics are loading, after a load failure, or for an empty period. The preview keeps the snapshot selected when it was opened.

Automatic lyrics searches await Lyprio within its existing 50-second timeout before trying a lower-priority provider. Fallbacks start only when Lyprio finishes without usable lyrics or reaches that timeout. Other providers retain their existing per-provider timeout. The final selection is cached after the search completes; this also applies to refetches. Saved per-song selections and local edits remain protected. Live-video request order does not change selection priority. Native videos use the same selector, and video-specific sources used during retiming also respect configured provider priority.

Manual lyrics search first opens the shared title and artist dialog, with clear buttons and a browser search action. OK or IME Search opens the provider picker with 24 dp side margins and a maximum width of 720 dp. All providers search in parallel, including disabled sources and the fixed User and YouTube sources. Only completed groups with results appear, inserted in settings order. One shimmer appears until results arrive; the empty message appears if every provider finishes without results. Expanding and collapsing groups reuse cached results for that query. Dismissing the picker, selecting a result or changing tracks cancels pending requests. Results show available song metadata and timestamped or plain previews; their chevrons reveal the full text. Selecting a result keeps the existing per-song override and closes the picker. Custom title or artist queries still omit the current track's video ID, album and duration.

Android, desktop and iOS use the shared full-screen lyrics editor. It opens the active provider or override, including generated translations, as MLX v2 JSON behind a wrapped timestamped text field. The field uses `[mm:ss.cc] text`, or three fractional digits when the source has millisecond precision. Embedded newlines and backslashes use `\n`, `\r` and `\\` escapes. Blank timed lines are valid. The timing buttons shift the selected lines or the cursor's line by half a second. The overflow menu shifts all lines, inserts the current playback timestamp, imports JSON or LRC, copies JSON and reverts the User fork. Ctrl/Cmd+Z and Ctrl/Cmd+Shift+Z undo and redo on desktop.

Unchanged JSON lines retain every field, including provider extensions, words and syllables, background vocals, agents, translations and romanization. Timestamp-only edits shift line, word and syllable intervals together. Text changes remove foreground word timings and stale foreground translations and romanization for that line, leaving line-level timing and background vocals. Legacy formats convert their parsed timing and metadata to JSON. The editor uses source timing when the player has retimed lyrics for a music video.

The first change creates a User fork in the existing song lyrics row. The provider cache and its translation cache remain separate. User lyrics take priority even during refetches or provider selection. The fixed User row appears first in source settings and, when it has results, the picker; users remove their fork through Revert in the editor. Autosave waits 500 ms after editing and flushes on closing or backgrounding. Invalid timestamps are underlined and reported by line number. Their text persists as a draft alongside the recoverable JSON, including across restarts. The lyrics view refreshes after a save. Revert deletes the fork and draft and restores provider lookup.

Automatic AI lyric language detection batches up to 40 unique vocals per request and restores their original order before translation. The song-level detector used for romanization and connection checks inspects all lyric text in sequential batches of at most 8,000 characters, stopping when a batch contains a foreign passage. A negative decision requires every batch to succeed. Long lyrics can require multiple detector requests.

On Android, desktop and the shared iOS host, the lyrics settings preview uses the current song's lyrics and playback position only during active playback, including its timing offset. Paused or idle playback and songs without lyrics use the existing Rick Astley sample. Opening the preview while paused does not start a lyrics lookup for the current song. Lyrics source rows have a left drag handle that starts on press. Clicking the handle opens the existing move menu for keyboard and accessibility use. The order is saved in the existing provider-order preference.

Appearance settings offer Home, Search, Library, Tracks, Favorites, Artists, Albums and Playlists as launch destinations on Android and desktop. Favorites opens the liked-song collection above Library in the navigation stack. Launching a library filter starts with that filter; navigation restoration within a running session keeps its current destination.

The desktop connected Spotify import can send a single playlist to Favorites, a new synced playlist or an editable synced playlist. Favorites uses the shared liked-song importer, which skips existing likes and deduplicates imported songs. Batch imports still create separate playlists.

## Troubleshooting

Shared MLX parsing rejects Han text in Lyprio/KUGOU romanization fields because older Lyprio KRC responses mislabeled Chinese translations as romanization. This applies to JSON and legacy MLX, including cached lyrics, before enrichment or display on any platform. Original lyrics, timing and separate translations are preserved; Latin romanization from corrected responses is retained. Missing romanization can then be generated locally according to the user's settings.

Automatic Lyprio lyrics lookup retries once with the source picker's full provider set after a completed search returns no lyrics. Both searches share the existing 50-second lookup budget. Errors and cancellation propagate without becoming cached misses, and incomplete lyrics remain uncached.

- For missing desktop resources, check the source directory and filename case.
- For protobuf errors, initialize `metroproto` and run `./gradlew :shared:desktopTest` to regenerate and test the codecs.
- If the configuration cache is stale, rerun the failing command with `--no-configuration-cache`.
- Never commit heap dumps, traces, account tokens or local configuration. They can contain private data.

Pending scrobbles are durable rows in Room (`pending_scrobble`, schema 58). The first queue operation migrates valid entries from `pendingScrobblesJson`, preserving IDs and retry metadata, and clears that legacy setting only after the database insert succeeds. Interrupted migrations keep existing rows; malformed legacy entries are quarantined in `corruptPendingScrobblesJson`. Acknowledging a submission deletes only its row.

Room schema 59 uses numeric boolean defaults for Android SQLite versions before 3.23. The migration preserves dependent library and history rows while rebuilding the six affected tables, and converts legacy text boolean defaults to integers. Historical schema exports remain unchanged.

Room schema 60 stores the lookup identity and expiry of confirmed lyrics misses. Matching misses survive app restarts for seven days; metadata, enabled providers, provider order, video context changes and explicit refresh trigger another lookup. Provider failures are not saved as misses, and legacy misses without lookup metadata are retried. Desktop retains a resolved empty lyrics state until expiry, request changes or explicit refresh, and checks persisted misses before showing loading.

The database uses [Room 3](https://developer.android.com/jetpack/androidx/releases/room3) with the Android system SQLite driver, the desktop JDBC driver and the iOS bundled driver. All platforms share the migration chain and transaction implementation. Schema 62 and the historical Room 2 schema exports retain their identities. Migration tests generate their fixtures from those exports, including the original identity hashes, for Android, desktop and iOS. Do not replace old exports when updating Room.

Android Discord credentials use encrypted shared settings, so app backup, restore and rollback use the active login. Startup, backup and restore migrate the old `discord_token` preferences before use. Successful migration removes that store; restored credentials take precedence, and logout removes legacy credentials even before initialization.

Android backup snapshots use Room's writer connection. API 30 and newer use `VACUUM INTO`. Older systems copy the main file and WAL while holding an exclusive transaction, then checkpoint the copied WAL into the staged database. The live database keeps its journal mode. Legacy-install migration retains its separate framework snapshot and rollback path.

Room schema 63 adds indexes for playlist position allocation and saved-song date ordering without rebuilding tables. Local Add to playlist batches commit at most 100 songs at a time and report each committed prefix before cancellation or a duplicate prompt. Appending still uses the highest stored position, so gaps remain valid.

Android video preload promotion updates video mode before publishing the new song, including manual Next, EOF and crossfade. Queue and recovery resources retain the audio-to-video counterpart map so switching back to Song uses the matching audio timestamp. Viewer visibility stays unchanged on promotion.

## Android music widgets

The music player defaults to 4x2. A shorter 4x1 placement keeps metadata and transport, and drops the cover before reducing the text space. Smaller placements retain the controls-only and square variants. Layout selection uses available dp and font scale, with size-specific RemoteViews on Android 12 and later and portrait/landscape layouts on earlier versions. Existing widget IDs and actions remain valid.

Music player placement uses 4x2 target cells and a 250x110 dp fallback for older launchers. Picker previews use a 2:1 box. The full player fits hosts at least 250 dp wide and 150 dp tall at the default font scale; shorter hosts retain their compact layouts. Turntable requests a fixed 2x2 placement with equal 110 dp minimum dimensions and a square preview. Its artwork and controls share a centered square even when a launcher supplies a rectangular host. Host-size changes refresh both idle and active turntables.

Recognizer requests 4x1 cells with a 250x40 dp fallback and a 300x72 dp picker preview. Its wide card wraps its content, normally 72 dp tall, so taller hosts do not stretch the background. Narrow hosts keep the mic-only variant. Recognition states, result artwork, actions and the listening spinner use the existing bindings.

The large layout places rounded artwork beside the title and artist, above Previous, circular Like, a wide Play/Pause button and Next. Play and Pause use different background shapes. Widget color roles remain in `androidApp/src/main/res/values*/widget_colors.xml`, including wallpaper colors on Android 12 and later. Outer corners use the system widget radius where available.

MusicService owns one 10-second progress sampler while a track with a known duration is playing, the screen is interactive and unlocked, and an installed music or expanded playlist widget has a progress layout. Screen return, seeks and resize requests refresh progress immediately. Progress publications skip unchanged levels and require a full widget publication for the current song first. Music widgets republish complete cached RemoteViews trees because Android does not merge child actions in orientation or size wrappers. Playlist widgets retain progress-only partial updates. Neither path reloads artwork for progress. Unknown-duration and live tracks hide progress. Pause, idle playback, screen lock/off, removal of the last progress widget and service destruction stop sampling. Providers still publish idle widgets without starting playback, and playlist observation still follows installed-widget demand.
