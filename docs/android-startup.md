# Android startup and playback binding

Start with `App`, `playback/PlayerConnection.kt` and `playback/MusicService.kt` under `androidApp/src/main/kotlin/com/metrolist/android/`.

## Startup order

Android starts navigation at the configured default tab when opening a fresh task or restoring an activity after process death. Saved navigation stacks are restored across activity recreation in the same process, including rotation. A library startup tab also resets the prior library filter so its configured category opens. Explicit incoming destinations still take precedence over the default tab.

Crash handling is installed during `attachBaseContext`, before locale and provider initialization. Pending fatal reports bypass ordinary startup before locale preferences are read. App-controlled startup failures are recorded without escaping the application or Activity initialization boundary; database readers waiting for failed startup are cancelled. The launcher releases its splash and opens recovery only after its window gains focus. Recovery then terminates the partially initialized main process, so Restart starts fresh. The `:crash` process skips ordinary startup; its report, launcher shortcut and recovery update flow are described in [Crash recovery](crash-recovery.md).

Every process initializes the Compose resource reader with its application context. The `:crash` process exits ordinary startup early, but still needs shared strings because Android does not run the resource content provider there.

`App.infrastructureReady` permits construction of platform/session objects after Koin, locale, migration checks and notification channels are ready. `App.startup.await()` also waits for liked-song loading, saved account restoration and database-dependent setup. Modern controllers, browse requests, queue restoration, downloads, widgets and activity content must wait for that completion.

Backup restore finishes before infrastructure and database readers initialize. While a restore is pending, the activity replaces the splash with a restore indicator that does not read settings or the database. Keep legacy migration recovery and SQLite identity checks synchronous until an alternative preserves Android's service-binding requirements. An onboarding flag cannot detect a database replaced by a legacy install.

Saved account restoration runs on IO because the first credential read decrypts through Android Keystore. Startup readers remain gated until the saved session is installed. Account-restoration requests may apply visitor data only if their original credentials and visitor data are unchanged. Login, logout or another update invalidates the result; cancellation stops restoration.

For an incoming video link, the activity starts metadata loading and playback-service binding after startup completes, before composing the app. Eligible local audio links also resolve their stream in that background task, using the same resolver cache as the service. Links requiring video or audio-counterpart selection keep the service path. The existing link handler awaits that preparation and still applies the link's start position. Superseding intents and activity destruction cancel the metadata request. Internal cancellation of speculative stream resolution yields to service playback while the intent remains active. Playback-intent startup also binds the token process and prepares its WebView without fetching a challenge or credentials. Ordinary browsing does not prewarm it. Unused bindings retain the minter's six-minute idle limit.

Preference writes update the in-memory snapshot immediately and persist on one ordered background worker. Pending writes coalesce into the latest snapshot, including clears and removals, so slow or failed storage does not retain an unbounded queue of obsolete values. `Settings.flush()` blocks until earlier blob and preference writes are durable, retrying pending preference changes and propagating persistence failures. Backup, restore completion and app restart use this boundary. Crash handoff attempts it for up to 500 ms after opening recovery, then terminates even if the writer is stuck. Ordinary writes can still be lost if Android kills the process before persistence completes.

Last.fm API credentials are initialized by `App` before settings can open, independently of playback service creation. Only Last.fm authentication error 4 is reported as invalid credentials; transport and service/API failures have separate messages.

The default-network monitor allows online requests when Android reports an internet-capable network that is not blocked. It does not require successful system validation probes, which can fail while YouTube remains reachable. Network loss, missing internet capability and blocked access still mark the app offline; individual requests handle unreachable services and captive portals.

## First content frame

The launcher retains the system splash until startup completes and Compose lays out its first themed frame. Home also waits for the shared viewmodel to read its saved, session- and locale-validated Home snapshot and the first database Speed Dial pins. The avatar reports its image request result before release. Cache and avatar preparation share a 1,200 ms deadline measured from Activity creation; a slow request then yields to the Home skeleton. This deadline never bypasses database startup or the first layout. Recovery and pending backup restore bypass the presentation wait, and onboarding and other startup destinations do not wait for Home.

The splash and post-splash window use the same background resource. Compose replaces the window background with its resolved surface color before the first layout. Cached sections stay visible during refresh. Without a usable feed, Android, desktop and the shared mobile host show the shared chips, Speed Dial and shelf skeleton immediately. Its grid uses the same size preference and column/row calculation as Speed Dial. It has no entrance fade, and fetched content replaces it without a page entrance animation.

