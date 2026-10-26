# Rendering reference

Use this page when changing artwork, animated covers or system themes. Shared components live under `shared/src/commonMain/kotlin/com/metrolist/shared/ui/`; desktop player and window controls also have implementations in `desktopApp`.

## Static artwork and backgrounds

Android and iOS share `ArtworkSizingInterceptor`. It chooses source-image resolution from the requested display size so a small thumbnail does not limit fullscreen artwork. Both use Coil's `Scale.FILL` for cropped images. Keep library artwork and container corner radii consistent through `ThumbnailCornerRadius`.

`ArtworkBackgroundShader.kt` supplies AGSL/SkSL for liquid, blurred and mirrored artwork and artist headers. Android uses `RuntimeShader` from API 33; desktop and iOS use Skia `RuntimeEffect`. On compilation or drawing failure, disable the renderer for that composition and use the CPU compositor or native blur fallback. On Android 9–11, player artwork backgrounds preblur a reduced-resolution texture off the UI thread because render-effect blur is unavailable.

Renderers cache bounded, reduced-resolution, preblurred textures. Rotation must reuse them rather than blur or read pixels back on every frame. Preserve aspect ratio, edge treatment and separate shader sample temporaries. Keep artist video scrims outside the static artwork shader so video appearance does not change.

Liquid rotation follows playback and visibility. Pause must preserve its angle; crossfades remain independent. Keep connected-button shapes valid during rapid toggles rather than using a spring morph that can produce negative corner sizes.

## Animated covers

Android and desktop resolve covers on the device, without Lyprio canvas searches. `DirectCanvasProvider` uses only the device's saved Spotify import session. `AnimatedArtworkService` searches Apple's public catalog without an Apple account. Requests and responses are bounded, media URLs must use trusted HTTPS hosts, and content locale follows user settings or the system. Static artwork remains available on API or video failure.

Android's Canvas style can also play matching YouTube clips or full music videos. Follow the configured source order and try the next source on failure. Resolving a song/video counterpart must not replace the current item's thumbnail until playback actually switches to that item.
Short YouTube clips use the resolved video stream's duration, and Android bounds prepared clips to the extracted video track duration before seeking.
Android short clips play from a prepared continuous file, including when persistent Canvas caching is disabled. Keep static artwork visible until the first video frame and remove uncached files when playback releases.

Desktop loops by seeking the existing FFmpeg decoder and reopens it only if seeking fails. Finite HTTP MP4/WebM covers use bounded temporary-file caching; HLS remains URL playback. Invalidate callbacks before releasing native resources on IO, and wait for decoder and bitmap cleanup before another load. FFmpeg scaler buffers need 32-byte-aligned row strides for chroma, luma and BGRA, including tiny portrait frames, to prevent native-memory overwrites.

Pause covered or hidden animations without unnecessarily recreating their decoders. Desktop `AnimatedCover.active` follows playback and visibility. The mobile player delays mounting until its sheet settles, retains presented covers through gestures, and releases the decoder for lyrics. Returning from lyrics should preserve the selected source's compact artwork layout. Pausing the YouTube Canvas clock must not reset its clip index.

Desktop player canvases crop portrait frames to fill the artwork slot. Show static artwork until the first frame arrives, and restore it if video playback ends.

## Android system colors

`androidApp/.../ui/theme/SystemDynamicColorScheme.kt` handles Material You. Android 12 and 13 use Compose dynamic colors. Android 14+ normally reads resolved platform roles and system accessibility contrast.

Samsung roles can disagree with the selected wallpaper palette. On Samsung Android 14+, pass all five `system_accent{1,2,3}_500` and `system_neutral{1,2}_500` colors to MaterialKolor with `SPEC_2025` and `UiModeManager.contrast`. Regenerating from only the primary seed discards the other palettes. Do not assume a later One UI version fixes the platform roles.

Refresh wallpaper colors on configuration changes and contrast through a lifecycle-scoped listener. Custom-seed and artwork themes also follow accessibility contrast. Apply pure-black surfaces after scheme generation.

## Verification

```bash
./gradlew :shared:desktopTest --tests 'com.metrolist.shared.ui.components.ArtworkTextureTest' --tests 'com.metrolist.shared.ui.player.CanvasLayersTest'
./gradlew :androidApp:testDebugUnitTest --tests com.metrolist.android.ui.theme.SystemDynamicColorSchemeTest
```

These are backend checks, not native rendering tests. On devices, compare square and portrait covers, fallback Android APIs, crossfades, pause/resume, covered players, lyrics transitions and caption controls. Check entering and leaving fullscreen lyrics with the hide-status-bar setting both on and off; the controls and collapsed queue area should move together without a mid-transition jump. Test Samsung light/dark palettes and accessibility contrast separately. Keep the expanded desktop background under the caption area while applying insets to controls. Compare CPU/GPU energy as well as frame time when changing shaders.
