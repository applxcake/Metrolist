# Device Connect

Device Connect uses its own authenticated, encrypted JSON protocol under `shared/.../deviceconnect/`. It does not use `metroproto` or Listen Together codecs. The audible device owns playback; controllers send commands and display its state.

Device Connect is available in Settings → Integrations and the player device picker on Android and desktop, without unlocking Devtools. It is off by default; the normal enable preference is restored on startup when local-network permission is available. Disabling Device Connect closes discovery, listeners, sessions and remote control without deleting paired devices. iOS does not expose Device Connect; its cryptography is not implemented.

A failed listener start is shown beside the enable setting with a retry action. Discovery failures are shown beside Rescan, separately from an empty device list. The enable preference retains the user's intent after a network failure.
Failed discovery registration or browsing is retried even before the first pairing, with exponential backoff from 30 seconds to 10 minutes. Disabling Device Connect stops retries.

Desktop uses the system hostname when the Device Connect name is empty. Custom names take precedence, and clearing a custom name restores the default. Model metadata remains separate; if the OS hostname cannot be read, the existing model name is used.

Android and desktop also offer **Connect by IP address** in Device Connect settings. Enable Device Connect on both devices and expand this section under Advanced to see each listener's current port. Enter the target's LAN or VPN address and its displayed port (`IPv4:port` or `[IPv6]:port`) on the initiating device. The listener uses an ephemeral port, so check it again after restarting Device Connect. VPN addresses come from the VPN client; multicast discovery is not required. The VPN and firewall must allow traffic between peers to this port.

Manual connections accept private IPv4, shared-address-space IPv4 (`100.64.0.0/10`, used by Tailscale and NetBird), and local IPv6 addresses. Public Internet addresses and hostnames remain blocked. The existing identity handshake, same-account checks, mutual code approval, saved pairing proofs and encryption apply unchanged. After losing a manual connection, enter the endpoint again to reconnect; automatic discovery still uses LAN interfaces.

The player device picker on Android and desktop offers a **Default playback device** selector for paired devices, including currently offline ones. Choose **None** to clear it. With no active Device Connect session, starting a queue, selecting a track or resuming playback uses that default only when its authenticated playback connection is available. An existing session keeps its selected output. Unavailable defaults and local-file queues play locally; forgetting the selected device clears the preference. Cast and Listen Together ownership take precedence, and discovery alone never moves current playback to the default.

## Trust and playback ownership

Pairing is mutual and non-transitive. Controllers A and C may both control B without trusting each other. Every new pair still needs approval. Code-capable peers compare the same code and approve on both devices, including when signed in to the same account; the public account fingerprint is only a discovery filter. Pairing acceptance uses a monotonic five-minute deadline, independently of wall-clock corrections.

Before transferring playback to another target, release existing controllers. They retain paused queues and must connect directly to the new target. Do not relay trust through a controller. Release messages apply only to their matching session.

Controllers stop local audio, video and preloads instead of decoding muted media. They publish metadata and a monotonic playback clock for artwork and lyrics. Only the audible target records scrobbles/history and publishes external presence.

On Android, a received queue-track change replaces the active player media directly. It must not enter same-track warm replacement, which waits for a second player to buffer and match the outgoing timeline. Queue edits that keep the current occurrence do not reload audio.

`DeviceConnectPlaybackPort.setControllerPlayback` applies received state without loading media. Null exits controller mode with the queue paused and is a no-op on an audible target. A disconnect or rejected pull-back request must not start local playback. Failed unconfirmed transfers restore the saved position without counting time spent waiting as played audio. Keep playback speed and pitch consistent across the target and its controllers, including transfers and pull-back.

Volume commands accept finite values from 0 to 1 and change the audible target's app volume without reloading playback. Full state and scalar updates report that volume to every attached controller. Controllers retain their own local volume for disconnect or pull-back, and transferring playback preserves the new target's volume. Older playback versions cannot join a playback session.

