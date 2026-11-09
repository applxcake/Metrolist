# Media menus

Menu action definitions belong in `shared/src/commonMain/kotlin/com/metrolist/shared/ui/menu/`. Platform hosts supply playback, navigation, download, sharing and dialog callbacks. A missing callback hides an unavailable action. Keep those capability checks when adding a caller.

Android search song menus and shared mobile song menus resolve missing album links when opened. Menu and mobile player lookups keep the existing watch-next lookup and try song metadata if it omits the album. Known albums, local songs, uploads and podcast episodes do not need menu lookups. Failed lookups preserve the original row metadata.

Episodes marked unavailable by YouTube Music keep that status through parsing and song conversion. Their rows remain visible and their menus retain save, removal, editing and sharing actions. Playback, queue insertion and new downloads are disabled; existing downloads can still be removed. Older serialized episodes without an availability field retain their available default.

Shared cursor and sheet headers place the explicit badge after the artist text. When the artist is missing, the badge follows the title. Desktop connected-player overflow actions use the same Expressive menu groups and item shapes as song menus, with a group per overflow action. The action model, checkmarks and dismissal behavior stay with the platform renderer.

`MediaMenuModel.kt` defines song, album, artist, playlist and podcast menus. `SongMenuActions.kt` supplies the common radio, playlist, share, dislike, block, album navigation, host suggestion and audio-control actions for item and player menus. Radio is omitted for guests; download actions retain their disabled progress state. Primary actions retain radio, playlist, share order. The playlist callback owns dismissal because some pickers keep their parent menu alive. Share and alternate-share invoke their handler before dismissing.

Android queue actions and group order live in `QueueMediaMenuModel.kt`. `QueueMenuSheetContent.kt` owns the header, like button, primary buttons and scrolling layout. The Android wrapper supplies its existing card renderer and sheet container, preserving card shapes, colors, haptics and TV focus behavior. iOS queue menus retain the song model and shared sheet renderer; desktop queue rows retain the song context menu.

`MediaMenuPlaybackActions.kt` handles play, shuffle, play next and queue append for album, artist, playlist and podcast menus on desktop and in the shared mobile app used by iOS. Hosts retain their loaders, scopes and error reporting. Ordered playback and queue insertion preserve duplicate occurrences. Artist playback uses songs-only mode. The mobile host clears shuffle before ordered artist playback; desktop retains its controller's existing shuffle behavior. Mobile collection loading now propagates cancellation for shuffle and queue insertion as well as play. Load failures still leave playback untouched; playback-handler exceptions propagate from mobile and retain desktop's existing snackbar handling.

## Preserved platform differences

Android's reusable `SongMenu` host supplies the native Share action when a screen does not override it. Album, playlist and artist song menus use this handler and build the track link through `ShareUrls.song`. Desktop uses the same song menu model with its clipboard handler, including Shift-sharing.

Song, queue and player menus share the confirmed Delete upload action for signed-in users. It reads stored upload metadata for rows built from downloads or incomplete queue metadata and fetches the complete uploads list if the entity ID is missing. Deletion clears library membership while preserving local audio, history and playlist entries; download removal and playlist removal keep their own actions.

| Surface | Difference and reason |
| --- | --- |
| Item menus | Android chooses a sheet or cursor menu from the input source. Desktop uses cursor menus. iOS uses sheets. All use shared item models and renderers. |
| Android player | Keeps volume, video resolution, system equalizer, notification permission, downloads and Toast integration. Its primary row includes radio and its navigation group includes song details. |
| Desktop player | Keeps window queue, lyrics and fullscreen controls, Shift-sharing, sleep-timer cancellation and desktop download integration. Its primary row has radio, playlist and share actions. Radio uses the existing playback controller, which forwards Device Connect commands and protects guest playback; unavailable songs keep it disabled. Edit uses the song-row metadata editor, including its busy and failure states. Details remain in the audio/settings group. |
| iOS player | Uses the shared mobile song model, including the like header and radio action. View artist, View album and Song details precede downloads, dislike and block actions, matching Android. Equalizer, tempo and pitch and room navigation follow. Sleep timer remains in the menu and is also available from the main player and queue, using the same playback session. The tempo and pitch action uses Playback speed when varispeed is enabled. |
| Queue menus | Android keeps its queue-first ordering, duration header, download-only action and room navigation. iOS retains song-menu ordering and download removal. Desktop retains occurrence removal callbacks supplied by the queue host. |
| Collection loading | Android's Media3 launchers also manage queue titles and album/playlist loading. Desktop resolves auto collections and stored membership; mobile uses its existing database and remote loaders. These remain host adapters. |
| Episode and library-only menus | Desktop has saved-episode and compact library management actions with no matching mobile menu. Their existing model composition stays in the desktop host. |
| Native actions | Download permissions, storage deletion/confirmation, native sharing, clipboard modifiers, file export and system equalizer launch remain platform callbacks. |

