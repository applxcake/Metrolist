# Android startup and playback binding

A browsing launch creates `PlayerConnection`, but does not bind or create `MusicService`. The connection decodes the existing persisted queue and position checkpoint on IO and publishes paused song metadata, queue summary, position, repeat and shuffle state. Queue occurrence keys belong to the live player and are not synthesized for the preview. Opening the full player connects before its editable queue becomes available.

Playback commands request one `BIND_AUTO_CREATE` connection and retain their order until the service finishes restoring its queue. A service started externally (Android Auto or Media3) signals the connection to attach. Authenticated Device Connect peers also require the playback port and trigger binding. A remembered queue alone does not auto-play: accepting the continue-playback prompt or pressing play resumes it. Dismissing the preview clears the persisted queue without creating a service.

Resuming an unprepared queue preserves its selected position. A seek during URL resolution replaces the pending playback request with the new position and current play/pause intent, so the completed resolution cannot restore an earlier seek target.

The manifest registers Media3's `MediaButtonReceiver`. `onConnectAsync` returns its authorization result immediately for legacy browsers: they block the main thread while waiting for that future, so completing it through the main-thread startup/restore jobs deadlocks. Modern controller connections, browse callbacks and playback-resumption callbacks retain their startup gates; `onPlaybackResumption` resolves the restored selection and position. Widget playback uses the same lazy connection. Cold widget updates and download-notification actions retain their broadcasts while waiting for startup, instead of being discarded.

Media button preferences put Like before Shuffle, Repeat and Radio. Android's system media controls typically expose only two custom-action slots, so putting Like third hides it. Command authorization and the presence of a current song still determine whether each action is enabled.

## Startup gates

Every application process explicitly initializes the Compose resource reader with its application context. The `:crash` process returns before ordinary app startup, and Android does not run the resource content provider there; crash reporting must still be able to load the shared strings.

`App.infrastructureReady` means Koin, locale, migration checks and notification channels are installed. Services can construct their platform/session objects at this point. `App.startup.await()` additionally waits for liked-song decoding and Compose snapshot publication on IO, persisted account restoration, and database-dependent setup. Media-session liked-state collectors, modern controller admission, browse requests, queue restoration, download draining, widgets and activity content wait for that gate. A pending backup restore is tracked separately, so ordinary hydration does not cause activity recreation. Backup restore still completes before infrastructure and database readers are initialized.

Visitor-data refresh during account restoration applies only while the persisted credentials and visitor data are unchanged. A login, logout, or another visitor-data update during the request discards its stale result; cancellation stops restoration.

## Optional startup work

- Listen Together's full manager is created on its screens, an invitation, or a persisted room session. Reading the guest-lock flag does not create its network client. Entering the room feature also requests its playback connection, including persisted room recovery and queue-import actions. Existing managers survive navigation.
- Spotify restores when the import screen or an import operation needs the account. Stored credentials are not presented as a newly validated session.
- Discord opens its preference store at startup, but only credential encryption/decryption accesses Keystore.
- Startup update checks use the single-release summary. The Updates screen loads cached history on IO. Due network checks retain their existing feed and prerelease rules.
- Downloaded-font loading and validation runs on IO on Android and desktop, with the system family displayed until it completes. Desktop retains its language-coverage check.
- The initial custom Android palette is reused by its producer, avoiding the second identical calculation.
- Android ordinary preference getters read one in-memory DataStore snapshot. Successful writes and batch imports replace the snapshot only after DataStore commits; rollback and synchronous failure behavior remain intact. First hydration and writes are still synchronous.

Full storage reconciliation runs at most daily after success, or when configured cache/download storage changes. Successful tracked-playlist reconciliation is reused for one hour; offline launches and failed requests do not advance its timestamp. These are launch-triggered audits, not a new background scheduler. Per-playback file validation and explicit storage migration remain in place. Backup restore resets both timestamps. A healthy library can therefore avoid its O(library-size) scan and remote playlist fetches on repeated cold starts; externally deleted files may remain listed until validation or the next audit.

Legacy migration recovery and SQLite identity classification remain synchronous. Caching only “onboarding completed” would not detect a database replaced by a legacy install; skipping the recovery marker check would risk an interrupted migration. A broader asynchronous infrastructure gate must preserve Android's synchronous service binding contract before moving that work.

## Verification and measurement

Backend tests cover deferred command ordering, disconnection/failure handling, real `PlayerConnection` construction with a counting service-binding context, paused preview restoration/dismissal, suspended startup hydration, maintenance deadlines/clock rollback, and preference snapshot/import/rollback behavior. Run Android assembly and unit tests plus `:shared:testAndroidHostTest`; compile desktop after changing font loading.

Projected changes from code paths, not device timings: browsing creates zero playback services/ExoPlayers instead of one; first preference hydration performs one DataStore collection instead of hundreds of per-key blocking collections; initial custom-palette generation falls from two calls to one; liked-catalog O(number-of-likes) decode/allocation and font file validation leave the main thread. Queue JSON is still decoded once on IO for the preview and again when a live service restores.

On hardware, trace a browsing launch with no queue and with 5,000/20,000 likes, and confirm there is no `MusicService created` event until a playback interaction. Test rapid cold play/seek/pause, queue selection after expanding the preview, dismissing the preview, returning to active playback, notifications, Bluetooth/media-button resumption after process death/reboot, Android Auto browse/search/resume, all widget playback targets, offline downloads, pending backup restore, Listen Together reconnect/guest synchronization, and Device Connect transfer. Compare startup main-thread slices, SQLite/Binder/filesystem activity and network requests; no device timing is asserted here.
