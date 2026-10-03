# Minimal desktop FFmpeg (Linux x86_64)

`bash scripts/build_minimal_ffmpeg.sh` builds FFmpeg 8.1.2 and emits
`build/minimal-ffmpeg/ffmpeg-8.1.2-1.5.14-linux-x86_64-minimal.jar`.
All downloads, native builds, caches, and intermediate files stay in `build/`.
Required tools: Bash, curl, tar, xz, Python 3, GCC/G++, GNU make, Perl, NASM,
Meson/Ninja, pkg-config, binutils (strip/ldd), and patchelf. Use
`FFMPEG_BUILD_JOBS=4` to bound native compilation. No Gradle runs inside this script.

## Inputs and JNI compatibility

The inspected javacpp-presets tag `1.5.14` resolves to commit
`d57d8a28635211e174df378611cb1952f751c943`. Its `ffmpeg/cppbuild.sh` builds
FFmpeg 8.1.2 and many unrelated dependencies. Maven was unavailable on the
validation host. This script instead builds upstream FFmpeg directly and
**obtains, rather than regenerates**, the seven JNI glue libraries from the
SHA-256-pinned **non-GPL** Maven artifact `org.bytedeco:ffmpeg:8.1.2-1.5.14:linux-x86_64`.
It does not reuse any stock FFmpeg, VA, or DRM library. Native and JNI libraries
are stripped and given `$ORIGIN` RUNPATH. `ldd -r` must resolve every native/JNI
symbol against the staged libraries before the jar is emitted.

FFmpeg, OpenSSL 3.5.7, dav1d 1.5.3, zlib 1.3.2, and the JNI binary/source jars
are pinned by URL and SHA-256 in the script. The three dependencies are static
PIC inside FFmpeg's shared libraries; only the standard C/C++ runtime is external.
OpenSSL implements HTTPS; dav1d supplies software AV1 decoding (FFmpeg's native
`av1` decoder alone depends on hardware); zlib supplies PNG/inflate and compressed
container support. No GPL codecs, hardware acceleration, external codec programs,
or optional system-library autodetection are enabled.

The libraries use the same SONAMEs and JNI layout as the preset:
`org/bytedeco/ffmpeg/linux-x86_64/{libav*.so.*,libsw*.so.*,libjni*.so}`.
FFmpeg's public 8.1.2 ABI matches the released bindings. Hardware-specific preset
patches and its private H.264 `MAX_SLICES` increase are not applied; unusually
high-slice H.264 content may differ from the preset. The unmodified FFmpeg sources
are included in the source bundle.

This is a repeatable, source-pinned **build recipe**, not a claim of cross-toolchain
bit reproducibility. Jar entries have fixed timestamps, order, and permissions;
compiler versions, glibc, absolute configure prefixes, and source build tools can
still change bytes. Use the same pinned CI image and checkout path for bit comparisons.
Rebuild in a fresh worktree to change dependency compile settings. The generated
`configure-flags.txt`, `config.h`, and license texts are embedded under
`META-INF/metrolist-ffmpeg/`; the script fails if a requested component is disabled
or GPL/nonfree becomes enabled.

## Application usage and retained components

| Flow | Production code | Requirements |
| --- | --- | --- |
| Direct/SABR music | `MusicPlayer`, `HttpRangeInputStream`, `SabrInputStream`, `AudioDecoder`, `FFmpegFrameGrabber` | Direct and SABR data use Kotlin HTTP and custom `AVIOContext` callbacks. WebM/Opus and fragmented MP4/AAC demuxing and seeking remain native. SABR is not an FFmpeg protocol. |
| URL fallback/local files | `AudioDecoder(path, headers)` | FFmpeg file and HTTP/HTTPS; HLS playlists/segments use native HTTP, MPEG-TS or MOV, AAC and crypto for AES segments. |
| PCM output | `FFmpegFrameGrabber` | swresample converts sample rate/layout/format to S16; seek uses `avformat_seek_file` and codec flushing. |
| Tempo/pitch | `AudioTempoProcessor` | `abuffer -> atempo -> atempo -> asetrate -> aresample -> aformat -> abuffersink`. Buffer endpoints are unconditional APIs. Volume is handled by `AudioRenderer`, not `volume`/`loudnorm` filters. |
| Video and animated covers | `VideoPlayer`, shared grabber | Software H.264, HEVC, VP8, VP9, AV1, MPEG-4; swscale pixel conversion. MJPEG/PNG handle embedded pictures. |
| Download conversion | `AudioDownloadTranscoder` (JavaCV) | Native AAC encoder and `ipod`/MP4 muxer; preserve metadata. |

The exact configure argument array is in `scripts/build_minimal_ffmpeg.sh` and
each generated `configure-flags.txt`. Starting from `--disable-everything`, it retains:

- Demuxers: matroska/WebM, MOV/MP4/M4A, HLS, MPEG-TS, WAV, Ogg, FLAC, MP3, raw AAC.
- Audio decoders: Opus, AAC/AAC-LATM, Vorbis, FLAC, MP3/MP3float, ALAC; PCM u8,
  s16/s24/s32 and f32/f64 in both byte orders, A-law and mu-law.
