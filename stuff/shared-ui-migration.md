# Shared UI migration

## Goal

Keep cross-platform Compose UI and navigation in `shared/commonMain`. Android and desktop modules should only host native lifecycle, windows, services, permissions, WebViews, media engines, file dialogs, installers, and other platform APIs.

A shared UI does not require identical layouts at every size. Common composables should adapt by window width, input mode, and `AdaptiveFormFactor` instead of branching on the operating system.

## Principles

- Migrate complete vertical slices and delete both platform implementations in the same change.
- Use one typed route model and one navigation state on Android and desktop.
- Keep state in shared caller-scoped ViewModels/controllers; platform code supplies the scope and native capabilities.
- Keep `expect`/`actual` at native leaf integrations, never at whole-screen boundaries.
- Resolve user-facing text from the shared Compose resource catalog inside shared UI.
- Prefer narrow capabilities such as sharing, file selection, and update installation over a large platform host interface.
- Do not create a third shared implementation while retaining two platform implementations indefinitely.

## Phase 1: shared navigation and app shell

1. Move the typed Navigation 3 state, navigator, and adaptive navigation scaffold into `shared/commonMain`.
2. Make Android and desktop use `shared.ui.navigation.Screen` and the same back-stack behavior.
3. Replace desktop string page keys and nullable-field history entries with typed routes.
4. Remove the legacy shared `state.NavigationState` after all callers are migrated.
5. Move reusable shell UI below the native Activity/Window boundary into shared code. Keep Android lifecycle/insets and desktop window chrome as hosts.

Reasoning: screens cannot become genuinely shared while every navigation callback must target one of two unrelated routers. Converging navigation first gives later screen migrations one stable destination API and prevents more route-specific global flags.

### Phase 1 status: completed

- `NavigationState`, `Navigator`, route serialization, back/forward behavior, `LocalNavigator`, and the navigation transition now live in `shared/commonMain`.
- Android and desktop both use `Screen`; Android's platform copy of Navigation 3 state was deleted.
- Desktop string page keys, nullable-field history entries, route booleans, and the old shared `state.NavigationState` were deleted.
- Desktop content selection is now derived from the current typed route. Browser-style back/forward and top-level navigation operate on the shared stack.
- The adaptive scaffold remains shared; Android keeps only touch/TV focus and haptic behavior, while desktop keeps native window chrome and its temporary legacy content-state synchronizer.
- A thin `DesktopNavigation` binding remains only because pre-shared desktop state objects still initiate navigation. It holds no route state or history and delegates directly to the shared navigator. Remove it feature-by-feature during Phase 3 as those state objects become caller-scoped shared presentation logic.
- The unused desktop integrations screen and obsolete platform transition were removed instead of being adapted.

This deliberately avoids moving desktop's global state bridge into common code: making a platform legacy singleton globally shared would reduce the platform file count while increasing architectural debt.

## Phase 2: shared media actions and menus

Expose the minimum common playback UI state and actions backed by Android `PlayerConnection` and desktop `PlayerState`. Share song, album, playlist, artist, and podcast menus. Keep permissions, downloads, and OS sharing behind narrow platform callbacks.

Reasoning: media actions are repeated across almost every screen and currently force otherwise-shared content to retain platform wrappers. Sharing the action model and rendering first lets Phase 3 move screens without depending directly on `PlayerConnection` or desktop global state, while keeping native download and sharing behavior at the platform edge.

### Phase 2 status: completed

- `PlaybackController`, `PlaybackUiState`, and `LocalPlaybackController` now live in `shared/commonMain`; Android and desktop provide thin adapters over `PlayerConnection` and `PlayerState` at their app roots.
- Song, album, playlist, artist, and podcast action models are shared. Both bottom-sheet and cursor-menu renderers consume the same groups, labels, icons, selected state, and callbacks.
- Android's media menu file now only chooses the native adaptive sheet/dialog host. Download permission and Android sharing remain narrow callbacks; common menu content, Speed Dial state, and media-item loading moved to shared code.
- Desktop's core media menus now adapt platform state into shared models instead of rebuilding rows. Duplicate queue, playback, library, Speed Dial, download, and navigation action helpers were deleted.
- Desktop album and playlist track overflow buttons now open the shared song menu; the prior no-op TODO callbacks were removed.
- Specialized local-library collection actions remain platform-side until their screens migrate. They compose the same shared menu renderer rather than duplicating its UI.

This deliberately does not move Media3, FFmpeg, download engines, permission requests, clipboard/OS sharing, or platform playback globals into common code. Phase 3 can consume the shared controller and models while deleting those globals feature-by-feature.

## Phase 3: complete shared screens

Migrate one feature at a time, including loading, errors, refresh, menus, dialogs, navigation, and responsive layout:

1. About
2. Album
3. Search
4. Home
5. Library
6. Playlist, auto-playlists, and local playlists
7. Artist
8. Browse and Podcast
9. History and Statistics

Reuse the existing shared Home, Search, Library, Album, and Artist ViewModel cores. Add caller-scoped shared presentation logic only where it is missing.

### Phase 3 sharing status: steps 1–6 completed

- About now has one shared screen; platform hosts provide only URI opening and app metadata.
- Album, Search, Home, and Library use their common responsive content and one shared resource-backed text mapping on Android and desktop.
- Playlist and auto-playlist hosts use the common playlist content, including sorting, reordering, suggestions, selection, empty states, and long-press selection.
- Desktop liked, top, downloaded, cached, and uploaded playlists now use the shared stored-playlist presentation. Desktop retains only local storage/upload loading, the native file picker, and cursor-menu adapters.
- Duplicate desktop local-playlist rows, headers, filters, selection controls, and confirmation dialogs were deleted.

Artist is the next Phase 3 slice.

## Phase 4: shared player UI

Move miniplayer, full player, queue, lyrics, sleep timer, casting controls, and player menus into common UI. Media3, FFmpeg, SABR, video rendering, and playback reporting remain platform backends.

## Phase 5: settings and integrations

Keep the shared settings registry and migrate common rendering for storage, backup/restore, updates, DevTools, integrations, and Listen Together. Inject filesystem, installer, logging, and restart operations. Native WebViews remain platform-specific while their dialog chrome and account picker stay shared.

## Phase 6: cleanup and enforcement

- Delete obsolete platform screen/state implementations after each slice.
- Keep platform-only UI clearly separated and justified by a native dependency.
- Add a small build-time source-boundary check preventing new duplicated cross-platform screens.
- Build Android and desktop after every slice; test moved navigation and presentation logic in shared tests.
