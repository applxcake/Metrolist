# InnerTube and playback clients

InnerTubeX, the YouTube streaming engine, lives in its own repository and is pinned with `innerTubeXVersion` in `gradle.properties`. This page covers how Metrolist uses it and how to test it against live YouTube.

## Client catalog

The retained SABR catalog has six end-to-end validated automatic fallbacks: `ANDROID_VR_SABR`, `WEB_REMIX_SABR`, `WEB_SABR`, `TVHTML5_SIMPLY_SABR`, `MWEB_SABR` and `WEB_SAFARI_SABR`.

- `ANDROID_VR_SABR` is a signed-out fallback for normal songs.
- `WEB_REMIX_SABR` passed normal, made-for-kids and age-restricted playback without a PO token.
- The other Web SABR profiles need compatible webpage attestation before they can be picked automatically.

The 2026-08-13 Android playback benchmark disabled every profile that passed none of its normal, made-for-kids and age-restricted cases: `TVHTML5`, `WEB_SAFARI`, `VISIONOS_SABR`, `TVHTML5_SABR`, `ANDROID`, `ANDROID_SABR`, `IOS`, `IOS_SABR`, `IPADOS`, `TVHTML5_SIMPLY_EMBEDDED_PLAYER`, `ANDROID_MUSIC` and `ANDROID_CREATOR`. Re-run the playback matrix below before re-enabling one.

## PO tokens and attestation

Web SABR needs a video-bound GVS token minted from a current webpage attestation challenge.

- Android and desktop pair the challenge with `EVENT_ID` from the same YouTube page before initializing BotGuard.
- The video-bound token is used only in the SABR streamer context. Profiles that require player attestation mint a separate visitor-bound token.
- Desktop advertises `WEBPAGE_ATTESTATION` only while its hidden, app-owned WebView runtime is mounted. Systems without a supported embedded WebView keep generic sidecar tokens only.
- For external-provider development, pass both `-DinnerTubePoTokenProviderUrl=http://127.0.0.1:<port>` and `-DinnerTubePoTokenProviderCapabilities=WEBPAGE_ATTESTATION`, or the matching environment variables. Only declared Web capabilities are accepted, and non-loopback or HTTPS override URLs are rejected.

## Live tests

Tests in `shared/src/desktopTest/kotlin/com/metrolist/shared/youtube/innertube/` that start with `Live` hit real YouTube. They are skipped unless explicitly enabled, and they never run in CI.

Provide the token text exported by the app's token login screen, base64-encoded, as `INNERTUBE_TOKEN_BASE64` in the environment or `local.properties`. Use `-DinnerTubeSignedOut=true` for signed-out runs.

```bash
# Per-client player matrix; by default fails only when a stream has no usable client
./gradlew :shared:desktopTest --tests '*LiveInnerTubeClientMatrixTest' -DrunLiveInnerTubeClientTests=true

# Strict: also fail on every individual client/stream incompatibility
./gradlew :shared:desktopTest --tests '*LiveInnerTubeClientMatrixTest' -DrunLiveInnerTubeClientTests=true -DfailLiveInnerTubeClientFailures=true

# Signed-in, read-only repository parser smoke suite
./gradlew :shared:desktopTest --tests '*LiveYouTubeRepositorySmokeTest' -DrunLiveInnerTubeClientTests=true

# Player request benchmark; a failed first probe is reported once and skips remaining iterations
./gradlew :shared:desktopTest --tests '*LiveInnerTubeClientBenchmarkTest' -DrunLiveInnerTubeClientBenchmarks=true -DinnerTubeBenchmarkIterations=5

# Real audio playback: every catalog client plays three URLs for 90 s with forward/backward seeks
./gradlew :shared:desktopTest --tests '*LiveInnerTubePlaybackMatrixTest' -DrunLiveInnerTubePlaybackMatrix=true

# Signed-out playback matrix
./gradlew :shared:desktopTest --tests '*LiveSignedOutPlaybackMatrixTest' -DrunLiveSignedOutPlaybackMatrix=true
```

Each `-D` flag also has an environment-variable form, such as `RUN_LIVE_INNERTUBE_CLIENT_TESTS=true`.

- The matrix and benchmark use two normal, two explicit and two kids music URLs. They print the client, content type, stream, iteration, status, audio format counts and timing as they go.
- To avoid rate limiting, runs wait at least 10 s between stream probes and 20 s between client/type groups. You can raise these limits but not lower them, using `-DinnerTubeStreamDelaySeconds` and `-DinnerTubeGroupDelaySeconds`.
- The playback matrix runs SABR clients first and waits at least 20 s between cases. It writes a sanitized HAR-compatible trace to `shared/build/reports/live-innertube/client-playback-matrix.har.json`. Supply exactly three distinct URLs with `-DinnerTubePlaybackUrls=<a>,<b>,<c>`, or narrow a follow-up run with `-DinnerTubePlaybackClientFilter=<c1>,<c2>` and `-DinnerTubePlaybackStreamOrdinalFilter=1,2,3`. Per-client failures are reported without stopping, unless `-DfailLiveInnerTubeClientFailures=true` is set.
- Reports are written under `shared/build/reports/live-innertube/`.
