# Minimal FFmpeg results — 2026-10-03

All changes are uncommitted in the `size2-ffmpeg-custom` worktree. No versions,
production playback code, git history, or other worktrees were changed.

## Measured size

Decimal MB throughout; exact bytes below. Both AppImages were built in this
worktree with `bash scripts/build_appimage.sh --max-workers=2
-Pkotlin.compiler.execution.strategy=in-process`, sequentially. Each output
was copied out of `dist/Metrolist.AppImage` before the next build.

| Artifact | Stock bytes | Custom bytes | Saved bytes | Reduction |
| --- | ---: | ---: | ---: | ---: |
| AppImage | 136,505,848 | 117,553,656 | 18,952,192 | 13.88% |
| FFmpeg jar in release distribution | 26,512,818 | 7,514,510 | 18,998,308 | 71.66% |
| FFmpeg jar from shared:desktopFfmpegNatives | 26,612,391 | 7,549,652 | 19,062,739 | 71.63% |

The raw Maven native jar is 26,915,834 bytes; the custom build output is
7,505,254 bytes. Gradle and ProGuard repackage jars with different compression
and metadata, hence the distinction above. Only the FFmpeg jar changed in the
release distribution's jar inventory (the content-hashed filename also changed).
The exact inventories are `build/minimal-ffmpeg/{stock,custom}-distribution-sizes.json`.

## Unpacked native libraries

Sizes are after stripping and RUNPATH editing for custom, from the stock Maven
artifact for stock. These are bytes, not compressed jar contribution sizes.

| Library | Stock bytes | Custom bytes |
| --- | ---: | ---: |
| libavcodec.so.62 | 35,138,984 | 5,611,681 |
| libavdevice.so.62 | 127,312 | 20,553 |
| libavfilter.so.11 | 8,093,880 | 146,609 |
| libavformat.so.62 | 12,158,392 | 6,330,633 |
| libavutil.so.60 | 6,847,032 | 5,404,361 |
| libjniavcodec.so | 630,480 | 630,480 |
| libjniavdevice.so | 101,232 | 101,232 |
| libjniavfilter.so | 245,088 | 245,088 |
| libjniavformat.so | 557,008 | 557,008 |
| libjniavutil.so | 1,285,048 | 1,285,048 |
| libjniswresample.so | 88,952 | 88,952 |
| libjniswscale.so | 138,304 | 138,304 |
| libswresample.so.6 | 121,296 | 114,401 |
| libswscale.so.9 | 1,129,376 | 824,097 |

Removed entirely: `libdrm.so.2` (84,592 bytes), `libva.so.2` (195,088), and
`libva-drm.so.2` (14,656). The seven JNI libraries are obtained from the pinned
release, not newly generated; their code is unchanged. Static OpenSSL is a
substantial part of the remaining avutil/avformat size. The decoder-only dav1d
build preserves software AV1 without retaining libaom/SVT-AV1 encoding stacks.

## Validation

| Check | Result |
| --- | --- |
| Stock initial decoder/player/tempo tests | 14 passed, 0 skipped |
| Expanded stock AudioDecoderTest | 5 passed, 0 skipped |
| Custom AudioDecoderTest | 5 passed, 0 skipped |
| Custom AudioPlayerTest | 9 passed, 0 skipped; real audio output supported |
| Custom AudioTempoProcessorTest | 3 passed, 0 skipped; speed and pitch matrix plus in-stream change |
| Stock/custom AnimatedCoverLoopTest | 1 passed each; second loop rendered |
| Stock/custom AudioDownloadTranscoderTest | 1 passed each; AAC export and metadata |
| Native link audit | `ldd -r` passes for all 14 libraries, staged dependency path only |
| Missing custom artifact fallback | Gradle output byte-identical to stock via `cmp` |
| Stock/custom AppImage builds | Both successful, packaging integrity gates passed |
| Packaged-native verification | All 14 packaged libraries byte-identical to those exercised by tests |
| Same-host repeat native build | Identical custom jar SHA-256 (6fc871...); not a cross-toolchain claim |
| Formatting/static checks | `ktlint --format` and subsequent lint; `shellcheck`, `bash -n`, `git diff --check` pass |

