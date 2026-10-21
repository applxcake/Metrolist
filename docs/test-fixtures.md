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
