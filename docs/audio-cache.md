# Playback audio caching

Direct-file capture is implemented by `HttpRangeInputStream` and `DirectPlaybackCache` in `shared/src/jvmSharedMain/kotlin/com/metrolist/shared/playback/ffmpeg/`. Android and desktop share this implementation.

## Capture and publication

Android and desktop may retain direct playback bytes without another transfer. The capture is separate from the reader's small memory cache. Video, manifests, unknown-length media and SABR do not use it.

A capture is complete only when recorded ranges cover exactly `[0, contentLengthBytes)`, responses agree on total length and the file length matches. Overlapping reads and backward seeks are safe. A forward seek leaving a hole must never publish a sparse file as complete.

The signed URL, headers and known length identify a capture. Consume it once, renaming when possible and copying otherwise. Wait for completion outside storage locks. Failed or incomplete captures fall back to a full download without failing playback; cancelling cache work must not cancel playback.

Captures have a separate bounded reservation budget and never count as available offline before publication. Preserve per-file, entry-count and free-space limits. Delete abandoned partials on first use after restart. Clearing or disabling caching must invalidate pending publication and discard captures or cancel pending jobs.

Desktop direct HTTP failures enter recovery once through the prepare/decoder error path, preserving status and play/pause intent. The range-stream expiry callback must not start duplicate recovery. Report only exhausted retries to Sentry; intermediate failures remain local.

## Downloads and replacement safety

Promote a cache entry to a download only after resolving the requested quality and matching known itag, MIME type, codecs, length and actual file size. Legacy desktop entries lacking representation metadata cannot be promoted. Preserve desktop's tagged M4A transcoding and Android's configured storage destination. A failed export must leave the cache source intact.

Android downloads require known-length agreement; a 206 response must cover the full requested file. Cancellation must cancel blocked OkHttp calls as well as coroutine work. Keep validated fallback handling for servers without usable range support.

Publish or remove related Android database rows in one transaction. Keep the old file until new metadata commits, and delete the new file if that commit fails. Once publication begins, finish file and metadata changes together despite coroutine cancellation. Log failed cleanup without removing the committed replacement.

On iOS, hold per-song locks across a transfer, but use the global storage mutex only for preparation and publication, never network I/O. Revalidate the source row before publishing. Cache clear invalidates pending writes, and reconciliation skips registered in-flight temporary files. Completion or cancellation removes those files.

## Format-specific constraints

SABR uses a separate download because its seekable spool is not a complete reusable muxed file. iOS uses an AVPlayer HTTPS asset with a separate cache transfer rather than AVAssetResourceLoader interception.

YouTube's fragmented m4a files can declare the full duration in an otherwise empty `moov`. AVFoundation adds fragment durations again, causing double-length playback and trailing silence. iOS zeroes `mvhd`, `tkhd` and `mdhd` durations after transfer and when opening older stored files. Leave files whose `moov` describes samples unchanged.

## Verification

Run shared backend tests and the affected platform's [checks](checks.md#platform-checks). On devices, test completed cold-cache playback, seeks, crossfades, cache clearing during capture, low disk space, migration failure and every configured download destination. On iOS, verify that a throttled transfer neither blocks unrelated playback nor republishes after cache clear.
