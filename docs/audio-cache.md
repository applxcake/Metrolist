# Playback audio caching

Direct-file capture is implemented by `HttpRangeInputStream` and `DirectPlaybackCache` in `shared/src/jvmSharedMain/kotlin/com/metrolist/shared/playback/ffmpeg/`. Android and desktop share this implementation.

Online Android song-mode playback and next-track preparation resolve a music video's music counterpart even when the video's audio is cached or downloaded. A selected counterpart uses its own audio resource and mapped position. Offline playback, failed discovery and failed counterpart playback retain the original cached audio and source position; counterpart discovery remains bounded to ten seconds.

Android song taps follow the current audio/video mode in Home, Speed Dial, playlists, albums, history, the queue and radio or mixes. In audio mode, a resolved album track replaces the current queue occurrence, so player metadata, Share and queue persistence use its ID. This also applies to restored queues and next-track preparation. Only video shelves, artist Videos sections, their view-all pages and results under the Videos search filter select video mode and show the viewer. The audio/video toggle can turn the viewer off again. Play all and shuffle follow the current mode outside those explicit video selections. Video mode keeps the video. Videos without an album counterpart, including UGC and other video types, retain their original ID and existing playback fallback. Synchronized playback retains the remote song identity.

## Android audio buffering

HTTP audio-only playback fills its encoded forward buffer toward 90 seconds or the existing 2 MiB allocation target, then waits until fewer than 20 seconds remain before refilling. Faster playback raises the refill threshold proportionally, up to 90 seconds. Startup, successor readiness and rebuffer thresholds remain 2 seconds, 500 ms and 5 seconds respectively. Local playback, selected video tracks and SABR retain their previous load-control limits; InnerTubeX owns SABR network scheduling.

Direct audio ranges grow from a probe of at most 64 KiB to approximately 60 seconds of encoded audio, capped at 1 MiB and the resolver's range limit. Android also limits subsequent ranges to two seconds of transfer at the last measured body rate, excluding response-header latency. Adaptive ranges stay at least probe-sized (64 KiB or the smaller configured range limit), except at EOF, so latency cannot progressively shrink them to tiny requests. A timeout resets the range limit and retries from the same byte with at most a probe before learning the transfer rate again. This shared-reader option is off for other callers. Uncached seeks reset to a small probe. The range reader retains at most four chunks and fetches only on demand, so a burst can retain up to one extra range beyond the parsed forward buffer. Cancellation, HTTP expiry recovery and validated capture writes use the existing shared reader. Larger bursts can waste more bytes when skipping; device measurements are still needed to establish radio idle time and battery savings.

## Capture and publication

Android and desktop may retain direct playback bytes without another transfer. The capture is separate from the reader's small memory cache. Video, manifests and unknown-length media do not use this direct-file capture. Unknown-length direct audio uses a separate transfer bounded by the configured cache budget and the platform file-size limit. On Android, the song-cache size setting controls capture and queue caching independently of the Auto load more recommendation setting.

A capture is complete only when recorded ranges cover exactly `[0, contentLengthBytes)`, responses agree on total length and the file length matches. Overlapping reads and backward seeks are safe. A forward seek leaving a hole must never publish a sparse file as complete.

The video id, itag, MIME type, codecs and known length identify a capture. Signed URL rotation does not invalidate it. Wait for completion outside storage locks and copy the file once. Only a capture covering the whole file is published; the cached list never shows a partial track. When playback finishes, uncaptured holes left by forward seeks are fetched to complete the capture before publication. If playback was abandoned before reaching the end, automatic caching aborts without starting a full transfer. Manual downloads keep their validated fallback transfers.

Partial captures stay session-scoped and serve later reads from `HttpRangeInputStream` without touching the network. A skipped track can resume from the captured prefix and then complete normally. Consume a complete capture once by copying it to the cache file. Cancelling cache work must not cancel playback.

Lowering the cache limit evicts existing entries immediately, including when caching is disabled. Before transferring or copying known-length audio, reclaim eligible cache entries for both the cache limit and disk-space reserve; explicit downloads are preserved. Unknown-length transfers enforce the configured per-file limit and disk reserve while streaming, without evicting existing songs. After a successful transfer, fit the actual completed size before publication, crediting temporary bytes already on disk so they are not reserved twice.

Captures have a separate bounded reservation budget and never count as available offline before publication. Preserve per-file, entry-count and free-space limits. Delete abandoned partials during storage startup and cache clearing, even before the next capture begins. Clearing or disabling caching must invalidate pending publication and discard captures or cancel pending jobs.

