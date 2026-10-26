# Playback audio caching

Direct-file capture is implemented by `HttpRangeInputStream` and `DirectPlaybackCache` in `shared/src/jvmSharedMain/kotlin/com/metrolist/shared/playback/ffmpeg/`. Android and desktop share this implementation.

## Capture and publication

Android and desktop may retain direct playback bytes without another transfer. The capture is separate from the reader's small memory cache. Video, manifests, unknown-length media and SABR do not use it. On Android, the song-cache size setting controls capture and queue caching independently of the Auto load more recommendation setting.

A capture is complete only when recorded ranges cover exactly `[0, contentLengthBytes)`, responses agree on total length and the file length matches. Overlapping reads and backward seeks are safe. A forward seek leaving a hole must never publish a sparse file as complete.

The video id, itag, MIME type, codecs and known length identify a capture. Signed URL rotation does not invalidate it. Wait for completion outside storage locks and copy the file once. Only a capture covering the whole file is published; the cached list never shows a partial track. When playback finishes, uncaptured holes left by forward seeks are fetched to complete the capture before publication. If playback was abandoned before reaching the end, automatic caching aborts without starting a full transfer. Downloads and SABR keep their validated fallback transfers.

Partial captures stay session-scoped and serve later reads from `HttpRangeInputStream` without touching the network. A skipped track can resume from the captured prefix and then complete normally. Consume a complete capture once by copying it to the cache file. Cancelling cache work must not cancel playback.

Captures have a separate bounded reservation budget and never count as available offline before publication. Preserve per-file, entry-count and free-space limits. Delete abandoned partials on first use after restart. Clearing or disabling caching must invalidate pending publication and discard captures or cancel pending jobs.

## Next-track pre-cache

After the current track has played for five seconds, desktop and Android may fetch the first 1 MiB of the next direct HTTP track into its capture. The trigger is fixed at five seconds and the size at 1 MiB; there is no setting. Pre-caching is best effort, runs once per target and is cancelled when the queue target or cache settings change. It never publishes a cache entry and never appears in the cached list.

The next player preload attaches to the same capture. `HttpRangeInputStream` serves already captured ranges from disk, so the 1 MiB prefix avoids a duplicate network request and the remaining ranges are recorded during normal playback. Only a fully played track reaches `[0, contentLengthBytes)` and becomes visible as cached. Android no longer downloads upcoming queue tracks in full. iOS uses AVPlayer's native next-item preload for queued tracks and pre-resolves the first suggested track's stream URL; its full cache transfer starts after playback completes because AVPlayer has no read-through into this capture.

At natural EOF, Android starts an already prepared successor in the player callback before the service advances queue metadata. Repeat, crossfade, remote playback and stop-after-current-song still follow their own completion paths.

SABR direct captures are also written during playback, but SABR caching waits until the source is released. SABR does not use the 1 MiB pre-cache.

Desktop direct HTTP failures enter recovery once through the prepare/decoder error path, preserving status and play/pause intent. The range-stream expiry callback must not start duplicate recovery. Report only exhausted retries to Sentry; intermediate failures remain local.

Network interface changes leave cached, downloaded and device-file audio playing on desktop. Remote audio still enters network-change recovery. Android retries on network changes only when a remote source has already failed and playback is still requested.

## Downloads and replacement safety

Desktop playlist actions cache the complete song membership before downloading, so collection badges and menus can use the shared database download query without opening the playlist.

Promote a cache entry to a download only after resolving the requested quality and matching known itag, MIME type, codecs, length and actual file size. Legacy desktop entries lacking representation metadata cannot be promoted. Preserve desktop's tagged M4A transcoding and Android's configured storage destination. A failed export must leave the cache source intact.

Android downloads require known-length agreement; a 206 response must cover the full requested file. Cancellation must cancel blocked OkHttp calls as well as coroutine work. Keep validated fallback handling for servers without usable range support.

Publish or remove related Android database rows in one transaction. Keep the old file until new metadata commits, and delete the new file if that commit fails. Once publication begins, finish file and metadata changes together despite coroutine cancellation. Log failed cleanup without removing the committed replacement.

On iOS, hold per-song locks across a transfer, but use the global storage mutex only for preparation and publication, never network I/O. Revalidate the source row before publishing. Cache clear invalidates pending writes, and reconciliation skips registered in-flight temporary files. Completion or cancellation removes those files.

iOS moves the app container on every update or reinstall, so stored absolute audio paths go stale while the files survive. Storage reconciliation rebases each entry onto the current directory by file name before validating it; otherwise it would drop every row and then sweep the surviving files as unknown.

## Format-specific constraints

SABR uses a separate download because its seekable spool is not a complete reusable muxed file. iOS uses an AVPlayer HTTPS asset with a separate cache transfer rather than AVAssetResourceLoader interception.

YouTube's fragmented m4a files can declare the full duration in an otherwise empty `moov`. AVFoundation adds fragment durations again, causing double-length playback and trailing silence. iOS zeroes `mvhd`, `tkhd` and `mdhd` durations after transfer and when opening older stored files. Leave files whose `moov` describes samples unchanged.

For direct streams that AVPlayer reads without a local file, iOS finishes at the song's metadata duration only when AVPlayer reports a native duration at least 1.5 times longer. It still uses the native end notification for streams with a normal timeline.

## Verification

Run shared backend tests and the affected platform's [checks](checks.md#platform-checks). On devices, test completed cold-cache playback, seeks, crossfades, cache clearing during capture, low disk space, migration failure and every configured download destination. On iOS, verify that a throttled transfer neither blocks unrelated playback nor republishes after cache clear.
