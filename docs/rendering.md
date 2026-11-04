# Rendering reference

Use this page when changing artwork, animated covers or system themes. Shared components live under `shared/src/commonMain/kotlin/com/metrolist/shared/ui/`; desktop player and window controls also have implementations in `desktopApp`.

## Static artwork and backgrounds

Artwork in players, mini-players, library grids, mixed shelves, Speed Dial, search Top results, lists and menus uses square slots with centered cropping, including video thumbnails. Dedicated video carousels, episode detail previews and video playback surfaces retain their wide layouts. Search Top results use the normal result card even when every result is a video.

Desktop **Crop album art** defaults to on and controls cropping inside the square player slots. A saved off value still fits the complete image in those slots. It does not change library or search artwork, dedicated video shelves, or video playback. Check both settings with landscape and portrait source images, and compare audio artwork with video mode on Android and desktop.

## Navigation and popup motion

Android, desktop and the shared mobile host use one `NavSharedTransitionLayout` per window. Nested route hosts reuse it and record the content viewport. Album artwork clips its overlay to that viewport so it stays below the desktop title bar and player.

| Navigation | Pattern |
| --- | --- |
| Media card or list row to album, playlist, artist or podcast, including Library auto playlists | Container transform through shared bounds. The selected source token belongs to the destination entry. |
| Artist album artwork and other album versions to album header | Existing shared artwork transform, including its changing corners and scrolling clip. |
| Artist About card to About Artist | Existing shared photo transform. |
| Mini player to full player | Android's existing sheet container and clipping; shared bounds on desktop and shared mobile. |
| Android caption search control to Search, Home recognition FAB to Recognition | Container transform through shared bounds. |
| Settings subpages, library lists and detail links without a source container | X shared axis with slide and fade. Forward and Back reverse direction, including in RTL layouts. |
| Account sign-in and channel pages without a source container | Z shared axis with scale and fade. |
| Bottom navigation or navigation rail switches, including restored detail stacks | Fade through. The outgoing page becomes transparent before the incoming page appears. |
| Dialogs, custom menus and sheets | Fade in with scale from 0.8, then a quick fade out. Standard Material menus and snackbars retain the dependency's theme-driven motion. |

`NavigationMotion` takes spatial and effects specs from the theme's `MotionScheme`. Its fade-through phases derive their duration and easing from the effects specs. `PopupVisibility` and `PopupContent` retain dialog windows and nullable payloads while the exit fade runs. Motion follows Compose's system duration scale; disabled animations remove destination and shared-container transforms.

Desktop retains destination saveable state so returning to Library restores the selected card or row token. Artist returns use the reverse container transform when the entry has a source, otherwise the reverse X shared axis.

Library album taps record the card preview before navigation. The album header uses its cached thumbnail while the full artwork loads. During a return container transform, the overlay draws the outgoing page and its full-size layout stops receiving input. Tapping Library can immediately start another navigation. Android artist callbacks also check that their entry is still current before opening another page.

Android predictive back retains simultaneous fades with the theme's fast effects spec. Artist and Library auto-playlist gestures use the same reverse pattern as completed pops. Library registers each source and selects it around navigation in shared code, including Liked, Downloaded, Uploaded, Cached and Top playlists. Navigation3 keeps that transform while completing or cancelling the gesture, so scrubbing has no black interval. Settings retain their existing predictive-back preview and scroll state.

Subtitle layouts measure both suffix variants during lookahead and the final pass. A shared-container resize can select a different variant between passes; Sentry `METROLIST-KMP-FE` reports an unmeasured lookahead delegate on this placement path.

`NavigationPatternTest` covers source-backed taps, hierarchy, top-level switches, forward/back selection and source ownership. `NavigationMotionTest` checks the non-overlapping fade-through phases for both Material motion schemes, predictive crossfades and disabled motion. On devices, check source and return geometry, rapid navigation, repeated media visits, slow image loading, RTL and disabled animations. Pause a Back gesture midway, then complete or cancel it. Check both desktop player placements and the shared mobile player. These backend tests do not verify native rendering or gesture behavior.