## Next-track pre-cache

After the current track has played for five seconds, desktop may fetch the first 1 MiB of the next direct HTTP track into its capture. Android starts successor preparation after five seconds plus a short settling delay, then immediately warms its prefix alongside that preload. The prefix size is fixed at 1 MiB; there is no setting. Pre-caching is best effort, runs once per target and is cancelled when the queue target or cache settings change. It never publishes a cache entry and never appears in the cached list.

The next player preload attaches to the same capture. `HttpRangeInputStream` serves already captured ranges from disk, so the 1 MiB prefix avoids a duplicate network request and the remaining ranges are recorded during normal playback. Only a fully played track reaches `[0, contentLengthBytes)` and becomes visible as cached. Android no longer downloads upcoming queue tracks in full. iOS uses AVPlayer's native next-item preload for queued tracks and pre-resolves the first suggested track's stream URL. With song caching enabled, eligible direct audio uses a resource-loader asset backed by validated disk ranges. Capture starts when the playback asset is created; enabling caching during a native stream applies to subsequent assets. Playback, preload, backward seeks and completion reuse those ranges; completion fetches only missing ranges left by forward seeks, then publishes the complete file without a second full transfer. Unknown lengths must be discoverable from the first response; otherwise playback stays native. HLS and streams that cannot be captured keep native playback and do not start a separate automatic cache download.

At natural EOF, Android starts an already prepared successor in the player callback before the service advances queue metadata. Repeat, crossfade, remote playback and stop-after-current-song still follow their own completion paths.

SABR playback spools use serialized random-access file reads and writes. Cancelling a Media3 load must not close the spool used by a backward seek or a replacement player. Replacement players publish the new source position before asking Media3 to seek, so an uncached range restarts SABR at the requested time.

Android SABR caching waits until playback releases the song or reaches EOF. It retains up to four complete playback spools within the configured cache limit, capped at 512 MiB, and copies the matching representation into the existing cache publication path. Capture reuse requires exact contiguous byte coverage, the declared file length and matching song, format revision, audio track and encoding metadata. Retained owners keep an unlinked spool alive independently of playback readers; copying uses serialized random-access reads and cancellation does not close another reader. Cache clearing invalidates retained and active captures. The original spool cleanup still applies. SABR does not use the 1 MiB pre-cache.

An incomplete Android SABR capture starts a fresh automatic download only after actual playing time reaches the listen-history threshold in `Settings.shared.historyDuration`. Paused and buffering time and seek offsets do not count. A song skipped before that threshold no longer gets a full cache download. A complete compatible capture can be published even below the threshold. Desktop SABR caching keeps its existing transfer behavior.

Desktop SABR cache waits observe playback completion, resource/preload ownership and cache-setting changes instead of polling. The initial eligibility wait runs outside the download mutex so a playing or paused source cannot block unrelated cache work. Eligibility is checked again before transfer and retains cancellation when caching is disabled.

Desktop direct HTTP failures enter recovery once through the prepare/decoder error path, preserving status and play/pause intent. The range-stream expiry callback must not start duplicate recovery. Report only exhausted retries to Sentry; intermediate failures remain local.

Android treats Media3's confirmed stuck-at-end exception as EOF for the active playback instance, using the existing completion and queue-advance path. Other stuck-player exceptions enter bounded renderer recovery, including when wrapped in a playback timeout. Recovery preserves the current resource and play/pause intent. Other unexpected runtime exceptions remain terminal. Verify recovery and queue advancement on a device when playback exceeds its declared duration without ending.

Android retries a failed video renderer with the same audio stream and no video track. This applies during queue preparation and active playback, preserves play/pause intent and position, and does not require another stream lookup. Audio decoder failures keep the existing bounded renderer recovery. Verify the fallback on hardware with a failing video decoder, including SABR video and paused queue selections.

Network interface changes leave cached, downloaded and device-file audio playing on desktop. Healthy remote audio also keeps playing; desktop network-change recovery requires a failed audio player, or an explicit Play retry after interruption. Android retries on network changes only when a remote source has already failed and playback is still requested. A failed read of a downloaded or cached YouTube track uses remote stream resolution during recovery without deleting the saved file. Device-local songs retain local recovery.

Desktop cached and downloaded YouTube songs use the shared history reporter to fetch fresh tracking data when playback starts. Eligibility uses current and saved song metadata so storage collection rows retain content-type exclusions; local files, uploads, podcasts and resources without matching song metadata do not enable this fallback. History privacy settings and the optional offline report queue still apply.

