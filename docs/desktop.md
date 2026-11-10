# Desktop reference

For a first build, follow [development.md](development.md). This page covers platform dependencies, packaging and support diagnostics. Desktop audio uses the FFmpeg libraries packaged by `shared`.

On Linux, automatic audio output selection tries ALSA `default` mixers first, then `pipewire` and `pulse` mixers so playback follows the system audio route. Busy or unsupported outputs retry after 100, 200 and 400 ms, with a fresh device list each time. If no system route opens, the player shows a retryable audio-output error and does not report the host setup failure to Sentry. It never selects arbitrary hardware, loopback or null outputs. An explicit `javax.sound.sampled.SourceDataLine` system property still delegates output selection to Java Sound. Verify audible playback and system-output switching on PipeWire/PulseAudio hosts.

For audible microcuts, export the playback event log immediately after a gap. The desktop renderer records an empty output buffer between writes, the actual buffer size and duration, time since the last write, device running state and render-thread priority. Startup, pause, seek flush and end-of-track drain do not count as underruns. Repeated underruns are counted with at most one log entry per second. These records can identify output starvation; they do not establish whether the decoder, network, JVM scheduling or audio driver caused it.

After a track ends, seeking keeps playback paused at the selected position. Play resumes there, or restarts from zero when the position is at the end. Repeat modes and queue advancement still use the normal EOF event.

Inline search history supports arrow-key selection, Enter to submit and Delete to remove the selected entry. Inline search is disabled and its history hidden while the expanded player covers it; the search shortcut remains available for opening floating search over the player.

Settings fades and scales in and out like the shortcuts overlay, remaining mounted until its exit transition finishes. Its dismissible scrim is a sibling of the settings card, so Space typed in search cannot bubble to the scrim's click handler. Check typing multiword queries, moving the caret with Left/Right, opening, closing with Escape, the close button and the scrim, and reopening during the exit transition.

Space toggles playback and Left/Right seek after pointer clicks on buttons, menu actions, lists and shelves. Clicking a button clears its stale playback-key focus. Text input, focused sliders, open dialogs and popup menus retain these keys. Tab and deliberate Up/Down navigation keep keys with the focused control until the next pointer press. Up/Down adjusts volume only while the playback background has focus; modified track-skip shortcuts keep their existing behavior. Verify menu dismissal, repeated Space presses, held seek keys, text editing, keyboard list navigation and slider arrows/Home/End on Windows and Linux. Shared slider focus tracking is supplied only by the desktop host; Android TV and D-pad navigation retain their existing behavior.

Horizontal trackpad gestures scroll carousels on desktop. Shift plus vertical wheel scrolling also scrolls a carousel; unmodified vertical wheel scrolling remains available to the surrounding page.

Main-window and mini-player render callbacks retain the previous frame time when Skiko supplies an older timestamp during resize. This prevents a negative spring-animation time from producing NaN color values. Verify artwork theme changes while resizing, maximizing, restoring and moving between monitors.

Native windows and dialogs detach their Compose panel when their content leaves composition. This prevents queued Swing validation from resizing a disposed panel. Check repeated mini-player, login and playlist-import dialog opening and closing while resizing the parent window, including nested login prompts. Keyboard shortcuts, mouse side buttons and window animations must keep working.

The player volume popup shows the current percentage above its vertical slider, formatted for the app locale and updated while dragging. Scrolling over the volume icon or anywhere in the popup adjusts volume by five percentage points per wheel tick. These events cannot scroll the page, even at minimum or maximum volume. Check scrolling in both directions, zero, intermediate and full volume in the player bar, expanded player and fullscreen video, including locales with different digits or percent spacing.

Desktop connected player controls show Queue, Lyrics, Shuffle, Repeat and Volume in that order. Overflow retains the same order and uses the inactive button colors until its menu opens. Check the bottom bar, expanded player and fullscreen video at narrow and wide widths, including connected end shapes and Listen Together guest controls. The bottom bar places the explicit badge after the artist names in both compact and wider layouts.

After songs are successfully added to an existing or newly created playlist, the picker closes and the bottom snackbar briefly shows the song count and playlist name. Failed or cancelled additions keep their existing in-dialog feedback.

Playlist artist names open the artist page when an artist ID and navigation callback are available, including in Liked Songs, reorder mode and suggestion rows. Check artist clicks in narrow and wide desktop windows, with reordering both off and on. Android and iOS playlist metadata remains non-clickable.

Storage settings fill the detail pane with 16 dp horizontal and 28 dp vertical content padding, matching the other desktop settings pages. The shared mobile Storage layout keeps its separate width limit and spacing.

In the wide Settings layout, Escape returns from a submenu to its parent tab before closing the modal. At the tab's top level, Escape closes Settings. Compact settings keep their page-by-page back navigation.

Library has a draggable vertical scrollbar in both grid and list views. Clicking the active Library navigation item returns to the top, matching Android. Back and switching from another top-level tab retain the scroll position. The desktop layout owns this state for the current session; it is not saved across app restarts. Verify long Tracks lists, grid resizing, short and empty libraries, and returning from a detail page.

Library albums open by album ID and expose the existing artwork Play action. Downloaded and cached album tracks open and play offline in their stored order. Verify a fully downloaded album with the network disconnected, both from its Library Play action and from Play all on the album page.

Stage's top-bar artwork opens the expanded player. Check mouse clicks and keyboard activation at narrow and wide widths with both player-control orders.

