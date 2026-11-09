# InnerTube integration

## Dependency development

InnerTubeX lives in [its own repository](https://github.com/MetrolistGroup/innertubex). `innerTubeXVersion` in `gradle.properties` pins the hosted JitPack artifact. Normal app builds do not need a source checkout.

For local dependency work, use one of these mutually exclusive options:

- `-PuseLocalInnerTubeX` substitutes the sibling `../innertubex` composite build.
- `-PuseMavenLocalInnerTubeX -PinnerTubeXVersion=<local-version>` uses Maven local.

With the composite build, add `-PuseLocalQuackJS` to substitute InnerTubeX's QuackJS dependency from `../quackjs`. These flags do not change hosted pins.

QuackJS handles player signature and throttling transforms. Unsupported transforms fail closed. It does not replace WebView/PO-token/BotGuard attestation. The old EJS startup and cache APIs are compatibility no-ops; existing EJS cache files remain untouched.

## Repository and pagination rules

App callers use `YouTubeRepository` under `shared/src/commonMain/kotlin/com/metrolist/shared/api/`. Preserve these behaviors when changing loading or synchronization:

- Artist browse failures retain available offline data. Without offline data, propagate the original failure and show its HTTP status or exception type through the shared page-error message. Log the browse/response stage and status without response bodies or request credentials.
- `getPlaylistPages` and `playlistPages` are cold flows without prefetch. `first()` must not request a continuation. Retain the last successful cursor to resume through `playlistPages(cursor).drop(1)`.
- History pagination fetches at most four continuation branches concurrently, including when traversing the full history without a request-count cap. Cancellation stops the active batch and queued branches.
- Imported history stores absolute date-bucket labels in the request locale and a separate server row order. Relative headings resolve to calendar dates (including locale week boundaries); month headings stay month-only. Android and desktop normalize Unicode decimal year digits before parsing localized month names. Refresh repairs token-matched remote rows without overwriting measured local timestamps. These labels remain valid offline and are refreshed in the current content locale on synchronization.
- Remote date buckets are excluded from hourly charts, even when listening duration is known; they still count in daily and total statistics. Legacy imports with neither a measured listening duration nor a date label also omit exact elapsed-time labels and hourly counts. Synchronization replaces their estimated timestamps with date buckets under the same repair policy.
- Each playlist emission contains a page delta. Preserve duplicate occurrences using `(id, playlistSetVideoId)`, not song ID alone. Album deltas need the existing cumulative/final decoration helpers.
- Consumers of the same playlist cursor share its successful continuation delta. Failed or cancelled requests leave the cursor retryable, and session checks still apply to reused results. Android playlist search playback in Original order starts from the loaded unfiltered queue and passes the cursor to playback; global sorts and synchronized queues still wait for completion.
- `getPodcastPages` emits episode deltas deduplicated by episode ID. It follows every distinct forward continuation token, including multiple branches in the first or later responses. Pending and consumed tokens travel with each page so scroll requests and retries retain sibling branches without repeating completed ones. Supply saved membership when needed; it does not fetch that membership itself. Request errors, account changes and cancellation must propagate. Android and desktop use `PodcastPager` to publish the first page immediately, fetch one continuation at a time near the list end, and retain loaded rows and the failed cursor for explicit retry. Saved membership loads concurrently. First pages are cached for five minutes (at most eight shows), keyed by account/session and locale; saving a show invalidates its entry. Continuation decoding runs off the UI thread. Screen loaders reject continuations after a session change. Whole-podcast actions still load all episodes. `getPodcast` retains collected episodes and a non-null continuation after a pagination failure; shared mobile shows Retry and passes that partial page back as `initialPage` to resume the failed continuation.
- Pass `loadAllPages = false` to `getBrowsePageData` or `getHomeSectionsContinuation` for interactive shelf loading. Their defaults remain `true`. Fetch shelf continuations with the originating login policy and retain retryable cursors.
- Home Listen Again expansion uses the source section's browse ID and parameters. On mobile, a shelf populated from local listening history opens its local items without a browse request.
- `PlaylistPage.isOffline` marks an incomplete local snapshot. Never replace full stored membership, remote counts or account likes with it. Liked-song sync disables offline fallback. Stored playlists replace membership only after a successful complete load.
- Authenticated browse and next responses reconcile explicit song votes. A disliked vote with a parsed song row stores its metadata alongside local dislike data. The `VLLM` liked-song refresh does not enumerate previously disliked songs; a fresh install discovers only dislikes exposed by responses it browses. Settings therefore has no disliked-song list. Disliking and removing dislikes from song menus and the player still sync votes, and disliked songs remain excluded from playback, queues, recommendations and statistics.
- A playlist queue finishes its continuations before adding recommendations. Android playlist Shuffle completes the playlist before starting the queue, including when launched from a playlist card, so it picks from every song; a failed continuation leaves it unstarted so it can be retried. Respect Auto load more, including in-flight results. Listen Together guest requests and Device Connect replacements still require complete wire snapshots.

Home retains card shelf collections and their child tracks using existing cards. It accepts ordinary and immersive carousel wrappers and retains their header strapline, thumbnail, browse endpoint, positive `numItemsPerColumn` and shelf continuation. Compact responsive shelves keep song rows even when every item is a video. API recommendation shelves retain response order after Speed Dial; local fallbacks follow them. Quick picks has an ordered Play all action. Home cards retain full playlist subtitles and available podcast metadata, and show numeric video/episode duration badges. Other pages keep their existing card defaults. See [the Home parity audit](home-parity-audit.md) for evidence and unverified rich preview panels.

Home cache identities exclude visitor data while content-region override suppresses it. A pending Home response can accept the initial visitor publication only through InnerTubeX's session compatibility check. Account, locale and browse-policy changes still invalidate responses.

Android and shared mobile/iOS Home show only saved `AlbumItem` music entries in API library shelves, including EPs and singles represented by that model. The published Home state observes `albumsLikedByCreateDateAsc()`, the bookmarked-album query used by Library Albums and populated by library sync. Bookmark changes filter cached cards without another Home request. Raw API sections stay cached so saving an album can restore its card. Podcast shows and episodes remain in separate podcast library shelves, including "Your shows", through merging, pagination and cache restoration. Podcast items cannot appear in a mixed music-library shelf. Their headers open the source browse endpoint. `shelfNavigationEndpoint()` reads the title endpoint or the header's `moreContentButton.buttonRenderer.navigationEndpoint`; its `browseEndpoint.browseId` becomes `HomeSection.browseId`. The visible-shelf projection matches the `FEmusic_library` prefix, never the localized shelf title. It preserves item order and section metadata, hides shelves without eligible items, and also filters restored Home shelves. Music-library headers open the existing Library Albums filter, including when fewer than four albums remain. Other shelves and general browse responses retain their items. Desktop Home continues to exclude library sections.

`HomePageParsingTest.homeLibraryShelfKeepsOnlyAlbumsWithoutMatchingItsTitle` uses synthetic reduced Home renderers with both endpoint locations, a Spanish library title, mixed item types, an album-free library shelf and an unrelated mixed shelf with the English library title. It checks initial responses, continuations and restored visible sections. No signed-in Home response was captured for this fixture.

Radio queues on Android, desktop and iOS retain the last 500 suggested song IDs in memory across queue replacements. They prefer unseen candidates and try up to two more pages after finding only recent suggestions. Empty or fully filtered pages can advance within an overall ten-page limit per selection. Exhausted or failed continuation searches reuse eligible recent songs, oldest first, so a limited candidate pool does not leave the queue empty. Only accepted suggestions enter this history; restarting the playback controller clears it.

Browse pages and Home continuations load up to three independent shelves concurrently, including shelves nested in item sections. Each shelf follows its own cursors in order and keeps its page limit and failed cursor for retry. Results retain the response's shelf order even when requests finish out of order. Interactive browse pages on Android, desktop and iOS request only the first page. They resume shelf cursors before outer cursors, keep failed cursors for Retry and preserve shelf order.

Podcast rows and browse cards show Played from existing episode history or a positive saved playback position. A saved position and known duration add a progress bar; history alone does not imply completion. The shared database projection is observed only while episode indicators are visible. Android and desktop show a podcast skeleton before the first page, a bottom loading indicator during pagination, and a retry row on errors.

Podcast pages retain the episode subtitle and playback duration text supplied by YouTube, including localized dates and units in either `runs` or `simpleText`. Display does not depend on recognizing English metadata; numeric durations remain separate for playback and progress indicators.

Playable search card subtitles put a localized row type before the first bullet. Remove that segment before parsing artist and album metadata, preserving navigation endpoints on the remaining runs. Ordinary rows and radio or queue bylines do not use that prefix rule. Fresh queue metadata repairs synthetic history artists on the next history write. Refetch metadata replaces saved artist associations; existing offline metadata needs that refresh before it can change.

Offline loading checks use `PodcastPagerTest` and `PodcastContinuationTest`: first-page demand makes one request without prefetch, duplicate demand cannot overlap requests, retry requests only the failed cursor, and a warm first-page cache makes no browse request. These are deterministic request-count and simulated-latency checks, not measurements of live YouTube or device rendering time.

Desktop keeps cached liked songs visible during refresh. With no cached likes, it displays page previews while loading; only a complete successful refresh replaces saved membership. Full-collection actions wait for completion. Partial likes cannot be reordered, and local votes made during loading are preserved.

Desktop publishes the first page of an uncached playlist while completing it in the background. Full-playlist playback, shuffle and download actions wait for completion; the cache is replaced only after all pages succeed. Android publishes the first page of saved remote playlists without draining continuations. It keeps stored membership until the last page succeeds and completes paginated playlists before presenting a global sort.

Liked-song refreshes retain pending likes and unlikes until a complete playlist response confirms membership or absence. HTTP success and row votes alone do not confirm the playlist change. Cached, downloaded and history songs use the same shared like state and video IDs as remote rows; liking does not require a song-table entry. Signed-out likes persist locally without sending votes.

Automatic liked-song refreshes reuse a complete successful scan for five minutes per account and session, including session restore, collection entry and Android Auto root requests. Local membership changes invalidate freshness. Pending votes still flush and require playlist confirmation before a scan becomes fresh. Pull-to-refresh and downloaded-playlist reconciliation force a scan. Failed, partial and cancelled scans remain stale.

Date Added uses a persisted recency sequence, independent of remote refresh order and manual reordering. Existing snapshots seed recency on upgrade; newly discovered remote likes are prepended in server order because the API does not supply historical like dates.

Previously saved local-only albums can be recovered from the album menu with **Save to YouTube Music** on Android, desktop and iOS while signed in. This explicitly saves the album to the selected account using fresh canonical metadata and repairs its artist associations. Recovery preserves the bookmark date and stored tracks; failed metadata or save requests leave local data unchanged. Library refresh remains a download/reconciliation operation, so it does not silently restore albums intentionally removed from the account.

A complete successful authenticated library refresh removes bookmarks for remote playlists absent from the feed, including restored database rows with no sync history. Local-only playlists, saved membership and downloaded audio remain intact. Partial or failed refreshes cannot confirm removals.

Authenticated playlist browse and content edit HTTP 404 responses remove the remote playlist row and its membership while preserving song rows and downloaded audio. Other failures retain cached data. Fresh playlist metadata replaces cached editability; album-derived and system collection IDs cannot be edited.

Android Auto Backup includes `song.db`, while backup rules exclude the settings datastore. Reinstalling can therefore restore playlist rows without their sync history. Library reconciliation does not depend on that history for remote playlists.

Playlist renames, reorders and song removals require `STATUS_SUCCEEDED` as well as HTTP success. A rejected removal must leave cached membership and counts unchanged.

Open playlist views reload after successful song removal, metadata edits and cover changes. If a remote rename succeeds but the description update fails, views still reload the saved name.

Playlist loading preserves repeated videos when YouTube omits occurrence IDs. Only rows with the same known occurrence identity are deduplicated, including across continuation pages and stored playlist reloads.

Generated `RD` mixes, excluding curated `RDCL` playlists and the saved-podcast collection, deduplicate by video ID across pages. User playlists retain distinct occurrence IDs and repeated rows without IDs. Mix artist subtitles do not identify a playlist creator. Browse requests use the `VL` playlist prefix for mixes. Pagination follows shelf continuations and continuation items, excluding tokens inside header menus and track actions. Failed track continuations still report an error and retain their cursor for retry.

Album tracks use the album cover when their own thumbnail is absent or blank. Stored song conversion uses the joined album cover too, so queue, player and Speed Dial items created from older database rows receive it without replacing existing track artwork.

Playlist and album rows with `MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT` remain in the track list. A greyed row with a nonblank title and either a positive duration or a watch endpoint can still play through normal stream resolution. YouTube Music can omit play controls even when it supplies the video's metadata. Artwork alone does not establish availability, and parsing does not compare localized private or deleted placeholder titles. Greyed rows without these structural signals remain unavailable. Parsing retains their video ID and playlist occurrence ID even when other metadata is missing. The database stores availability and keeps these rows in playlist membership and counts. Refreshing a playlist can mark a previously unavailable song available again.

Unavailable rows use the disabled appearance on Android and desktop. Their menus and playlist editing gestures remain available, while playback, queues, playlist mix seeds, downloads and Android Auto browse results exclude them. Content filters leave them visible, so they do not increase the playlist header's hidden count. Download completion checks require downloads only for available tracks.

`UnavailablePlaylistTest` uses reduced public WEB_REMIX responses from `VLPL_9VDNdrlb8qexQEo8Wv6lsDj9y47WaK4_0.json` and `VLPLDCecPcalK_0_3.json`, supplied for the rc8 investigation. The fixtures keep one greyed-out row and one ordinary row from each response, without telemetry or menus. The two complete captured playlists contain 32 and 1 greyed-out rows. Private and deleted owner rows use synthetic missing-metadata variants in the test; they have not been verified with a signed-in owner response.

`addPlaylistToPlaylist` copies a complete unchanged selection only when the source has no duplicates or destination overlap. If acknowledgement fails, refresh destination membership before a per-song fallback so an applied copy is not repeated.

Content language and country follow user settings or the system locale. For System content language, send the system locale's primary language code as `hl`, including when iOS supplies a full tag such as `en-ID`; keep `gl` independent and preserve explicitly selected language codes. Country choices must be ISO countries, not locale macroregions. The selective JSON decoder must preserve continuations, menu tokens, occurrence IDs and unknown fields, and syntax-check skipped data. Use its existing decoder fallback for unsupported syntax.

Playlist imports disable offline search fallback and report exhausted search failures separately from unmatched songs. Metadata matching compares title and artist, accepts a match when at least one source artist is present for collaborations, rejects conflicting durations, and prefers the source album; unresolved tracks remain available for review. Spotify import also attempts tracks marked unavailable by Spotify because that availability does not determine whether they can be found on YouTube Music. Provider playlist artwork is stored as the imported playlist cover, but generated mosaics are treated as missing artwork. Playlists without an explicit photo use the Metrolist logo instead of a generated collage. Local playlist writes are atomic. Spotify link imports fail when continuation loading cannot establish a complete source playlist.

## Listening history

Android, desktop and iOS use the shared playback reporter. Playback and watchtime requests require a signed-in account, YouTube sync enabled and listening history unpaused. Disabling sync keeps local recording active. Pausing listening history also pauses local recording. Re-enabling it keeps earlier allowed listening time and excludes the paused interval, including outgoing crossfade sessions. Logout invalidates the active session and clears pending reports before browser cookie cleanup.

The existing offline-history preference controls persistence of failed reports. Queued reports retain their originating `dataSyncId` and auth-user index. Replay checks the active account and privacy settings before every request, including after waits. Switching accounts leaves the other account's pending reports unsent.

History displays the latest play per song after merging local events with the active account's cached YouTube history. Search, sorting, paging and selection use that same set of rows. Desktop and shared mobile fetch full rows in pages and use IDs for bulk selection, including remote deletion eligibility outside the loaded page. Unicode search and sorting scan compact ordering fields before loading the requested full rows, preserving Kotlin case folding and stable ties. Page reads reuse blocked-artist exclusions until a blocklist, event, snapshot or artist-credit change invalidates them. Database triggers invalidate prepared exclusions in the same transaction as metadata writes. The database retains all events and measured local listening times for statistics. Imported remote events carry their account key. Signed-out or sync-disabled History shows local events only; remote events with unknown ownership remain stored until a sync can identify them. Refresh checks the originating session before committing imported rows, and its five-minute throttle belongs to the database and session.

Shared mobile History imports remote history on opening and refresh. Android and desktop retain their repository import paths. iOS resolves localized server headings with Foundation date formatters and stores calendar buckets rather than invented exact play times.

## Uploads and playback

Android and desktop accept MP3, M4A, WMA, FLAC, OGG and Ogg Opus (`.opus`) uploads. The desktop picker uses the shared extension list; Android also accepts the `application/ogg` MIME type. YouTube Music's [web uploader](https://music.youtube.com/) accepts `audio/ogg`, the MIME type for [Ogg Opus](https://www.rfc-editor.org/rfc/rfc7845#section-9). Its [documented upload formats](https://support.google.com/youtubemusic/answer/9716522) and current web uploader exclude WAV. WAV and other unsupported files show a localized error asking the user to convert them before uploading; Metrolist does not transcode them. Format rejection must not open the file stream or send an upload request.

Upload library loading uses authenticated `FEmusic_library_privately_owned_tracks`, independent of the general browse-login preference. Load every upload continuation before treating the result as complete. HTTP failures or account changes must not become successful empty lists.

A complete authenticated uploads refresh removes absent uploads from library membership, including stale entries left by older syncs. It runs when opening the Uploaded collection on Android, desktop and iOS, and during library refresh even if another library category fails. It preserves the song, upload playback metadata, downloads, likes, history and local playlist entries. Offline upload lists require library membership. Albums and artists retain the existing tracked-bookmark reconciliation; local-only entries are preserved. Failed, cyclic, ambiguous or unrecognized upload continuations cannot confirm removals.

Uploaded collections observe stored rows while refreshing. Automatic collection and library refreshes share active complete upload scans and reuse successful results for five minutes per account and session. Uploads and deletions invalidate these results. Explicit refresh, retry, deletion lookup and upload-processing polls force a scan. External upload and like changes can remain unseen during the five-minute window.

Active callers retry a shared upload or liked-song scan if its owner is cancelled while their account and session remain unchanged. Cancelling a waiting caller still stops that caller, and cancelled scans do not count as fresh.

Uploaded songs offer a confirmed Delete upload action in song and queue menus on Android, desktop and the shared mobile host. Menus resolve missing upload flags and entity IDs from the stored song, or fetch the complete uploads list when the entity ID is missing. A successful deletion clears library membership and keeps local audio and playlist entries. Download removal and playlist removal remain separate actions.

Preserve upload flags and entity IDs through parsing, storage, queues and retries. Uploaded tracks require account-authenticated audio extraction and must never fall back to a catalogue song or music video. A successful transfer acknowledgement does not mean YouTube has finished processing the upload; `awaitProcessedUpload` polls the listing until the new track appears. Once a file has been processed, uploading the same file again finalizes with HTTP 409, reported as `UploadFailure.ALREADY_UPLOADED`. Deleting an upload sends the row's `musicDeletePrivatelyOwnedEntityCommand` entity ID to `music/delete_privately_owned_entity`. Offline fixtures cannot establish visibility or CDN playback for a real account; see [test-fixtures.md](test-fixtures.md#uploaded-song-response-shapes).

Artist Play all and Shuffle use shelf previews only when no full-songs endpoint exists. Failed or incomplete full-song requests leave playback unchanged; artist screens report the failure.

Tapping an artist shelf song or a song on its expanded browse page queues the loaded songs in display order, starting at the selected song, on Android, desktop and iOS. Android expanded Home sections also retain their displayed list. These row actions use the visible list; they do not fetch the watch endpoint's playlist continuation. Explicit Start radio actions retain their radio behavior.

Search-history clearing binds all reads and feedback batches to the originating session. An account change cancels the operation before another batch can use the newly selected account.

Search keeps displayed suggestions while a replacement query waits for the debounce and network response, including after a failed request. Queries shorter than two characters show the search landing page. Submitting or resetting search clears suggestions, and cancelled requests cannot publish results for an old query. Verify continued typing, deletion to one character, clearing, submission and Back on Android, desktop and iOS.

Search preserves local fallback results while marking failed online requests, and failed continuations retain their cursor for an explicit retry. Music-video counterpart searches disable offline fallback and treat online failures as retryable errors; only successful searches can cache a missing counterpart. Library refresh publishes items before optional playlist count enrichment; count lookups are cached per session and source count for five minutes. After the music library finishes its bounded fan-out, podcast subscriptions and saved episodes load concurrently. Either can fail independently; reconciliation still requires all three collections to succeed, and account changes cancel the reads.

Search summary parsing maps singular API item categories to plural section identifiers, including `Episode` to `Episodes`. Shared search UI resolves these identifiers through localized resources on Android, desktop and iOS.

Artist radio uses the header's `startRadioButton` endpoint, including its playlist ID, parameters and optional seed video. Do not invent radio playlist IDs from channel IDs. iOS requests audio even for items that also have video, because its controller does not render video.

Audio counterpart lookups share pending work and cache successful track metadata for five minutes, up to 200 entries per resolver. Keys include source matching metadata, account identity and content locale. Misses and errors remain retryable. Clearing the cache or refetching either song invalidates the result.

A successful video-to-audio lookup also saves the original video in the persistent music-video cache, with the timing map reversed. Cached audio results refresh that link so two videos sharing one audio track return to the most recently selected video. Switching back can then restore that video even when `/next` has no counterpart wrapper and video search omits the UGC upload. Refetching either side removes the saved link.

## Audio quality and client availability

Android reads the audio-quality setting for fresh playback, video-to-audio fallback, stream recovery, downloads and cast extraction. Sonos still requests MP4 for compatibility. Existing downloaded/cached files and an already playing stream are reused; changing the setting does not upgrade their encoded audio. Desktop already passes the setting. iOS accepts compatible Opus and AAC at the selected quality and prepares SABR audio as a complete temporary file. See [iOS Opus playback](ios-opus.md).

InnerTubeX selects High by bitrate among usable original/default audio tracks in the chosen response. Auto prefers WebM; Low prefers the lowest-bitrate MP4. High is not a promise of a particular itag or bitrate, and extraction does not exhaust every client to compare all their formats. A returned, usable itag 774 is eligible: there is no 251-only allowlist. The offline `PlaybackAudioQualityTest` covers synthetic 774/251 responses and High versus Auto ranking; these are not captured YouTube responses.

After parsing a live HLS master, Auto video selection uses the resolved `ContentHints.maxVideoHeight`, including Android's 720p ceiling. Explicit quality choices keep their target height. If every rendition exceeds the limit, selection uses the lowest rendition to keep playback available. Auto retains its 1080p ceiling when no height limit is supplied. `DefaultStreamResolverTest` covers these choices across all three live resolution paths with the existing HLS fixture.

### Video audio diagnostics

Canvas and artwork video players never output audio: Android's artwork players disable audio tracks and desktop's `VideoPlayer` disables audio decoding. Playback event logs include each event's media ID, the video viewer and Canvas settings, and the target, queue request and position of Canvas lookups, video-mode requests and main/next player preparation and commits. A stream opening without a matching main-player commit does not mean its audio became audible. InnerTubeX v0.11.3 still logs the bootstrap's audio MIME type and length for SABR video tracks, so `sabrMime=audio/webm` on a video track is a logging artifact. This release updates QuackJS to 0.1.3 without changing the cipher API.

### Tokenless stream renewal

Automatic audio playback on Android and desktop tries eligible Direct profiles before SABR. iOS already uses this order because SABR needs whole-file preparation. InnerTubeX still prefers SABR when `wantVideo` is true; changing that field during an audio/video switch does not require changing `sabrFirst`. The explicit SABR-first Devtools selection retains its preference. Failed playback profiles are excluded so recovery can select another compatible client in either transport. Automatic resolution tries full-length candidates before `VISIONOS_0_1__nopo` and `VISIONOS_SABR__nopo`; the preferred pass has a 20-second bound so slow alternatives leave time for VISIONOS within the existing overall resolve deadline. Explicit Devtools overrides and local audio retain their existing selection. Android queue starts keep a 30-second deadline. An explicit Devtools `TVHTML5_SAMSUNG` override has 55 seconds so its server-required 30-second pre-roll can finish. Both tokenless VISIONOS profiles remain eligible when other clients cannot play the track.

The November 8 slow-start capture resolves explicit tracks `Ltit5Qd_MwE` and `yBvvXARpefE` through `WEB_SABR__po` in 250 and 345 ms. Their first UMP responses contain no media and a 4,000 ms server backoff; the next responses deliver audio 4,289 and 4,293 ms later. Normal `WEB_REMIX_SABR__nopo` starts return media in the first response. The SABR-first default introduced in `88ba33ad7` exposed this wait. The initial-backoff allowance from `a1c722f13` remains necessary for SABR fallback, so transport still honors the server policy. Direct-first changes selection without disabling tokens, explicit-content checks, SABR recovery or tokenless-stream renewal.

An opt-in signed-out Linux JVM probe with the desktop token provider selected `WEB_REMIX__po` for both IDs. Warm resolution plus the first 65,536 bytes took 164 and 129 ms. Complete delivery returned the expected 3,138,559 and 2,416,346 bytes, both itag 251, in 340 and 265 ms. These are network delivery measurements, not audible startup or paced playback. Tokenless `WEB_REMIX_SABR` began immediately but failed attestation after 60,001 ms of media on this network. Raw WEB SABR requests returned a 4,800 ms initial policy with and without explicit playhead, clock, visibility, player-state and audio-only format fields. No tested request-field change removed the wait, and switching every explicit track to tokenless WEB_REMIX SABR would trade startup latency for incomplete playback.

Direct Web playback still needs its declared token provider and signature/n transforms; Web SABR also needs an n transform and can require page-bound attestation. Direct audio starts with a 64 KiB range on the JVM players, while the tester's first SABR media responses contain roughly 325 to 385 KB. Both transports deliver the same encoded audio at the same itag, so this selection change does not promise lower total data use. Android retains its adaptive ranges and buffer limits, desktop retains demand-driven ranges, and iOS retains Direct-first with whole-file SABR fallback. Video keeps SABR's existing selection and recovery. Device startup, paced playback past the observed tokenless cutoff and audible recovery still need platform verification.

Background renewal starts after 20 seconds of media progress on a cutoff-prone tokenless resource, or when playback starts or seeks beyond that position. Android, desktop and iOS use this shared policy. Pauses do not advance the window; backwards seeks do not erase media already consumed on the current resource. The final 15 seconds of a known track do not need renewal. Queue changes cancel pending work, and results from an old playback instance cannot replace the selected track. Desktop and iOS warm replacements normally meet the outgoing stream one second ahead; if it stops advancing for 1.5 seconds, they hand off at its current position. The existing 45-second threshold still applies to stalled-source recovery and SABR downloads.

Renewal bypasses the URL cache and the per-request Devtools override. It excludes all tokenless profiles and uses a six-second token resolution bound. Failed or timed-out resolution, a mismatched track or another cutoff profile retains current playback. There are at most three attempts per resource, with five seconds between failures. Existing retry and recovery paths handle later playback failures.

Next-track preloads on Android, desktop and iOS keep the normal client selection. Metrolist no longer falls back to Samsung during renewal or preloading. `TVHTML5_SAMSUNG` remains a manual-only client in InnerTubeX, available through the generic Devtools override path. InnerTubeX handles its pre-roll wait.

Android warms a replacement against the outgoing audio clock while the current player renders. It commits the prepared clock without another seek, which would discard readiness and cause a gap. If the outgoing source has already stopped rendering, recovery prepares a paused replacement with a five-second readiness bound and seeks it to the current position. Desktop renewal prepares and prebuffers a separate player at the outgoing clock before committing. iOS renewal reuses prepared-player creation, waits for readiness, seeks and prerolls before handoff. Both retain the outgoing player on failure and preserve play/pause intent at handoff. Actual buffering and audible continuity still require platform playback verification.

After a tokenless source stalls at or beyond the renewal threshold, Android and desktop skip the same-URL timeout retry and exclude tokenless profiles during client selection and network recovery. Other timeouts retain one same-URL retry. Preparing a replacement does not reset the recovery budget; sustained playback progress does. Media3's `STUCK_BUFFERING_NOT_LOADING` and `STUCK_BUFFERING_NO_PROGRESS` are source timeouts. They must not take the renderer-only rebuild path. Ready-state output stalls retain renderer recovery, including for downloaded audio.

The regression review compared playback, stream, JVM transport and dependency changes in `160cf3556..origin/main`. `cec60ccc5` classified every Media3 stuck exception as a renderer failure, including buffering stalls, which reused the failed resource without trying another client. `15f045d6e` added recurring tokenless replacements and allowed another tokenless resource to count as a successful renewal. Its paused Android replacement also sought after readiness while retiring the outgoing player. These paths can retain a cutoff or introduce periodic gaps. No InnerTubeX dependency bump occurred in this range; `innerTubeXVersion` remained `v0.11.2` in `gradle.properties`. `2410c164b` changed loading presentation, and `8f4e03333` expanded progress monitoring and wake protection. Neither adds a media seek on its own. `4d9ba3262` already precedes rc7, so it cannot be the new regression. `15f045d6e` follows the rc8 version bump, so the original recording may predate renewal, while the maintainer's current-main reproduction includes it.

Other playback changes reviewed in the range were `cbc78565f` for Android crossfade output, `8f87be9f0` for live streams, `a2b34a60c` for interrupted SABR seeks, `6aa5cf5e1` for live progress and seek guards, `21b2cba65` for hardware pitch recovery, `452e14ceb` for SABR downloads, `17bb63758` for route/network recovery, and `f0020892f` for video-decoder fallback. The network-recovery callers now carry the same tokenless exclusions. The pitch-only path does not apply when hardware processing is off and pitch stays at its default.

The supplied 25-second recording is silent for its first 22 seconds. Its notification cycles between 1:09 and 1:11, but this does not establish that the decoded audio repeats or that a recovery seek occurs. The rc8 Sentry FC event `b88d8a6459734638bea1e3fbbddfe36b` records playback starting with `VISIONOS_SABR__nopo`, a final `VISIONOS_0_1__nopo` profile, `stream_retry_exhausted`, and replacement preparation timing out. It does not record the failure position. The tester's current-main playback log is still needed to identify which recovery path ran on that device.

The cutoff depends on the network/IP. The maintainer's OnePlus 15 played stock rc8 through 3:17 without stalling. An earlier signed-out delivery probe on 2026-11-03 fetched all 5,117,906 bytes of the 306-second `XKNZ-Zg53nk` through `VISIONOS_0_1__nopo` and `WEB_REMIX__po`, while `VISIONOS_SABR__nopo` delivered segments through 100,001 ms. These observations do not justify removing VISIONOS from initial selection.

Backend tests cover tokenless replacements that report readiness but share a cutoff, bounded failed renewal, progression after a full-length replacement, buffering versus output-stall recovery, candidate ordering, cancellation and resolution deadlines. Device validation must include a network that reproduces the cutoff, playback beyond two minutes, seeking, pausing, queue changes and a VISIONOS-only connection. Export the Devtools playback log after each run.

### rc6 quality investigation

The report compares `KkwAlhtMDRo` at itag 774 / about 274 kbps in YTDLnis with `VISIONOS_0_1__nopo`, itag 251 / about 150 kbps in Metrolist. Android playback and recovery hardcoded Auto even when the setting was High; downloads did not. This predates rc6. Both rc5 (`d44cb8675`) and rc6 (`b072ad48e`) pin InnerTubeX `v0.11.2`; the intervening resolver changes concern cooldowns and refresh sharing, not format ranking.

The dependency source at `c863ddf15be01a1abfa4630329bdc0a1e95f1531` explains the client choice:

- `InnerTubeExtractor` tries a config-free pass when eligible, or obtains watch configuration first to enable the visitor-backed legacy client. `ContentAwareFallbackStrategy` admits `VISIONOS_0_1` for normal/explicit audio with visitor data and ranks it before other healthy direct clients. Its `loginSupported` is false, even in a signed-in app.
- For explicit, non-age-gated audio with login, all token capabilities, watch configuration and no health penalties, the candidate order is `VISIONOS_0_1`, `WEB_REMIX`, `WEB_EMBEDDED_PLAYER`, `WEB_CREATOR`, then SABR profiles `VISIONOS_SABR`, `WEB_SABR`, `WEB_REMIX_SABR`, `MWEB_SABR`, `WEB_SAFARI_SABR`. Missing capabilities, health, age restrictions and manual overrides change eligibility/order. `PlayerClientDirector` can return at the first ready response; later candidates need not be requested.
- Authenticated High plus an independently confirmed `ContentHints.premium` skips the anonymous fast path and promotes login-capable clients within each transport tier. Metrolist currently does not populate this entitlement hint. Login alone is not Premium, and a missing hint is not proof that the account lacks Premium. Do not set the hint merely because High was selected: it also affects token requirements.

No checked-in fixture establishes whether 774 requires Premium, which client returned it to YTDLnis, or whether the two apps use the same account. The screenshots do not establish those facts either. This investigation therefore confirms an ignored Android setting, but does not classify the remaining 774 discrepancy as a proven account/server limitation. No live YouTube requests were made.

To verify on a device, remove this song's downloaded/cached copy, keep the playback-client override on Auto, select Low and start `KkwAlhtMDRo` afresh. Confirm the extraction diagnostic records `LOW`. Repeat with High and confirm `HIGH`, including after a forced stream refresh. Compare the reported client/itag/bitrate with a fresh YTDLnis extraction under the same account and independently confirmed subscription state. If available to the verifier, repeat with the Web Remix client override to distinguish client availability from format ranking, then restore Auto. Do not treat a missing 774 as a failed setting test when the response does not offer it.

## Playback network changes

Stream requests keep one resolve deadline across invalidation retries. Retry exhaustion raises a network failure so Android and iOS startup can leave loading and allow another Play attempt. Superseded requests and resolver shutdown still cancel.

Desktop fingerprints the source addresses and interfaces selected by the OS for the active stream host, or the configured proxy. Before a stream is selected it checks the route to YouTube Music. Creating or removing an unrelated Docker bridge, veth or VPN interface does not invalidate playback. A VPN that carries the selected route still changes the network scope. The route probe does not send packets, so it cannot prove internet access; stream resolution and preparation establish that separately.

SABR route checks use the bootstrap's HTTPS streaming URL. The `sabr://<video-id>` resource identifier is not a DNS host. Local resources use the YouTube Music route check. A changed desktop snapshot invalidates resolver caches but leaves healthy audio playing. DNS address-family changes and switching between the metadata and media hosts can change that snapshot without breaking an active connection. Automatic network-change recovery requires a failed audio player; Play can explicitly retry an interrupted stream after recovery exhaustion.

Desktop and Android keep buffered audio during network recovery. They re-resolve and prepare a replacement with retry delays rising from one to ten seconds. Each attempt has a 30-second deadline. Only stalled playback with play intent consumes the two-minute reconnect window; paused playback can wait indefinitely. The player shows **Reconnecting...** after one second without progress. Recovery uses the current position and play/pause intent at handoff. Track changes and stop cancel stale replacements. Exhaustion retains the queue and position so Play retries the selected track.

Android starts this recovery from active Media3 load errors before the source becomes a terminal player error. Audio load retries keep the buffered samples while recovery owns the deadline. Preloads and replacement preparation retain their own readiness deadlines. Other failures keep their existing recovery policy.

The desktop attempt list in the network-change report is not a desktop VISIONOS exclusion. Current main uses the shared resolver on both platforms: the first pass defers `VISIONOS_0_1__nopo` and `VISIONOS_SABR__nopo`, then admits them if preferred clients fail or their 20-second selection window expires. A successful preferred client, such as `WEB_CREATOR__po`, ends selection before that fallback. FFmpeg accepts these profiles and desktop already renews tokenless streams. This change does not alter client ordering. The reported attempt list alone cannot establish which selection pass an older build logged.

## Stream resolution cooldown

`DefaultStreamResolver` shares extraction cooldowns across playback, preloads and downloads in the current account/locale and network scope. An HTTP 429 from YouTube during extraction stops client fallback immediately and honors `Retry-After` (seconds or an HTTP date). Without a longer server delay, cooldowns start at five seconds and double to at most one minute. Two distinct player clients failing with transport errors or transient server statuses, or two failed network resolutions, also open the cooldown. Client rejection and track playability failures do not open it.

Cooldown checks do not sleep or schedule retries. The next request after expiry can extract immediately; a successful resolution resets the backoff. Account/locale and network changes use fresh cooldown state. Downloaded audio and valid cached URLs remain usable. Ordinary resolves join an ongoing refresh with the same video, hints, quality and session; refreshes never join older normal work. When healthy clients cannot play a track, the last-resort extraction admits only the cooling manifests, preserving their transport and token variants without replaying healthy clients.

When a reported playback failure or network change invalidates an extraction, active callers retry with the current network and excluded profiles. A late failure from a released preload cannot silently cancel foreground resolution after a skip. User cancellation still releases its waiter and cancels extraction when no callers remain.

The app's Ktor hook runs only inside resolver-owned extraction, before InnerTubeX discards HTTP error headers. A private cancellation signal unwinds the dependency's client loop and is converted to the existing localized network-error category at the resolver boundary; caller cancellation still propagates normally. Browse and other HTTP requests outside extraction are unaffected.

## PO tokens and attestation

The shared page-bound minter requests `app=desktop` on the watch page. Mobile user agents otherwise receive a redirect to the mobile site, which the minter rejects. Redirects remain disabled.

A CDN 403 from an explicitly untokenized (`_nopo`) profile excludes that profile but preserves the token provider and its cached attestation for the next profile. Tokenized or unidentified profiles still invalidate attestation on CDN 403. This avoids restarting Android's token service when the rejected request used no token.

Android shares pending mints by video, visitor data and cookie. Cancelling a preload releases its caller while the bounded mint finishes, so a foreground request can reuse the attestation. Explicit invalidation and provider shutdown still cancel pending mints and discard cached tokens. Active callers retry after that internal cancellation; cancelling the caller still stops its request. Binding, reply and idle deadlines remain in effect.

Web SABR requires a video-bound GVS token from current webpage attestation. Pair the challenge with `EVENT_ID` from the same page. Use that token only in the SABR streamer context; profiles needing player attestation mint a separate visitor-bound token.

Desktop advertises `WEBPAGE_ATTESTATION` when its app-owned page runtime is available and selected. Linux initially prefers the sidecar; stream attestation invalidation activates the available page runtime for recovery and subsequent tracks. While that runtime remains available, a failed mint returns no token on a cache miss, including during its cooldown. Cached page tokens retain their expiry. If the runtime becomes unavailable, the provider stops advertising webpage attestation and resumes sidecar requests and prewarming. The provider cannot substitute a generic sidecar token while the selected page runtime remains available. Token logs identify the minter without recording token values.

A rejected tokenless SABR profile is excluded before the first refresh, which clears the client override so a token-capable profile can be selected. Tokenized profiles retain one same-manifest token refresh. Repeated rejection excludes the failed profile and prefers Direct while keeping other SABR profiles eligible within the existing retry budget. A caller's explicit transport restrictions remain in effect. Generic sidecar tokens do not supply webpage attestation. For an external provider, pass both `-DinnerTubePoTokenProviderUrl=http://127.0.0.1:<port>` and `-DinnerTubePoTokenProviderCapabilities=WEBPAGE_ATTESTATION`, or their environment equivalents. Overrides accept loopback HTTP only and require declared capabilities.

Desktop and iOS failed token minters back off for 30 seconds, doubling to at most two minutes on repeated failures. Desktop tracks page-bound and sidecar failures separately; a sidecar failure can activate the available page runtime without inheriting the sidecar's cooldown. Successful minting, visitor/account changes and network changes reset the corresponding backoff. Attestation invalidation discards tokens without bypassing a failed minter's cooldown. The minter's own JavaScript deadline counts as a failure; caller cancellation does not. Android retains its existing 30-second minter cooldown.

iOS page-bound WebKit navigation retries use exponential backoff capped at 30 seconds. If navigation remains unavailable after the initial retry limit, the runtime logs the exhaustion once and continues retrying at the capped interval until navigation succeeds or the host is disposed.

Token callbacks must retain request-local results. Cancelling Kotlin polling does not cancel the WebView promise, so late callbacks must not overwrite another request. Check this without a WebView or network using `node --test scripts/test_page_bound_po_token.mjs`.

## SABR and Android playback constraints

`SabrAudioStream` accepts an optional suspend token supplier. With an untokenized bootstrap it starts minting alongside the first request. Later requests attach a ready result in streamer-context field 2. Before requesting beyond 80 seconds of media, transport waits for the mint's remaining 30-second bound. A PENDING or REQUIRED response can wait and retry with the token before spending the protection retry allowance. Supplier failure, a null result or expiry keeps the existing attestation failure path. Bootstrap tokens bypass the supplier; streams without a supplier retain their request bytes and retry behavior.

Metrolist supplies the platform provider's streaming token for the bootstrap's media video and player visitor. Capability checks reject providers that cannot satisfy the profile, and minting still uses each provider's failure cooldown. A session change or mismatched returned visitor discards the result. Tokenless native SABR profiles can try page attestation; YouTube's acceptance of a web-minted token on VISIONOS_SABR is unverified. Whole-file iOS preparation waits for the result rather than assuming wall-clock playback will leave enough time. Without a usable token, an incomplete track fails capture and recovers through another profile.

Playback audio and whole-file capture allow one UMP response without media progress or safe readahead, because WEB and MWEB can first return a backoff policy before supplying audio. A second response without progress fails so recovery can try another client. SABR video and downloads retain their existing no-progress retry limits.

`SabrAudioFetchTest` covers the same initial backoff during whole-file capture. `SabrPlaybackStreamsTest` uses mocked UMP responses to check the playback limit, initial server backoff, safe-readahead exception and unchanged three-request limits for video and the default audio stream used by downloads. `ContentHintsTest` checks Direct-first automatic audio, unchanged explicit-content hints, SABR availability for video and manual client selection. `DefaultStreamResolverTest` checks fallback in both directions and keeps cutoff-prone profiles deferred.

`SabrInputStream.shareCachedDataFrom` requires an unopened replacement with the same encoded representation. Android checks `PlaybackResource.hasSameSabrAudio`. Storage is reference-counted, but each stream owns its cursor, cached ranges, producer and failure state. Closing one owner must leave the other usable; only the last release deletes the file. A gap before a downloaded range is an incomplete stream, not EOF, even when total length is unknown.

Audio streams also validate normal producer completion against the bootstrap duration when segment timestamps are available. If a session ends early and byte length is unknown, the input reports an incomplete stream so the existing playback recovery can retry or select another client instead of treating the truncated audio as a successful EOF.

Android closes storage asynchronously off the playback thread. Hidden video production may pause only after the initial container probe finishes, so audio preparation cannot deadlock. Reattachment resumes from the audio clock with seek preroll and retained bytes. Test hiding, seeking and quality replacement together when changing this behavior.

Music players keep Media3's default dynamic scheduling, which lets the playback thread sleep between audio buffers instead of waking every 10 ms. Media3 1.12 fixed the stale position reads that previously forced it off for lyrics; see [the upstream position issue](https://github.com/androidx/media/issues/3286). Android requests compressed offload only while software audio processing is unnecessary; Media3 checks format, route and gapless support. Libopus playback remains PCM. Confirm actual offload and power savings on a supported device.

When an Android track cannot start or exhausts recovery, skip to the next queue item unless playback is paused, offline, failing on network or timeout, or repeating one track. Stop after three consecutive skips without 30 seconds of healthy playback. Publish the terminal session error only when playback stops: it idles the session, so leaving it set while the next track plays drops the notification and foreground service status. After an error, Media3's default idle-notification mode keeps the notification so playback can be resumed.

Apply crossfade gain through each player's output volume, including before incoming playback starts. Applying it to decoded PCM before silence skipping and tempo processing miscounts rendered progress and leaves preloaded audio unfaded.

## Live tests

Tests named `Live*` under `shared/src/desktopTest/kotlin/com/metrolist/shared/youtube/innertube/` contact YouTube. They are opt-in and never run in CI. Base64-encode the text exported by the app's token-login screen and supply it as `INNERTUBE_TOKEN_BASE64` through the environment or untracked `local.properties`. Use `-DinnerTubeSignedOut=true` for signed-out runs. Never commit credentials or unsanitized traces.

```bash
# Client matrix; fail only if a stream has no usable client
./gradlew :shared:desktopTest --tests '*LiveInnerTubeClientMatrixTest' -DrunLiveInnerTubeClientTests=true

# Also fail on each individual client incompatibility
./gradlew :shared:desktopTest --tests '*LiveInnerTubeClientMatrixTest' -DrunLiveInnerTubeClientTests=true -DfailLiveInnerTubeClientFailures=true

# Signed-in, read-only repository parser checks
./gradlew :shared:desktopTest --tests '*LiveYouTubeRepositorySmokeTest' -DrunLiveInnerTubeClientTests=true

# Player-request benchmark
./gradlew :shared:desktopTest --tests '*LiveInnerTubeClientBenchmarkTest' -DrunLiveInnerTubeClientBenchmarks=true -DinnerTubeBenchmarkIterations=5

# Real playback with seeks
./gradlew :shared:desktopTest --tests '*LiveInnerTubePlaybackMatrixTest' -DrunLiveInnerTubePlaybackMatrix=true

# iOS whole-file SABR capture, with public normal-video probes and local remux output
./gradlew :shared:desktopTest --tests '*LiveIosSabrAudioTest' -DrunLiveDesktopSabrPlaybackTest=true

# Signed-out playback
./gradlew :shared:desktopTest --tests '*LiveSignedOutPlaybackMatrixTest' -DrunLiveSignedOutPlaybackMatrix=true

# Upload, list, decode and delete a track on the signed-in account
ffmpeg -f lavfi -i "sine=frequency=$((300 + RANDOM % 600)):duration=40" -c:a libmp3lame /tmp/upload-test.mp3
./gradlew :shared:desktopTest --tests '*LiveUploadedSongTest' -DliveUploadFile=/tmp/upload-test.mp3
```

The upload test changes the account. Use a file that is not already uploaded, at least 30 seconds long; the test deletes it afterwards.

Each enable flag has an environment form, such as `RUN_LIVE_INNERTUBE_CLIENT_TESTS=true`. Keep the minimum probe delays to avoid rate limiting. `-DinnerTubeStreamDelaySeconds` and `-DinnerTubeGroupDelaySeconds` can raise them, not lower them.

Reports go under `shared/build/reports/live-innertube/`. The playback matrix writes a sanitized HAR trace. Override its three distinct URLs with `-DinnerTubePlaybackUrls=<a>,<b>,<c>` or narrow a run with `-DinnerTubePlaybackClientFilter=<c1>,<c2>` and `-DinnerTubePlaybackStreamOrdinalFilter=1,2,3`. Revalidate actual playback before enabling an excluded client; a successful player response alone is insufficient.

## Parser benchmark

```bash
RUN_YOUTUBE_JSON_BENCHMARK=true ./gradlew :shared:desktopTest \
  --tests 'com.metrolist.shared.api.YouTubeJsonBenchmarkTest' --rerun-tasks
```

This compares selective decoding and flag/vote extraction against existing fixture results. It needs no credentials or network. Timings in the Gradle XML report are diagnostic, not CI thresholds or evidence of device performance. The corpus contains no captured authenticated production responses.

## Crossfade output

On Android, the crossfade envelope follows outgoing rendered position and is applied through each player's output volume, after PCM normalization and the queued audio processor chain. The incoming player starts muted and keeps rendering throughout the overlap. Both gains update together, and the incoming player joins the queue after the outgoing fade ends. The players share an Android audio session so system effects stay attached across promotion. A user seek cancels the active fade, and outgoing EOF completes the transition. Casting progress interpolation uses the receiver's normal 1x rate.

Desktop keeps the preloaded decoder paused until promotion, including when playback resumes during fade-out. The fade clock retains elapsed output time across promotion and speed changes, and fade-in continues after the preload token is cleared. Completing or cancelling the transition restores normal progress sampling.

iOS retains its overlapping crossfade envelope. Its incoming AVPlayer runs throughout the transition, so it does not use the held-preload fade-through envelope.