## Downloads and replacement safety

Android retains downloaded covers in private app storage independently of Coil's disposable image cache, including when image caching is disabled. Missing covers are retried when downloading an existing song and when the app starts online or reconnects. Failed artwork fetches leave audio available and remain eligible for repair. Removing downloads or reconciling storage prunes covers no longer referenced by any download; cached-only songs continue to use the ordinary image cache.

On Android, Auto download on like also downloads albums and playlists after a successful like. Playlist downloads complete pagination before queuing tracks; unlikes, failed likes and a disabled setting do not queue downloads.

Android manual downloads continue when notification permission is denied; progress remains available in the in-app download queue. Cached collections remember their sort and direction independently of downloads on Android and iOS.

Android provides completed download IDs from the database to shared song rows, including search results. Download badges update when downloads finish or are removed; playback-only cache entries do not count as downloads.

Desktop remembers approved download directories when the destination changes or resets, so existing files remain playable and removable in their original folders. New destinations must pass an actual write probe; an inaccessible configured folder never silently redirects downloads. Audio becomes available before lyrics enrichment, which runs independently of audio download slots and optional artwork. Startup checks stored lyrics IDs in batches and queues only missing results. Pending fetches retry with exponential backoff from one minute to one hour; successful results and confirmed provider misses leave the retry queue. Missing rows preserve pending work across restart.

Desktop keeps failed downloads in the top-bar queue with a localized error and Retry and Dismiss actions. The queue counts completed, active and failed songs separately; failures and cancellations never count as completed. Retry uses the original song metadata and the existing transfer path. Failure feedback does not change HTTP recovery.

Desktop downloaded and cached collection removals run off the UI thread and persist one catalog update per batch. Failed file deletions retain their entries for retry and report an error. Downloaded collection song metadata and file sizes are prepared on the I/O dispatcher when the catalog changes.

The desktop Downloaded collection menu asks for confirmation before removing all downloads, from both the Library tile and the Downloaded screen. Canceling or dismissing the dialog preserves downloads; confirming removes only the downloads counted when the dialog opened.

Desktop cache eviction uses the last successful cached playback lookup, retaining creation time for legacy entries. Access times update in memory immediately and persist in batches after one minute, on cache catalog changes, and at shutdown, without rescanning or republishing unchanged files on playback. Startup removes unindexed managed audio, artwork and temporary files from the cache directory to recover interrupted publication.

Desktop playlist actions cache the complete song membership before downloading, so collection badges and menus can use the shared database download query without opening the playlist.

Android playlist menus start with the library item's known download status while observing database changes. Menu downloads cache every playlist page before queuing songs, so badges and removal actions work without opening the playlist.

When downloads exist, shared library refresh also repairs missing or incomplete remote playlist membership in the background. It fetches every page before replacing cached songs, so older downloads gain collection badges and removal actions without opening each playlist. Failed or offline fetches preserve the cache and retry on a later refresh; complete and local playlists are left alone.

Downloading a whole remote or local playlist, or the liked-songs collection, remembers that collection across restarts on Android, desktop and iOS. Stored membership changes and liked-song refreshes enqueue missing songs; remote playlist edits also trigger reconciliation. Startup retries tracked collections (Android retains its network and interval gate). Downloading selected songs does not enable collection tracking. Removing a collection's downloads stops tracking it; removing a song does not remove it from its playlist. Automatic reconciliation preserves Android/iOS paused and cancelled queue entries and skips local device files.

On Android, removing a song's download saves its cancellation before deleting the file, so tracked collections do not download it again. An explicit download can queue it again. Clear all downloads stops collection tracking before cancellation and deletion. Cancel batch still preserves completed downloads and tracking. Selected removal confirms and deletes only the visible selection captured when the dialog opens.

Android and desktop Downloads reuse stored song metadata, including podcast identity and resume progress, while retaining local artwork. Legacy downloads without a song row use their catalog metadata without a network request.

Album download badges and menus use the stored album track list once it covers the album's song count. Other songs carrying the same album ID, such as music-video versions encountered during playback, do not require extra downloads. Partial track lists still include known songs from their album metadata and require the full song count before showing a downloaded badge.

Promote a cache entry to a download only after resolving the requested quality and matching known itag, MIME type, codecs, length and actual file size. Legacy desktop entries lacking representation metadata cannot be promoted. Preserve desktop's tagged M4A transcoding and Android's configured storage destination. A failed export must leave the cache source intact. iOS also promotes a complete matching cached representation by copying it into download storage; a quality mismatch or invalid file retains the validated download path.