Focused custom tests: **19 passed, 0 failed, 0 skipped**. Source-level native
configuration also asserts every explicitly requested component is enabled,
GPL/nonfree are off, and LGPLv3 is on. Video fixtures cover H.264, HEVC, VP8,
VP9 and AV1 in addition to MPEG-4 looping. Audio seeks forward and back across
all seven file/stream formats. HLS uses a localhost HTTP playlist with AAC TS
segments. No UI tests were added.

PCM comparison enforced the same sample count, <= 1 S16 unit maximum error and
< 0.1 mean error. In fact, all eight outputs were **byte-identical**:

| Fixture | PCM bytes | Stock and custom SHA-256 |
| --- | ---: | --- |
| aac-140.m4a | 356,352 | `c967593bec2f27a7221fb9785ffb8b363e653a37fe56bb204845cad1720906bb` |
| alac.m4a | 384,000 | `6e2a87802994c2ca393743846ae5c1398d069297b31eed34ced49bd3177dbeaf` |
| flac.flac | 384,000 | `6e2a87802994c2ca393743846ae5c1398d069297b31eed34ced49bd3177dbeaf` |
| hls.m3u8 | 360,448 | `dd6f69fad5133a86abe9d5a3eb8687cc9aaf7ef8605e00c3bbd0d4bad211495e` |
| mp3.mp3 | 387,260 | `487626b958b5fd11d1cd8e25d83f6bf6df208623ac530d54ae9271b1b3161c41` |
| opus-251.webm | 384,000 | `9528d61ddc6e8b564dd400bbf0a1bd242b1bf13c1209f956f0acd9c6e053398d` |
| pcm.wav | 384,000 | `6e2a87802994c2ca393743846ae5c1398d069297b31eed34ced49bd3177dbeaf` |
| vorbis.ogg | 384,000 | `e5fa88ae8362a8d8595e26f69dddaa603952d7f6134c3be7c4afe3c315c3f623` |

Evidence: `build/minimal-ffmpeg/stock-expanded-test-results/`,
`custom-test-results/`, `stock-expanded-tests.log`, `custom-tests.log`,
`stock-appimage.log`, `custom-appimage.log`, `fallback.log`, `final-build.log`,
`rebuild.log`, and `reproducibility.sha256`. The small no-reflection server
verification task also passed as an existing dependency of `desktopTest`;
this was not a full repository test run.

For repeat PCM captures on an already-built checkout, append task-local
`--rerun` immediately after `:shared:desktopTest` to force test execution even
if Gradle considers its normal inputs unchanged. The environment variables
are an opt-in comparison aid; saved PCM is kept under `build/`, not committed.

## Exact FFmpeg configure arguments

The following is the actual recorded invocation (absolute build paths included):

