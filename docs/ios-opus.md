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

The tester's updated report concerns the IPA built from `dbd8176d4` on iOS 27.0.1. Every Opus stream crackles constantly through Bluetooth headphones. The phone speaker does not noticeably crackle, other apps sound clean, and AAC fallbacks in this app sound clean on the same headphones. Disabling crossfade and EQ did not help. Normalization, the headphone model and wired output remain untested. The earlier log had normalization enabled and speed 1.0; it does not establish the active route or pitch during this reproduction.

No audible root cause is confirmed. The updated evidence ranks the remaining candidates as follows.

| Rank | Candidate | Evidence and limits |
| --- | --- | --- |
| 1 | Short source reads in the native pitch bridge | The tap and its `NewTimePitch` unit stay installed with EQ disabled and pitch at unity. `IosPitchAudioUnit.read` previously fetched source only once and padded a short read with zeros, even before EOF. A source supplying at most a 960-frame Opus packet for a 1024-frame request would insert 64 silent frames per request. The fix joins positive short reads until the request is full, EOF arrives or a read makes no progress. The native backend regression checks exact source continuity for mono, interleaved stereo and planar stereo, EOF padding and bounded zero-read handling. Whether AVFoundation makes those short reads on this Bluetooth route is unverified. |
| 2 | AVFoundation Opus decoding or route-dependent conversion | Opus uses a 48 kHz source clock, while AAC can use 44.1 kHz. The actual Bluetooth rate is unknown. Different source and hardware formats can change conversion and render requests. Apple documents that [route changes can change sample rate, buffer duration and channel counts](https://developer.apple.com/library/archive/documentation/Audio/Conceptual/AudioSessionProgrammingGuide/HandlingAudioHardwareRouteChanges/HandlingAudioHardwareRouteChanges.html). Linux PCM equality does not test Apple's decoder or its output chain. |
| 3 | Above-full-scale PCM and normalization | The real capture decodes above full scale in float. Integer conversion before gain reduction could clip it. The tap applies positive normalization before the shared peak limiter, even with EQ off; attenuation happens later at AVPlayer volume. Normalization has not been excluded by the tester. The shared float limiter already handles above-full-scale input, including when EQ is off. No clipping defect in our remux or limiter was established. |
| 4 | Shared render-callback work | The retained fix moves EQ settings reads, preference locks and possible JSON parsing into a control-scope observer and inlines a capturing buffer callback. Those reads happened even with EQ disabled. This addresses a real-time defect, but clean progressive AAC would weaken it as the explanation for Opus-only noise. Kotlin/Native pauses, profile-change allocations, meter locking when visible and native pitch processing still require device profiling. |
| 5 | Remux timing or packet corruption | The real capture and our remux decode to identical float PCM. Packet counts, packet sizes, pre-skip, channel metadata and the 48 kHz timeline agree. No repeated gap, duplicate sample or new discontinuity was found. This lowers a remux defect substantially, without proving that Apple's parser handles the MP4 identically. |
| 6 | HFP selection or crossfade | The host selects playback/default. There is no play-and-record category, HFP option, microphone or speech-recognition session reconfiguration, including Listen Together. Apple says [playback automatically permits A2DP](https://developer.apple.com/documentation/avfaudio/avaudiosession/categoryoptions-swift.struct/allowbluetootha2dp). Clean AAC on the same session and the crossfade-off result weigh against these explanations. Port-type logging must still confirm the route. |

### Remux and PCM evidence

The demuxer checks EBML and lace boundaries, TOC packet durations, timestamp continuity, codec delay and final discard padding. It accepts only mapping-family-zero mono/stereo. The remuxer preserves compressed packets and their sizes, writes big-endian `dOps` fields, uses a 48 kHz media/movie clock and sample-entry rate, and expresses pre-skip through the edit list. The final sample duration excludes end padding. The sample-entry size of 16 is required metadata, not a conversion of Opus to PCM16. These fields follow the [Opus MP4 mapping](https://www.opus-codec.org/docs/opus_in_isobmff.html).

`OpusMp4DecodeTest.remuxPreservesFloatSamplesIncludingPeaksAboveFullScale` now compares float bits before integer conversion. It checks the existing 20 ms tone fixture and a new 5 ms stereo fixture whose decoded peak is 1.342324. `METROLIST_OPUS_WEBM` adds a local capture to the same comparison without putting downloaded music in git. The original PCM16 and seek test remains.

The 2026-11-06 run also checked an existing local 4,605,080-byte stereo WebM capture. Its SHA-256 is `991fd14fa00836a8c92f0c142138279e8f8fd3db37c4fae56139b16a9b565d4e`. This is not a recording supplied by the crackling tester. It contains 14,076 Opus packets of 960 frames, pre-skip 312 and final discard 306. Its `dOps` fields are version 0, two channels, input rate 48000, gain 0 and mapping family 0. The remux's last sample duration is 654 frames, with all earlier deltas 960.

All 13,512,342 presented stereo frames match bit-for-bit between WebM and MP4. The MP4 decoder emits 306 extra frames beyond the presentation, exactly the declared final discard. It adds no interior silence, duplicated samples, clipping or discontinuities. Silence and repeated samples already present in the source remain identical. Peak magnitude is 1.289342, 21,910 scalar samples exceed full scale and no sample is non-finite. This demonstrates why a PCM16-only comparison was insufficient. [Opus recommends float decoding when later processing can preserve headroom](https://www.opus-codec.org/docs/opusfile_api-0.5.pdf).

An independent FFmpeg n9.0.2 check trimmed both inputs to the same presentation before route-like conversion. Direct float decode at 48 kHz matched, resampling to 44.1 kHz matched, and AAC 256 kbps encode/decode at each rate also matched. The resampled peak reached 1.308421. This excludes a remux-dependent difference in those Linux conversion chains. It does not reproduce Apple's resampler, Bluetooth encoder, headphone DSP or perceived sound.

A timing defect would normally recur at the same media positions on every route. Headphones can expose high-frequency clicks that a phone speaker masks. Bluetooth conversion could change their audibility, but the matched Linux conversions found no remux-added click to amplify. The current evidence points to the iOS decode/render path or route interaction rather than different encoded audio in our MP4.

### Tap formats and system reports

Progressive AAC and Opus both use the tap. HLS AAC bypasses it, so a log must confirm whether the clean AAC fallback is progressive or HLS before treating it as a control for tap behavior. Both tapped codecs use native pitch processing at unity; disabling EQ does not bypass this unit or normalization.

Each tap prepare callback rebuilds its scratch buffer, equalizer and pitch unit from the supplied format and maximum frame count. Apple permits [repeated preparation with a new format or capacity](https://developer.apple.com/documentation/mediatoolbox/mtaudioprocessingtappreparecallback). The code handles planar and interleaved float buffers, validates channel counts and byte lengths, and does not force the tap rate to the hardware rate. Oversized requests fail pitch rendering or bypass float processing without overrunning the scratch buffer. No stale-format defect was established under that contract.

Apple's [tap callback contract](https://developer.apple.com/documentation/mediatoolbox/mtaudioprocessingtapprocesscallback) allows short source reads and requires continuous processed samples. The bridge now copies each returned segment into owned storage before requesting more, because source pointers need not survive another callback. It still pads after EOF or a zero-frame read, and preserves source errors. This fixes avoidable gaps without changing pitch, rate, route preferences or Opus selection.

Apple exposes [the Opus format identifier](https://developer.apple.com/documentation/coreaudiotypes/kaudioformatopus), but that does not guarantee every container and output route. [WebKit bug 307632](https://bugs.webkit.org/show_bug.cgi?id=307632) records that AudioFile could not read Opus in MP4 and switched to AVAssetReader. It concerns a different API, not Bluetooth crackling in AVPlayer. An [Apple forum report](https://developer.apple.com/forums/thread/781313) describes AirPods startup pops with a time-pitch node at zero cents using MP3; Apple requested a reproducer. It does not establish constant Opus noise. No confirmed public Apple decoder bug matching this report was found.

The playback event log records session category, mode, options, input/output port types, sample rate and I/O buffer duration on activation and route changes. Tap preparation records its rate, channels, maximum frames, format ID, flags, bit depth and bytes per frame. Logs omit port names and device identifiers. The render callback does not write log events. Read-only Sentry queries on 2026-11-06 found no unresolved rc8 Opus or Bluetooth issue; audio matches were Android/desktop. Latest iOS hang/fatal events did not establish an Opus or tap failure. Crash reports do not measure audio underruns.

### Next device check and maintainer decision

The next discriminating test is the exact same remuxed MP4 on the same iPhone and Bluetooth headphones through an AVPlayer with no `audioMix`, at rate 1. If it plays cleanly, the app's tap/pitch/gain path leads. If it still crackles, Apple's Opus decode or downstream route conversion leads. Failure to open the file is inconclusive. Use the exported playback log to identify progressive versus HLS AAC and the actual output port/rates. The maintainer must provide or run this untapped probe; EQ off in the shipping app is not that test.

If noise persists after the callback fixes and the untapped probe implicates native Opus playback, Audio quality MP4 is the smallest already available mitigation, supported by the tester's clean AAC result. Automatic Bluetooth fallback would need a maintainer decision and a route-change policy. Connecting Bluetooth during Opus would cancel incompatible preloads/crossfades, resolve AAC at the current position, preserve playback intent and keep AAC until a later item or explicit quality change. Disconnecting must retain the existing pause behavior. Resolution failures must remain visible. Nothing in this investigation adds that policy.

Bundled libopus decoded off the render thread into float PCM would bypass Apple's Opus decoder. A whole-file PCM CAF or supported PCM-in-MP4 path could retain AVPlayer and the existing tap, at the cost of startup time and much larger storage. This capture alone needs about 108 MB as float PCM. CAF is safer to prototype than assuming PCM-in-MP4 support. AVAudioEngine with scheduled PCM buffers supports bounded decoding but requires new seeking, timing, background playback, crossfade and rate/pitch integration. Neither option guarantees a fix for downstream resampling or tap defects. Do not start that rewrite without the untapped probe and a maintainer decision.

macOS CI must compile `:shared:compileKotlinIosArm64` and `:shared:compileKotlinIosSimulatorArm64`, run `:shared:iosSimulatorArm64Test`, and build the framework and Swift host. It must confirm the EQ snapshot/cancellation, short-read continuity, EOF/no-progress/error handling, normalization, buffer-layout and pitch tests. Linux cannot compile these cinterop-backed iOS targets or verify Bluetooth audio. Device checks must confirm the callback fixes, route changes, seeks and EOF before calling the crackling resolved.
