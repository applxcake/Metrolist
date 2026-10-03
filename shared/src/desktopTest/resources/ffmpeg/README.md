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