```sh
./configure \
  --prefix=/home/nyx/projects/Metrolist-KMP.worktrees/size2-ffmpeg-custom/build/minimal-ffmpeg/install \
  --disable-everything \
  --disable-autodetect \
  --disable-programs \
  --disable-doc \
  --disable-debug \
  --disable-static \
  --enable-shared \
  --disable-gpl \
  --disable-nonfree \
  --enable-version3 \
  --disable-hwaccels \
  --enable-pic \
  --enable-small \
  --optflags=-Os \
  --enable-runtime-cpudetect \
  --enable-pthreads \
  --enable-network \
  --enable-openssl \
  --enable-libdav1d \
  --enable-zlib \
  --pkg-config-flags=--static \
  '--extra-cflags=-I/home/nyx/projects/Metrolist-KMP.worktrees/size2-ffmpeg-custom/build/minimal-ffmpeg/install/include -ffile-prefix-map=/home/nyx/projects/Metrolist-KMP.worktrees/size2-ffmpeg-custom/build/minimal-ffmpeg=.' \
  --extra-ldflags=-L/home/nyx/projects/Metrolist-KMP.worktrees/size2-ffmpeg-custom/build/minimal-ffmpeg/install/lib \
  --enable-avutil \
  --enable-avcodec \
  --enable-avformat \
  --enable-avfilter \
  --enable-avdevice \
  --enable-swresample \
  --enable-swscale \
  --enable-decoder=opus,aac,aac_latm,vorbis,flac,mp3,mp3float,alac \
  --enable-decoder=pcm_u8,pcm_s16le,pcm_s16be,pcm_s24le,pcm_s24be,pcm_s32le,pcm_s32be,pcm_f32le,pcm_f32be,pcm_f64le,pcm_f64be,pcm_alaw,pcm_mulaw \
  --enable-decoder=h264,hevc,vp8,vp9,libdav1d,mpeg4,mjpeg,png \
  --enable-encoder=aac \
  --enable-muxer=ipod,mp4 \
  --enable-demuxer=matroska,mov,hls,mpegts,wav,ogg,flac,mp3,aac \
  --enable-parser=aac,aac_latm,opus,vorbis,flac,mpegaudio,h264,hevc,vp8,vp9,av1,mpeg4video,png \
  --enable-protocol=file,pipe,http,https,tcp,tls,crypto,data,udp \
  --enable-filter=abuffer,abuffersink,atempo,asetrate,aresample,aformat \
  --enable-bsf=aac_adtstoasc,extract_extradata,h264_mp4toannexb,hevc_mp4toannexb,vp9_superframe_split
```

Actual dependent selections, component rationale, source pins, JNI loading
chain and porting instructions are in [the build guide](minimal-ffmpeg.md) and
[build script](../scripts/build_minimal_ffmpeg.sh). `config.h` and
`config_components.h` are embedded in the jar. No GPL/nonfree components are
configured; native FFmpeg reports **LGPL version 3 or later**.

## Build failures encountered and resolved

- The initial Kotlin daemon could not create its home-directory marker in this
  sandbox; Gradle's fallback compiled successfully. Subsequent builds explicitly
  used in-process Kotlin compilation.
- Meson selected ccache, which initially tried a read-only home cache. The build
  script now sets `CCACHE_DIR` and `TMPDIR` inside its work directory.
- Omitting UDP left `ff_udp_set_remote_addr`/`ff_udp_get_last_recv_addr`
  unresolved through FFmpeg's MOV/RTP chaining dependency. UDP is now enabled;
  the all-symbol relocation check rejects this class of failure.
- Initial shell/make quoting produced a bad RUNPATH. The script now uses
  `patchelf --set-rpath '$ORIGIN'` directly and audits the resulting libraries.
- PNG was initially disabled by configure because zlib was missing. Pinned
  static zlib is now built and enabled; explicit component assertions prevent
  silently omitted requested features.
- The generated ALAC MP4 initially put metadata at EOF and yielded no audio
  through nonseekable stream input. The fixture was regenerated with
  `-movflags +faststart`; both stock and custom now decode and seek it.
- The animated-cover test initially failed on Skiko's read-only home cache,
  then on an empty custom library directory. Extracting the resolved Skiko
  native library under `build/` and setting its supported library-path property
  fixed the test environment. These failures were not silently skipped.
- ShellCheck's comma-array warning was resolved by quoting FFmpeg's comma lists.

## Risks and unverified scope

**This host-built artifact is not yet a portable Linux release artifact.** It
requires **GLIBC_2.38**. Host tools were GCC 16.2.1, glibc 2.44, NASM 3.02 and
patchelf 0.19.2. Rebuild using the oldest supported glibc CI image and test on
that baseline before shipping. The script pins sources; the CI image/toolchain
is not pinned by this change.

Hardware acceleration is deliberately removed. Video is retained in software,
but high-resolution performance/battery cost was not benchmarked. The fixture
check verifies decoded frames and dimensions, not video pixel equivalence to
stock. Native Opus/AAC/Vorbis/FLAC/MP3/ALAC/PCM output was compared exactly.

