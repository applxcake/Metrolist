# Audio decode fixtures

Generated 2-second, 440 Hz stereo tones, not downloaded YouTube content.
These exercise the containers/codecs used by itag 251 (WebM/Opus), itag 140
(M4A/AAC), and the HLS URL fallback (AAC in MPEG-TS). Tests call the production
`AudioDecoder` and `FFmpegFrameGrabber`, including S16 PCM conversion, without
an audio device, external network, or a system FFmpeg installation.

Generated with FFmpeg n9.0.2; from this directory:

```sh
ffmpeg -f lavfi -i 'sine=frequency=440:sample_rate=48000:duration=2' -ac 2 -c:a libopus -b:a 128k opus-251.webm
ffmpeg -f lavfi -i 'sine=frequency=440:sample_rate=44100:duration=2' -ac 2 -c:a aac -b:a 128k -movflags +faststart aac-140.m4a
ffmpeg -i aac-140.m4a -c:a copy -f hls -hls_time 1 -hls_playlist_type vod -hls_segment_filename 'hls-%d.ts' hls.m3u8
```

The generated tones are dedicated to the public domain (CC0-1.0).
The test allows 60 ms for AAC priming/padding and reports PCM hashes for
before/after native dependency comparisons. Missing native libraries fail
the tests rather than skipping them.

Additional minimal-build coverage uses the same public-domain tone, at 48 kHz:

```sh
ffmpeg -f lavfi -i 'sine=frequency=440:sample_rate=48000:duration=2' -ac 2 -c:a libvorbis vorbis.ogg
ffmpeg -f lavfi -i 'sine=frequency=440:sample_rate=48000:duration=2' -ac 2 -c:a flac flac.flac
ffmpeg -f lavfi -i 'sine=frequency=440:sample_rate=48000:duration=2' -ac 2 -c:a libmp3lame mp3.mp3
ffmpeg -f lavfi -i 'sine=frequency=440:sample_rate=48000:duration=2' -ac 2 -c:a pcm_s16le pcm.wav
ffmpeg -f lavfi -i 'sine=frequency=440:sample_rate=48000:duration=2' -ac 2 -c:a alac -movflags +faststart alac.m4a
```

Five-frame, 64x64, 10 fps test patterns cover software video decoding and
swscale conversion. Generated with the same FFmpeg version:

```sh
ffmpeg -f lavfi -i 'testsrc2=size=64x64:rate=10:duration=0.5' -threads 2 -c:v libx264 h264.mp4
ffmpeg -f lavfi -i 'testsrc2=size=64x64:rate=10:duration=0.5' -threads 2 -c:v libvpx vp8.webm
ffmpeg -f lavfi -i 'testsrc2=size=64x64:rate=10:duration=0.5' -threads 2 -c:v libvpx-vp9 vp9.webm
ffmpeg -f lavfi -i 'testsrc2=size=64x64:rate=10:duration=0.5' -threads 2 -c:v libaom-av1 av1.mp4
ffmpeg -f lavfi -i 'testsrc2=size=64x64:rate=10:duration=0.5' -threads 2 -c:v libx265 hevc.mp4
```

The MPEG-4 fixture at `desktopApp/src/jvmTest/resources/ffmpeg/cover.mp4`
uses the same pattern with `-c:v mpeg4`. The existing animated-cover backend
test now reads this fixture instead of requiring a production MPEG-4 encoder
solely to generate test input. These patterns are also CC0-1.0. The codecs
used to **generate** fixtures are not dependencies of the app or its tests.

`AudioDecoderTest` checks decoding, duration, RMS, seeking and rewinding.
Set `METROLIST_FFMPEG_PCM_OUTPUT` to an absolute directory under `build/` to
save S16 PCM. Set `METROLIST_FFMPEG_PCM_REFERENCE` to the stock output directory
to enforce identical sample counts, maximum error <= 1 and mean absolute
error < 0.1 S16 units. Comparison also checks that the custom FFmpeg was loaded.
Do not set the reference variable for a stock run. Missing fixtures or native
libraries fail; these tests never skip absent codecs.