The Swift iOS host does not define separate media context menus. It mounts `MobileApp`, whose item and player menus already live in common code. TV queue controls also remain in common code with their remote-control interaction model. In TV playlist reorder mode, holding a song row or pressing Menu opens that row's Move actions. Touch long-press dragging and the TV queue's song menu and move mode keep their existing behavior. Lyrics editors, artwork-card overflow entry points and account menus are separate from this consolidation.

Android and iOS song, queue and player menus use the shared player session for dislikes. Adding a dislike to the current song invokes the existing Next command, including its room restrictions and remote playback routing. Removing a dislike or disliking another song does not advance playback. Existing queue occurrences remain in place.

The shared mobile playlist menu offers local hiding for remote and stored playlists. Hiding keeps the playlist on YouTube Music and uses the existing hidden-library restore setting. Built-in collections and history playlists keep their existing menus.

On Android phones and the shared mobile host, opening Equalizer slides the player menu closed before opening `MetroEqSheet`. The equalizer has one modal sheet, scrim and drag handle. Tempo and pitch opens inside that sheet with the shared page transition; Back and Done return to Equalizer. Closing the sheet returns to the player. Android's direct Tempo and pitch menu entry animates its existing page in both directions. Desktop and Android TV retain the equalizer dialog.

Built-in collections use the existing Speed Dial pin action and playlist rows. They include Liked songs, Downloaded, My top 100, Cached, Uploaded, New episodes, Episodes for later, History, and the weekly and monthly history playlists. Shortcut IDs resolve to their Library destinations. Tiles resolve their titles from resources and use collection covers or existing icons, including when a collection is empty or the user is signed out. Account playlist aliases share pin state with the corresponding shortcut. Desktop Home keeps these pins in Speed Dial while continuing to exclude library and local sections elsewhere.

Desktop menu hosts capture presses with the shared `contextMenuAnchor` modifier, which converts local pointer positions to window coordinates before child click handlers run. Every menu state opened by a host must use that capture, including separate header and item states. Artist shelves share one item state for songs, videos, albums, playlists, related artists, podcasts and episodes.

Desktop media menus, video menus, podcast episode menus and the lyrics-panel menu share `CursorDropdownMenu` and stock Material dropdown open and close motion. Hosts retain the selected item while dismissing so Material can finish its exit. Right-click menus start at the cursor and flip at window edges. Button menus use the trigger bounds captured by `navigationPopupSource`, leave an 8 dp gap, and open below or flip above. Tall button menus scroll within the larger space above or below the trigger. The player More menu opens beside its button and uses the window height, with level-3 tonal elevation. It flips sides at window edges and falls back above or below when neither side fits. Android and iOS keep their existing menu presentation.

On Android and desktop, About Artist photos open a full-screen viewer with Share and Download actions and a link to the photo's Last.fm page when available. These actions belong to the viewer. The shared iOS host retains gallery-only behavior.

## Collection headers

Album and playlist pages share a connected playback ButtonGroup below the header metadata at compact, medium and wide widths. Shuffle is on the left and Play all is on the right. Both buttons have an icon and label and split the available row width equally through weights. Long labels ellipsize within their buttons. Android, desktop and the shared mobile host show a Like toggle at the end of album headers, using the same bookmark state, sync and error feedback as the menu. All three also show it for remote, non-editable playlists. Built-in collections and local or editable playlists omit Like. Playback buttons disappear when the displayed song list is empty. Wide headers retain independent scrolling.

Playlist pages show one cover. Built-in collections no longer show a cover carousel for switching collections. Open another collection from Library. Shared mobile playlists use the same sort, direction, reorder and search controls as Android and desktop. Editable mobile playlists use Android's shared Add song content, including duplicate confirmation, inside the mobile sheet host. Item song menus also expose Details for the selected song, even when it is not playing.