Paused Android downloads retain a separate Resume notification after the foreground service exits. If Android denies a service start or ends its time allowance, runnable downloads become paused and can be resumed from the notification or Downloads. A synchronously denied start reports failure to the caller.

Android manual downloads can proceed without notification permission; the foreground service still supplies its required notification. Download progress covers the whole batch, and successful completion opens the downloaded library. Cancelling a batch preserves completed requests.

Android downloads require known-length agreement; a 206 response must cover the full requested file. Cancellation must cancel blocked OkHttp calls as well as coroutine work. Keep validated fallback handling for servers without usable range support.

Android retries transport failures within the affected range up to three attempts. Retried prefixes do not increase completed-byte progress. Unsupported or malformed ranges retain the whole-file fallback.

Android removes abandoned temporary and unindexed files from its internal audio and export directories during reconciliation and clearing. Indexed files and active transfer destinations remain protected. Deletion and backup restore check canonical audio roots, locally approved document trees and app-owned MediaStore audio. Foreign restored references lose their catalog rows without deleting the referenced files. Download-folder settings do not establish ownership and stay local during portable backup export and import.

Publish or remove related Android database rows in one transaction. Keep the old file until new metadata commits, and delete the new file if that commit fails. Once publication begins, finish file and metadata changes together despite coroutine cancellation. Log failed cleanup without removing the committed replacement. If the download queue was explicitly cancelled during publication, remove that completed download before releasing the cancelled task.

Android treats unknown document lengths separately from confirmed absence. Readable unknown-length files remain playable; inaccessible entries are retained for permission recovery but do not suppress replacement downloads. Download-location migration continues after individual failures, removes temporary exports and reports failures with a retry action.

On iOS, hold per-song locks across a transfer, but use the global storage mutex only for preparation and publication, never network I/O. Revalidate the source row before publishing. Cache clear invalidates pending writes, and reconciliation skips registered in-flight temporary files. Completion or cancellation removes those files. Once iOS file publication starts, finish the metadata transaction and old-file cleanup without cancellation; a committed replacement must remain on disk even when the caller is cancelled.

iOS moves the app container on every update or reinstall, so stored absolute audio paths go stale while the files survive. Storage reconciliation rebases each entry onto the current directory by file name before validating it; otherwise it would drop every row and then sweep the surviving files as unknown.

iOS counts audio storage, including session playback captures, after startup reconciliation and when storage settings opens. Transfer and capture-range completion, failure or cancellation and file deletions request a coalesced refresh; idle playback does not rescan the audio directories. Counts use the files on disk, including retained partials and failed deletions, rather than database sizes. Active transfers are reflected at the next refresh or when they finish. Reopening storage settings also picks up external file changes. The visible page still refreshes Coil's image-cache size separately.

## Format-specific constraints

Android shared-folder and custom-folder exports remux WebM/Opus to Ogg Opus and AAC (including fragmented M4A) to M4A without re-encoding. Both embed title, artist and optional album tags. Failed conversion or tagging fails the download or migration instead of publishing the unconverted source. Partial exports are removed; existing cache entries and downloads remain intact for retry. Private storage keeps the original representation.

Android remuxes WebM/Opus into tagged Ogg `.opus` files before publishing audio to shared storage. Shared-cache transfers and remux output stay in private temporary storage; a failed remux does not publish a WebM cache file. Startup reconciliation retries existing shared-cache WebM entries, preserving their original files until the replacement and format metadata commit together, then rescanning both paths to refresh the media index. Failed migrations retain the original cache entry for retry at the next scheduled storage audit. Private caches retain their original representation.

SABR manual downloads and eligible incomplete playback captures use a separate validated transfer. Android retries failed transfers with SABR preferred over direct streams. Tokenless SABR downloads on Android and desktop renew their session after 45 seconds of downloaded media and resume at the last segment boundary. Renewal must preserve the encoded format, revision, track and size; repeated initialization and overlapping boundary bytes are skipped. Gaps, changed representations and incomplete transfers fail without publishing a partial file. Android shows a specific incomplete-audio error when renewal cannot preserve the file or the stream ends early. iOS direct capture uses `AVAssetResourceLoader` with the same trusted-URL, redirect, response-range and length validation as downloads. At most four session captures reserve up to the configured cache limit, capped at 512 MiB, while preserving a 16 MiB disk reserve. Only unwritten capture bytes reserve additional free space; unused captures are reclaimed before refusing a new capture. Preloads, crossfades and quality-reload fallback items retain their capture until detached. Releasing the last playback or publication owner cancels unfinished network responses, including whole-file HTTP 200 responses, while retaining validated completed ranges for later playback. Cache clearing or disabling caching invalidates publication; bytes still needed by an attached player remain session-only until it releases them. Abandoned session files are removed on startup. A capture failure leaves native HTTPS playback available through the existing recovery path.

