# Listen Together

Listen Together uses binary protobuf frames over WebSocket with [metroserver](https://github.com/MetrolistGroup/metroserver). Shared client logic lives under `shared/.../listentogether/`.

## Protocol

Do not modify the `metroproto` schema from this repository. Coordinate upstream changes and keep all representations in sync:

1. The `.proto` definitions in `metroproto/`.
2. JVM class generation in `listenTogetherProto`.
3. Kotlin models and validation in `shared/src/commonMain/.../listentogether/network/Protocol.kt`.
4. Both `shared/src/jvmSharedMain/.../listentogether/codec/MessageCodec.kt` and the hand-written `PortableMessageCodec.kt` in `commonMain`.

Import shared models from `com.metrolist.shared.listentogether.network.*`, not generated JVM types. The JVM codec import is `com.metrolist.listentogether.codec.MessageCodec`. Native targets have no generated protobuf runtime, so add fields and messages to the portable codec by hand. The portable parser rejects messages with more than 16,384 fields per protobuf object to bound allocation work. Room-entry responses require a state with matching room identifiers.

`ProtocolFeatures.supported` advertises capabilities and the server returns the enabled subset. Older servers enable none. Preserve that compatibility path:

- `request_id` correlates responses. Automatic-traffic errors go to the log rather than clearing the room or appearing to users. Retry `sync_rate_limited` after a second; still report `queue_too_large`.
- `origin_tag` prevents echoed host edits from reverting newer state. `host_sequence` prevents older observations from overriding a seek.
- `drift_report` supplies timeline correction. `desync_canary` requests full state when track/queue hashes disagree.
- `server_restarting` retains playback and reconnects after the announced delay plus jitter without counting a failed attempt.
- `replace_queue`, `track_revision` and `suggestion_ack` provide complete queue replacement, track-change acknowledgement and guest suggestion IDs. Empty replacement queues must still replace existing state.

Codec work runs on `Dispatchers.Default`. Outgoing encoding stays ordered, captures the negotiated compression setting and discards results after a connection changes. Incoming decoding stays sequential; playback and room updates resume on the caller's dispatcher after checking the connection generation.

## Guest and recovery rules

Keep the previously committed queue and station metadata until room audio preparation succeeds. Remote queue loads prepare paused; guests resume only after synchronization, and host queue imports explicitly start playback. Failed or cancelled loads must not destroy that state. Recovery stays paused even when the host sends play. Host transport updates cannot change retained local playback before the guest has its room track. Empty sync snapshots cancel pending loads and pause without discarding the committed queue.

Pending joins can be cancelled and are resubmitted after a transport reconnect. Approval decisions stay visible until delivery. After reconnect attempts are exhausted, Retry resumes the connection while Leave Room unlocks local playback. Failed guest track loads show the affected track and a retry action.

Auto-approved song suggestions notify the host only after server confirmation. Android keeps the confirmation notification separate from pending approval actions; all platforms also show an app-wide message. Rejections, manual decisions and leaving or losing the host role discard pending automatic-approval feedback.

Guest suggestions made during reconnect wait for room authentication. With `suggestion_ack`, unacknowledged sends retry after reconnect, and repeated taps coalesce while the same song awaits a decision. A server `duplicate_suggestion` response confirms that a retry reached an existing pending suggestion. Leaving the room clears unsent suggestions.

With `request_id`, host approval and rejection rows stay visible until the server acknowledges the decision. Failed decisions remain available for retry. Confirmed automatic approvals use that acknowledgement for host feedback.

Leaving a room unlocks local playback. Reconnecting a host on the same track resumes publication without a new track barrier. Reconcile disconnected queue/volume edits against the server snapshot before publishing them again.

Guest volume and mute controls change local volume. Turning off Sync host volume prevents host volume updates from overriding that choice; transport and queue controls remain locked.

Listen Together settings need only the integration master switch to be on. Hosts and guests can edit preferences, manage servers and blocked users, read help and inspect logs, even with a blank username. Room creation and joining still require a username. Automatic approval preferences apply when that user hosts a room; guests cannot change the current host's approval rules or moderate participants. Changing servers or disabling the integration still leaves the current room.

Queue publication reads the player's queue snapshot, including its current occurrence, rather than delayed UI flows. Server queue updates serialize with host publication and preserve unpublished host additions, removals and reordering. Guest queues follow the resulting canonical upcoming queue, including duplicate occurrences and empty replacements. Legacy host queue acknowledgements are consumed once.

Removing the final host track pauses guests and clears the upcoming queue. The current server retains the last track's metadata because `change_track` requires a track. Clearing that metadata needs an upstream server action.

Changing servers replaces an active or reconnecting connection immediately. It cancels pending room requests and clears the previous server's room and saved session; rooms are not transferred between servers. Selecting a server while disconnected only saves the selection.

On Android, reading guest-lock state must not construct the network manager. Room entry and recovery request playback binding on demand; see [Android startup](android-startup.md). Read the playback position when synchronizing instead of forwarding an idle UI position clock.

The integration master switch defaults to on. Disabling it disconnects the transport, cancels pending room requests and retries, and clears the saved room session. Room creation, joining and session restoration remain blocked until the switch is enabled again. Enabling it does not rejoin the previous room. While disabled, Listen Together is hidden from navigation, player and queue menus, and settings search on every platform. Invitation links and room shortcuts do not open it. Its entry in Integrations remains available to turn it back on.

## Invitation links

On Windows, launching the packaged desktop app registers `metrolist://` for the current user, with no administrator privileges. The registry command quotes the packaged executable and forwards the URL as one argument. Both `metrolist://listen?code=ABCDEFGH` and `metrolist://listen-together/ABCDEFGH` use the existing desktop invitation handler, including forwarding to a running instance. Development runs do not register a handler. Launch the app again after moving its portable directory to refresh the registered path.

HTTPS invitations still need a website handoff: the invitation page must offer a link to `metrolist://listen?code=<encoded room code>`. Registering the custom scheme does not associate the HTTPS domain with Windows. The separate MetrolistManager installer does not yet register or remove this handler; installation without a first app launch and uninstall cleanup need companion changes there. Verify browser activation with the app closed and running on Windows, including an installation path containing spaces and non-ASCII characters.

Desktop retains invitations when direct joining needs a username or room-switch confirmation. Leaving the screen consumes the invitation. Invitations prefill the join form. Android and iOS use shared validation for eight-character room codes in HTTPS invitations and `metrolist://listen-together/<code>` links. Android also accepts invitations shared as plain text. If another room is active, the shared screen shows both room codes and asks whether to leave before opening the join form; dismissing the prompt keeps the current room. On iOS, `iosApp/Configuration/iosApp.entitlements` requests `applinks:metrolist.cc`, and URL/user-activity handlers forward to the shared parser.

Direct delivery of `https://metrolist.cc/listen?code=...` still requires deployment work after the signed app identifier is known:

- Serve valid Apple App Site Association JSON at `https://metrolist.cc/.well-known/apple-app-site-association` or the domain root, without redirects or an HTML fallback.
- Register the signing-team-prefixed application identifier and allow `/listen`.
- Use a provisioning profile with Associated Domains. Unsigned or independently re-signed IPAs are not covered by that association.

A preview deployment on another domain does not configure `metrolist.cc`. Verify links copied from another app on a real device, including cold starts. Linux Kotlin compilation cannot verify Swift handlers, entitlements or delivery.

## Verification

Run `./gradlew :shared:desktopTest` for generated JVM classes and codec tests. `PortableMessageCodecTest` is in `commonTest`. After protocol or synchronization changes, test guest failures, empty queues, reconnects, seeks and mixed server capabilities on devices. Do not infer native link or playback behavior from backend tests alone.

`ListenTogetherServerIntegrationTest` runs two shared managers against a real local metroserver process. Build metroserver in its separate checkout with `go build -o /tmp/metroserver-test ./cmd/metroserver`, then set `METROLIST_TEST_METROSERVER_BINARY=/tmp/metroserver-test` when running `:shared:desktopTest --tests '*ListenTogetherServerIntegrationTest'`. The suite skips when that variable is unset and fails when the supplied executable cannot run.

Each test uses a temporary database and an available port. Fake playback avoids YouTube and audio hardware; real WebSocket capability negotiation and protobuf messages go through the server. The tests cover creation, pending joins and approval, play/pause, paused and playing seeks, track and queue changes, suggestion approval, leaving, guest and host reconnection after TCP loss, and the Retry action after reconnect attempts run out. They assert the manager flows collected by the desktop control screen, including participant connection status, authentication, role and pending actions. The tests do not change production settings or connect to public rooms.

Manually verify the desktop screen layout and button interaction, audible synchronization with two players, prolonged network outages, and recovery on the deployed server. The local tests do not exercise the desktop audio adapter, real track resolution, TLS, or mixed server versions.

Custom server URLs can contain credentials. Store both the selected URL and the custom-server list through secure settings. Diagnostic reports redact WebSocket URL credentials, query strings and fragments before local sharing or upload.
