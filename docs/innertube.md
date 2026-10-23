# InnerTube and playback clients

InnerTubeX, the YouTube streaming engine, lives in its own repository and is pinned with `innerTubeXVersion` in `gradle.properties`. This page covers how Metrolist uses it and how to test it against live YouTube.

## Player transforms

The default hosted dependency is `com.github.MetrolistGroup.innertubex:innertubex:v0.11.2`,
which uses `com.github.MetrolistGroup.quackjs:quackjs:0.1.0` for player signature and
throttling transforms. It no longer bundles QuickJS natives or the EJS runtime.
Unsupported transforms fail closed rather than returning an unchanged cipher value.

Metrolist no longer installs persistent preprocessed-player cache callbacks or warms
EJS at startup; those library APIs are compatibility no-ops. Existing EJS cache files
are left on disk untouched. Other playback caches and WebView/PO-token/BotGuard
attestation are unchanged: QuackJS replaces player transforms only.

The default build resolves hosted artifacts from JitPack. For library development,
`-PuseLocalInnerTubeX` still substitutes the sibling `../innertubex` composite build;
`-PuseMavenLocalInnerTubeX -PinnerTubeXVersion=<local-version>` enables Maven local.
These opt-ins are mutually exclusive and are not required for normal builds.

To test the full source dependency chain, add `-PuseLocalQuackJS` alongside
`-PuseLocalInnerTubeX`. InnerTubeX then substitutes its QuackJS dependency with
the sibling `../quackjs` checkout; hosted dependency pins remain unchanged.

## Content countries

Country choices come from the platform ISO country catalog, rather than available
locales, which also include macroregions such as Europe (`150`). YouTube rejects
those macroregions in the request's `gl` field. Previously saved non-country
selections reset to System when applying the content locale, using the system
country and the existing region cache invalidation. On JVM platforms, a missing
system country or a system macroregion uses the system locale's CLDR likely
country. Valid explicit countries and the content language remain unchanged.

## Response decoding and parser benchmark

Playlist pages mark offline fallback data with `isOffline`. These pages contain only
tracks available on the device; they must never replace complete cached playlist
membership. Liked-song synchronization passes `allowOfflineFallback = false` so a
downloaded subset cannot become the account's authoritative likes list.

Metrolist's bounded `bodyLimited<JsonObject>()` path builds a selective DOM directly
from the response text. It omits only `trackingParams`, `clickTrackingParams`,
`loggingContext`, and `loggingDirectives`. Menus, unknown fields, continuations,
feedback tokens, playlist occurrence IDs, and playback endpoints remain intact.
Skipped values are still syntax-checked; unusual syntax or nesting beyond the fast
reader's 128-level limit uses the existing kotlinx.serialization decoder. Other
typed response decoders and InnerTubeX are unchanged. The bounded response string
is still allocated; this is not streaming HTTP decoding.

Item flags and playlist editability inspect JSON keys/values without serializing
renderers or responses. A normal typed playlist header no longer implies editability
merely because its Kotlin `toString()` includes a null editable-header property.
Vote extraction visits the response once and preserves row-menu precedence over
global buttons, explicit-target validation, and nested-row precedence.

Episode detail tiles (`MPED<videoId>` and episode detail page types) decode as
playable episodes with the underlying video ID. This keeps Home and Speed Dial
taps on the episode playback path instead of opening an empty generic browse page.

Search top-result cards retain both badge arrays before content filtering, using
the same conversion for flat search and search summaries. Linked artist and album
names take precedence over date heuristics (for example, an album named `1989`).
Multi-row episode durations accept clock text from playback progress or fixed
columns; the progress separator is optional.

Search, browse, account parsing, vote reconciliation/typed browse conversion, and
podcast page transformations use `responseDecodeDispatcher`. Podcast flows dispatch
individual transformations rather than using `flowOn`, preserving the no-prefetch
contract and `first()` behavior.

`YouTubeJsonBenchmarkTest` compares the selective tree, items, browse results,
continuations, flags and votes against the stock decoder and legacy flag/vote
algorithms using literal JSON fixtures embedded in the existing API tests. Invalid
typed browse shapes must fail on both paths. It does not need credentials or network
access. The opt-in timing test is skipped by default:

```bash
RUN_YOUTUBE_JSON_BENCHMARK=true ./gradlew :shared:desktopTest \
  --tests 'com.metrolist.shared.api.YouTubeJsonBenchmarkTest' --rerun-tasks
```

The harness reports median wall time and JVM thread-allocated bytes over seven
samples after warmup. It measures the existing fixture batch, 1,000 repeated
fixture rows, and a separately labelled synthetic telemetry-heavy case. Flag
and vote passes are measured separately. Results are printed in the Gradle XML
test report; timings are diagnostic, not CI thresholds. There are no captured
production response files in this corpus, so device profiling and fresh
authenticated response coverage remain necessary before broader field pruning.

Local JVM measurements on 2026-10-20 (JDK 25, median per batch; decimal bytes):

| Workload | Before, µs / allocated bytes | After, µs / allocated bytes |
| --- | ---: | ---: |
| Decode 101 existing fixtures | 320 / 489,777 | 343 / 459,017 |
| Decode 1,000 repeated fixture rows | 481 / 2,440,081 | 492 / 2,462,593 |
| Decode 1,000 rows with synthetic telemetry | 1,249 / 5,264,081 | 1,329 / 2,574,593 |
| Extract flags from 1,000 fixture rows | 854 / 7,100,625 | 266 / 259,905 |
| Extract votes from 1,000 fixture-based rows | 399 / 928,857 | 251 / 517,521 |

Selective decoding trades roughly 6–7% more time for reduced allocation in the
fixture/telemetry batches; it saves about 51% allocation in the telemetry stress
case. Without telemetry, the repeated-row case allocates about 1% more. The main
measured CPU gain is removing renderer serialization for flags. These separate
microbenchmarks do not establish end-to-end request latency or device frame gains.

## Synced playlists and offline snapshots

Opening a stored YouTube Music playlist on Android keeps its local songs visible
while the shared playlist loader fetches every continuation. Only a successful,
complete remote result replaces the stored membership; scrolling is not required
to finish syncing. Playlists opened before they are stored still load incrementally.
The iOS mobile playlist screen also shows complete stored membership before its
background refresh and keeps it visible if that refresh fails or returns an offline
subset. A stored playlist without cached songs shows its first page, then finishes
and saves the remaining pages in the background. Playlists that are not stored still
load continuations as the user scrolls.

`PlaylistPage.isOffline` identifies a local snapshot, including fallback after a
network failure. These snapshots contain only locally available songs and must
never replace the full stored playlist or its remote count. Local playlist lookup
accepts the database ID and either form of the YouTube browse ID (`PL…`/`VLPL…`).
`PlaylistSyncTest` covers full continuation loading, failed-sync cache retention,
duplicate occurrences, and offline refreshes with both network states.

## Uploaded songs

The complete library load includes `FEmusic_library_privately_owned_tracks`, with
explicit WEB_REMIX account authentication regardless of the general browse-login
preference. It drains upload shelf continuations before marking the result complete.
Both `musicShelfContinuation` and `musicPlaylistShelfContinuation` are supported;
HTTP failures and account changes must not become successful empty upload lists.
`LibraryViewModel` persists these tracks for `SongDao.uploadedSongsByNameAsc()` and
retains known upload flags/entity IDs when another library row omits them.

General search, browse, history and queue parsing recognize
`MUSIC_VIDEO_TYPE_PRIVATELY_OWNED_TRACK`. Responsive upload rows use the upload
parser, including menu queue-target IDs and deletion entity IDs. `SongItem` carries
that flag through database/history mapping and serialized queues. The content-hints
mapper also recognizes the type in older snapshots that explicitly stored a false
flag. Uploads cannot switch to a catalogue recording or music video; the stream
resolver enforces audio-only extraction before caching and preserves the upload hint
through refreshes and client retries, including callers that request video mode.

