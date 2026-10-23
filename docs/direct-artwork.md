# Direct animated artwork

Android and desktop resolve animated artwork on the device; playback sends no canvas search to Lyprio. Spotify canvas uses the saved Spotify import session through `DirectCanvasProvider`. Apple Music motion covers use `AnimatedArtworkService`, which searches Apple's public catalog and selects a video variant using the animated-cover quality setting. Apple does not require an Apple account. Artwork URLs and video files have separate caches.

Resolving a song/video counterpart preserves the playing item's static thumbnail. Switching playback to the counterpart uses that item's artwork. Metadata hydration and artwork edits for the playing item also update the displayed cover; an initially missing thumbnail is not retained for the rest of the track.

Android's Canvas player style can also show short clips or the full video of a matching YouTube music video. Its source-order setting controls whether YouTube video, Spotify canvas, or Apple Music is tried first; the default begins with YouTube. Other Android thumbnail styles use Apple Music motion covers, and desktop overlays Spotify or Apple artwork on the player. If a video fails, Android tries the next available source or returns to static artwork.

Spotify is attempted only with the device's own saved import login cookie; it never borrows a server cookie or proxies through Lyprio. Apple obtains a short-lived token from its public web player. These external APIs can change or become unavailable; animated covers remain optional and static artwork stays available. Requests and responses are bounded, and media URLs must come from trusted HTTPS hosts. Content country and language follow the user's content settings or system locale.

Desktop looping video rewinds the existing FFmpeg decoder, reopening only if seeking fails. Finite HTTP MP4/WebM covers are cached in a temporary file for that player, capped at 32 MiB and a 15-second download; oversized or failed downloads fall back to FFmpeg URL playback. The temporary file is deleted on teardown. HLS playlists remain on FFmpeg URL playback and are not cached by this path. Desktop close invalidates frame callbacks immediately and performs native release on IO; a subsequent load waits for decoder and bitmap cleanup.

Desktop video bitmaps use 32-byte-aligned row strides for FFmpeg's SIMD scaler. This applies to the smaller chroma planes as well as luma and BGRA; tightly packed tiny portrait frames can otherwise overwrite native memory during scaling.

The shared YouTube Canvas clock observes playback intent as a `StateFlow<Boolean>`. Pausing suspends position sampling without resetting the clip index; resuming keeps the current clip and restores the existing 100 ms SABR clock updates.

## Decorative surface activity

Desktop `AnimatedCover` accepts `active: Boolean = true`. Player callers combine playback with settled fullscreen-overlay coverage; artist headers use destination visibility. Activity changes pause/resume the existing decoder. Video target sizes settle for 320 ms before publishing to the backend, while the renderer scales existing frames through drawer/artwork transitions. The shared player keeps Canvas surfaces mounted but pauses them while its opaque expanded queue covers the visual stack.

The shared mobile player mounts new animated covers after the player sheet settles. Once a cover has presented a frame, it stays mounted through sheet gestures while its playback pauses. Opening lyrics releases the cover decoder but retains the compact Canvas artwork layout for that selected source, so returning to Canvas does not briefly expand the album cover. Presentation history is keyed to the song and source URL and ignored after a failure. Lyrics use compact artwork with immersive mode enabled as well.

Run the backend presentation-state regressions with `:shared:desktopTest --tests 'com.metrolist.shared.ui.player.CanvasLayersTest'`. Visual validation still needs an Android device: lyrics with immersive mode on/off, lyrics-to-Canvas transitions, and collapsing or cancelling a collapse with Spotify/YouTube Canvas and Apple Music covers.