`MetrolistStartup` logs the splash-release elapsed time, cache and avatar readiness, and recovery/restore state. The shared `HomeViewModel` logs `startup cache restored` with the snapshot-read elapsed time and `startup cache ready` after loading database pins. Android 10 and newer also record the async trace section `Metrolist.startup.firstFrame`, from Activity creation to splash release. These intervals exclude process and Application creation; they measure preparation, not cold-start latency or display presentation. Device measurements and visual verification belong to the maintainer.

Verify cached and cleared-cache cold launches, slow/offline avatar requests, light/dark/pure-black themes, both grid sizes and portrait/landscape layouts. Check onboarding, non-Home default tabs, incoming links, backup restore and the startup recovery handoff. Compare a recorded launch before and after, including the first visible Home frame, to confirm the grey window and empty shell no longer appear.

MusicService restores normalized saved speed and pitch as soon as it creates its backend, including service-only Android Auto startup. A later phone UI connection observes active parameters without restoring preferences over temporary session parameters.

## Android Auto discovery

For an app missing from the car launcher, first check the [Android Auto installation steps](install/android.md#android-auto). `App.setPlaybackServicesEnabled` disables `MusicService` and `DownloadService` until onboarding completes, then enables both. Open the phone app after installation or a force stop before testing discovery.

Tester packaging uses the `release` build type and application ID `com.metrolist.music.kmp`. There are no product flavors or ABI splits. Debug and benchmark use `com.metrolist.music.debug` and `com.metrolist.music.benchmark` respectively. Inspect each variant's merged manifest under `androidApp/build/intermediates/merged_manifests/<variant>/process<Variant>Manifest/AndroidManifest.xml` after running its `:androidApp:process<Variant>Manifest` task.

The application must retain `com.google.android.gms.car.application` pointing to `@xml/automotive_app_desc`, whose `automotiveApp` element contains `<uses name="media" />`. `MusicService` must be enabled and exported, with both `android.media.browse.MediaBrowserService` and `androidx.media3.session.MediaLibraryService` actions and no binding permission. Keep the foreground-service and media-playback permissions. For a shrunk release APK, inspect the packaged manifest and referenced XML with the SDK's `aapt2 dump xmltree` and `aapt2 dump resources`; source XML alone does not verify packaging.

Check the installed release without changing component state:

```bash
adb shell cmd package query-services --brief -a android.media.browse.MediaBrowserService -p com.metrolist.music.kmp
adb shell dumpsys package com.metrolist.music.kmp
```

Use `adb -s <serial>` when multiple devices are connected. The query should return `com.metrolist.android.playback.MusicService`. In the package dump, check the installed version, stopped state and enabled or disabled component overrides. A successful query verifies Android service discovery, but Android Auto can still filter a sideloaded app through its own settings. Confirm launcher visibility and library browsing on a connected head unit or Desktop Head Unit.

## Background playback

Android playback uses Media3's network wake mode for primary, preloaded and replacement players. Media3 holds the CPU and Wi-Fi locks while playback is requested and the player is ready or buffering, then releases them on pause, stop or release. Audio offload may release the CPU lock while retaining the Wi-Fi lock. The playback foreground service does not replace these locks.

Progress sampling continues in the background once per second, with finer updates near crossfades. Ready PCM output and offloaded playback enter the existing bounded renderer recovery after 12 seconds without position changes. Pause, focus suppression and pending transitions reset that deadline. PCM network buffering keeps its source timeouts. Failure logs include screen interactivity, power-save mode and playback suppression to distinguish output stalls from interruptions.

The delayed screen-off focus recovery checks `AudioManager.isMusicActive` after the interruption and yields when another music session is active. It retains the interrupted-player, instance and queue-request guards. During crossfade, the secondary follows the primary's transient focus suppression and focus-gain resume without owning focus itself; ordinary buffering does not pause the overlap. Playback commands also cancel pending unmute resume, including a sleep-timer pause after an automatic mute pause.

Playback event exports include foreground changes, primary and preloaded playback intent, published playing state, surface attachment and Media3 audio underruns. For freezes on downloaded tracks or audio heard while the UI shows paused, export the log immediately after reproduction. These records distinguish output starvation, focus suppression and state disagreement without restarting playback on foreground entry.

AudioTrack initialization and release records include the actual offload mode, encoding and buffer size. State records also include offload sleep, normalization gain and the progress watchdog's elapsed stall time. Requested offload alone does not establish that the device used it. A brief buffering state does not trigger recovery unless position stops advancing for twelve seconds.

### Silent output diagnostics

Position changes do not establish audible output. AudioTrack replacement can retain the audio session, preferred device and output thread. Process death clears more state than a seek or track replacement. Do not infer a system-wide Bluetooth failure from one app's silence.

The Android audio output probe samples the raw AudioTrack playback head and routed device once per second. It counts bytes that the output accepted, including partial writes, and measures PCM16 peaks without changing the buffer. It logs `playback_head_stalled` after two seconds with queued frames and no head movement, or `zero_pcm` after two seconds of exact-zero PCM while playback is requested and output volume is positive. It records the matching `_cleared` event when a signal disappears during requested playback. These signals request diagnostics only. Source silence can produce `zero_pcm`; neither signal starts a recovery. Pauses and flushes reset stall tracking. Encoded offload is not interpreted as PCM.

Output creation, play, pause, flush, release and sampled route changes log an output identity, session, preferred/routed device IDs and types, usage/content type, performance mode, sample rate, encoding, accepted frame count, raw playback head, underruns and applied output volume. Ordinary player events, including the existing five-second position samples, include the latest output sample and its elapsed-realtime timestamp. Player records include primary/next identities, sessions, normalization, user volume, sleep and transition gains, and preload state. Output events add AudioManager mode, stream mute/volume, spatializer availability and MetroEQ format, preamp and limiter gain reduction. Compare event and sample timestamps, especially for paused preloads. The probe uses Media3's [AudioTrack output access](https://github.com/androidx/media/blob/1.12.0-alpha02/libraries/exoplayer/src/main/java/androidx/media3/exoplayer/audio/AudioTrackAudioOutput.java) and does not change routing or processing.

MetroEQ and normalization process PCM; the app does not create session-attached Android effects. External equalizers and vendor effects require an AudioFlinger dump to establish the actual session chain, enable/suspend state and gain. A spatializer reported enabled by AudioManager does not prove that a particular track uses its output. Public app APIs do not expose the AudioFlinger output handle or all external session effects.

For silence with advancing nonzero PCM and playback head, the probe cannot detect endpoint audibility. Export the playback log before killing the app, and record the audible onset and every attempted recovery with timestamps. Capture repeated AudioFlinger, policy and Bluetooth snapshots to compare the app's track/session, effect chain, output handle, route and streaming state. Preserve the first silent state before pausing, seeking or changing the route.

The following read-only commands are for the maintainer. Start logcat before reproduction, then run the second block as soon as sound disappears. Use the installed package name and one chosen serial. Keep captures private until credentials and personal data have been removed.

```bash
serial=DEVICE_SERIAL
capture_dir="sound-stop-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$capture_dir"
adb -s "$serial" logcat -b all -v threadtime > "$capture_dir/logcat.txt"
```

In a second terminal with the same `serial` and `capture_dir`:

```bash
date -Ins > "$capture_dir/audible-onset-host.txt"
adb -s "$serial" shell date > "$capture_dir/audible-onset-device.txt"
adb -s "$serial" shell pidof com.metrolist.music.kmp > "$capture_dir/pids.txt"
for sample in 1 2 3; do
    adb -s "$serial" shell 'date; cat /proc/uptime; dumpsys media_session' > "$capture_dir/media-session-$sample.txt"
    adb -s "$serial" shell 'date; dumpsys media.audio_flinger' > "$capture_dir/flinger-$sample.txt"
    adb -s "$serial" shell 'date; dumpsys media.audio_policy' > "$capture_dir/policy-$sample.txt"
    adb -s "$serial" shell 'date; dumpsys audio' > "$capture_dir/audio-$sample.txt"
    adb -s "$serial" shell 'date; dumpsys bluetooth_manager' > "$capture_dir/bt-$sample.txt"
    sleep 3
done
```

Stop logcat with Ctrl-C after exporting the app log. Record any pause, seek, route change, app kill or spontaneous recovery separately, then repeat the snapshots. A new session or player recovery needs evidence that it repairs the detected failure; a timer alone does not justify it.

For issue #1005, compare the same downloaded track in the background with flat MetroEQ at unity gain, then with MetroEQ enabled and a non-flat band to require PCM. Export a log after each freeze and record the audible gap time. Hardware audio processing controls speed and pitch through AudioTrack, not compressed offload, so toggling it does not isolate offload. Retain the screen-off power checks below when comparing the paths; do not disable offload globally from this report alone.

### Screen-off playback verification

The rc8 report [#982](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/982) includes cellular playback with silence skipping and crossfade enabled. The Wi-Fi lock alone cannot explain that report. Device verification must establish whether the output recovery removes the persistent stall and capture the original interruption.

On the OnePlus 15, use USB ADB so disabling Wi-Fi for the cellular test does not disconnect log capture. Set `serial` to the device serial from `adb devices` and install the debug APK:

```bash
adb -s "$serial" install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

Start an uncached track with at least three minutes remaining, enable silence skipping and crossfade, then capture playback with the screen off:

```bash
adb -s "$serial" logcat -v threadtime -T 1 > screen-off-logcat.txt &
capture_pid=$!
adb -s "$serial" shell input keyevent KEYCODE_SLEEP
adb -s "$serial" shell dumpsys power > screen-off-power.txt
adb -s "$serial" shell dumpsys wifi > screen-off-wifi.txt
adb -s "$serial" shell dumpsys activity services com.metrolist.music.debug > screen-off-services.txt
adb -s "$serial" shell dumpsys media_session > screen-off-session-start.txt
```

Leave the screen off for at least three minutes, listen for gaps and note their elapsed times. Keep it off across a queue transition. Before waking it, collect the ending state:

```bash
adb -s "$serial" shell dumpsys media_session > screen-off-session-end.txt
adb -s "$serial" shell dumpsys audio > screen-off-audio.txt
adb -s "$serial" shell dumpsys deviceidle > screen-off-idle.txt
adb -s "$serial" shell input keyevent KEYCODE_WAKEUP
kill "$capture_pid"
```

Export the app's playback event log immediately afterward. Confirm that position advances, the media playback service remains foreground, and `ExoPlayer:WakeLockManager` and `ExoPlayer:WifiLockManager` appear while PCM playback is active. After pausing from the lock screen, repeat the power and Wi-Fi dumps and confirm those locks are released. Repeat on cellular with Wi-Fi disabled, with a downloaded track, and with silence skipping and crossfade disabled to exercise eligible offload. Also check seek, next, a real audio-focus interruption, and returning from background video playback. Do not infer uninterrupted audio from notification progress alone.

## Service binding

Browsing creates `PlayerConnection` without creating `MusicService`. It restores paused metadata and a queue summary on IO. The preview has no live occurrence keys and must connect before exposing an editable queue. Dismissing it clears saved playback without creating the service.

Playback commands request one `BIND_AUTO_CREATE` connection and keep their order until queue restoration finishes. Android Auto, Media3, active room recovery and authenticated Device Connect peers can also require binding. A saved queue alone never starts playback. Preserve the selected position and the latest seek/play/pause intent while resolving media.

Android Auto library-root requests refresh the active account's liked songs after startup, independently of the phone UI. Browsing keeps using the cached snapshot while the refresh runs; offline or failed refreshes preserve it. The service notifies Liked Songs subscribers when the displayed songs change, including signed-out legacy Room likes.

Android Auto projection disconnection pauses local playback even when the route change does not send `ACTION_AUDIO_BECOMING_NOISY`. The service observes the public CarConnection provider contract for its lifetime, queries off the main thread, and invalidates pending automotive playback requests on a confirmed projection-to-disconnected transition. Initial disconnected state and unavailable provider results do not pause playback. Cast and Device Connect remote playback are unaffected. Pausing also cancels delayed audio-focus recovery and mute-triggered resume. Delayed focus recovery belongs to the interrupted player, playback instance and queue request, so it cannot resume a paused replacement. Every primary, secondary and replacement ExoPlayer retains noisy-audio handling through the common player factory.

The CarConnection receiver uses the application context so service teardown cannot remove it before coroutine cleanup. Each observer unregisters once after successful registration. Registration failure stops observation without changing playback; cleanup tolerates a receiver Android has already removed.

Startup shuffle uses the remembered shuffle preference even when Persistent queue is disabled or no queue can be restored. Remember shuffle and repeat controls restoring this mode; Persistent shuffle across queues controls carrying it into a newly selected queue. Saving an empty queue does not erase the remembered shuffle preference.

Legacy browser `onConnectAsync` authorization must complete immediately. Those browsers block the main thread waiting for the result, so routing completion through main-thread startup jobs deadlocks. Modern connections keep their startup wait. Retain widget and notification broadcasts while waiting rather than dropping them.

Outside the trusted and Android Auto groups, controllers with a verified package identity may use playback transport, select queue items, change volume, rate the current song and use the notification's like, shuffle and repeat actions without library browsing or queue replacement. Legacy platform controllers, including Wear OS and Bluetooth bridges, may use transport, queue selection and volume even when Android cannot verify their package/UID. This fallback does not grant library browsing, queue replacement, ratings or custom actions. Unverified modern controllers receive read-only session access. Listen Together guests remain unable to change playback; volume stays available. Local phone volume uses Android's system stream, while Cast volume uses the player's advertised device-volume commands.

Podcast episode positions are saved through shared `PodcastLibrary` on pause, track change, service shutdown and every five seconds during playback, independently of queue persistence and listening-history settings. Shutdown flushes ordered background writes. Episode rows show partial progress until the saved position reaches 95% or less than 30 seconds remain, matching desktop resume behavior. Completed checkpoints remain stored for the Played indicator but are excluded from resume lookup; history without a position does not establish completion.

## Optional work and maintenance

Reading the Listen Together guest-lock state must not create its network client. Create its full manager for room screens, invitations or persisted sessions. Restore Spotify only when an import needs it. Keep file/font validation and large decoding work off the main thread. Download queues restore on IO independently of activity startup; queue mutations and service draining wait for that restoration.

Cast browsing runs only while the player device picker is open and its activity is started. Backgrounding or dismissing the picker stops mDNS and repeated DLNA searches; returning refreshes the device list without disconnecting established Cast playback. Android NSD manages foreground multicast reception from [T extension 7](https://developer.android.com/reference/android/net/nsd/NsdManager) onward, so only older implementations take an app-owned multicast lock. That lock is released on stop or once all mDNS searches, retries and pending resolutions finish, including total discovery failure.

Pending NSD resolutions are cancelled on Android 14 or T extension 7 and newer. Resolution stays serialized across picker restarts until cancellation or the old request completes; older Android versions must wait for completion. Old callbacks release the resolution slot without publishing stale receivers.

Startup skips the legacy equalizer preferences file when portable profiles already exist. Music and turntable widget updates load artwork only when either widget type is installed, and prepare circular artwork only for turntables. The widget manager serializes updates across IO work so older artwork cannot overwrite a newer snapshot.

Successful storage reconciliation is reused for a day and tracked-playlist reconciliation for an hour. Offline or failed checks do not advance their timestamps; storage changes and backup restore invalidate them. These are launch-triggered checks. Per-playback file validation still detects missing media between checks.

Recognition status is observed in the application scope after database initialization. Independent observers refresh installed widgets and request state updates for the active Quick Settings tile, including terminal and cancellation states. The tile initializes its state when added; exposing an initialized tile does not require passive listening. Widget microphone taps pass through the recognition launch activity to recheck permission before starting the microphone foreground service. Identified songs are published before optional playback lookup; history is saved before the recognition service ends, and playback enrichment continues in the application scope. A failed history write leaves the match visible with a warning.

Recognition screen requests, including automatic start and permission results, wait for the screen lifecycle to resume before requesting microphone access. Leaving the screen cancels a pending request. Screen, widget and tile starts handle Android denying service start or foreground promotion without crashing; a denied request can be retried from the recognition screen. The microphone service retains its foreground notification throughout recording and recognition.

## Verification

Run the [Android checks](checks.md#platform-checks). On a device, cover cold browse without service creation, rapid play/seek/pause, process-death resumption, Android Auto, widgets, pending backup restore and remote playback. Backend tests cannot verify Android's actual service and media-button lifecycle.

For Android Auto, turn the car off during playback through AAWireless, wired USB and Bluetooth A2DP, including during crossfade, buffering and with the screen off. Confirm playback stays paused on the phone, the queue and position remain available, and reconnecting does not resume without a play request. Capture `AndroidAutoConnection` and player logs to establish whether the host reports projection disconnection and whether Android sends the noisy-audio broadcast. Also verify ordinary headphone disconnection, service recreation and remote playback while a car disconnects.

For Cast discovery, leave the picker open, background the app, then return and dismiss it. Verify browsing and any legacy multicast lock stop in the background, the device list refreshes on return, and an already connected receiver keeps playing. Cover both legacy NSD and T extension 7 or newer devices.

Storage audit failures are logged without interrupting startup. The last successful audit time and location remain unchanged so the next startup retries; cancellation still propagates.