DASH **manifest** input, uncommon codecs/containers (including AC3/EAC3 audio),
most network protocols/filters/encoders and capture devices are removed. Direct
fragmented MP4/WebM and SABR's custom AVIO route remain supported. No live
YouTube/SABR session, remote HTTPS validation, encrypted/live HLS variation,
rare PCM layout, H.264 streams above upstream's slice limit, or manual listening
session was verified. Linux ARM64, Windows and both macOS architectures have
only documented CI porting steps; they use stock fallback until artifacts exist.

Only the listed focused backend tests and packaging gates were run; no full
repository suite, Android build, physical-device tests, or cross-distribution
AppImage launch was claimed. No standalone AppImage GUI session was launched.

The build uses shared LGPLv3 FFmpeg with GPL/nonfree disabled. Licenses and
source archives are bundled, but a release must also publish corresponding
sources and provide notices/source links as described by the
[FFmpeg compliance checklist](https://ffmpeg.org/legal.html). No binary, source
bundle or release was published externally during this task.

## Artifacts

All paths below are relative to the worktree and ignored by git:

| File | Bytes | SHA-256 |
| --- | ---: | --- |
| `build/minimal-ffmpeg/Metrolist-stock.AppImage` | 136,505,848 | `12d982ac61366a79997873ddafda1a0e4930ebdc9d9d070281600f0966427c46` |
| `build/minimal-ffmpeg/Metrolist-minimal.AppImage` | 117,553,656 | `80396ade5a8009eca5aa3aee9eef6add5e857d094c131287ecde9463d7b6d7b0` |
| `build/minimal-ffmpeg/ffmpeg-8.1.2-1.5.14-linux-x86_64-minimal.jar` | 7,505,254 | `6fc87109512e0a575aa2ef521002ebb6c34e52251ba3c71548fc5bba2089bafc` |
| `build/minimal-ffmpeg/ffmpeg-8.1.2-1.5.14-minimal-sources.tar` | 67,860,480 | `516dd7999bb37cbea8c4f8438cf7ec9b1c7228829f1bb1725404fe59a2ac4edb` |

The source bundle is laid out with `scripts/`, `docs/`, and cached archives in
`build/minimal-ffmpeg/`; extract it and run `bash scripts/build_minimal_ffmpeg.sh`.
It still obtains the checksum-pinned JNI binary from Maven. JNI source
regeneration is not claimed as tested. FFmpeg/dependency sources are unmodified.

## Files changed

- `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/playback/AnimatedCoverLoopTest.kt`
- `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/storage/AudioDownloadTranscoderTest.kt`
- `desktopApp/src/jvmTest/resources/ffmpeg/cover.mp4`
- `docs/minimal-ffmpeg-results.md`
- `docs/minimal-ffmpeg.md`
- `scripts/build_minimal_ffmpeg.sh`
- `shared/build.gradle.kts`
- `shared/src/desktopTest/kotlin/com/metrolist/shared/playback/ffmpeg/AudioDecoderTest.kt`
- `shared/src/desktopTest/resources/ffmpeg/README.md`
- `shared/src/desktopTest/resources/ffmpeg/alac.m4a`
- `shared/src/desktopTest/resources/ffmpeg/av1.mp4`
- `shared/src/desktopTest/resources/ffmpeg/flac.flac`
- `shared/src/desktopTest/resources/ffmpeg/h264.mp4`
- `shared/src/desktopTest/resources/ffmpeg/hevc.mp4`
- `shared/src/desktopTest/resources/ffmpeg/mp3.mp3`
- `shared/src/desktopTest/resources/ffmpeg/pcm.wav`
- `shared/src/desktopTest/resources/ffmpeg/vorbis.ogg`
- `shared/src/desktopTest/resources/ffmpeg/vp8.webm`
- `shared/src/desktopTest/resources/ffmpeg/vp9.webm`