- Video decoders: H.264, HEVC, VP8, VP9, libdav1d AV1, MPEG-4, MJPEG, PNG.
- Encoder: AAC only. Muxers: ipod, MP4 (MOV selected as a dependency).
- Parsers: AAC/AAC-LATM, Opus, Vorbis, FLAC, MPEG audio, H.264, HEVC, VP8, VP9,
  AV1, MPEG-4 video, PNG.
- Protocols: file, pipe, HTTP, HTTPS, TCP, TLS, crypto, data, UDP. UDP is needed
  by FFmpeg 8.1.2's MOV muxer/RTP chaining code even with the RTP protocol disabled;
  omitting it produced unresolved `ff_udp_*` references. No UDP playback path is added.
- Filters: atempo, asetrate, aresample, aformat, plus buffer source/sink APIs.
- Bitstream filters: aac_adtstoasc, extract_extradata, h264_mp4toannexb,
  hevc_mp4toannexb, vp9_superframe_split.

FFmpeg also selects H.263 decoding for MPEG-4, AC3 parsing/demuxing and EAC3
demuxing for its container dependencies, and vp9_superframe. This does **not**
retain AC3/EAC3 audio decoders. All seven library families remain: avutil,
swresample, avcodec, avformat, swscale, avfilter, avdevice. Preset inheritance
loads dependencies; JavaCV additionally loads/registers avdevice. avdevice has
no capture devices and remains a small ABI shell. Removing swscale/avfilter/
avdevice or their JNI jars would break loading or an existing app feature.

## Gradle and packaging

`desktopFfmpegNatives` automatically uses a matching custom jar from root
`build/minimal-ffmpeg/`. Override that artifact directory with
`-PdesktopFfmpegNativesDir=path/to/artifacts`. The filename includes the FFmpeg /
JavaCPP version and JavaCPP platform. A missing host artifact falls back to the
stock preset, including Windows, macOS and Linux ARM64. Force stock with
`-PdesktopFfmpegStock=true`. Native building is deliberately explicit, not an
implicit network/native-toolchain step during ordinary Gradle builds.

The existing packaging integrity gate still requires the host platform only,
all seven native/JNI pairs, readable jars, and no bundled ffmpeg/ffprobe binaries.
Do not bypass it. CI should build/test the native artifact first, then invoke:

```sh
bash scripts/build_appimage.sh --max-workers=2
cp dist/Metrolist.AppImage build/minimal-ffmpeg/Metrolist-minimal.AppImage
```

No app versions, coordinates of Java bindings, or application playback code change.
The build output is ignored by git: another checkout must run the script or fetch
the approved CI artifact. A custom jar is not committed to the repository.

## Verification

Run sequentially; never run two Gradle invocations concurrently:

```sh
mkdir -p build/minimal-ffmpeg/stock-pcm
METROLIST_FFMPEG_PCM_OUTPUT="$PWD/build/minimal-ffmpeg/stock-pcm" \
  ./gradlew :shared:desktopTest --tests '*AudioDecoderTest' --tests '*AudioPlayerTest' \
  --tests '*AudioTempoProcessorTest' -PdesktopFfmpegStock=true --no-configuration-cache
METROLIST_FFMPEG_PCM_REFERENCE="$PWD/build/minimal-ffmpeg/stock-pcm" \
  METROLIST_FFMPEG_PCM_OUTPUT="$PWD/build/minimal-ffmpeg/custom-pcm" \
  ./gradlew :shared:desktopTest --tests '*AudioDecoderTest' --tests '*AudioPlayerTest' \
  --tests '*AudioTempoProcessorTest' --no-configuration-cache
./gradlew :desktopApp:jvmTest --tests '*AudioDownloadTranscoderTest' \
  --tests '*AnimatedCoverLoopTest' --no-configuration-cache
```

On a sandboxed host use `-Pkotlin.compiler.execution.strategy=in-process` and
set `JAVA_TOOL_OPTIONS` with `-Djava.io.tmpdir=$PWD/build/minimal-ffmpeg/tmp` and
`-Dorg.bytedeco.javacpp.cachedir=$PWD/build/minimal-ffmpeg/native-cache` after
creating these directories. Animated-cover decoding uses Skiko's native bitmap
implementation; if its normal cache is read-only, extract `libskiko-linux-x64.so`
from the resolved Skiko runtime jar to `build/minimal-ffmpeg/skiko/` and add
`-Dskiko.library.path=$PWD/build/minimal-ffmpeg/skiko`. This is a test environment
setting, not a product workaround. An audio output device is required for all
AudioPlayer tests; inspect XML skip counts before claiming they passed.

Fixtures, generation commands and PCM tolerances are documented in
`shared/src/desktopTest/resources/ffmpeg/README.md`. The video loop test reads a
fixture instead of forcing a video encoder into the shipped runtime. Native
loading failures now fail that test and the AAC export test instead of silently
skipping them. Results and size evidence are in `docs/minimal-ffmpeg-results.md`.