Album and playlist pages have no playback FABs. Editable playlists retain the Add song FAB. It collapses its label on forward scrolling and hides near the list end or during search. It uses the host's player and navigation padding and stays inside the desktop content pane.

Back, More and cover editing keep their existing positions. Like and Remove from library also remain in the top-bar menu, and desktop header right-click opens that menu. Search stays at the right end of the sort row, aligned with the artwork and title card.

Download, download progress, removal, editing and other collection actions remain in the existing menus. Collection margins remain 16 dp in single-column layouts and 24 dp at the outer edges of the wide layout. Background loading stays top-centered without shifting the header or tracks.


## Selection toolbar

Song selection uses the shared `SelectionToolbar` and Material 3 `FlexibleBottomAppBar` on Android, desktop and the shared mobile host. The toolbar docks above the player and navigation area. It reserves space below the content and enters and exits with the theme's spatial and effects motion specs. The screen header stays visible.

Play, Play next, Add to playlist, Download and removal appear when the host supplies them. Add to queue, Shuffle and Like stay in overflow. Narrow panes move primary actions into overflow without changing their order. Close and Select all remain beside the selection count, including with no selected songs. Guest playback restrictions, download progress and removal confirmations still use the existing action callbacks. History keeps its deletion-only actions. Queue keeps its occurrence-based selection, play and removal rules, and TV keeps its remote-control menu.

## Verification

`MediaMenuPlaybackActionsTest` covers ordered album/playlist playback, artist shuffle behavior, shuffled duplicate occurrences, queue insertion, empty loads, failures and cancellation. It exercises handlers without a UI harness.

Build Android and desktop and run shared and Android backend tests using the repository's required build launcher. Compile and exercise iOS on macOS. Manually compare song, album, artist, playlist, queue and player menus with and without a playing track; check guest mode, missing album/artist IDs, like/dislike, download progress, alternate sharing and playlist picker dismissal. Check Android touch, mouse and TV focus, desktop cursor placement and Shift-sharing, and iOS sheet navigation.

Check explicit-song headers with short, long and missing artist names, linked artists, large text and RTL. The badge must remain visible after the text. In desktop player overflow, check the grouped rows and active checkmarks for connected devices, Cast, video, mini-player and fullscreen, including narrow windows and fullscreen video.

For desktop placement, open artist header overflow buttons, song and video row menus, and artwork-card right-click menus, including the latest-release card. Repeat after scrolling, with the navigation sidebar visible, and at different display scales. Check search results and playlist and podcast headers too; right-click menus should start at the cursor and stay inside the window. Check song rows, album and playlist cards, the player bar, fullscreen player, queue, video and podcast menus, and the lyrics-panel menu. Button menus must leave the trigger visible, including near the top and bottom edges and in short windows. Check open and close motion, scrolling, outside-click and Escape dismissal, keyboard activation, RTL and reduced motion.

For collection headers, check Liked Music, an empty playlist, a remote playlist, an editable playlist and an album at phone, medium and two-pane widths. Album and playlist playback actions must appear below the header metadata, with Shuffle first and no playback FABs. Confirm that Add song still works with the player and navigation visible. On desktop, open the queue and lyrics panels and check that the buttons remain inside the content pane. Play all and Shuffle must use the current collection and preserve the existing search and sort behavior. Toggle Like in an album or remote playlist header, then open the menu to verify its state. Repeat through the top-bar menu and desktop header right-click menu, and check error feedback on a failed save. Verify Add song on editable playlists, including empty ones, and preserve cover editing. Repeat with a long Shuffle translation, large fonts, RTL, search, reordering and selection mode. Back and More must remain available after scrolling.

For selection, check playlists with duplicate songs, albums, Liked Music, Downloads, Cache, History and Queue on Android and desktop. Enter selection, deselect every row, select all, invoke each available bulk action and close. Check removal cancellation and failures. Resize with the toolbar and overflow open, including a narrow queue pane. The final row must scroll above the dock, and the dock must stay above the mini-player, app navigation and system insets. Repeat with playback dismissed, long translations, large fonts, RTL and system animations disabled. Check TalkBack names, desktop Tab activation, Escape, existing playback shortcuts and keyboard queue reordering. The maintainer verifies devices; shared iOS rendering needs a Mac or device.
