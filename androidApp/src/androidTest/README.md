# Canvas media fixtures

`assets/canvas-source.mp4` and `assets/canvas-source.webm` are synthetic media generated with FFmpeg's `testsrc2` (moving test pattern) and `sine` (440 Hz tone) filters. No downloaded footage, music, artwork, or third-party recordings are used. The commands below establish the provenance of these replacement fixtures; the generation history of the earlier, larger files was not verified.

These are instrumentation-test assets, not application assets: they are packaged only in the test APK, never the release APK. Together they occupy approximately 135 KiB.

Both fixtures contain 32 seconds of 64×48 video at 10 fps, with keyframes every second and an audio track. MP4 exercises H.264/AAC; WebM exercises VP9/Opus. `CanvasClipsTest` extracts four nonsequential three-second clips, verifies continuous timestamps, confirms audio is excluded, and reads the cached result after reopening the cache without a network source.

The media is wholly synthesized; there is no external content license or attribution to carry forward. FFmpeg and its encoders retain their own software licenses; their executables are not distributed with these fixtures.

## Regeneration

Run from the repository root with FFmpeg including libx264 and libvpx-vp9/libopus (generated using FFmpeg n9.0.2). Exact bytes may vary by encoder version; tests depend on the media properties, not file hashes.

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