## Other platform CI work (not yet implemented or validated)

Keep stock fallback until each artifact passes the same tests and package gate.
The Linux x86_64 script intentionally refuses other hosts; the following are
porting steps, not already-supported script switches:

1. **Linux x86_64 release:** build on the oldest supported glibc image, pin its
   container digest/toolchain, and audit `readelf --version-info` and `ldd -r`.
   The development-host artifact requires GLIBC_2.38 and is not suitable for
   older distributions. Run the packaged runtime on the baseline image before publishing.
2. **Linux ARM64:** use a native ARM64 runner with that glibc baseline; OpenSSL
   target `linux-aarch64`, native dav1d Meson build, FFmpeg's same feature array.
   Change the platform guard/classifier to `linux-arm64` and pin that stock
   JNI jar's SHA-256. Keep `$ORIGIN`, strip, ELF relocation audit and jar layout.
3. **Windows x86_64:** use MSYS2 MinGW64, GCC/binutils, NASM, Perl, Meson/Ninja,
   pkg-config, Python, and a JDK. Build OpenSSL with `mingw64`, static PIC
   dav1d/zlib, FFmpeg with `--target-os=mingw32 --arch=x86_64` and the same feature
   array. Obtain the pinned `windows-x86_64` JNI jar. Package `av*-*.dll`,
   `sw*-*.dll`, `jni*.dll`, and required MinGW runtime DLLs in the platform folder.
   Replace patchelf/ldd with `objdump -p` dependency checks and a real Windows
   JNI-load/decode test. Review LGPL relinking for runtime DLLs too.
4. **macOS arm64/x86_64:** native macOS runners, Xcode/Clang, Meson/Ninja and
   NASM for x86_64; set the supported `MACOSX_DEPLOYMENT_TARGET`. OpenSSL targets
   `darwin64-arm64-cc` or `darwin64-x86_64-cc`. Use the same FFmpeg features,
   native architecture and versioned dylibs; use `install_name_tool` to set
   `@rpath` IDs and `@loader_path` sibling references. Obtain each platform's
   matching JNI jar, inspect with `otool -L`, and strip/sign **after** editing
   load commands. Test before producing separate signed platform artifacts.

Do not reuse this Linux jar or its compiler outputs across architectures.
Every new platform needs new dependency checksums, library-layout assertions,
license audit, baseline/custom PCM comparison, AAC export, software video/loop,
seek, speed/pitch, package checks, and actual OS runtime validation.

## Removed functionality and limitations

Removed: CLI programs, all encoders except AAC, capture devices, hardware
acceleration, almost all filters, DASH manifest demuxing, RTSP/RTMP/SRT and
unrelated network protocols, uncommon containers/codecs and third-party stacks
(x264/x265, libvpx, libaom encoder, SVT-AV1, FreeType/HarfBuzz, WebP, libxml2, etc.).
YouTube's individual DASH media streams still work as MOV/WebM over custom AVIO;
opening a `.mpd` manifest directly does not. Local files using WMA, AC3/EAC3,
DTS, APE, WavPack, etc. no longer decode with the custom artifact. PNG/MJPEG
are retained, but other attached-image codecs are not. Hardware settings fall
back to software decode; CPU/battery usage, especially high-resolution video,
can increase. Restore the stock jar for unsupported media or hardware needs.

HTTPS is linked, but remote TLS/HLS variants, encrypted HLS, live services/SABR,
rare PCM layouts, high-slice H.264, high-resolution video performance, and other
operating systems are not all represented by the local fixture tests. Do not
claim those as verified based solely on a successful build.

## Notices and source distribution

This custom FFmpeg build reports **LGPL version 3 or later**, with GPL and
nonfree disabled. `--enable-version3` accommodates the Apache-2.0 OpenSSL 3
combination. OpenSSL and the JavaCPP bindings carry Apache-2.0 notices, dav1d
uses BSD-2-Clause, and zlib uses its own permissive license. The jar preserves
the preset's META-INF notices and includes component license texts; some
upstream notices describe optional components that are not in this build.
`COPYING.GPLv3` accompanies LGPLv3 because LGPLv3 incorporates GPLv3 terms;
its presence does not mean GPL-only codecs were enabled.

The script also produces `ffmpeg-8.1.2-1.5.14-minimal-sources.tar`, containing
the exact upstream source archives, Java binding sources, configure flags,
this guide and build script. Publish that bundle beside binaries and retain
license/attribution text. Shared libraries remain replaceable; do not forbid
reverse engineering for debugging modifications. Download pages and the
application's existing attribution mechanism must identify FFmpeg and provide
the corresponding-source link before a release is published. There is no
central third-party notice catalog in this checkout, so notices are carried
with the native artifact rather than adding unlocalized UI text.

Follow the [FFmpeg license checklist](https://ffmpeg.org/legal.html) and
[LGPLv3 text](https://www.gnu.org/licenses/lgpl-3.0.html); dynamic linking alone
does not fulfill the source-distribution and notice obligations. This work
does not publish binaries or source bundles externally.
