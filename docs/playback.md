# Playback errors

**Skip to the next song on error** is off by default. Android, desktop and iOS retry the current song through their existing recovery paths first. After a terminal preparation, stream, decoder or resolution failure, playback pauses on the failed queue occurrence. The existing playback error and retry controls remain available. This also applies to downloaded and local audio.

Turning the setting on allows one automatic advance after an eligible terminal failure. Android retains its existing limit of three consecutive failure-driven skips. Desktop and iOS use the same limit. Healthy playback rearms the limit after 30 seconds of media progress. A failing repeat-all queue therefore cannot cycle indefinitely. Repeat-one, a user pause, known offline state and network or timeout failures stop instead of advancing.

Android Auto, notifications and lock-screen controls follow the same setting. Android publishes its existing media-session error only when playback stops, preserving the notification during an allowed advance and retaining the sign-in action for authentication errors.

Listen Together hosts and audible Device Connect hosts use their local setting. Guests and Device Connect followers report local failures without changing the host queue. Staged room and Device Connect loads retain their coordinator's admission and retry rules. A failed background preload or stream renewal retains the current song and does not trigger an error skip.

Android and desktop retain network recovery after a stream timeout even if a replacement fails preparation with another error. Desktop uses its warm handoff for on-demand replacements at the outgoing position, so preparation does not pause the outgoing audio. Live streams and pending resume positions retain their existing handoff. The existing network recovery wait expires after two minutes of stalled playback; advancing or paused playback does not consume that wait.

Android and desktop keep recovered failures in the playback event log and skip Sentry capture. SABR attestation rejection and transport timeouts remain reportable when recovery is exhausted. Their exception type alone does not prove recovery succeeded. Desktop terminal reports include the original failure category, stage, playback instance and position alongside the last recovery error.

For Android position jumps, export the playback event log immediately after reproduction so its 500-event buffer retains the affected song. `Android seek requested.` records a seek through the playback controller. `Android native position discontinuity.` records Media3's reason and old and new positions. Both include the playback instance and queue request. Compare them with preparation and recovery events to distinguish requested seeks, native timeline changes and stream replacements. A `user_seek` output-recovery signal alone does not list every seek.

Desktop prebuffering retains media-source errors so recovery can classify rejected URLs, attestation failures and timeouts.

Rejected or expired media URLs have up to two fresh-URL recovery attempts per song, including when earlier SABR recovery spent its retry budget. Recovery keeps the playback position. A 403 excludes the rejected profile and leaves sibling SABR transports available. Expiry renews the URL through the selected client without excluding its profile. After ten seconds, automatic audio extraction also tries SABR while the original extraction continues. The first usable result wins within the existing twenty-second preferred-client window, and the remaining attempt is cancelled. Explicit client selections and video keep their existing waits. Queue deadline reports identify stream resolution or its recovery action. iOS range captures retain HTTP status codes and retry rejected or expired URLs before the existing codec fallback.

Normal song completion, manual Next and Previous, crossfades and the existing offline selection of cached songs retain their behavior. Unavailable items remain excluded from queues.

iOS retires failed URL captures when the replacement request changes, even while an old asset retains a lease. An unchanged rejected request stays excluded so optional captures can fall back to native HTTPS once. Codec failures retain their format exclusions. A SABR extraction cooldown leaves an already pending Direct result eligible; caller cancellation still cancels both attempts.

Backend checks cover the shared decision and skip limit, Android terminal-error state, desktop occurrence validation and iOS resolution and native failures. Maintainers should verify both setting values on devices with an uncached failing song, local audio, repeat-one, repeat-all, paused recovery, Android Auto, notification retry and synchronized host playback. iOS native tests require macOS and Xcode.

## Sleep timer

Android, desktop and iOS use the shared sleep timer dialog. It accepts durations from one minute through 23 hours and 59 minutes. Set as default saves the duration, option to finish the current song and fade option. Reset restores those saved values, or 15 minutes with both options off when no default exists. Closing an active timer dialog leaves the timer running; Cancel timer stops it and restores its gain.

With finish current song enabled, the countdown keeps full volume until it expires, then arms the existing end-of-song timer and cancels any crossfade. Fade out applies to the final song instead of the countdown. Android and iOS fade over the final minute, or the remaining portion when the timer expires with less than a minute left. Desktop preserves its existing fade curve based on the final 60 seconds of output, including playback-speed changes, and its Cast volume restoration. Unknown-duration songs keep full gain until their duration becomes available. The end-of-song event stops playback even when the duration stays unknown. Desktop retains its wall-clock deadline so time spent suspended consumes the countdown.

## Seek diagnostics

The exported playback log records each Android seek request separately from native position discontinuities. `seekSource` identifies lyrics taps, the seek bar, media-session commands, recovery, replacements, queue restores and other callers. Lyrics taps include the original line index, rendered list index, displayed line start in milliseconds, song and global offsets, and whether the displayed lyrics were retimed. Media-session seeks include the command, so Bluetooth or other external-controller seeks can be distinguished from app gestures. Recovery and replacement requests include their reason and the primary or secondary player identity. These events use the existing 500-event buffer. Export it immediately after a jump.

Seek-bar release requires a new value change and the same song and duration used by the gesture. Changing the duration or track cancels the pending gesture. Unknown-duration and live tracks cannot be scrubbed through the shared player seek bar.

Warm audio replacements keep the candidate muted until the outgoing player has paused and completed release. Only then does the replacement become the primary player and restore its output gain. A retired player's callbacks cannot publish playback intent, completion or position changes. Failed preparation leaves the outgoing player active. Intentional crossfades retain their existing overlap and gain ramps.

The event buffer also records each native player's creation, play intent, rendering state, volume, speed, AudioTrack lifecycle and release, with its player ID. Compare player IDs and output gains to check for overlapping replacement audio. Muted replacement playback during warm-up is expected. Volume-only changes are sampled at most twice per second per player, using the latest gain. Mute and restore transitions and lifecycle events log immediately; release cancels pending volume samples.