YouTube's fragmented m4a files can declare the full duration in an otherwise empty `moov`. AVFoundation adds fragment durations again, causing double-length playback and trailing silence. iOS zeroes `mvhd`, `tkhd` and `mdhd` durations after transfer and when opening older stored files. Leave files whose `moov` describes samples unchanged.

iOS preserves catalog duration when saving audio and restores it when opening cached or downloaded files, including when the queued song has no duration. The player prefers that metadata over AVPlayer's file timeline. Without metadata, it rounds the displayed duration up to whole seconds, matching the queue. Native completion still determines the end of ordinary playback.

For direct streams that AVPlayer reads without a local file, iOS finishes at the song's metadata duration only when AVPlayer reports a native duration at least 1.5 times longer. It still uses the native end notification for streams with a normal timeline.

For [iOS Opus playback](ios-opus.md), the resource loader remuxes a complete WebM input of at most 32 MiB to MP4. This temporary capture works even with song caching disabled or its limit set to zero. It never publishes raw WebM as offline audio. Manual downloads stay on AAC, and existing AAC downloads and cache entries retain playback priority.

## Verification

Run shared backend tests and the affected platform's [checks](checks.md#platform-checks). On devices, test completed cold-cache playback, seeks, crossfades, cache clearing during capture, low disk space, migration failure and every configured download destination. On iOS, verify that a throttled transfer neither blocks unrelated playback nor republishes after cache clear.

The storage summary reports total app usage without a combined disk capacity, because downloads and caches may live on different volumes. Individual cache rows use their configured limits; the Android download row uses the download directory capacity when available.

Storage usage rows show a delete button that opens the same confirmation as clicking the row. Desktop, Android and iOS share this control. Check each button with a pointer, keyboard and screen reader, then cancel and confirm to verify that only the selected category is cleared.

## Animated artwork

Desktop stores animated artwork media in `animated_artwork_cache` under its data directory: `$XDG_DATA_HOME/metrolist` on Linux, `%LOCALAPPDATA%/Metrolist` on Windows and `~/Library/Application Support/Metrolist` on macOS. Linux defaults to `~/.local/share/metrolist`. It reuses the shared disk-cache wrapper for least-recently-used eviction and the same `animatedArtworkCacheSize` preference as Android, initially 2048 MiB. Storage settings show the current size, a clear button and a size slider. Zero disables retention.

Finite MP4/WebM covers and unencrypted finite HLS media playlists can be retained, with a 32 MiB per-file limit and a 15-second transfer deadline. HLS initialization data and segments, including byte ranges, become one loop file. Live, encrypted, discontinuous and cross-origin playlists keep native URL playback. Failed, partial and oversized transfers never publish a cache entry. Desktop artwork selection continues to use Spotify and Apple Music. The separate music-video cache control still clears resolved video URLs, not video files.

Players hold disk snapshots until their readers close. Clear removes entries from future lookup and prevents downloads already in progress from republishing them. Active files remain readable and counted until the last player releases them. A changed size limit takes effect after active snapshots close; temporary playback files remain available when retention is disabled or publication is invalidated. Those session files keep the existing JVM temporary-directory location and are deleted when the player closes.

## Filter downloads by playlist

Android and desktop downloaded-song collections offer a library playlist selector with **In playlist** and **Not in playlist** modes. Filtering precedes search and sorting; selection, playback and selected-download removal use the visible results. Choose **All** in the playlist selector to clear the filter.

Local playlist membership updates from the database. Remote membership is fetched through every page without content filtering or offline fallback when selected or refreshed. A response without a playlist header is unavailable, even when HTTP succeeds; it must not be treated as an empty playlist. The picker excludes browse feeds such as New Episodes and Episodes for Later, podcast shows and library browse pages because they do not expose complete playlist membership. Until loading succeeds, all downloads remain visible and neither membership mode is marked as applied. A failed first page or continuation shows an error and leaves the filter unapplied. Use Refresh after editing a remote playlist on another device, or Retry after a loading failure. Filtering never deletes downloads automatically.
