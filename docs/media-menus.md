# Media menus

Menu action definitions belong in `shared/src/commonMain/kotlin/com/metrolist/shared/ui/menu/`. Platform hosts supply playback, navigation, download, sharing and dialog callbacks. A missing callback hides an unavailable action. Keep those capability checks when adding a caller.

`MediaMenuModel.kt` defines song, album, artist, playlist and podcast menus. `SongMenuActions.kt` supplies the common radio, playlist, share, dislike, block, album navigation, host suggestion and audio-control actions for item and player menus. Radio is omitted for guests; download actions retain their disabled progress state. Primary actions retain radio, playlist, share order. The playlist callback owns dismissal because some pickers keep their parent menu alive. Share and alternate-share invoke their handler before dismissing.

Android queue actions and group order live in `QueueMediaMenuModel.kt`. `QueueMenuSheetContent.kt` owns the header, like button, primary buttons and scrolling layout. The Android wrapper supplies its existing card renderer and sheet container, preserving card shapes, colors, haptics and TV focus behavior. iOS queue menus retain the song model and shared sheet renderer; desktop queue rows retain the song context menu.

`MediaMenuPlaybackActions.kt` handles play, shuffle, play next and queue append for album, artist, playlist and podcast menus on desktop and in the shared mobile app used by iOS. Hosts retain their loaders, scopes and error reporting. Ordered playback and queue insertion preserve duplicate occurrences. Artist playback uses songs-only mode. The mobile host clears shuffle before ordered artist playback; desktop retains its controller's existing shuffle behavior. Mobile collection loading now propagates cancellation for shuffle and queue insertion as well as play. Load failures still leave playback untouched; playback-handler exceptions propagate from mobile and retain desktop's existing snackbar handling.

## Preserved platform differences

| Surface | Difference and reason |
| --- | --- |
| Item menus | Android chooses a sheet or cursor menu from the input source. Desktop uses cursor menus. iOS uses sheets. All use shared item models and renderers. |
| Android player | Keeps volume, video resolution, system equalizer, notification permission, downloads and Toast integration. Its primary row includes radio and its navigation group includes song details. |
| Desktop player | Keeps window queue, lyrics and fullscreen controls, Shift-sharing, sleep-timer cancellation and desktop download integration. Its primary row has playlist and share actions. Details remain in the audio/settings group. |
| iOS player | Uses the shared mobile song model, including the like header and radio action. Equalizer, playback speed, details, sleep timer and room navigation remain trailing actions. Its speed action keeps the existing Playback speed label. |
| Queue menus | Android keeps its queue-first ordering, duration header, download-only action and room navigation. iOS retains song-menu ordering and download removal. Desktop retains occurrence removal callbacks supplied by the queue host. |
| Collection loading | Android's Media3 launchers also manage queue titles and album/playlist loading. Desktop resolves auto collections and stored membership; mobile uses its existing database and remote loaders. These remain host adapters. |
| Episode and library-only menus | Desktop has saved-episode and compact library management actions with no matching mobile menu. Their existing model composition stays in the desktop host. |
| Native actions | Download permissions, storage deletion/confirmation, native sharing, clipboard modifiers, file export and system equalizer launch remain platform callbacks. |

The Swift iOS host does not define separate media context menus. It mounts `MobileApp`, whose item and player menus already live in common code. TV queue controls also remain in common code with their remote-control interaction model. Lyrics editors, artwork-card overflow entry points and account menus are separate from this consolidation.

Desktop menu hosts capture presses with the shared `contextMenuAnchor` modifier, which converts local pointer positions to window coordinates before child click handlers run. Every menu state opened by a host must use that capture, including separate header and item states. Artist shelves share one item state for songs, videos, albums, playlists, related artists, podcasts and episodes.

About Artist photos are display-only carousel items. They do not open a viewer or expose share, download or photo-details menus on Android, desktop or iOS.

## Collection headers

Playlist and album headers reuse the connected Expressive playback group. Play uses the playlist-play icon without text. Shuffle shows its label when it fits and keeps an accessible icon button at narrower widths. Playlist and album headers place playback on the left and a connected Like, Edit and More button group on the right. The Like button retains its checked state. Search sits at the right end of the sort row above the tracks. Android also retains its top-bar menus for access while scrolled.

Desktop playlists keep download, download progress and removal in the existing More menu, without a separate Download row. Local collections use the same header menu entry point, and desktop albums open their existing album menu from More. Desktop playlist and album pages reuse the artist page's Back button at the panel's top-left, with 8 dp start and top padding, outside the centered content. Collection headers, sort controls and track lists use the artist section margins: 16 dp in single-column layouts and 24 dp at the outer edges of the wide layout. The left pane has equal artwork margins, with metadata and actions aligned to the artwork. Narrow headers align the artwork, playback group and sort row on the left, and the trailing action group and search button on the right. Android retains its top-bar Back button; the shared iOS screens use the header Back button. Playlist background loading overlays the top center of the content without moving the header or tracks, including local collections, matching Android's collection loading; mobile pagination and pull-to-refresh indicators retain their existing placement.

## Verification

`MediaMenuPlaybackActionsTest` covers ordered album/playlist playback, artist shuffle behavior, shuffled duplicate occurrences, queue insertion, empty loads, failures and cancellation. It exercises handlers without a UI harness.

Build Android and desktop and run shared and Android backend tests using the repository's required build launcher. Compile and exercise iOS on macOS. Manually compare song, album, artist, playlist, queue and player menus with and without a playing track; check guest mode, missing album/artist IDs, like/dislike, download progress, alternate sharing and playlist picker dismissal. Check Android touch, mouse and TV focus, desktop cursor placement and Shift-sharing, and iOS sheet navigation.

For desktop placement, open artist header overflow buttons, song and video row menus, and artwork-card right-click menus, including the latest-release card. Repeat after scrolling, with the navigation sidebar visible, and at different display scales. Check search results and playlist and podcast headers too; menus should start at the clicked position and stay inside the window.

For collection headers, check Liked Music, a remote playlist, an editable playlist and an album at phone, medium and two-pane widths. Compare Back with the artist page at the same window size, including widths above the 1400 dp content cap. Confirm that background loading stays top-centered without shifting the page, Search opens from the sort row, Like and More stay at the right edge, and Play and Shuffle remain connected on the left. Check equal artwork margins in the wide left pane and matching artwork, action and sort-row edges in narrow layouts. Verify Back remains available during initial loading and after a load failure. Repeat with a long Shuffle translation and a larger font, then open and close search, reorder tracks and enter selection mode.