InnerTubeX v0.11.2 already uses account-first watch configuration for upload hints,
restricts upload client selection and attaches account cookies to allowed media URLs.
It skips embedded playback for uploads. These dependency paths are unchanged.
The Prism #101 diagnosis informed this investigation (GPL-3.0-or-later;
[Prism source](https://github.com/Yigder/Prism/tree/498965a9a3031ac3864051a334a0025334ba6a29)); no Prism code was copied or executed.

Android and desktop upload screens already fetch uploads again after a successful
transfer; this is an uncached request. Transfer acknowledgement does not establish
when YouTube finishes processing a file. No processing poll, brand-account override,
or speculative header change is added. Real-account confirmation is still required
for visibility immediately after upload, account selection and CDN playback. In
particular, files reported absent from music.youtube.com itself are not explained
by the library-sync/parser fixes. See [test-fixtures.md](test-fixtures.md) for the
limits of the offline response evidence.

## Client catalog

The retained SABR catalog has six end-to-end validated automatic fallbacks: `ANDROID_VR_SABR`, `WEB_REMIX_SABR`, `WEB_SABR`, `TVHTML5_SIMPLY_SABR`, `MWEB_SABR` and `WEB_SAFARI_SABR`.

- `ANDROID_VR_SABR` is a signed-out fallback for normal songs.
- `WEB_REMIX_SABR` passed normal, made-for-kids and age-restricted playback without a PO token.
- The other Web SABR profiles need compatible webpage attestation before they can be picked automatically.

The 2026-08-13 Android playback benchmark disabled every profile that passed none of its normal, made-for-kids and age-restricted cases: `TVHTML5`, `WEB_SAFARI`, `VISIONOS_SABR`, `TVHTML5_SABR`, `ANDROID`, `ANDROID_SABR`, `IOS`, `IOS_SABR`, `IPADOS`, `TVHTML5_SIMPLY_EMBEDDED_PLAYER`, `ANDROID_MUSIC` and `ANDROID_CREATOR`. Re-run the playback matrix below before re-enabling one.

iOS playback requests audio for every track, including music videos and video episodes. Its controller does not render video; passing the source item's video flag to extraction unnecessarily excludes audio clients such as `VISIONOS_0_1`. The shared content-hints mapper accepts an explicit video requirement while preserving content metadata. iOS downloads already request audio separately.

## PO tokens and attestation

Web SABR needs a video-bound GVS token minted from a current webpage attestation challenge.

- Android and desktop pair the challenge with `EVENT_ID` from the same YouTube page before initializing BotGuard.
- The video-bound token is used only in the SABR streamer context. Profiles that require player attestation mint a separate visitor-bound token.
- Desktop advertises `WEBPAGE_ATTESTATION` only while its hidden, app-owned WebView runtime is mounted. Systems without a supported embedded WebView keep generic sidecar tokens only.
- For external-provider development, pass both `-DinnerTubePoTokenProviderUrl=http://127.0.0.1:<port>` and `-DinnerTubePoTokenProviderCapabilities=WEBPAGE_ATTESTATION`, or the matching environment variables. Only declared Web capabilities are accepted, and non-loopback or HTTPS override URLs are rejected.

## Playback failure reporting

Playback reporters exclude expected availability failures, including
`EXPLICIT_UNSUPPORTED`, and recognized transient connectivity errors from Sentry.
Ktor timeouts use type checks so Android release obfuscation cannot defeat the filter.
Playback still exposes those failures to the caller. Unclassified extraction,
cipher, HTTP and client-lifecycle failures remain reportable for diagnosis.

## Artist radio

Artist radio resolves the artist header's `startRadioButton` endpoint before calling
`/next`, preserving its playlist ID, parameters and optional seed video. Channel IDs
cannot be converted into radio playlist IDs. A missing or disabled radio button does
not start a queue.

Token-generation callbacks keep a result object for their own request. Cancelling
Kotlin polling leaves the WebView promise running, so a late callback must not
replace the next request's result. Run `node --test scripts/test_page_bound_po_token.mjs`
to test both completion orders and late success/failure without a WebView or network.

SABR spool reads treat a gap before an already downloaded range as an incomplete
stream even when the total content length is unknown. Reporting EOF there would
silently truncate playback; `SabrInputStreamTest` covers the error and seek recovery.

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

## Incremental browse APIs

`YouTubeRepository.getPlaylistPages(playlistId, applyContentFilters = true)` is a cold
`Flow<PlaylistPage>`. It fetches the first page on collection; `playlistPages(initial,
applyContentFilters = true)` starts with an existing cursor without fetching it again.
Each emission contains only that page's sections and songs, plus the remaining cursor.
The first emission is the supplied initial page, which may already contain several pages.
Playlist deltas are not globally deduplicated; merge occurrences by `(id, playlistSetVideoId)`,
not song ID alone.
There is no prefetch: `first()` does not request a continuation. Collection propagates
request errors, session changes and cancellation. Retain the last successful cursor to
resume with `playlistPages(cursor).drop(1)`. Album continuation deltas contain raw rows;
use the existing cumulative `continuePlaylistPage` for album track decoration, or
`completePlaylistPage` to decorate and persist the final aggregate. Full loads append
pages once; interactive cumulative cursors remain immutable.

`getPodcastPages(podcastId, savedEpisodes = emptyList())` is a cold `Flow<PodcastPage>`
that emits the initial page and then only new episodes, deduplicated by episode ID.
It does not fetch saved membership: supply a saved-episode snapshot when needed.
Continuation emissions retain podcast metadata and report the loaded episode count.
Errors propagate; `getPodcast` remains the compatibility API that fetches saved membership,
loads all episodes and keeps partial results after an ordinary continuation failure.

`getBrowsePageData(browseId, params = null, title = null, loadAllPages = false)` and
`getHomeSectionsContinuation(token, isPersonal = false, loadAllPages = false)` return
without following shelf cursors. The default remains `true` for existing callers.
Use `getBrowseShelfContinuation(token, setLogin)` to fetch one shelf page as
`YouTubeDataPage<YTItem>`; append its items and retain its continuation. Pass the same
login policy as the originating browse. Empty shelves with cursors are retained.
Bounded legacy shelf loads now keep the next cursor (including after a failed request).

`addPlaylistToPlaylist(playlistId, sourcePlaylistId): Result<Unit>` performs one queued,
session-checked server mutation and notifies playlist observers only after acknowledgement.
The YouTube import path uses it only for complete, unchanged source selections without
source duplicates or destination overlap. Other selections use existing per-song imports.
Source loading includes playlist songs and podcast episodes while excluding suggestion shelves.
A failed copy refreshes destination membership before fallback, so an applied mutation
with a missing acknowledgement is not blindly repeated.

Android Home/Library collection playback and automotive voice playlist playback retain
an initial `PlaylistPage` and let the queue coordinator fetch continuations. Continuation
insertion preserves duplicate occurrences and the original order when shuffle is disabled.
Recommendation bootstrap waits until that cursor is exhausted, so generated tracks cannot
delay the remaining playlist pages. Ordinary single-song playback uses a finite queue and
respects Auto load more; the explicit Start radio action still loads an initial mix.
Queue rows display the localized source label, including generated mix additions.
Desktop automatic recommendations also respect Auto load more, including in-flight responses.
At the queue's end, manual Next can request recommendations when enabled. Desktop radio
retains its continuation and skips duplicate or filtered pages with a bounded request loop.
Automotive browse pages convert only their requested slice and resolve selected occurrence
indices against the latest parent queue snapshot.

Android podcast screens consume `getPodcastPages` on viewport demand using locally saved
episode membership. Whole-show actions still complete the episode stream. Listen Together
guest requests and Device Connect queue replacements still need a complete wire snapshot;
there is no cursor or continuation acknowledgement in those requests. Superseding a collection
request cancels its pending fetch.

Opening Android playlist/album menus reads persisted download completeness without browsing
YouTube. Unknown or incomplete membership does not claim the collection is fully downloaded.
Removing a known downloaded collection uses cached membership, including while offline.
Single-song playlist edits use occurrence IDs and refresh the first page after success rather
than draining the old cursor; a missing cached occurrence invalidates the cached total.

Mobile playlist screens keep a cumulative cursor in `PlaylistPageLoader`: the first page
renders before continuations, scrolling requests another page, and search or full-queue
actions finish that same cursor. Desktop Browse retains both shelf and outer cursors and
requests one page at a time, with the originating login policy and retryable errors.
Opening playlist/album menus does not fetch their remote track inventory.

`getAlbum(..., applyContentFilters = false)` retains the loaded album's tracks and
recommendations for consumers that apply filters locally. `AlbumViewModel` uses this
source so unblocking content restores it without another request, including offline.
The repository still applies content filters by default; album bulk actions also filter
the current track selection.

Home reads the account-matched persisted library snapshot maintained by `LibraryViewModel`;
it does not enumerate the remote library itself. Android owns one LibraryViewModel at
its app root and passes it to LibraryScreen so snapshot refresh does not wait for a visit
to that tab. Library updates reapply Speed Dial and
desktop shelf exclusions. Optional Last.fm work runs independently with a five-minute
username cache. Chip pages use a six-entry LRU and two-minute freshness window; session,
locale and explicit refreshes invalidate them. Stricter blocks and content filters apply locally; relaxing them triggers a coalesced
refresh because API results may
already have been filtered. Speed Dial artwork reuses library thumbnails and remembers
successful missing/stale-pin repairs for one day in `speedDialArtworkRefreshTimes`.

`setEpisodeSavedWithToken(episodeId: String, saved: Boolean,
playlistSetVideoId: String? = null): Result<String?>` returns the added playlist-entry token
when supplied by YouTube. The existing `setEpisodeSaved` retains its `Result<Unit>` API.
Saving an episode publishes locally after the mutation without fetching saved membership.
When removing an episode without a token, paging stops at the first matching saved entry.
Podcast synchronization writes batches of 100 inside database transactions and preserves
existing playback progress, custom metadata and library timestamps.


## SABR source ownership and Android buffering

`SabrInputStream.shareCachedDataFrom(source: SabrInputStream)` replaces the old
byte-copy API. Only an unopened replacement may acquire storage, and the caller
must verify the same encoded representation (`PlaybackResource.hasSameSabrAudio`
on Android). The file backing is reference-counted; each stream keeps its own
cursor, cached-range snapshot, producer, clock and failure state. Later writes do
not publish ranges into the other stream. Closing either owner leaves the other
usable; the last release closes and deletes the file. Creation is lazy on the
reader/producer thread. Android uses `closeAsync(): Job` to cancel reads immediately
and dispose the backing on IO; ordinary `close()` remains synchronous on desktop.

Android suspends the SABR video producer when no surface is attached. An initial
merged-source container probe must finish before suspension so it cannot block
audio preparation. Prepared next-track video is also suspended after warmup.
Attachment restarts from the audio clock with the existing seek preroll and retains
cached bytes. Hidden video no longer follows the advancing audio clock. Test
screen-off playback, attach after seeking while hidden, and detach during a
quality replacement together; pending reads must survive intentional suspension.

Direct Media3 range requests cap their existing resolver limit to four seconds of
encoded bytes, using the audio/video bitrate or content length and duration. Missing
rate metadata preserves the resolver limit. Manual Next (including selection of
the immediately following queue item at position zero) tries the ready preload
through `AndroidPlaybackPlayer.consumePreloadedNext` before starting a new request.
`AndroidQueueTransitions` owns that callback so promotion retains selected
counterpart metadata and clears its preload bookkeeping.

Media3 1.11.1 still needs dynamic scheduling disabled for accurate lyric positions:
its `ExoPlayerImpl.getCurrentPositionUsInternal` only estimates position while
sleeping for offload. The [upstream fix](https://github.com/androidx/media/issues/3286)
was postponed beyond 1.11. Hardware offload remains disabled: the preferred libopus
renderer produces PCM, and settings changes require a safe transition back from
encoded output to the EQ/normalization/silence/tempo chain. Capability and power
benefit must be established on actual formats and devices before changing this.
The crossfade envelope continues following outgoing rendered position; evaluating
it in the existing processor before silence skipping and Sonic would count decoded
rather than rendered samples, with independently queued output in each player.
Android applies that envelope through each ExoPlayer's output volume, including
before starting the incoming player. The normalization processor only applies the
static loudness boost: baking the fade into PCM leaves preloaded audio unfaded and
delays later gain changes until the queued audio has drained.