## Compatibility and queues

Peers require exact playback version 4 (including batch reordering, volume commands and feedback). The authenticated optional `supportsPlaybackClock` capability defaults to false when absent. Never infer support from unauthenticated state.

The authenticated optional `supportsPlaybackPitch` capability defaults to false. Send `PITCH` commands only to targets that advertise it. Controllers reject pitch commands locally when the target lacks this capability; speed and other playback controls remain available. Snapshots and scalar updates carry an optional `pitch` multiplier from 0.5 to 2. Missing pitch preserves the receiving player's current pitch. Older peers ignore the added JSON fields, so playback version 4 remains compatible. Speed commands leave pitch unchanged, and pitch does not affect the playback clock.

Capable peers may use scalar `UPDATE` messages referencing an accepted `queueRevision` and nonempty `queueStateId`. Validate indices and scalar values. A cache miss requests full `STATE`; new queues still need song, occurrence, shareability and transport-size validation. Preserve duplicate occurrences and revision checks for indexed commands.

Legacy peers receive full state on track or scrobble-session changes and one-second progress updates. Capable peers use immediate changes and less frequent clock corrections. Clocks honor speed, stop while paused/buffering and stay within track duration. Keep the scrobble session available for transfer.

Android media-session bulk move, remove and replace requests remain rejected while following another device; that adapter still exposes only single-item move and remove commands.

Selected queue reordering sends one revision-checked `REORDER` command containing a permutation of queue indices. The target validates that every occurrence appears exactly once and retains its current occurrence, playback position and shuffle identity, even if playback advanced while the command was in transit. Both peers need playback version 4; version 3 peers cannot join these playback sessions.

Radio queue replacement sends the optional `preserveCurrentTrack` flag. The audible target keeps its current position and playback instance when the seed still matches a ready track; if it has advanced to another track, the seed starts at zero. Older targets ignore the flag and use the supplied position, so they may briefly reload audio.

Queue replacement still requires a complete snapshot. First-page-only replacement needs negotiated continuation ownership, cancellation and acknowledgement support before it can be introduced.

## Transport and account identity

Incoming unauthenticated connections are limited to two per source and four total, leaving capacity for outgoing and authenticated peers. Discovery retains alternate endpoints and prioritizes authenticated endpoints until a connection attempt fails; advertisements do not replace a live session endpoint. Desktop discovery shutdown waits are bounded and report stalled operations.

Each peer has a bounded outgoing queue. Replace only adjacent redundant clock samples; preserve state, seek and command ordering. Assign encrypted sequence numbers and send chunks under the send mutex. Disconnect a stalled or overloaded peer instead of blocking playback. Local queue acceptance is not proof of remote delivery, so retain transfer timeouts and disconnect recovery.

Personal data-sync IDs such as `||account-id` normalize to `account-id`; channel IDs such as `channel-id||account-id` normalize to `channel-id`. Use the same helper for web/token login and pairing. Cached account identity must be keyed by the exact cookie and data-sync ID and invalidated by logout, credential rotation or account changes.

Existing signed-in sessions without a usable account ID cannot pair. Peers exchange the existing `resolved` identity flag, without an account proof for an unresolved session, before rejecting the connection. This lets both updated devices show an account-identity recovery message instead of **Different account**, and retain the peer for retry. Sign in again and select the same YouTube channel on both devices. Explicitly reselecting the current account uses its returned data-sync or page ID when the saved ID is missing; if neither is available, the login flow must obtain fresh credentials. Recovery never guesses a channel or allows unresolved accounts to pair. Genuine account mismatches remain blocked.

## Verification

```bash
./gradlew :shared:desktopTest --tests 'com.metrolist.shared.deviceconnect.*'
```

Compile Android, desktop and shared iOS code after changing the playback port. Test mixed versions, multiple controllers, rejected transfers, pause/buffering and disconnect on devices. Confirm controllers open no local media streams.
