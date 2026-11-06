# iOS Opus playback

Resolves [issue #1020](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/1020). iOS playback accepts WebM Opus by default and remuxes its encoded packets to MP4 for AVPlayer. No feature flag or extra setting is required. Format support depends on the returned stream, not the client name.

The maintainer confirmed audible playback on an iPhone with client `VISIONOS`, profile `VISIONOS_0_1__nopo`, itag 251, `audio/webm`, `opus`, 152 kbps, 48000 Hz and a 4.4 MB file. This confirms that VISIONOS can supply Opus; it is not an AAC-only fallback. Other clients can supply compatible Opus or AAC too.

## Quality, clients and offline audio

The pinned InnerTubeX v0.11.3 [format selector](https://github.com/MetrolistGroup/innertubex/blob/v0.11.3/src/commonMain/kotlin/com/metrolist/innertubex/extraction/FormatSelectors.kt) determines the format within each client's response.

| Audio quality | Streaming | Manual downloads |
| --- | --- | --- |
| Auto | Prefers the best WebM audio, with AAC accepted when WebM is absent. | Best available AAC/MP4. |
| High | Uses InnerTubeX's high-quality ranking, including premium formats when the account and response expose them. Opus and AAC are accepted. | Best available AAC/MP4. |
| Low | Prefers the lowest-bitrate AAC, or the lowest-bitrate audio when AAC is absent. Compatible Opus is accepted. | Lowest-bitrate AAC when available, otherwise retries AAC/MP4. |
| MP4 | Requests AAC/MP4. | Best available AAC/MP4. |

Unsupported representations and no-playable-stream responses retry AAC/MP4 before playback permits HLS. Network and authentication failures retain their existing error handling. Opus inputs with a known size above 32 MiB also retry AAC. Downloads never permit HLS or publish raw WebM.

Devtools Playback client overrides still select the request client. AAC retries retain that override; an override with no compatible response can still fail. SABR remains disabled for iOS audio. The [client catalog](https://github.com/MetrolistGroup/innertubex/blob/v0.11.3/src/commonMain/kotlin/com/metrolist/innertubex/extraction/strategy/PlaybackClientCatalog.kt) and [selection strategy](https://github.com/MetrolistGroup/innertubex/blob/v0.11.3/src/commonMain/kotlin/com/metrolist/innertubex/extraction/strategy/ContentAwareFallbackStrategy.kt) continue to enforce token and account requirements. No client or itag is required specifically for Opus.

Existing downloaded and cached AAC files retain playback priority, including after a quality change. Use an uncached, undownloaded song to check streaming quality or a client override. Automatic caching publishes only eligible AAC playback captures. Opus captures are temporary even when song caching is enabled; disabling caching or setting its limit to zero still permits the capture needed for Opus playback.

## Remuxing and audio processing

The deployment target is iOS 17.0. Apple exposes [`kAudioFormatOpus`](https://developer.apple.com/documentation/coreaudiotypes/kaudioformatopus), but decoder availability alone does not establish native WebM container support. The implementation supplies indexed MP4 through `AVAssetResourceLoaderDelegate`. It preserves AVPlayer's presentation clock, seeking, lyrics, Now Playing, remote commands, audio session, crossfades and audio processing tap. It adds no native dependency or Swift host bridge.

`playback/opus/WebmOpusDemuxer.kt` reads mono/stereo mapping-family-zero Opus, SimpleBlock and BlockGroup, all lacing modes, and unknown-sized segments and clusters. It validates element boundaries, codec delay, packet durations and timestamp continuity. It rejects encryption, extra Opus tracks, other channel mappings, leading discard padding and discontinuities.

`playback/opus/OpusMp4Remuxer.kt` copies compressed packets into an indexed MP4. It preserves pre-skip, final discard padding, decoder gain, input sample rate and seek preroll. Complete sample tables and explicit movie, track and media durations use a 48 kHz timeline. An edit list defines the trimmed presentation, and the final sample duration excludes end padding. See the [Opus MP4 mapping](https://www.opus-codec.org/docs/opus_in_isobmff.html) and [WebM guidelines](https://www.webmproject.org/docs/container/).

Progressive AAC and remuxed Opus use the existing `MTAudioProcessingTap` path for MetroEQ, normalization and independent pitch. Bounded-range AAC uses the resource loader too. HLS bypasses the tap, EQ and independent pitch; playback speed remains available. See [audio processing](audio-processing.md).

## Limits

`IosPlaybackCache` keeps the trusted-URL, redirect, range, length and free-space checks. Opus requires the complete input before playback starts, with a 32 MiB input limit. AVFoundation reads MP4 byte ranges from the remuxed buffer. The player refuses to send a capture-dependent representation directly to native HTTPS when capture admission fails. Capture leases cover preloads, crossfades and resource reloads; the final release removes temporary Opus files.

Whole-file preparation adds startup latency and holds input, packet and output buffers during remuxing. The 32 MiB limit bounds input size, not total process memory. Progressive fragments, larger Opus files, offline Opus publication and SABR remain unsupported.

Capture admission, transfer and remux failures retry the song once as AAC/MP4 through the existing resolver, including unknown-size inputs that exceed 32 MiB during capture. The retry preserves the queue, position and paused or playing state without reporting a local capture failure against the playback client. Later resolutions for that song keep AAC, including stream renewal and quality changes, until another song is selected. A failed AAC retry shows the existing playback error and does not start another automatic retry. Client overrides and the existing HLS fallback still apply.

## Verification

`generateOpusTestFixture` embeds the existing CC0 two-second `desktopTest/resources/ffmpeg/opus-251.webm` in common test code. JVM tests cover parser validation, remuxing, decoded PCM and seeking. iOS tests use AVAssetReader to check system decoding, duration, presentation timing and signal; storage tests exercise capture with caching disabled. AVAssetReader and FFmpeg can expose final-packet padding beyond the declared MP4 presentation duration, so tests bound that padding by the WebM declaration.

A [standalone AVPlayer probe](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/42129233546) rejected both AAC and Opus fixtures with `AVFoundationErrorDomain/-11800` and `NSOSStatusErrorDomain/-12746`. That probe does not verify rendering in the app. The maintainer's iPhone playback confirms the reported VISIONOS stream; it does not cover every quality, account, route or iOS version.

macOS CI must compile the iOS targets, run `:shared:iosSimulatorArm64Test` and build the app/framework. On an iPhone, test uncached songs at every quality with automatic selection and Devtools overrides, AAC-only responses, unavailable clients, downloads and cached AAC. Check opening audio, the final second, duration, lyrics, repeated seeks, pause/resume, quality changes, cache clearing during preparation and cancellation. Repeat with song caching enabled, disabled and limited to zero. Confirm no raw WebM appears as offline audio.

Device checks also cover background and lock-screen playback, remote commands, headphones, route changes, interruptions, crossfades, speed, pitch and EQ. Test iOS 17 and a current release, ordinary and Premium responses, and inputs above the size limit. The maintainer runs these checks; backend tests do not establish those results.

## Bluetooth crackling investigation

The tester reported crackling with Bluetooth headphones on an IPA built from `dbd8176d4`. Their earlier playback log records iOS 27.0.1, High quality, normalization enabled, a five-second crossfade, silence skipping disabled and speed 1.0. That log does not establish the route, headphone model, pitch, EQ configuration or stream used during the noise. Bluetooth-only reproduction and Opus-only reproduction remain unconfirmed.

The evidence ranks the candidates as follows:

| Rank | Candidate | Evidence and limits |
| --- | --- | --- |
| 1 | Audio callback blocking and allocation | `IosAudioTapState.process` read `EqualizerProfiles.configuration` on every buffer. That getter builds configuration objects and reads Compose preferences through `Settings.Preference` locks, including while EQ is disabled. A changed profile can also trigger JSON parsing. The non-inline buffer helper created a capturing callback on every render. These violate Apple's [real-time tap guidance](https://developer.apple.com/documentation/mediatoolbox/mtaudioprocessingtapprocesscallback). The fix observes EQ settings in the player's control scope, publishes a volatile snapshot, cancels observation when the tap is finalized or creation fails, and inlines the buffer helper. The backend regression checks snapshot delivery, cancellation and PCM normalization. It does not establish audible improvement. |
| 2 | Native pitch processing and crossfade load | Every supported progressive item uses `NewTimePitch`, including unity pitch. AVPlayer separately uses its spectral algorithm for speed. A crossfade renders two tapped items with separate pitch units, EQ state and buffers. An [Apple forum report](https://developer.apple.com/forums/thread/781313) describes startup pops with AirPods Pro 2 and a time-pitch node at zero cents. Apple requested a reproducer, without confirming a cause or fix. This is evidence for testing the pitch path, not an Opus decoder defect. Crossfade is a stronger candidate if noise occurs only near track boundaries. |
| 3 | Bluetooth route or downstream conversion | The Swift host selects playback/default, and `MusicPlayer` restores playback when needed. The repository has no HFP option, play-and-record session, microphone or speech-recognition reconfiguration. Listen Together does not change this session. Apple says [playback automatically permits A2DP](https://developer.apple.com/documentation/avfaudio/avaudiosession/categoryoptions-swift.struct/allowbluetootha2dp). A low-bandwidth HFP route would fit the reported radio-like sound, but the code does not select one. Session and tap diagnostics are needed to identify the actual route. |
| 4 | Remux timing or packet boundaries | The demuxer checks timestamp continuity, EBML bounds, lace lengths, TOC duration and final discard padding. The remuxer copies packet bytes, records their sizes, uses a 48 kHz timeline, writes family-zero mono/stereo channel metadata, preserves pre-skip in `dOps` and the edit list, trims the final packet duration and declares seek preroll. These match the [Opus MP4 mapping](https://www.opus-codec.org/docs/opus_in_isobmff.html). Existing tests compare decoded PCM and seek output with WebM. They do not exhaustively validate every compressed payload or Apple's rendering. No periodic timing defect was established. |
| 5 | AVFoundation Opus decoder defect | Apple documents [the Opus format identifier](https://developer.apple.com/documentation/coreaudiotypes/kaudioformatopus), and the maintainer has heard the remuxed stream on an iPhone. Neither establishes correctness on all routes or iOS versions. Searches of Apple forums and public project reports found no confirmed Opus-in-MP4 Bluetooth crackling defect that explains this report. The time-pitch report above uses an MP3 source. |

The tap already rebuilds its scratch buffer, equalizer and pitch unit in each prepare callback. Apple documents that [prepare can recur](https://developer.apple.com/documentation/mediatoolbox/mtaudioprocessingtappreparecallback) and supplies the processing format and maximum frame count. The code takes the sample rate from that format rather than assuming 48 kHz. It supports interleaved and planar float buffers, validates channel counts and byte lengths, and bypasses EQ for unsupported layouts. A pitch render above the prepared maximum returns an error; float processing above scratch capacity returns without writing. There is no proven stale-format defect under the documented callback contract. A hardware route rate and the tap's source rate need not match, so forcing them to match would be speculative.

The fix removes recurring settings access and the capturing lambda, but it does not make the whole Kotlin callback allocation-free or lock-free. Profile changes can rebuild EQ coefficients, larger non-identity buffers can grow the EQ workspace, an open meter consumer takes the shared spectrum lock, and pitch failure disposes the unit on the callback thread. Kotlin/Native runtime pauses and native pitch processing still need profiling on a device. No route-rate override or pitch bypass was added without a reproducer.

Both progressive AAC and remuxed Opus use this callback. HLS bypasses it. Opus's 48 kHz source clock and an AAC stream's source clock can require different downstream conversion, but the app does not implement a Bluetooth-specific decoder or resampler. A timing error in the encoded presentation would normally recur at the same media positions on every route. A small speaker's bandwidth could mask an artifact that headphones reveal; a different route can also change scheduling and conversion. Speaker playback alone cannot rule either out.

The playback event log now records category, mode, category options, input/output port types, session sample rate and I/O buffer duration on activation and route changes. Tap preparation records sample rate, channels, maximum frames, format ID, flags, bit depth and bytes per frame. It copies tap format values before dispatching the log write to the control scope. It never records port names or device identifiers, and the render callback does not write log events.

Read-only Sentry checks on 2026-11-06 found no unresolved rc8 issue matching Opus or Bluetooth. The rc8 audio matches concerned Android and desktop. Latest events for the iOS hang and fatal groups did not establish a tap or Opus failure. Sentry crash reports cannot establish the absence of audio underruns.

For the next device run, use the same uncached, undownloaded song and export its playback event log. Compare speaker, wired audio if available and Bluetooth, then set Audio quality to MP4 to request AAC. Noise confined to Bluetooth points toward the route; noise confined to Opus points toward decoding, remuxing or source-rate conversion. Noise in both progressive codecs keeps the shared tap in scope. Cached or downloaded AAC can invalidate this comparison.

Close the EQ page and compare EQ/normalization off, then crossfade off, changing one group at a time. EQ/normalization changes isolate gain and filter processing but do not remove the tap or its pitch unit. Crossfade-only improvement implicates overlap or transitions. Report whether noise is constant, starts with pairing or playback, or repeats at exact song positions, plus phone/headphone models and whether other apps sound clean on those headphones.

macOS CI must compile `:shared:compileKotlinIosArm64` and `:shared:compileKotlinIosSimulatorArm64`, run `:shared:iosSimulatorArm64Test`, and build the framework and Swift host. This includes the EQ snapshot/cancellation regression, PCM normalization, buffer-layout and native pitch tests. Linux cannot verify those targets or audible Bluetooth playback.
