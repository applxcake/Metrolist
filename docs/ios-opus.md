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
