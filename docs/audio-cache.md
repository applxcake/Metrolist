# Playback audio caching

Android and desktop can retain direct-file playback bytes without a second media
transfer. `HttpRangeInputStream` sends each validated HTTP response range to an
optional `DirectPlaybackCache.Capture`. The capture is separate from the reader's
small in-memory chunk cache. Video, manifests, unknown-length direct media and
SABR do not use this path.

A capture becomes eligible only when the union of recorded ranges covers exactly
`[0, contentLengthBytes)`, every response reports the same total length, and the
file length matches. Tail probes, overlapping reads and backward seeks are safe;
a forward seek leaving a hole cannot publish a sparse file as complete. Closing
an incomplete source deletes its capture and releases waiting cache work to the
existing full-download fallback. A cache-job cancellation does not cancel playback.

The existing automatic-cache eligibility threshold and manual-removal policy
still decide retention. Eligible work waits for capture completion or source
closure outside storage locks. Completed captures are consumed once, using rename
when possible and copy otherwise, before the normal cache publication and eviction
steps. The exact signed URL, headers and known length identify a capture; a new
resource URL may miss it and use the fallback. A failed capture never fails playback.

Desktop direct audio hands HTTP failures to recovery through the normal prepare or
decoder failure path, preserving the original status and play/pause intent. It does
not also trigger recovery from the range stream's expiry callback. Expired or
rejected URLs are refreshed within the existing recovery budget; unsuccessful
intermediate candidates are logged locally, and only exhausted recovery is sent
to the playback error reporter.

Captures reserve at most the configured cache budget (at most 512 MiB per file)
and retain at most four entries. Starting another capture discards oldest entries
when that reservation would exceed the budget. Disk-space checks keep a 1 MiB
reserve and amortize filesystem queries over at most 8 MiB of writes. Temporary
captures are not cache entries and are not advertised as available offline. Their
reservation is separate from the persistent cache limit, which still runs on
publication. Abandoned partials from an earlier process are removed when the
capture directory is first used again. Clearing or disabling the cache discards
outstanding captures. Android cache clear also invalidates pending publication;
desktop clear/disable cancels pending cache jobs.

SABR keeps its existing separate-download and active-playback exclusion policy:
its seekable spool does not establish a complete reusable muxed file through this
API. iOS continues using AVPlayer's HTTPS asset and a separate cache transfer;
there is no AVAssetResourceLoader interception yet.

## Downloads and storage

Android and desktop reuse an existing complete cache entry for a download only
when the resolved selection has the same known itag, MIME type, codecs and length,
and the actual file size matches the recorded size. Resolution still runs to
check the requested quality. Legacy desktop cache entries without representation
metadata cannot be promoted. Desktop retains its existing tagged M4A transcoding
step; Android retains configured internal, MediaStore and document-tree publication.
The cache source survives a failed copy/export; normal successful Android
publication replaces it with the download record.

Android single-stream downloads require exact agreement with known length, and
206 responses must represent the entire requested file. Coroutine cancellation
and download-control cancellation cancel OkHttp calls, including blocked response
reads and probes. Known-length range transfers omit the one-byte probe and use
four workers that claim the next chunk immediately. Unknown-length range probing
and validated single-stream fallback remain available.

Android publication/removal updates related database rows in one transaction.
Downloads and location migrations retain the previous file until the new metadata
commits, and remove the newly published file if that commit fails. Once publication
starts, coroutine cancellation waits for the file and metadata to finish together;
transfers remain cancellable before publication. Failure to delete an obsolete
source is logged while the committed replacement stays available.
Reconciliation rereads only missing-file candidates under their song lock. Download
membership queries are restricted to candidates in batches of 900. Availability
checks can use `getCachedPlaybackResource(song, touch = false)`; playback LRU writes
are coalesced to at most once per minute per song. Automatic cache intentions retain
at most 32 tracks; speculative SABR targets are pruned on queue-session changes.
Failures wait 60 seconds between attempts and stop after three attempts per session.

On iOS, transfers use unique temporary files under a song stripe. The global
storage mutex protects only preparation and publication, not network I/O. Readers
still wait for an in-progress publication and validate the latest row. Publication
rejects a replaced/removed source row, and clearing the cache invalidates pending
cache writes. Reconciliation and clearing skip registered in-flight temporary
files; completion/cancellation removes them.

YouTube's direct m4a files are fragmented MP4, yet their empty `moov` declares the
full duration. AVFoundation adds the fragment durations on top, so a saved file
played at double length with trailing silence. iOS zeroes the `mvhd`, `tkhd` and
`mdhd` durations of such files after each transfer, and again when an older
stored file is opened. This matches what ffmpeg writes for fragmented output.
Files whose `moov` describes samples are left unchanged.

## Verification

Backend regression suites cover capture coverage and identity, cancelled blocking
HTTP calls, truncated single responses, useful range requests without probes,
cache-to-download promotion, publication failures/cancellation, migration rollback
and retry backoff. The iOS storage test verifies that
a blocked transfer does not block a lookup and cannot republish after cache clear.

Device validation should measure CDN bytes over completed cold-cache listens,
seek/skip and crossfade transitions, cache disable/removal during capture, low-disk
failures and cached-album downloads to every storage destination. For iOS, test
cached playback during a throttled unrelated download, and clear/cancel while a
transfer is suspended. No UI or live-network tests are required for the backend
fixtures.
