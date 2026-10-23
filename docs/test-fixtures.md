# Test media fixtures

All checked-in test media is synthesized with FFmpeg. None of it is downloaded footage, music or artwork, so there is no content license to carry forward. FFmpeg and its encoders keep their own licenses, and their executables are not distributed. Tests depend on media properties, not file hashes, so exact bytes may differ between encoder versions.

## Desktop audio decode (`shared/src/desktopTest/resources/ffmpeg/`)

Two-second 440 Hz stereo tones covering the containers and codecs behind itag 251 (WebM/Opus), itag 140 (M4A/AAC) and the HLS URL fallback (AAC in MPEG-TS). Tests call the production `AudioDecoder` and `FFmpegFrameGrabber`, including S16 PCM conversion, without an audio device, network or system FFmpeg.

- Missing native libraries **fail** these tests rather than skipping them.
- AAC gets a 60 ms allowance for priming and padding.
- PCM hashes are reported, so native dependency upgrades can be compared before and after.
- The tones are dedicated to the public domain (CC0-1.0).

Regenerate with FFmpeg n9.0.2, from the repository root:

```sh
cd shared/src/desktopTest/resources/ffmpeg
ffmpeg -f lavfi -i 'sine=frequency=440:sample_rate=48000:duration=2' -ac 2 -c:a libopus -b:a 128k opus-251.webm
ffmpeg -f lavfi -i 'sine=frequency=440:sample_rate=44100:duration=2' -ac 2 -c:a aac -b:a 128k -movflags +faststart aac-140.m4a
ffmpeg -i aac-140.m4a -c:a copy -f hls -hls_time 1 -hls_playlist_type vod -hls_segment_filename 'hls-%d.ts' hls.m3u8
```

The desktop `ffmpeg/canvas-source.mp4` fixture is a copy of the synthesized Android canvas clip below. `VideoGrabberTest` uses its muxed audio/video tracks to verify that audio-only decoding never opens a video codec. Regenerate the Android MP4 with the command below and copy it to `shared/src/desktopTest/resources/ffmpeg/canvas-source.mp4`.

## Android canvas clips (`androidApp/src/androidTest/assets/`)

`canvas-source.mp4` (H.264/AAC) and `canvas-source.webm` (VP9/Opus) each hold 32 seconds of 64x48 video at 10 fps, with a keyframe every second and an audio track. Together they are about 135 KiB. They are packaged only in the instrumentation test APK, never in the app.

`CanvasClipsTest` extracts four nonsequential three-second clips. It checks that timestamps are continuous and audio is excluded, then reads the cached result after reopening the cache with no network source.

Regenerate with FFmpeg n9.0.2 built with libx264, libvpx-vp9 and libopus, from the repository root:

```sh
ffmpeg -hide_banner -loglevel error -y \
  -f lavfi -i 'testsrc2=size=64x48:rate=10:duration=32' \
  -f lavfi -i 'sine=frequency=440:sample_rate=8000:duration=32' \
  -c:v libx264 -profile:v baseline -pix_fmt yuv420p -crf 35 \
  -g 10 -keyint_min 10 -sc_threshold 0 -c:a aac -b:a 8k -map_metadata -1 \
  androidApp/src/androidTest/assets/canvas-source.mp4

ffmpeg -hide_banner -loglevel error -y \
  -f lavfi -i 'testsrc2=size=64x48:rate=10:duration=32' \
  -f lavfi -i 'sine=frequency=440:sample_rate=8000:duration=32' \
  -c:v libvpx-vp9 -b:v 0 -crf 45 -g 10 -c:a libopus -b:a 6k -map_metadata -1 \
  androidApp/src/androidTest/assets/canvas-source.webm
```

## Prism backup import (`shared/src/desktopTest/resources/backup/prism.sql`)

This is an authored, synthetic SQLite fixture with invented songs and listening events,
not a user's backup. `PrismBackupImportTest` creates the database from the SQL at test
runtime and wraps it with synthetic JSON/XML entries in a ZIP. No binary fixture or
external generator is needed; edit the SQL and inline companion records to regenerate it.

The format was researched from [Yigder/Prism at 498965a9a3031ac3864051a334a0025334ba6a29](https://github.com/Yigder/Prism/tree/498965a9a3031ac3864051a334a0025334ba6a29)
(GPL-3.0-or-later): `data/Backup.kt`, `data/db/Database.kt`, the exported Room v8 schema,
`data/PrismLibrary.kt`, `data/OfflineLibrary.kt`, `data/ArtistPrefs.kt`, and
`data/model/Models.kt` under `app/src/main/java/com/prism/music/`. The importer was
implemented independently; no Prism implementation code was copied or executed.

Prism ZIP backups contain `databases/prism.db` and optional SQLite sidecars. The
foreign importer also reads these exact companion paths after detecting Prism's schema:

- `files/library/prism.json`: local playlists with track order, descriptions and
  timestamps, plus locally saved albums.
- `files/offline/library.json`: the last synced artist, album and playlist bookmarks.
- `files/offline/pages/<id>.json`: cached membership of playlists listed in that
  library snapshot, preserving track order and editability.
- `shared_prefs/artist_prefs.xml`: starred artists, from the `favorites` JSON string.

Song metadata, credited artists, likes and their dates, and `play_events` timestamps
and listening durations map into the existing foreign-library merge. Listening totals
are summed from events, including events excluded only from Prism's taste profile.
The `lastPlayed` track-start marker does not supply a listening duration and is not
turned into a fabricated completed play. Raw database imports cannot recover the
companion collections. Existing Metrolist metadata is retained, and repeat imports
reuse the existing playlist and history deduplication behavior.

Settings and credentials, local media, downloads, live stations, mixes, podcast-show
bookmarks, browsing-only caches, lyrics/romanization caches, recognition records,
artwork files, and Prism-specific recommendation data are not restored. Video, upload,
explicit and episode flags are retained where the source records provide them. Saved
remote playlists without a cached page are imported as bookmarks with no local tracks.
No network requests are made to fill missing data. Archive extraction remains bounded
by the existing size limits, with up to 4,096 entries to allow Prism's many companion
files; unusually large backups should be exported without downloads. Malformed
recognized companion data fails before any library merge, and external XML entities are rejected.

## Uploaded-song response shapes

`shared/src/commonTest/kotlin/com/metrolist/shared/api/UploadedSongsTest.kt` contains
synthetic JSON with invented titles, IDs and cookies, not captured account responses.
It combines the existing `HomePageParsingTest` shelf/tab/continuation shapes with the
upload renderer paths already handled by `YouTubeResponseParser`. The second direct
continuation shape is declared in the pinned InnerTubeX v0.11.2 `BrowseResponse` model.
The private-upload video type is also used by Prism's `data/innertube/Parser.kt` and
its #101 playback fix, reviewed as source only. The fixture checks queue-menu,
playlist-item, watch and overlay IDs, upload metadata, both shelf continuations,
authenticated library inclusion, HTTP errors, session changes and queue serialization.
It does not establish the response currently returned for a particular Google account.
`DefaultStreamResolverTest` checks upload identity and hints across video-mode requests
and a rejected-client retry without accessing YouTube.