Touchscreen input reported as primary mouse input supports vertical dragging in lists, grids and scrolling columns, including settings and dialogs. Drags wait for touch slop and lock to the initial dominant direction, so taps remain clickable and vertical swipes over horizontal shelves scroll the page. Native Android and iOS scrolling is unchanged. On touchscreen hardware, verify Home shelves, both Statistics layouts, library grids, settings, dialogs and queue reordering; also check mouse clicks, text selection, sliders, wheel scrolling and horizontal dragging.

In sidebar edit mode, drag an item's handle to reorder it without holding first. The handle highlights on hover, and the row highlights while dragging. The order is saved when dragging ends.

The forward mouse side button restores the next route in navigation history once per press. Desktop input maps X11/XWayland's AWT button 7 (button 5 on other toolkits) before Compose receives the event, leaving X11's horizontal scrolling buttons available for scrolling.

Closing and reopening Settings restores the selected page for the current app session. Playlist-import and developer-tools shortcuts still open their requested page.

The bottom player gives song metadata more of the row at expanded widths (960–1279 dp). Inline lyrics beside the metadata appear only at extra-large widths (1600 dp and above), and do not reserve space when disabled or unavailable. The compact and medium layouts, swapped controls, and action order are preserved. Check title and artist readability around 1000, 1192, 1280, 1400 and 1600 dp in both control orders; text that still exceeds its available width uses the existing marquee.

The player overflow menu uses the shared artist action: one navigable artist opens directly, while multiple artists open a scrollable chooser. This applies to the bottom, expanded and fullscreen players.

Clicking an artist name in the expanded player restores the fullscreen window before opening that artist and closing the expanded player. The bottom player's artist links keep their existing navigation.

The expanded player's queue keeps an 8 dp margin below the caption area and along the window edges. Its More button sits beside the title and Like/Share controls. Bottom action buttons retain fixed dimensions and corners during presses, with Material ripple and checked-color feedback. The volume popup leaves an 8 dp gap above its button and shrinks short track segments near zero and full volume instead of hiding them.

Player style hides the mobile-only Thumbnail choice on desktop. The desktop expanded player sizes artwork from its window; Android and iOS retain Compact rounded and Full screen choices.

Desktop playlist and automatic-collection cover pickers filter image filenames and retain directory navigation. Selected files still pass the existing decoder, size and pixel-count validation before saving. Check native pickers on Linux, Windows and macOS, including cancellation, uppercase extensions and invalid image contents.

Desktop and mobile use the same playlist chooser header, sort controls, grouped rows, checkboxes and Add button. Desktop keeps its sign-in, loading, cancellation and partial-add messages. Selected destinations run in order; a failed or cancelled add stops the batch, and completed destinations stay disabled on retry.

The Hidden items button in Library uses an opaque tonal container so its label stays readable over scrolling artwork. Its placement, restore dialog and button-shape motion remain unchanged.

## Navigation defaults

Collapsed and expanded sidebars show the same configured destinations, in the same order. Hidden items and the Listen Together master switch still control visibility. The destination list scrolls when the window is too short. The expanded sidebar uses Material's 220 dp minimum width. Its rows use a full-width Material pill for selection, hover and keyboard focus; long labels ellipsize inside it.

Browse pages, including New releases, and artist pages place Back in their shared header. Search keeps its own back action. The desktop content host does not draw another button over page titles. Check French and longer labels, both sidebar states, short windows, RTL, keyboard focus, and header scrolling on New releases, other Browse pages, Artist and Search.

Appearance → Navigation tabs → Default open tab selects Home, Search, or a library category, including Playlists. Home and library categories are offered only while their sidebar items are visible; Search remains available independently. Hiding the selected destination chooses the first available startup option. The sidebar edit button controls visibility and order.

Changing the default clears the saved library filter so the selected category opens on the next launch. Subsequent library filter changes remain saved, matching mobile behavior.

Desktop playlist and album song rows link artist names to their artist pages. The mini-player links artists in both layouts and the album in its standard layout, bringing the main window forward to show the destination. Links use only the label text as their click target; metadata without a destination ID remains plain text. Mobile playlist and album rows retain their existing playback interaction.

Wide artist track rows keep title, artist/duration, plays and album in weighted columns. Download badges stay inside the title column so mixed download states cannot move the other columns. Desktop artist, album, playlist and search rows show the explicit badge immediately after the single-line title; long text ellipsizes and row height can grow with the font size.

## Horizontal scrolling

Horizontal rows use the shared `carouselScroll` modifier. It reads horizontal scroll deltas before the row's native scroll handler, so consumed input cannot scroll twice. Shift+wheel also scrolls the row. Unmodified vertical wheel and two-finger vertical input remain available to the containing page, including when the pointer is over a carousel. Mouse dragging and keyboard navigation remain available.

Compose 1.13.0-beta01 converts AWT Shift-wheel events into `scrollDelta.x`. Temurin 25 delivers macOS horizontal scrolling and Windows `WM_MOUSEHWHEEL` this way. On X11, including Wayland sessions running the app through XWayland, Temurin instead exposes X11 wheel buttons 6/7 as AWT mouse buttons 4/5. The desktop event queue uses shared `desktopScrollEvent` to replace each press with one Shift-wheel event and discard the matching release/click. This happens before Compose can interpret the input as a click or dismiss a popup. Existing wheel events and mouse navigation buttons pass through unchanged. No native Wayland button mapping is assumed.

