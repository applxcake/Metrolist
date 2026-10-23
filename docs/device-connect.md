# Device Connect

Device Connect uses its own authenticated, encrypted JSON protocol. It does not use or modify `metroproto` or the Listen Together codecs. The audible device owns the queue and playback state; controllers route commands to it.

## Multiple devices

Several controllers can share one audible target. If A and C are each paired with B, both can follow and control B without pairing with each other. Pairing grants are not transitive; every new device pair requires mutual approval.

When the audible target transfers playback to another device, it releases its existing controllers before following the new target. Released controllers retain their queue paused. They must connect directly to the new target to follow it; Device Connect does not relay playback through a controller or automatically grant trust between its peers. Releasing the destination first also distinguishes an ordinary transfer to an existing controller from a response to that controller's pull-back request.

## Controller playback

Android and desktop controllers publish song metadata, queue, duration, playback intent and a monotonic clock through their existing player flows. They stop the local media pipeline, including preloads and video, instead of resolving and decoding muted audio. Artwork and visible lyrics continue to use the ordinary metadata consumers. Scrobbling, history and external presence remain owned by the audible target.

`DeviceConnectPlaybackPort.setControllerPlayback(playback: DcLocalPlaybackState?)` publishes a received state without loading media. A null value exits controller mode with the retained queue paused; it is a no-op on an audible target. Pulling playback back, or recovering a failed transfer, applies the saved snapshot through the ordinary media-loading path. Disconnect does not start local playback automatically.

Android applies controller speed changes to its stopped local player as well as its published clock, so returning playback to that player uses the same tempo while retaining the local pitch setting.

A rejected or unanswered pull-back request keeps the existing controller session without starting local audio. The target keeps playing if its return handoff cannot be queued. An unconfirmed outgoing transfer restores the saved position on failure, so time spent waiting is not counted as played audio. Release messages affect only their matching session.

The clock is clamped to the track duration, honors playback speed, and freezes while paused or buffering. The target samples its actual player every second and reanchors when drift exceeds 300 ms. Controllers publish progress locally every second; UI interpolation and lyrics continue to read their platform clock.

## Compatibility and queue revisions

The playback version remains **3** because existing peers require an exact match. Authenticated `DeviceInfoPayload.supportsPlaybackClock` is an optional capability, false when absent. No handshake or authorization rule changes.

When both peers support the capability, `UPDATE` can advance `trackRevision` and `index` while referencing the accepted `queueRevision` and nonempty `queueStateId`. It also carries `ready`; buffering freezes clock extrapolation. A queue cache miss requests `STATE`, and invalid scalar values are rejected. New queue content still receives full song, occurrence, shareability and transport-size validation.

Older peers receive full `STATE` on track and scrobble-session changes and retain one-second progress updates. A new controller accepts legacy `STATE` and `UPDATE` without the capability or `ready` field. Capable peers receive immediate state changes and approximately ten-second clock corrections during uninterrupted playback. For capable peers, ordinary progress and scrobble accumulation do not resend the queue; clock updates include the current scrobble session for handoff.

Platform ports read the immutable published queue snapshot. Sanitized queue lists are reused while queue content is unchanged, so periodic observations and received scalar updates avoid per-song copying and validation. Queue mutations still preserve duplicate occurrences and validate indexed commands against their revision.

## Transport and account state

Each peer owns a bounded playback outbox. Adjacent redundant clock samples may be replaced; state, seek and command boundaries retain their ordering. The peer worker assigns encrypted sequence numbers and sends all chunks under the existing send mutex. A full outbox or a five-second send deadline disconnects that peer rather than blocking the playback event processor. Broadcast snapshots share their immutable message and cached encoded bytes across peer workers. Queueing reports local acceptance, not remote delivery; existing transfer timeouts and peer-disconnect handling remain necessary.

Android and desktop web login normalize data-sync IDs with the same helper as token login and Device Connect. A personal-account ID such as `||account-id` retains `account-id`; a channel ID such as `channel-id||account-id` retains `channel-id`. Previously discarded IDs require signing in again to capture the missing identity.

Account material is cached against the exact cookie and data-sync ID. Every existing authorization check still reads those settings, so logout, credential rotation and account changes invalidate the cached identity immediately.

## Verification

Run shared Device Connect tests with `:shared:desktopTest --tests 'com.metrolist.shared.deviceconnect.*'`. They cover legacy/capable peer behavior, controller clocks, queue cache misses, bounded outboxes, multi-controller handoff and authenticated manager integration. Compile Android, desktop and iOS shared code after changing the port. Device tests should verify artwork/lyrics, media-session controls, pause/buffering, transfer and disconnect with mixed app versions, and confirm controllers open no audio streams.

Remote first-page queue replacement remains deferred: continuation ownership, cancellation and acknowledgements need a separate negotiated protocol. Full queue metadata interning and occurrence-delta undo are also deferred; the existing complete snapshot remains the recovery format.

## Related presence artwork

Discord external-asset resolution retains successfully resolved images when another image fails. Missing or failed URLs back off from 30 seconds to 30 minutes, permanent client errors wait 30 minutes, and rate limits honor numeric `Retry-After` or `retry_after` seconds. Concurrent requests serialize and recheck a bounded cache before sending, avoiding duplicate resolution of the same image. Tests use a mock HTTP engine (`DiscordExternalAssetsTest`); they do not contact Discord.
