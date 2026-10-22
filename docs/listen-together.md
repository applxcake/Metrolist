# Listen Together

Real-time shared playback over WebSocket with binary protobuf frames, against [metroserver](https://github.com/MetrolistGroup/metroserver).

## Protocol

The schema is the `metroproto` submodule, which is shared with the server. **Do not modify it from this repository.** A protocol change touches four places, and they must stay in sync:

1. `metroproto/` (upstream): the `.proto` definitions.
2. `listenTogetherProto`: generates protobuf-javalite classes from `metroproto/` for the JVM source sets. Output goes to `listenTogetherProto/build/generated/sources/proto/main/java/`.
3. `shared/src/commonMain/.../listentogether/network/Protocol.kt`: the Kotlin models (`TrackInfo`, `UserInfo`, `RoomState`, payloads, `MessageTypes`, `PlaybackActions`) and the payload validation.
4. The codecs:
   - JVM (Android and desktop): `shared/src/jvmSharedMain/.../listentogether/codec/MessageCodec.kt`, which maps the models onto the generated classes.
   - iOS: `PortableMessageCodec.kt` in `commonMain`, a hand-written proto3 wire codec, because there is no generated protobuf runtime on Kotlin/Native. A new field or message must be added here by hand.

`./gradlew :shared:desktopTest` regenerates the classes and runs `MessageCodecTest`, and `PortableMessageCodecTest` runs in `commonTest`. Import the models from `com.metrolist.shared.listentogether.network.*` and the JVM codec from `com.metrolist.listentogether.codec.MessageCodec`. Do not mix in generated types.

### Negotiated features

The client lists `ProtocolFeatures.supported` in `client_capabilities.features`, and the server answers with the subset it enabled for the connection. Older servers answer with none, and the client then behaves as before. The enabled features change behavior as follows:

- `request_id`: every message carries a request ID. Errors that answer automatic traffic (playback publication, `buffer_ready`, `request_sync`, pings) are only logged, not shown to the user or used to clear the room, and `sync_rate_limited` retries the sync after a second. `queue_too_large` is still reported.
- `origin_tag`: the host ignores queue broadcasts that echo its own edits, so an in-flight echo cannot undo a newer local edit.
- `drift_report`: while settled and playing, a guest's ping reports its position. The pong returns the drift from the room timeline, which feeds the same speed-or-seek correction as `driftCorrection`.
- `desync_canary`: a guest's ping carries `roomStateHash` of its current track and queue. On mismatch, the server pushes a `sync_state`.
- `server_restarting`: before a graceful server restart, the client keeps playing and reconnects once after the announced delay plus jitter, without counting a failed attempt.
- `host_sequence`: play, pause and seek carry a sequence taken when the position was sampled, so the server drops observations older than a seek sent meanwhile.
- `replace_queue`, `track_revision`, `suggestion_ack`: `change_track` always replaces the queue (even when it is empty), `buffer_ready` names the track change it acknowledges, and guests receive the IDs of their own suggestions.

Android creates the full Listen Together manager only for its screens, invitations, or a persisted session. The guest-lock facade remains available without creating its network client. Playback commands bind the Android service on demand; see [Android startup](android-startup.md).

Android room synchronization reads the current playback position directly from `PlayerConnection` when needed; the adapter does not forward the UI position clock while idle or in a room.

## Guest playback rules

- Failed or cancelled room-track resolution keeps the previously committed queue and its station metadata.
- Failed loads stay paused while room recovery retries, even if the host sends play.
- Host queue, position and skip commands cannot change the retained local playback until the guest has the room track. Updates to an in-flight matching room queue stay isolated from the committed local queue.
- Leaving the room unlocks local playback.
- Empty sync snapshots cancel pending room-track loads and pause playback while preserving the committed queue.

When a host reconnects with the same current track, it resumes publishing position, queue and volume without starting a new track barrier. Queue and volume changes made while disconnected are compared with the server snapshot and published again.

## Entry points (Android and iOS)

On expanded Android windows with a mouse or trackpad, Listen Together remains inside the persistent navigation rail and the app's centered, width-limited content pane. This is a presentation change only; room synchronization and the protocol are unchanged.

The Host/Join toggle clips both selected and unselected ripple effects to each button's rounded outline.

Open **Listen Together** from the home app bar to create or join a room without loading a song. **Settings > Appearance > Home actions** chooses whether Listen Together, history and statistics appear in the app bar, the account menu or nowhere. Listen Together defaults to the app bar, and history and statistics default to the account menu. These placement preferences do not apply to desktop.

The player and **Integrations > Listen Together** also expose room controls. Hiding a home shortcut does not leave an active room or disable synchronization.

## Invitation links

Invitations open the join form with the room code filled in. The code stays available in room settings.

On iOS, the target requests `applinks:metrolist.cc` through `iosApp/Configuration/iosApp.entitlements`, which both Xcode configurations inherit. Browsing-web user activities and custom-scheme URLs are forwarded to the shared invitation parser.

Opening `https://metrolist.cc/listen?code=...` directly in the iOS app needs configuration outside this repository, and it is **deferred until the signed application's identifier is known**:

- Serve valid Apple App Site Association JSON at `https://metrolist.cc/.well-known/apple-app-site-association` (or the root), with no redirects and without the website's HTML fallback.
- Register the signed app's application identifier in `applinks`, allowing `/listen`. That identifier includes the signing team prefix, not just the bundle ID from `Config.xcconfig`.
- Sign with a provisioning profile that supports Associated Domains. `build_ios.sh` produces an unsigned IPA, and sideloaded or re-signed builds are not covered by the website's association.

Deploying the `metrosite` preview (`https://feat-redesign2-metrosite.metrolist.workers.dev/`) does not associate the `metrolist.cc` domain. After setup, verify a copied invitation from another app on a real device, including from a cold start. Kotlin compilation on Linux verifies none of the Swift, entitlement or link-delivery behavior.