The upstream [CMP-2528](https://youtrack.jetbrains.com/issue/CMP-2528) remains open. Its GitHub predecessor documents the missing Linux wheel delivery; the [1.13.0-beta01 release notes](https://github.com/JetBrains/compose-multiplatform/releases/tag/v1.13.0-beta01) do not list a fix. The mapping above follows the shipped Compose source and Temurin 25's `XWindow`, `CPlatformResponder` and Windows `AwtComponent` implementations. Recheck the adapter when changing the desktop runtime.

Verify on Linux X11, Linux Wayland/XWayland, Windows and macOS with the packaged runtime:

1. Open an artist with enough Top tracks and Albums to overflow. Hover both the artwork and text, swipe horizontally in both directions without holding Shift, and reach the first and last items. Repeat on Home shelves, Speed Dial, album versions, recent searches and Statistics.
2. Swipe vertically over the middle of each row and at both ends. The page must scroll vertically without moving the row. Repeat with an ordinary mouse wheel. Hold Shift while wheeling to scroll the row instead, and check that each tick moves only once.
3. Check fractional slow swipes, quick swipes, direction changes and the system's natural-scroll setting. Repeat with RTL and display scaling. X11 button input has discrete ticks; the adapter cannot recover precision that AWT never delivered.
4. Open horizontally overflowing filter chips, the CSV import column picker, lyrics-share options and a Listen Together participant row. Check both axes, including in dialogs. A horizontal swipe must not click a card, dismiss a dialog or navigate Back/Forward. Test actual mouse Back/Forward buttons separately.
5. Check mouse dragging, keyboard navigation and touch paging on Android/iOS. Backend tests cover AWT event translation and shared delta routing; physical trackpad behavior still requires these manual checks.

## Linux audio setup

Desktop playback decodes audio with bundled FFmpeg libraries and sends it through Java Sound, which uses ALSA on Linux. Metrolist prefers ALSA's default output when available. To route that output through PipeWire or PulseAudio, the system needs the corresponding ALSA plugin and default-output configuration; bundled FFmpeg libraries do not provide that system integration.

If playback progresses but no sound is heard, check that ALSA's default output routes to your active audio server. On affected PipeWire installations, install your distribution's ALSA integration package and restart Metrolist. Arch Linux provides this as [`pipewire-alsa`](https://archlinux.org/packages/extra/x86_64/pipewire-alsa/); installing it resolved the silence reported in [issue #682](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/682#issuecomment-6138875398). Package names and setup differ by distribution. For PulseAudio installations, use your distribution's ALSA-to-PulseAudio integration instead.

## Navigation defaults

Appearance → Navigation tabs → Default open tab selects Home, Search, or a library category, including Playlists. Home and library categories are offered only while their sidebar items are visible; Search remains available independently. Hiding the selected destination chooses the first available startup option. The sidebar edit button controls visibility and order.

Changing the default clears the saved library filter so the selected category opens on the next launch. Subsequent library filter changes remain saved, matching mobile behavior.

## Linux login and window integration

Startup account lookups revalidate a 401 or 403 once after one second before expiring the active YouTube session. Failed revalidation caused by network or server errors preserves the session. Account changes cancel the old lookup, and confirmed expiry leaves saved credentials intact.

Linux launchers default GTK to X11 (`GDK_BACKEND=x11`), including on Wayland through XWayland, because embedded login windows are children of AWT X11 windows. Explicit environment overrides are preserved.

Embedded login requires GTK3, WebKitGTK 4.1 and JavaScriptCore. The app checks whether these libraries load on an I/O dispatcher before creating a WebView, showing a loading indicator while discovery runs. The `ldconfig` probe has a two-second process timeout. Keep successful probe handles alive for the process lifetime. Unloading them can leave native background threads executing unmapped code.

If `DISPLAY` is missing, startup accepts only a verified display from the session’s `XDG_RUNTIME_DIR/x11-display` file; it never selects another login’s global X socket.

Launchers default `WEBKIT_DMABUF_RENDERER_FORCE_SHM=1` to use shared-memory buffers for login and avoid GPU-buffer allocation failures. Explicit environment values win. Set it to `0` to restore WebKitGTK's default buffer transport. This does not disable the app's GPU renderer.

Custom title-bar dragging under AWT's X11 toolkit, including XWayland sessions, uses [`_NET_WM_MOVERESIZE`](https://specifications.freedesktop.org/wm-spec/latest/ar01s04.html) so the window manager handles moving and snapping. The Gradle runner and packages open `sun.awt` and `sun.awt.X11` for access to AWT's X11 connection. Other toolkits retain Compose's manual dragging where supported.

Cursor and scale discovery runs before AWT initialization. JVM startup probes share a two-second process deadline. `METROLIST_CURSOR_CONFIGURED=1` prevents repeating launcher queries in the JVM. Do not turn this into unbounded startup shell calls.

On GNOME, startup scale discovery reads Mutter's primary logical monitor scale, and the background watcher refreshes every active monitor's geometry and scale. Window density follows the monitor with the largest window intersection. If no scale probe succeeds, the app leaves the toolkit density unchanged.

Hyprland visibility handling is in `desktopApp/src/jvmMain/kotlin/com/metrolist/desktop/window/HyprlandRenderVisibility.kt`. On leaving a workspace, it copies the last frame into Java-owned pixels, retains it in a Swing component and hides the Skia layer immediately so off-workspace GL swaps cannot keep blocking media commands on the EDT. The retained frame stays visible to the compositor during workspace animations and is released on return or disposal. Vsync and the renderer frame limiter stay enabled. See [hidden-workspace MPRIS verification](issue-345-hidden-workspace-mpris.md) for the regression history and native checks.

Linux MPRIS volume should update both the in-app slider and D-Bus readback. With the app running, check `playerctl -p metrolist volume 0.5`, then `playerctl -p metrolist volume`; the latter should report `0.5`.

The pinned Nucleus backend changes the MPRIS track ID on every metadata update. Until the [upstream fix](https://github.com/NucleusFramework/Nucleus/pull/905) is published, Linux sends one metadata snapshot per song ID, including when different songs have identical display metadata. Later duration, artwork and album corrections do not reach MPRIS for that song. Windows and macOS continue to receive metadata corrections. Check that `playerctl -p metrolist metadata mpris:trackid` stays unchanged while a song plays and changes when selecting another song.

## Playback scheduling

Switching from a counterpart music video back to the song restores the original lyrics timing and invalidates pending video retiming, including work started during the initial lyrics fetch. Reopening video uses the current transition's timing; late results from an earlier transition cannot replace it. Hiding a native video keeps its video timeline.

Desktop music video runs only while its mini or fullscreen viewer is presented in the visible main window. Minimizing, hiding to tray, leaving the Hyprland workspace or covering the mini video with the expanded audio player closes the video source and decoder and stops video buffer polling and stall recovery. Audio continues on its current timeline, and viewer selection persists. Revealing the viewer reloads video at the live audio position, including after hidden track changes or seeks. The separate audio miniplayer does not keep video active. Check these transitions during startup, playback, pause, seeking and live streams; confirm that buffering and stall recovery still work while video is visible.

The original song's audio keeps resolving while video is hidden so closing the viewer can restore the song source. Check minimizing during that resolution, revealing the window and closing the viewer.

Accepted local plays update cumulative song listening time in the same transaction as history, feeding artist, album and playlist Playtime sorting. When the desktop database opens, retained events with measured listening time repair totals that are below their sum. Larger imported totals are preserved, so restarting or restoring a backup does not add the same history twice. Deleted events and legacy plays without measured durations cannot be reconstructed; overlapping imported totals and old desktop plays provide only a lower bound for past listening.

Desktop audio samples progress every 50 ms while a playback window is visible, during startup/buffering and active crossfades, and near pending crossfade, end-of-song fade or SponsorBlock boundaries. Other background playback samples at most once per second between boundaries. Window minimization, closing and Hyprland's off-workspace Skia-layer visibility are observed through AWT events across the main window and mini-player; focus alone does not determine visibility. Transport, seek, speed and sampling-policy changes wake the sampler immediately. EOF remains callback-driven. Video synchronization, Listen Together synchronization, resume checkpoints, Cast handoffs and relative seeks read the renderer clock directly instead of relying on the UI sample.

Short tracks also schedule a sample just after the 500 ms media-position threshold for successor preparation, even when its lead deadline is already past.

Native media controls receive immediate state, track, speed and seek updates. Linux MPRIS reads the live clock every 250 ms while playing, independently of window visibility, because its backend returns the last published position without advancing it. Windows and macOS ordinary position corrections remain limited to once per second and read from the live clock at publication time. The current Nucleus `MediaPlaybackState` API exposes status and position only; it has no playback-rate field, so non-default speeds still rely on position corrections. Check SMTC, MPRIS and macOS Now Playing progress, including pause/resume, seeks and changed speed, on their native hosts.

Timed sleep timers wait until fade start or expiry when their countdown is not visible. Opening the player menu refreshes the countdown from the deadline and enables 500 ms display updates; fading retains the same cadence independently of window visibility. End-of-song fades continue to follow playback position and speed. Cancellation and Cast volume restoration retain their existing paths. Verify suspend/resume, minimizing both windows, showing only the mini-player, hidden crossfades and sleep-timer expiry on a real desktop; backend tests do not measure energy savings or native presentation.

## Fullscreen player and window placement

Desktop shares the current track's artwork between the compact and expanded player with a 300 ms tween that cannot overshoot. The bottom player bar and expanded background fade for 200 ms without changing their bounds. Both bottom-bar sizes and top-bar artwork use the same transition. Reduced motion disables the flight and fades. Android and iOS keep their sheet transitions.

At 1920 by 1030 dp, the expanded desktop player uses 556 dp artwork, a 650 dp control column and 78 dp top and 62 dp bottom spacing. Sizes and gaps scale with the available height and player-pane width. Measured controls can reduce artwork further for large fonts, inline lyrics and other player styles. Artwork stays centered without lyrics. Lyrics sit beside it when the player pane is at least 760 dp wide, with a 700 dp lyrics column and larger text at the reference size. Artwork width follows the available player pane, including when Up Next is open. Check the reference size, smaller windows, display scaling, RTL, inline lyrics, large fonts, all player styles, animated covers and video playback. Controls retain scrolling when they exceed the window height; the Standard seek bar keeps the stock Material 3 Slider.

On Windows, empty space across the full 48 dp custom title bar uses native caption hit-testing for dragging, double-click maximize/restore and Aero Snap. The window buttons remain 32 dp high, and the expanded player keeps its 32 dp caption. The background focus handler starts below the full caption inset so it cannot turn the lower part of the title bar into client input. Search, account, refresh and other title-bar controls retain their input. Verify both desktop layouts, dragging from the upper and lower parts of empty title-bar space, floating and maximized windows, dragging after restore and player fullscreen, double-click, Snap, display scaling and open overlays on a Windows host. Linux and macOS keep their existing title-bar handling.

The hit-test bridge ignores the shared popup-source reset observer. This observer sees presses across the whole window without consuming them. Counting it as a control would turn every blank caption hit into client input. The observer still resets popup and page animation origins before child controls handle each press.

Desktop omits the mobile immersive-player setting because expanding the player does not hide system bars. Use the player's fullscreen button to enter fullscreen.

Lyrics and Up Next can stay open together when the desktop layout has room. The regular layout reserves the primary content width and divides the remaining space between the drawers, with at least 280 dp each. The expanded player keeps its wide artwork/lyrics layout beside the queue; video fullscreen reserves at least 480 dp for video beside both drawers. Narrowing the window keeps the most recently opened panel. Check opening in either order, resizing and switching between regular, expanded and video fullscreen players.

The desktop queue header keeps its title, track count, duration and lock button. Its top corners match the panel's 16 dp radius. The list omits the second Queue heading, and the header has no close button. Close the panel with the floating toolbar's right-pointing chevron or the player's Queue button. The chevron mirrors in RTL. Mobile sheets keep their existing headings and downward collapse arrows.

The player fullscreen button, F and Escape use the same toggle, with dialogs and overlays taking priority over Escape. Exiting fullscreen keeps the expanded player open. On Windows 10/11 the custom borderless window restores its previous style, frame and placement when leaving fullscreen. Entering player fullscreen records the current window placement, size and position; leaving restores them. On macOS and Linux, F and Escape also exit native fullscreen to the last non-fullscreen placement, or floating after a restart, with or without a track loaded. Native window controls and the macOS View menu still exit native fullscreen. Exiting native fullscreen separately cancels the player's fullscreen state so Escape cannot reopen it. Quitting while maximized or fullscreen retains the latest floating window size and position. Window placement is restored on launch; positions whose title bar is outside all connected displays are recentered. Confirm native frame restoration on a Windows host after switching from both floating and maximized windows.

## Linux ARM64

Build on ARM64 with an ARM64 Temurin 25 JDK. Renaming an x64 artifact does not cross-compile it. Gradle builds the missing ARM64 Compose WebView native from pinned, checksum-verified Rust sources and packages it at JNA's `linux-aarch64` resource path.

On Ubuntu 24.04:

```sh
sudo apt-get install build-essential pkg-config libgtk-3-dev libwebkit2gtk-4.1-dev libxdo-dev rustup
rustup toolchain install 1.97.1 --profile minimal --no-self-update
./gradlew :desktopApp:build :shared:desktopTest
./scripts/build_appimage.sh
```

Other distributions need equivalent development packages for building and runtime libraries for login. Test interactive login, audio, tray integration and video on the target desktop environment.

## Updates

All desktop platforms check the public GitHub release list, including numbered prereleases, automatically at startup when enabled and at least an hour after the previous attempt. Settings also provides a manual check, the installed version, the last successful check, cached release history and release notes. Failed checks retain cached notes and pending updates and show a retry action. The update-notification preference controls an in-app snackbar for a newly discovered version, with an action to open Updates settings. Desktop does not expose Android's system notification settings or an update-channel selector.

Registered Windows installations download and verify the stable release installer before handing off and closing the app. Settings shows download progress and cancellation; failures allow retry and write diagnostics to the application log. Portable installations, other operating systems and prereleases open the release page. Cancellation removes the partial download, and checks cannot replace an active download. Release notes and version information use the same shared components as Android.

Manually verify an online and offline check, cached history after restart, automatic checks disabled, notification opt-out, release-note links and long notes at narrow widths. On registered Windows, verify progress, cancellation, retry and installer handoff. On portable Windows, Linux and macOS, verify the download action opens the selected release page without starting an installer.

## Native packages

The Arch package recipe in [`aur/`](../aur/) builds the self-contained desktop runtime under `/opt/metrolist`. From this checkout, `make aur-install` builds and installs the package from the local tree; a standalone copy of the recipe fetches the remote Git source for AUR use once the project is public. WebKitGTK 4.1 is required at runtime; building requires JDK 21 and Temurin 25. The recipe accepts `GRADLE` as an executable path for a build wrapper. In a lane checkout, use `GRADLE=/mnt/work/projects/Metrolist-KMP-lanes/bin/gradlew-lane makepkg --nodeps` from `aur/`. Run `bash aur/test-recipe.sh` to check source selection, wrapper failures and package contents without building the app.

```bash
./scripts/build_appimage.sh
# On macOS
./gradlew :desktopApp:packageReleaseDmg
```

The AppImage script writes `dist/Metrolist.AppImage`. The macOS task writes an unsigned, self-contained DMG under `desktopApp/build/compose/binaries/main-release/dmg/`. Background and volume-icon updates share one mount and one recompression. A failed detach retains the writable image and mount for recovery.

Windows login uses the C# WebView2 helper. With the .NET 8.0 SDK installed, run `metro-wv2-helper/build_helper.bat`. It copies the self-contained `win-x64` helper to `desktopApp/src/desktopMain/resources/windows/`.

The helper waits for authentication cookies plus page visitor data, account identity and an explicit session index. It retries while page configuration loads, and writes credentials only once even when navigation callbacks overlap. Run its platform-independent backend checks with `dotnet run --project metro-wv2-helper/tests/LoginCompletion.Tests.csproj`; Windows packaging runs them before publishing the helper. Verify slow login and a non-default account on Windows with WebView2.

The Windows taskbar thumbnail controls use outlined ICO glyphs from `desktopApp/src/jvmMain/resources/` so they remain visible against light and dark previews. To regenerate the four icons, install Pillow 13.0.0 and run `python3 scripts/outline_taskbar_icons.py` from the repository root. The script preserves the white glyphs and can be rerun without expanding their outlines.

Sidecar binaries under `desktopApp/src/desktopMain/resources/{linux,macos,windows}/` are gitignored. `generateSidecarChecksums` records checksums for those present during packaging.

### Windows media session identity

Windows releases use a jpackage app image in the portable ZIP. The separate [MetrolistManager installer](https://github.com/MetrolistGroup/MetrolistManager) installs that image and creates `%APPDATA%/Microsoft/Windows/Start Menu/Programs/Metrolist.lnk`, plus an optional desktop shortcut. It does not currently stamp an AppUserModelID on those shortcuts.

`desktopApp/src/desktopMain/resources/nucleus/nucleus-app.properties` declares `app.aumid=Metrolist.Desktop`. The resource is included in the application JAR for both Gradle launches and packaged builds. `WindowsAppIdentity` reads the same ID as Nucleus, sets it before creating app windows, and registers the existing app-name resource and packaged PNG under `HKCU/Software/Classes/AppUserModelId/Metrolist.Desktop`. Without this metadata, Nucleus replaces the process ID with its main-class fallback when configuring SMTC.

Media setup completes before listeners or metadata updates can create a session. The pinned Nucleus backend stamps the existing `Metrolist.lnk` Start-menu shortcut with `System.AppUserModel.ID` during configuration, allowing Windows to resolve the session name and executable icon. This uses the installer's existing shortcut; it does not create one for a portable or Gradle launch. The Windows shell expects [matching process and shortcut AppUserModelIDs](https://learn.microsoft.com/en-us/windows/win32/shell/appids).

On Windows 10 and 11, verify a fresh manager installation and an upgrade from a previous release. Start playback after launching from the Start menu, the optional desktop shortcut and the executable. Check that the session's `SourceAppUserModelId` is `Metrolist.Desktop`, the Start-menu shortcut has the same `System.AppUserModel.ID`, and both Windows media controls and Fluent Flyout show Metrolist with its icon. Test play/pause, next/previous, seeks, relaunch and an installation path containing spaces and non-ASCII characters. Linux backend tests cannot verify these shell and SMTC behaviors.

A ZIP-only launch without a registered Start-menu shortcut still lacks shell application discovery for consumers that require it. Creating a shortcut for portable users and stamping both shortcuts at install time need a packaging decision and companion work in MetrolistManager; its pinned source is outside this repository. Check portable and Gradle launches separately from installed builds.

### macOS package verification

CI builds the x64 DMG on `blacksmith-6vcpu-macos-15`. Gradle, Kotlin compilation and ProGuard use native Temurin 25. The x64 job passes `-Pmetrolist.desktop.arch=x86_64` for target natives and `-Pmetrolist.desktop.javaHome=<x64 JDK>` for jlink, jpackage and the bundled runtime under Rosetta. The arm64 job keeps its native JDK and runner. The x64 job mounts the finished DMG read-only and checks the launcher, JRE and bundled `.dylib`/`.jnilib` files with `file` and `lipo -archs`. Checked binaries must contain only x86_64. JAR resources in explicit arm64 folders are allowed only when the same JAR has a matching x64 library that passes verification. Packages remain unsigned and unnotarized.

`build-desktop.yml` supports manual verification. A manual run performs the usual Linux checks and builds both macOS DMGs as `verify-desktop-macos-arm64` and `verify-desktop-macos-x64` artifacts. It does not publish a release or upload Sentry source context. After the workflow change reaches the default branch and the selected ref is available remotely, run:

```sh
gh workflow run build-desktop.yml --repo metrolistgroup/metrolist-kmp --ref <ref>
```

To compare the Intel fallback, add `-f macos-x64-use-intel-runner=true`. The repository variable `MACOS_X64_USE_INTEL_RUNNER=true` also selects Intel. Compare cold and warm job/build-step timings, download both DMGs, check the Finder background, icon positions and volume/file icons, then verify launch, playback and login on an Intel Mac. A hosted build and hardware checks remain required; Linux cannot validate Rosetta or DMG packaging.

To build the Windows portable ZIP instead of the DMGs, add `-f windows-pixeldrain=true`. The run uploads `metrolist-desktop-windows-x64-<sha>.zip` to Pixeldrain with `PIXELDRAIN_API_KEY`, links it in the job summary and skips the macOS packages.

To build the Linux x64 release AppImage instead of the DMGs, add `-f linux-pixeldrain=true`. The run uploads `metrolist-desktop-linux-x64-<appVersion>.AppImage` with the same `PIXELDRAIN_API_KEY` and checksum verification as Windows. It prints the Pixeldrain URL in the job log and step summary, skips GitHub artifact uploads and macOS packages, and keeps the usual Linux checks. Both Pixeldrain inputs can be enabled in the same run.

### macOS first launch

Open the downloaded DMG and copy Metrolist to Applications. Try opening the app once. If macOS blocks it because the developer cannot be verified, and you trust the downloaded release, open System Settings → Privacy & Security, scroll to Security, click Open Anyway for Metrolist, then confirm Open. This creates an exception for this app without disabling Gatekeeper. See [Apple's instructions for unsigned apps](https://support.apple.com/en-us/102445).

### Flatpak

The manifest is `flatpak/com.metrolist.desktop.yaml`; the app ID is `com.metrolist.desktop`. Builds use the working tree, including uncommitted changes, and require initialized submodules.

```bash
make flatpak-deps
make flatpak-install
make flatpak-run-installed
make flatpak-bundle
```

`make flatpak-run` runs from the build directory without installing. The manifest uses GNOME Platform/SDK 50 and a pinned, checksum-verified Temurin 25. Update the manifest and `FLATPAK_RUNTIME_VERSION` in `Makefile` together when changing the runtime.

Flatpak permits network access for Gradle downloads and copies the verified jpackage image into `/app`. It forces `WEBKIT_DISABLE_DMABUF_RENDERER=1` and `WEBKIT_DISABLE_COMPOSITING_MODE=1` for the sandboxed WebView. Other Linux launchers default both to `1` to avoid black-screen and GBM errors but keep values the user already exported. The README links to these local build instructions, not a published KMP Flathub package. The local manifest is not ready for Flathub. [Distribution packaging](distribution.md#flatpak-and-flathub) covers the offline release-artifact recipe, permissions and remaining source-build requirements.

## Runtime and CDS cache

`desktopApp/build.gradle.kts` defines launcher options, including compact object headers. Packaging generates a matching Java 25 base CDS archive without running the app. ProGuard uses the toolchain's `jmods`, or extracts library inputs with `jimage` when needed; those inputs are not shipped.

Normal exit can create an optional `appcds-<bundle-id>.jsa` archive. Later launches reuse it. Cache directories are:

- Linux: `$XDG_CACHE_HOME/metrolist`, or `$HOME/.cache/metrolist` if XDG is absent or relative. Flatpak uses the sandbox's cache directory.
- macOS: `$HOME/Library/Caches/com.metrolist.desktop`.
- Windows: `%LOCALAPPDATA%/Metrolist/cache`.

Keep archives outside read-only app mounts. An absent or incompatible archive does not prevent startup. A corrupt archive may need deletion while the app is closed. An unwritable cache can produce a non-zero exit status when HotSpot tries to save it at shutdown. No application startup improvement has been measured.

## Credentials and settings files

Windows uses DPAPI, Linux uses Secret Service, and macOS encrypts its credential file with an AES-GCM key from Keychain. Linux requires libsecret, `secret-tool` and `dbus-send`. Reads and writes call libsecret directly through the existing JNA dependency. This avoids the 8192-byte stdin limit in `secret-tool store` and selects the same credential item for both operations. Native calls use a cancellable with the same startup and recovery deadlines as credential subprocesses. Missing tools, a missing service, locked collections, failed reads and timeouts leave credential recovery pending; they do not mean that the user signed out. Before accepting absence, Metrolist checks matching items and collection locks through Secret Service.

Initial credential subprocesses share a one-second startup deadline. Linux retries in the background with a delay capped at 30 seconds, including when `secret-tool` was missing at launch or Secret Service starts later. The account menu shows loading while the initial credential read is unresolved. Anonymous visitor-data fetches and session restoration wait for that read; recovered YouTube, scrobbling and enabled Discord sessions reload without restarting the app. Missing `secret-tool` is reported explicitly in the log; installing it in the existing PATH allows recovery on the next retry.

Once Linux reads the keyring and commits the merged pending changes locally, session restoration proceeds even if the following keyring write or verification fails. Synchronization keeps retrying with the journal intact. A failed synchronization must not keep recovered accounts behind the startup loading indicator.

Linux commits credential mutations atomically to the existing owner-only `secrets.properties` fallback before acknowledging them. This file contains pending values and deletion markers, not a replacement for unread keyring entries. Keyring reads and writes run outside the settings write lock. A login, account switch, logout or partial token refresh during recovery is retained and replayed in order; unrelated saved credentials survive. Recovery removes the fallback only after Secret Service accepts all pending mutations. A failed write or restart retains the pending file, and ordinary writes keep retrying after startup. Legacy fallback values still take precedence over older keyring values. The file is plaintext with POSIX mode 0600 while pending, as with the previous Linux fallback policy.

After writing, Linux reads the same Secret Service attributes back and compares the parsed values before removing the pending file. Before replacing the keyring payload, the journal also retains the loaded values, so a truncated write cannot lose unrelated credentials. A truncated value or a lookup that returns a different matching entry leaves the pending changes available after restart.

Lookup and store use the same service, schema and account attributes. Both search across collections and select the most recently modified readable record, with its object path breaking timestamp ties. They try unlocking when a locked item could rank above the readable selection, including any locked match beside a header-only record. Items that report unlocked but have no loaded secret follow the same ranking and unlock checks. Unknown modification times also require unlocking. An older locked duplicate does not prompt when a populated record provably outranks it. If a possibly higher-ranked item stays unreadable, reads and writes fail and retain the pending journal. Unlocked malformed duplicates can be skipped; if every match is unreadable, writes fail. Populated records take precedence over legacy header-only writes. An explicit clear stores a marker so an older populated duplicate cannot restore cleared credentials. Store updates the selected item directly; it uses the provider's default collection only when no matching item exists. Other entries retain their contents. The legacy preference cleanup does not delete translator keys. Credential failures log the operation and exception type without key contents. Startup warnings wait until the application logger is ready.

An unavailable macOS Keychain is also retried after startup. macOS may save new credentials to an owner-only fallback, but an existing encrypted macOS file must never be replaced with plaintext.

### Isolated Linux credential verification

[`verify_linux_credentials.py`](../scripts/verify_linux_credentials.py) runs the production settings backend in fresh JVMs against a throwaway GNOME Secret Service. It uses fake credentials, a private D-Bus configuration without service activation, and temporary HOME/XDG/keyring/Java-preferences directories. It covers locked startup and live unlock, a service starting late with existing credentials, missing `secret-tool`, writes during recovery, payloads larger than 8192 bytes, an abrupt JVM halt between a keyring write and verification, duplicate entries in two unlocked collections, older and newer locked duplicates alongside a readable item, a header-only default with populated locked Login credentials, malformed duplicates, preservation when every match is unreadable, an unlocked default collection with Login locked, and restarts before and after recovery. It does not launch the desktop app or access the normal profile. Requirements: `dbus-run-session`, `dbus-send`, `secret-tool`, `gnome-keyring-daemon`, Python with PyGObject (`gi`), and the project JDK.

To export the compiled desktop test runtime classpath, create `/tmp/credential-probe.init.gradle`:

```groovy
gradle.projectsEvaluated {
    def shared = gradle.rootProject.project(':shared')
    shared.tasks.register('writeCredentialProbeClasspath') {
        dependsOn(shared.tasks.named('desktopTestClasses'))
        doLast {
            new File('/tmp/credential-probe.classpath').text = shared.tasks.named('desktopTest').get().classpath.asPath
        }
    }
}
```

Run with the Gradle wrapper approved for your workspace (use the locking wrapper when sharing a machine):

```sh
"$GRADLE" --no-configuration-cache -I /tmp/credential-probe.init.gradle :shared:writeCredentialProbeClasspath
python3 scripts/verify_linux_credentials.py --classpath-file /tmp/credential-probe.classpath --java "$JAVA_HOME/bin/java"
```

The script must finish with `PASS isolated Secret Service`. Separately verify the desktop account menu, responsiveness during a locked-keyring startup, restored scrobbling/Discord connections, and an account switch followed by restart. Use a disposable account/profile for those interactive checks. KDE Wallet, macOS Keychain and Windows DPAPI need their own platform verification.

If a macOS key no longer authenticates the file, startup preserves it as a unique owner-only `secrets.properties.*.bak` and continues without those credentials. Sign in again to create a new file. Keep the backup if the original Keychain might be restored; only the original key can decrypt it. A locked or unavailable Keychain must not trigger this recovery. Log paths and exception types, never credential values.

Write settings snapshots and blobs through bounded file streams into owner-only temporary files, then replace atomically. A whole-payload NIO write can retain a payload-sized native buffer. Preserve pending writes on failure and include them in explicit and shutdown flushes.

## Logs and profiling

Sanitized WARNING and ERROR records always go to `$XDG_STATE_HOME/metrolist/logs/app.log`, or `~/.local/state/metrolist/logs/app.log` without XDG. On Windows the default is `%USERPROFILE%\.local\state\metrolist\logs\app.log`. The logging preference enables lower-severity records. Rotation retains five archives in addition to the current file, each limited to 10 MiB.

Application logging queues up to 1,000 records and drops the oldest pending record on overflow. A single background writer formats, sanitizes and appends each batch through a buffered stream every 250 ms. Export, normal shutdown and uncaught exceptions flush pending records before proceeding. The playback log remains a separate in-memory buffer.

For Windows title-bar drag reports, enable logging, restart the app, hover empty title-bar space and try dragging. `[INFO] [WindowsWindowFrame] Caption hit test ignored passive popup-source observer` confirms that the bridge excluded the window-wide observer and found no interactive control at that point. `[WARN] [WindowsWindowFrame] Compose caption hit test failed` includes the first reflection failure. Attach `app.log` with the build, Windows version, display scaling and whether the player was expanded. Builds before this diagnostic have no log line for the passive observer.

Packaged desktop apps ask HotSpot to write native JVM crash reports to `hs_err_pid<PID>.log` in the same directory, including `%USERPROFILE%\.local\state\metrolist\logs` on Windows. Attach this file with the Windows Event Viewer Application Error entry when a native crash leaves no exception in `app.log`. Packaged JVM arguments set the default path. Startup creates the directory and relaunches once if the JVM path differs from the configured state directory, including when `XDG_STATE_HOME` is set. HotSpot cannot change `ErrorFile` after JVM startup. Native termination outside HotSpot's fatal-error handler can still leave no `hs_err` file.

Desktop credential failures use this application log even when detailed logging is disabled.

Playlist browse and continuation failures use this application log even when detailed logging is disabled. To capture a playlist failure, open the playlist, press Retry, wait at least five seconds or quit normally, then collect `app.log` and its rotated files from this directory. Playback exports cover playback events and may not contain browse failures.

Signed URLs, authorization and cookie headers, URL credentials and IP addresses must be sanitized before writing. Native termination may lose buffered records. Stream recovery reports to Sentry only after retries are exhausted; intermediate failures belong in the local playback log.

`scripts/metromem --help` describes AppImage, PID and Gradle profiling modes. Logs go under `$XDG_STATE_HOME/metrolist/memory-logs`. Keep dumps and traces local because they may contain private data.

## Backup restore recovery

The restore pickers in settings and onboarding accept `.zip` and `.backup` files. Both extensions use the same archive validation; renaming a `.backup` file is unnecessary.

Backup archives use unique temporary files with owner-only access from creation. Interrupted installs retain the original database, sidecars and settings snapshot until the restore succeeds or rollback completes. Rollback settings are synced to a private temporary file and published atomically before installation starts. An incomplete snapshot can be recreated only before any installation marker or database recovery file exists. If launching the restart helper fails, the restore is disarmed and the settings screen reports the failure.