Library New playlist and playlist Add song share a stock extended FAB. After 48 dp of downward scrolling they collapse to the plus icon. Near the final row they fade and slide out; upward scrolling shows the icon again, then restores the label after 48 dp. Short lists and the top of a list keep the label visible. Both controls retain their host's player and bottom insets. Check both directions in library grid/list views and editable playlists, including short or empty lists, search, TV focus, resizing and active playback. `FabScrollTrackerTest` covers the state changes without UI tests.

The mapping follows the [Material transition patterns](https://m3.material.io/styles/motion/transitions/transition-patterns).

Artist latest-release and album cards share artwork with album headers on Android and desktop, as do other-version cards between album pages. Desktop keeps the outgoing album page and shows a selected album preview while its details load. A cached preview remains visible if the larger cover fails; desktop album refresh failures show a retry action. Unknown song counts are omitted until known. Verify opening and returning from each destination, rapid navigation, slow image loading, and albums with repeated artwork. Album source tokens belong to individual navigation entries, so repeated album visits and back/forward navigation retain their own source. Album artwork flies in the shared overlay so it can leave its row, and its overlay clip starts at the card's visible area and opens with the distance from its resting place, so cards cut off by a row's edge still land clipped. The album overlay clips to the navigation content viewport, so artwork stays below the top bar and player. The bounded preview cache retains up to 32 other-version cards per album without songs, and preview actions stay disabled until full details load. Image loading uses a cached preview directly when available; a nested preview request runs only on a cache miss.

The shared player's lyrics preview over fullscreen artwork or Canvas uses a dark-tinted secondary container palette with 88% opacity and the theme's large rounded shape. Active text uses white; inactive lines and upcoming words retain reduced opacity. Check light and dark palettes, word-synced lyrics and line transitions on Android and iOS.

Library list/grid toggles replace the layout at its final cell size and dispose the previous layout animations. The shared grid retains its scroll state and stable item keys; sorting within a view still animates item placement. On Android and desktop, rapidly alternate both views with built-in collections, playlists, albums and artists visible, including while sorting or scrolling. Check that artwork never expands to row width, tiles do not overlap, and item menus and manual ordering still work.

Video-only shelves use the shared Material carousel on Home, Search and artist pages. Home artwork shelves and artist album, single, playlist and related-artist shelves use the same carousel with square artwork slots. Captions measure within each item's visible mask and fade out below half width, so compressed items do not cut through letters. The artist library carousel uses the same caption layout. Cards retain their navigation sources, artwork menus and album play actions. Carousel viewports use the section header inset, including About Artist photos. Speed Dial, song rows and chips retain their existing layouts. Expanded browse pages use vertical rows for videos, with the existing continuation loading and retry controls.

About Artist uses the shared centered-hero Material carousel. On Android and desktop, photos open in a full-screen pager with zoom, sharing, downloads and Last.fm photo details. The selected thumbnail morphs through a stand-in measured at the carousel hero's visible mask, because carousel layers do not expose their drawn bounds to shared elements. Opening a peeking photo first centers it; closing the viewer places the carousel on the displayed photo before the return morph. Gallery input stays disabled until the viewer closes. Mouse dragging and Shift+wheel settle with the carousel's fling behavior. The About card and gallery share their photo across navigation through `LocalNavSharedTransitionScope` and the destination's `LocalNavVisibilityScope`, while the current navigation fade and album artwork transitions remain active. The shared iOS host keeps its gallery without viewer actions. At widths of at least 960 dp, the gallery sits beside the scrolling biography and statistics.

`LastFmArtistCache` loads from the artist page and About Artist. Public Last.fm page scraping supplies the gallery without a Last.fm login. Public track and album charts confirm catalog matches when API metadata is available; the overview supplies catalog titles when charts are unavailable. Overview scraping also supplies biography, tags, audience counts and an avatar as fallbacks. Localized `artist.getInfo` metadata retains `autocorrect=1` and supplies similar artists when available. The Last.fm biography remains separate from YouTube text and links back to Last.fm for attribution. Monthly audience uses YouTube Music's count. Catalog titles travel to About on all hosts; newly loaded titles restart an unvalidated request instead of leaving the gallery empty. There are no additional gallery-page requests.

Gallery HTML requests use the browser User-Agent, HTML Accept and resolved content language. Responses are bounded to 2 MiB; gallery photos must use HTTPS on Last.fm's image CDN. A challenged gallery or overview can use the registered temporary WebView renderer on Android and desktop. The gallery falls back to image URLs on the overview when its image list is empty. Successful galleries refresh after 24 hours; empty or failed scrapes retain cached photos and can retry. Empty entries written by the simplified loader also retry immediately. Artist images from the API or overview follow the gallery photos without duplicates. Changing the content language hides the previous biography until refresh, and scraped biographies require a matching page language. The cache persists at most 50 artists in local settings and stays out of backups. Offline fixtures cover scraping without login or API metadata, similar-artist metadata, challenge rendering, blocked overviews and catalog-loading races.

The viewer requests details only for Last.fm image-page URLs. It displays available uploader, upload date, title and description, and remains usable when details fail. Android and desktop can render challenged detail pages through their temporary WebView loaders; iOS has no loader. Successful details persist for 24 hours in a cache of at most 100 entries, outside settings backups. Foreground requests start at least one second apart; adjacent-photo prefetch waits five seconds after the previous load. HTTP 429/503 and avatar rate limits honor Retry-After, with one foreground retry. Cancelling the viewer cancels pending details and prefetch. Photo bytes use Coil's cache. Artist photos reuse one fixed, inexact request across the card, gallery and viewer. `ArtworkSizingInterceptor` evicts unreadable disk entries and retries once.

Android and iOS share `ArtworkSizingInterceptor`. It chooses source-image resolution from the requested display size so a small thumbnail does not limit fullscreen artwork. Both use Coil's `Scale.FILL` for cropped images. Keep library artwork and container corner radii consistent through `ThumbnailCornerRadius`.

The shared expanded player prepares its static cover at the window's physical pixel dimensions and shares that decoded image with its artwork surfaces. Other fullscreen artwork requests use the crop area's physical pixel dimensions: the sharp region above the mirrored fade in portrait and the full backdrop in landscape. Resizing updates the decode request. Source selection still uses the existing resolution buckets, up to 2400 pixels, and falls back to smaller cached artwork when a larger source cannot be fetched.

The shared mobile player's fullscreen artwork crop and fade use title and artist positions relative to the player. Moving the bottom sheet must not change these bounds. Check tapping the mini-player, dragging open and closed, and reversing a drag with fullscreen thumbnail style, including immersive mode and display scaling. The artwork must retain its crop through the final expansion frame.

Playlist covers preserve provider artwork, including 2×2 mosaics, without classifying image pixels or URLs. Local playlists without a custom cover use the first four distinct available track thumbnails, including music videos, in library cards and all header layouts. Custom and imported covers take precedence; missing or failed covers use the same Metrolist logo fallback. Library refreshes retain current account artwork ahead of older stored thumbnails.

iOS local playlists expose cover editing in the playlist header and edit dialog. The system Photos picker stages a preview until Save; Cancel leaves the stored cover unchanged. Selected images are limited to 16 MiB and 16,777,216 pixels, normalized to JPEG at up to 1024 pixels on the longest edge, and stored in Application Support. Replacement and removal delete the previous app-owned file only after the database update succeeds. The header observes the stored cover, including after reopening the playlist.

On iOS, verify choosing a photo, cancelling the picker, cancelling the editor, saving, replacing and removing a cover, then reopening the playlist and restarting the app. Check both empty and populated playlists, JPEG/PNG/HEIC inputs, iCloud Photos and an import failure. `MobilePlaylistEditorTest` covers staging and retry; `IosPlaylistCoverPickerTest` and `IosPlaylistCoverStorageTest` require macOS and cover image bounds and file rollback.

Android and desktop allow local cover overrides for read-only remote playlists and built-in collections. Only editable remote playlists upload cover changes to YouTube Music. Collection covers are stored in app data and selected through a shared preference; removing an override restores the provider artwork or bundled collection cover.

Previous artwork previews are displayed only while replacement artwork is loading. The shared expanded player prepares one static cover for the title, artists, thumbnail and artwork background. A track change publishes that presentation together after decoding; failed or missing artwork publishes the new metadata with the existing error treatment instead of retaining the previous song. Rapid skips cancel pending presentations. The title does not animate independently, and each new Canvas starts with its own video fade so the prepared cover stays visible until its first frame. Audio-driven artwork crossfades retain their existing timing.

The shared player prefetches the next and previous queue covers into Coil memory while the app is resumed, including repeat-all boundaries. Each static artwork surface uses its measured pixel size and decode scale for prefetch requests, so the sizing interceptor selects the same URL variant as the displayed cover. Queue changes and artwork revisions update the requests; backgrounding cancels them. The existing five-item, 256-pixel disk prefetch remains for queue thumbnails. Verify manual skips, automatic advance, shuffle, repeat-all, rapid skips and rotation on iOS; cold requests in the shared expanded player retain the previous track presentation while loading. Check automatic advance and rapid skips in Canvas and music-video mode, including a failed image request, repeated covers, portrait, landscape and tablet layouts. Title, artist, cover and backdrop must identify the same track throughout; the video may appear after the prepared static cover.

Desktop player surfaces share the current track's largest displayed static cover as a loading preview, so opening fullscreen retains the visible thumbnail while the larger request loads. Changing the track or artwork URL clears that association; failed requests keep the existing error display.

Shared expanded player titles stay on one line and scroll once per track after a three-second delay when they exceed the available width, including while playback is paused. The existing track marquee helper stops scrolling when the player is hidden or the app leaves the resumed lifecycle state, without restarting an attempted pass when it returns. Verify LTPO refresh behavior on a device during stationary lyrics, word highlighting, title scrolling and after the title stops.

When lyrics replace the large cover in the shared landscape player, a 48 dp artwork thumbnail appears beside the title, matching portrait lyrics mode. It follows track crossfades and is omitted when the song has no artwork.

Desktop artwork theme colors clear when artwork is missing or color extraction fails. The theme and player gradients then use the saved theme color, or the normal default when none is saved, instead of the previous song's palette.

Mobile player artwork follows horizontal swipes and springs back on release or cancellation.

With immersive player enabled, landscape keeps artwork and music video in the normal player layout. Fullscreen requests and Canvas taps cannot expand it; rotating from an expanded portrait player clears expansion before drawing landscape. Portrait and non-immersive landscape keep their existing behavior. Android draws the immersive landscape background beneath either display cutout edge while content uses safe drawing insets. `MainActivity.enableEdgeToEdge` already selects short-edge cutout layout on Android 9–10 and always on Android 11 or later; player window effects hide system bars without changing that mode.

On an Android phone with a cutout, enable immersive player and repeat these checks with the cutout on the left and on the right:

- Open the player with static artwork, an Apple Music animated cover, a Canvas backdrop and a music video. Tap, double-tap, swipe, skip tracks and wait for automatic track changes. Artwork and video must stay in their normal slot, with no fullscreen action or enlargement animation.
- Try blurred artwork, gradient, animated gradient, liquid and solid backgrounds, including fullscreen thumbnail style. The selected background must reach the cutout edge; controls, lyrics, queue and menus must remain clear of the cutout. Reveal transient system bars with an edge swipe and let them hide again.
- Expand video or minimize Canvas controls in portrait, then rotate to each landscape orientation. Return to portrait and verify expansion remains available. Disable immersive player and verify landscape video fullscreen still works.
- Collapse and reopen the player, open lyrics and queue, and leave and resume the app. Check the mini-player and navigation content retain their side insets. Repeat with gesture navigation and three-button navigation.

The blurred-artwork player background uses a blur radius of 60 and a 50% black overlay, without an additional artwork opacity reduction. The mobile player retains the blurred-artwork painter and renderer when switching to and from lyrics so an empty image-loading frame cannot expose the base color. Desktop blurred backgrounds use a radius of 60 in the expanded player, mini-player and lyrics drawer; the expanded player uses the same 50% black overlay.

Android media-session and Android Auto artwork use stable content URIs. Metadata queries do not inspect the disk cache; the artwork provider checks retained download covers first, then resolves the original URL and cached size variants on IO when a client opens the URI. Cache misses fetch only approved HTTPS URLs, with a temporary descriptor when image disk caching is disabled.

The current media-session cover retains its authorization separately from the bounded queue and browse approvals. Publishing a large queue must not invalidate the current cover before a background notification loads it. Verify automatic advance and rapid skips with the activity backgrounded, both with cached covers and uncached covers, including queues over 2,000 tracks.

Speed Dial titles on Android, desktop and iOS have a dark backing across the full label row, in addition to the artwork gradient. The backing follows the text height so white labels remain legible over bright artwork or embedded titles at larger font scales. Keep the title text and tile actions accessible.

Speed Dial fills recommendations up to 26 media items, reserving the 27th tile for Randomize so a 3×3 layout fits three pages. Stored pins take priority: all 27 supported media pins remain visible, with Randomize as an additional tile when the pin capacity is full. This shared policy applies to Android, desktop and iOS.

`ArtworkBackgroundShader.kt` supplies AGSL/SkSL for liquid, blurred and mirrored artwork and artist headers. Android uses `RuntimeShader` from API 33; desktop and iOS use Skia `RuntimeEffect`. On compilation or drawing failure, disable the renderer for that composition and use the CPU compositor or native blur fallback. On Android 7–11, player artwork backgrounds preblur a reduced-resolution texture off the UI thread because render-effect blur is unavailable.

Renderers cache bounded, reduced-resolution, preblurred textures. On Android 7–11, retain the completed blur for the same artwork while a changed radius is computed, then replace it directly so lyrics toggles do not briefly show unblurred artwork. Rotation must reuse them rather than blur or read pixels back on every frame. Preserve aspect ratio, edge treatment and separate shader sample temporaries. Keep artist video scrims outside the static artwork shader so video appearance does not change.

Liquid rotation follows playback and visibility. Pause must preserve its angle; crossfades remain independent. Keep connected-button shapes valid during rapid toggles rather than using a spring morph that can produce negative corner sizes.

Desktop lyrics-drawer gradients and liquid backgrounds follow actual playback, retaining their animation phase while paused. Each desktop window independently suspends artwork video, background and wave clocks, and progress interpolation when hidden or minimized, including Hyprland workspace hiding. Showing a window resumes its retained cover decoder and refreshes progress from the current playback sample; keyboard focus does not determine visibility.

Shared player canvas backdrops loop independently of audio playback, including when the player opens with audio paused. They still follow the uncovered player activity state: expanding the queue pauses all retained and fading cover layers, and collapsing it resumes them even while audio is paused. Hidden or covered players retain the cover frame and presentation state. Apple Music covers inside the artwork square continue to follow audio playback.

## Library resizing

Library reorder handles have no background. Their white icons use difference blending against the card or row behind them on desktop and Android 10 or newer. Compose does not support this blend mode on Android 7–9, where the icon draws white without inversion. The button size, drag gesture, focus highlight, accessibility label and move menu remain unchanged. Check grid artwork and list rows with light and dark content on Android and desktop, including keyboard focus and the move menu.

Library cards follow the grid constraints directly while side panels animate. The grid retains item placement animations for sorting and column changes. Avoid adding per-card bounds springs or a library-local lookahead scope: an animated drawer changes their target bounds every frame. Verify queue, lyrics and device panels with a dense library grid, rapid toggles, window resizing, sorting and list/grid switching.

## Playback progress

Playback samples retain their original precision for lyrics, crossfade timing, reporting, casting and video. The shared mobile player's slider and Android mini-player filter display progress to the nearest physical pixel before writing Compose state. Slider resolution follows its measured width; the modern mini-player uses its ring circumference and the vintage mini-player uses its bar width. Elapsed labels and accessibility descriptions use whole seconds from the original position, independently of the rounded track. Dragging and seek commands retain their original precision.

The shared slider supplies progress through its value provider so position samples do not recompose the surrounding player. Mini-player indicators read progress during drawing and have their own graphics layers. Hidden mini-players stop collecting display progress; reopening or changing display resolution seeds from the current sample. The expanded player's position collection still resumes during sheet expansion, while decorative animation waits for the sheet to settle.

Backend `PlaybackDisplayStateTest` checks pixel error, invalid inputs, seek and resize samples, and the reduction in distinct display values for a five-minute track. This is not a frame-time benchmark: repeat device CPU and `gfxinfo` measurements for the expanded player and both mini-player styles, including pause, seek, rotation, lyrics, video and casting. Animated slider styles, artwork, lyrics and video continue to animate as configured.

## Lyrics viewports

Shared mobile and desktop inline captions adapt their bounds to the measured length of the displayed text, including translations and romanization. When displayed over fullscreen artwork or desktop player backdrops, captions have an adaptive translucent rounded black backing (30% opacity across all platforms).

Inactive lyrics and unsung words use 35% text opacity (reduced to 20% when plus-lighter blending is enabled on liquid backgrounds to prevent over-brightening) in the lyrics view, while player captions use 35%; active line text remains opaque and active translations use 70%. Check readability against light artwork and light-theme surfaces as well as dark backgrounds.

Line-only lyrics use playback-rate-adjusted deadlines for line changes, scroll leads, overlaps and trailing holds. Only one vocal line is highlighted and centered at a time: when lines overlap in the source timing, the earlier line ends as soon as the next one starts, and it does not return once that line finishes. The final line stays highlighted until 800 ms after its own end. Deactivated lines release their alpha and word colors over 250 ms, while activation keeps its staggered timing. Playback samples re-arm those deadlines after seeks; rate, offset and track changes restart the schedule. Sparse clock updates must not be treated as seeks by the sync engine. Captions use the same deadline clock with their own line-end and visibility boundaries. Word animations retain a smooth position timer that does not itself request display frames; only changing visual consumers invalidate drawing. Line-timed background words and disabled romanization do not enable the word clock. Visible gap indicators interpolate only for the duration of the gap, read progress only while drawn, and stop their decorative wave while paused. Upcoming inactive lines do not read the live clock; outgoing Apple-style wipes and emphasis retain their animation tails.

Lyrics visibility is separate from playback state: hidden surfaces stop interpolating and scheduling deadlines, mirror raw position samples, and reseed from the current sample when shown again. Desktop window visibility also cancels line and caption deadline scheduling while hidden or minimized. Paused, visible lyrics still observe samples to acknowledge seeks. `LyricsRenderClockTest` covers frame-independent ticks and word-clock eligibility. `LyricsDeadlinePositionTest` and `LyricsDeadlineSyncTest` cover deadline timing, cancellation, offsets, rates, seeks, overlaps and gap/hold behavior. Device energy and animation quality still require manual verification.

Timed romanization maps the main-text wipe over visible syllable characters, excluding surrounding whitespace. Romanized glyph widths and trailing spaces have separate wipe intervals in Apple, Expressive and Simple styles; cumulative romanized advances keep screen-position gaps from shifting the highlight. `RomanizedWipeGeometryTest` covers these calculations without rendering a UI. Manually verify spaced syllables, wrapped lines and RTL source lyrics on each platform.

Lyrics edge fades are capped at one quarter of the available height so they cannot overlap the active-line anchor in compact players or while the offset editor is open. Plain lyrics use the same bounded fade lengths for their scroll padding.

Verify these layouts on a device or emulator, including scrolling, return to the current line, pause/seek, fullscreen and opening the offset editor. Build checks do not establish text legibility.

## Animated covers

Android and desktop resolve covers on the device, without Lyprio canvas searches. `DirectCanvasProvider` uses only the device's saved Spotify import session. `AnimatedArtworkService` searches Apple's public catalog without an Apple account. Requests and responses are bounded, media URLs must use trusted HTTPS hosts, and content locale follows user settings or the system. Static artwork remains available on API or video failure.

Android animated-cover and artist-video players target at most 8 MiB of compressed video buffering, with no back buffer. They retain the 30-second time ceiling and can start when the byte target is reached, even before the normal startup duration. This replaces Media3's 125 MiB remote-video target and 18.75 MiB local-video target; the time minimum no longer overrides the byte target for cached covers. The limit covers the sample allocator, not decoder surfaces, HTTP buffers or image caches. At 8 Mbit/s it holds about eight seconds, so high-bitrate covers may refill more often. Verify remote and cached covers, seeks, loops and rapid track changes on a 256 MiB Android heap. `ArtworkVideoLoadControlTest` checks loading and startup at the byte target.

Android and iOS offer an opt-in **Disable animated artwork on mobile data** switch in Artwork settings. It stops Canvas and animated-cover lookups, preloading and playback on cellular connections, including cached animations and Android artist videos. Static artwork and explicitly selected music-video playback remain available. Switching back to Wi-Fi or turning off the restriction restores animations without changing their source or quality settings. Android reports cellular transport from the default network's capabilities; iOS uses the active Network framework path's cellular interface flag.

`AnimatedArtworkService` loads its cover and artist URL caches in one background job. Fetches and cache clearing wait for that job, so initialization cannot restore entries after a clear; generation checks continue to reject stale fetch results and saves.

Android's Canvas style can also play matching YouTube clips or full music videos. Follow the configured source order and try the next source on failure. Resolving a song/video counterpart must not replace the current item's thumbnail until playback actually switches to that item.
Android fullscreen Canvas backdrops sample the existing video texture at most twice per second, with its longest side capped at 64 pixels. The shared backdrop uses these frames instead of album artwork, including with blurred, gradient and liquid backgrounds. Source changes, playback failures and surface teardown clear the sample; static artwork remains the fallback until a new frame arrives. Sampling runs only on texture updates with a backdrop consumer, so paused or hidden decoders do not need a sampling timer.
Short YouTube clips use the resolved video stream's duration, and Android bounds prepared clips to the extracted video track duration before seeking.
Android short clips start from the source stream while a continuous loop file is prepared, including when persistent Canvas caching is disabled. A source-stream error or stall stops streaming while preparation continues; a successful loop can still take over. Report failure only after preparation and available playback recovery fail. The same player switches to the completed file and retains a source that has not failed as recovery; startup streaming never writes full-video bytes under the compact loop cache key. Keep static artwork visible until the first video frame and remove uncached files when playback releases. Music-video surfaces also retain artwork until their own first-frame callback; knowing the video dimensions does not mean a frame has rendered.
Only queue preloading waits for persistent clip preparation. An uncached foreground Canvas returns its stream immediately, using a separate cache identity from the prepared loop.
Canvas preloading starts the next and previous queue entries together after foreground artwork requests finish. Each neighbor publishes independently; hiding the player or changing the queue cancels both jobs, and completed entries retain the existing three-song cache limit.

Desktop loops by seeking the existing FFmpeg decoder and reopens it only if seeking fails. Finite HTTP MP4/WebM covers and supported finite HLS playlists use the persistent [animated artwork cache](audio-cache.md#animated-artwork). Unsupported playlists keep URL playback. Invalidate callbacks before releasing native resources on IO, and wait for decoder and bitmap cleanup before another load. FFmpeg scaler buffers need 32-byte-aligned row strides for chroma, luma and BGRA, including tiny portrait frames, to prevent native-memory overwrites.

Pause covered or hidden animations without unnecessarily recreating their decoders. Desktop `AnimatedCover.active` follows playback and visibility. The mobile player delays mounting until its sheet settles, retains presented covers through gestures, and releases the decoder for lyrics. Returning from lyrics should preserve the selected source's compact artwork layout. Pausing the YouTube Canvas clock must not reset its clip index.

Desktop player canvases crop portrait frames to fill the artwork slot. Show static artwork until the first frame arrives, and restore it if video playback ends.

Android UI theme and gradient extraction and upcoming queue thumbnail warming run only while an activity is visible and the screen is interactive. Hiding cancels in-flight work; returning analyzes the current cover and warms thumbnails from the current queue position, without replaying hidden track changes. Media-session, notification and widget artwork retain their independent lifetimes.

## Auto theme and pure black

Appearance settings show a **Pure black** switch when theme mode is **Auto**. It defaults to off and applies black surfaces only while the system uses dark mode on Android, desktop and iOS. Light, Dark and Pure Black modes retain their explicit behavior. The Auto preference is saved independently and included in settings backups.

Android passes its current Compose dark-theme state to the shared pure-black helper; desktop and iOS use their synchronized system-theme state. Check a light-to-dark-to-light system transition with the switch both enabled and disabled, including the app background and navigation surfaces.

## Android system colors

`androidApp/.../ui/theme/SystemDynamicColorScheme.kt` handles Material You. Android 12 and 13 use Compose dynamic colors. Android 14+ normally reads resolved platform roles and system accessibility contrast.

Non-Tonal Spot wallpaper styles use the complete Material Color Utilities `SPEC_2025` scheme generated from the wallpaper seed. Artwork and custom-seed themes use the same shared `themeColorScheme` generator on Android, desktop and iOS. Keep each style's accent and neutral roles together; do not cap neutral chroma or replace generated surfaces with another scheme's roles. Android's default Tonal Spot wallpaper path retains the native system scheme.

Samsung roles can disagree with the selected wallpaper palette. On Samsung Android 14+, pass all five `system_accent{1,2,3}_500` and `system_neutral{1,2}_500` colors to MaterialKolor with `SPEC_2025` and `UiModeManager.contrast`. Regenerating from only the primary seed discards the other palettes. Do not assume a later One UI version fixes the platform roles.

When song artwork colors are off, a saved custom theme color takes precedence over the system palette. Without a custom color, Material You uses the system palette.

Refresh wallpaper colors on configuration changes and contrast through a lifecycle-scoped listener. Custom-seed and artwork themes also follow accessibility contrast. Apply pure-black surfaces after scheme generation.

## Palette motion and haptics

Android and the shared desktop/iOS theme use `animateColorScheme` at the theme root. One progress animation interpolates every `ColorScheme` role with the root's default effects spec. A new palette retargets from the displayed colors. Compose's disabled duration scale and iOS Reduce Motion apply the target scheme immediately.

`MetrolistHaptics` gates semantic events through Appearance's existing **Haptic feedback** preference, which defaults to on. Android uses compatible platform feedback constants and respects the system touch-feedback setting. iOS uses UIKit impact, selection and notification generators. Desktop does nothing. The root provider routes Compose controls and gesture-library feedback through the same policy. Reorder handles report drag start and position changes; settings and tempo/pitch sliders report discrete detents rather than every pointer update.

Check rapid artwork changes, light/dark and pure-black switches, wallpaper changes, and disabled animations. On Android and iOS, check switches, long-press menus, Library and lyrics-provider reordering, queue and playlist handles, the Speed Dial dice, and slider detents with haptics on and off. Android's system touch-feedback setting must also suppress feedback. These interactions need device verification.

## Lyrics source selection

Explicit lyrics-source selections and local edits retain their text and provider across video/audio mode changes and cached reloads. Video timing adapts a selected synced audio-track source without replacing it; selected native-video lyrics keep their original video timeline, and plain lyrics remain untimed. Automatic selection still prefers video-specific lyrics, and explicit refetch retains the existing automatic lookup behavior. Keep the persisted raw source on its original timeline, separate from display retiming and per-video offsets. Native video songs use their own offset even when the video viewer is closed, so offset edits and reloads address the same timeline.

Database version 57 adds `lyrics.isUserSelected` without rebuilding or clearing tables. Existing local edits are marked selected; older provider caches have no recoverable selection provenance, so users must select those sources again to pin them. Verify preserved-data upgrades, source selection in video mode, close/reopen, track changes, app restart, offsets and automatic fallback. Backend coverage lives in `LyricsPersistenceTest`, `DesktopDatabaseMigrationTest`, `PlayerLyricsRetryTest` and `MusicVideoLyricsRetimerTest`.

## Verification

```bash
./gradlew :shared:desktopTest --tests 'com.metrolist.shared.ui.components.ArtworkTextureTest' --tests 'com.metrolist.shared.ui.player.CanvasLayersTest'
./gradlew :androidApp:testDebugUnitTest --tests com.metrolist.android.ui.theme.SystemDynamicColorSchemeTest
```

`VisibleWorkTest` and `PlayerArtworkTest` cover cancellation and current-only resumption of palettes and queue thumbnails. Also verify screen-off/background playback and return on Android, and pause, minimize, tray restore and Hyprland workspace changes with both desktop windows open.

These are backend checks, not native rendering tests. On devices, compare square and portrait covers, fallback Android APIs, crossfades, pause/resume, covered players, lyrics transitions and caption controls. Check entering and leaving fullscreen lyrics with the hide-status-bar setting both on and off; the controls and collapsed queue area should move together without a mid-transition jump. Test Samsung light/dark palettes and accessibility contrast separately. Keep the expanded desktop background under the caption area while applying insets to controls. Compare CPU/GPU energy as well as frame time when changing shaders.
