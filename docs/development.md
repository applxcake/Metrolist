# Development

Things about building and working in this repository that are not obvious from the Gradle files. Module layout and the hard rules for contributors live in [`AGENTS.md`](../AGENTS.md).

## First checkout

- Initialize submodules before the first build: `git submodule update --init --recursive`. An uninitialized `metroproto` breaks shared compilation, and `opusDecoder` needs `libopus` for its JNI build.
- Run `./scripts/setup-hooks.sh` once. It points `core.hooksPath` at `.githooks/`; see [checks](checks.md#pre-commit-hook).
- `./scripts/deps.sh` (or `make deps`) installs Temurin 25 through SDKMAN and an Android SDK, then writes `sdk.dir` into `local.properties`. The `make help` text still says Java 21; the script installs 25.
- `make help` lists shortcuts for the common Gradle, AppImage, Flatpak and iOS invocations.

## JDK and bytecode

- Every module's toolchain requires **Eclipse Temurin 25** (vendor `ADOPTIUM`). This includes Gradle's daemon criteria, test launchers and the JDK used to run and package desktop. Set the IDE's Gradle JVM to Temurin 25 too.
- For a JDK in a custom location, use Gradle's `org.gradle.java.installations.paths`. `compose.desktop.javaHome` is no longer used.
- Java/Kotlin bytecode still targets 21 so Android and shared stay compatible. Compact object headers are not enabled.
- Release packaging uses ProGuard 7.10.0 for Java 25 and Kotlin 2.4. When the JDK has no `jmods` directory, `:desktopApp:extractProguardJdkClasses` uses that JDK's `jimage` to prepare shrinker library inputs under `desktopApp/build/proguard/`. These inputs are never bundled.

## Desktop specifics

- Desktop resources go in `desktopApp/src/desktopMain/resources/`, not `jvmMain/resources`. Kotlin sources are in `desktopApp/src/jvmMain/kotlin/com/metrolist/desktop/`, with main class `com.metrolist.desktop.MainKt`.
- Run with `./gradlew :desktopApp:run`.
- Window size is saved when the application UI is disposed, including tray, media-control and restart exits. Restoring the main window preserves its fullscreen or maximized placement.
- Audio uses GStreamer. Linux development runs and distro packages use the system runtime, and only the AppImage bundles it. macOS package builds use the official universal runtime at `/Library/Frameworks/GStreamer.framework`. Homebrew GStreamer still works for local runs.
- `./gradlew :desktopApp:packageReleaseDmg` on macOS builds an unsigned, self-contained DMG under `desktopApp/build/compose/binaries/main-release/dmg/`.
- `./scripts/build_appimage.sh` builds `dist/Metrolist.AppImage`. For Linux ARM64 prerequisites and WebKitGTK defaults, see [linux-desktop.md](linux-desktop.md). For Flatpak, see [flatpak.md](flatpak.md).
- Sidecar binaries (`bgutil-ytdlp-pot-provider-rs`, `metro-wv2-helper.exe`) are gitignored under `desktopApp/src/desktopMain/resources/{linux,macos,windows}/`. When present, `generateSidecarChecksums` writes their SHA-256 into the packaged resources.
- Desktop logs are covered in [desktop-logging.md](desktop-logging.md).

Settings snapshots and blobs use bounded file-stream copies into owner-only temporary files before atomic replacement. Avoid writing the entire payload through an NIO output stream: it allocates a native buffer as large as the payload, which can exhaust direct memory on Java 21 and retains unnecessary native memory on newer runtimes.

### Desktop credentials

Desktop credentials use DPAPI on Windows, Secret Service on Linux, and an AES-GCM file keyed by macOS Keychain on macOS. When the service is unavailable and no encrypted file blocks fallback writes, Linux and macOS persist new credentials in an owner-only `secrets.properties` fallback in the Metrolist state directory. An existing encrypted macOS file is never replaced with a plaintext fallback while Keychain is locked or unavailable. On Linux, newer fallback values overwrite secure values during migration; the fallback is deleted only after the secure write succeeds.

If the macOS encryption key no longer authenticates the encrypted file (for example, after a Keychain reset), startup preserves the file as a unique owner-only `secrets.properties.*.bak` alongside it and continues without those unreadable credentials. Sign in again to create a new encrypted file. The backup can only be decrypted with its original key; keep it if the original Keychain might be restored. This recovery logs the backup location and exception type without credential values and does not report the authentication failure as a crash. A locked or unavailable Keychain does not trigger this recovery.

### Desktop class-data sharing

Native release distributions use JDK 25's automatic dynamic CDS archives with the existing C1-only and compact-header configuration. The runtime build temporarily restores the toolchain's `java` executable to generate a matching base archive, then removes the executable again. The package integrity gate requires that base archive. No application is run during packaging.

On the first normal exit, `-XX:+AutoCreateSharedArchive` writes the classes used by that session to `appcds-<bundle-id>.jsa`. The bundle ID incorporates platform, app version and source revision. Later launches reuse it. Cache locations are:

- Linux: `$XDG_CACHE_HOME/metrolist`, or `$HOME/.cache/metrolist` when the XDG value is absent or relative. The packaged shell launcher resolves this before the JVM starts.
- macOS: `$HOME/Library/Caches/com.metrolist.desktop`.
- Windows: `%LOCALAPPDATA%/Metrolist/cache`.

The app creates the cache directory before normal exit. The archive is optional: `-Xshare:auto` and `-XX:+VerifySharedSpaces` allow startup to continue without an absent, incompatible or damaged archive. An unwritable cache does not prevent startup, but HotSpot can return a non-zero exit status at shutdown when archive writing fails; the cache directory must be writable for clean archive creation. JDK changes recreate compatible dynamic archives automatically; a corrupt header may require deleting the cache file to enable sharing again. Old release cache files can be deleted while the app is closed. See [the JDK 25 CDS documentation](https://docs.oracle.com/en/java/javase/25/docs/specs/man/java.html#creating-dynamic-cds-archive-file-with--xxautocreatesharedarchive).

AppImage archives stay outside the mount; Flatpak uses its sandbox-provided `XDG_CACHE_HOME`. Cold-launch timing must compare the same distributable with sharing disabled and with a trained archive after normal shutdown, using launch-to-first-frame timing and identical C1 settings. No application startup improvement has been measured yet.

### Windows login helper

On Windows, login uses an external C# WebView2 helper to extract cookies reliably. Install the .NET 8.0 SDK and run `metro-wv2-helper/build_helper.bat`. Spotify sign-in uses the locale-neutral `/login` route so the service can choose the language. It publishes a self-contained single-file `win-x64` build and copies `metro-wv2-helper.exe` to `desktopApp/src/desktopMain/resources/windows/`.

## Android specifics

- Android 9 (API 28) is the minimum runtime.
- Releases ship one universal APK. ABI splits are intentionally unsupported, and `scripts/collect_android_apks.py` renames AGP's output to the filename that installed updaters recognize.
- Android excludes `kotlin-reflect` from its runtime classpaths. Read [kotlin-reflect.md](kotlin-reflect.md) before touching the embedded Ktor server or upgrading Ktor.
- Debug APKs are about 4.5x larger than release. Do not compare debug sizes. See [android-apk-size.md](android-apk-size.md).

### Performance profiling

The `benchmark` build type uses release R8 and resource shrinking with the local debug signing key. It is **not debuggable**, but it allows shell profiling on Android 10+. Its `.benchmark` application ID suffix gives it the package ID `com.metrolist.music.benchmark`, so it installs alongside `.debug` and `.kmp` builds. Older benchmark APKs incorrectly used `.debug` and replaced the debug installation; their data is not migrated to the separate benchmark package. It uses the release no-op network inspector and skips Sentry uploads. As with release, Lyprio URLs must be HTTPS; pass `-PLYPRIO_BASE_URL=<https-endpoint>` to override a local URL.

```bash
./gradlew :androidApp:assembleBenchmark
adb -s <serial> install -r androidApp/build/outputs/apk/benchmark/androidApp-benchmark.apk
adb -s <serial> shell am start -n com.metrolist.music.benchmark/com.metrolist.android.MainActivity
adb -s <serial> shell dumpsys meminfo com.metrolist.music.benchmark
```

When measuring:

- Complete onboarding first. Compare cold home, playback, repeated track changes and background idle with the same content and settings.
- Include app-owned WebView renderer processes. Record PSS, RSS, swap and Java/native/graphics separately, and never compare Java heap alone against another app's total.
- Disable allocation recording for baselines and note whether a profiler was attached.
- Keep heap dumps and traces local and uncommitted, because they can contain account or media data.
- Record the ART compilation state. A raw `adb install` can leave the package in `verify` mode even with R8, which is not equivalent to a profile-compiled install. App-specific Home/player rules are in `androidApp/src/main/baseline-prof.txt`. To compare against a profile-compiled run:

```bash
adb shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE \
  -n com.metrolist.music.benchmark/androidx.profileinstaller.ProfileInstallReceiver
adb shell am force-stop com.metrolist.music.benchmark
adb shell cmd package compile -f -m speed-profile com.metrolist.music.benchmark
```

Do not attribute a `verify` versus `speed-profile` difference to source changes. See [Android's Baseline Profile guide](https://developer.android.com/topic/performance/baselineprofiles/manually-create-measure).

Paused playback workers wait for transport/backend changes. Desktop and iOS position sampling keeps its active cadence but parks during a stable pause; native readiness, seek and failure updates still refresh state. Desktop video pacing waits toward frame deadlines, with short clock rechecks during underruns. Verify pause/resume, paused seeks, EOF and recovery together when changing these signals.

Desktop network snapshots run every two seconds during playback and every minute while idle, with an immediate refresh on activation. Device Connect maintenance parks without peers or pairings and wakes on network/account/discovery changes. Offline YouTube reports and scrobble retries wake for queue/account/network changes or an eligible retry deadline. Discord credentials remain loaded with presence disabled, but its gateway is suspended.

Discord token refreshes share the reconnect lock, including gateway authentication failures. Transient refresh failures retry with exponential backoff from one second to 64 seconds while presence is enabled; invalid grants require authorization again. Disabling presence, logging out or shutting down cancels pending refresh retries. A restored gateway session replays the latest pending activity and clears the connection error.

For desktop memory, `scripts/metromem` launches an AppImage, attaches to a PID, or wraps `:desktopApp:run`. It samples memory across scripted stages and writes CSV logs under `$XDG_STATE_HOME/metrolist/memory-logs`. Run `scripts/metromem --help` for the modes.

## Shared code conventions

- Preferences: define keys in `shared/src/commonMain/kotlin/com/metrolist/shared/constants/PreferenceKeys.kt` and read them through `Settings.shared.<name>`.
- Strings: see [strings.md](strings.md). There is one shared catalog, and Android gets a generated subset of it.
- Listen Together protocol changes span three places. See [listen-together.md](listen-together.md#protocol).

### Pointer input in large Android windows

Android observes connected mouse/trackpad input devices. An expanded or wider window (840 dp and up) with a precise pointer uses `AdaptiveFormFactor.DESKTOP` and provides `LocalUseDesktopUi`; phones, touch-only tablets, TV and automotive keep their existing conventions. This selects shared cursor menus and anchored account menus without changing the Android playback engine. The Android rail reads the existing sidebar destination configuration and stays visible on detail routes. Route content is centered with `DesktopContentMaxWidth` (1200 dp), and navigation uses fades instead of the mobile scale transition.

Desktop library grids use adaptive columns even when a phone pinch-column preference is saved. Pinch gestures in desktop interaction mode do not change that phone preference.

The app root records menu coordinates in window space. Secondary-button gestures are consumed before primary-click handlers, and speed-dial items use their normal menu action if no separate secondary action is installed. Android supplies the system's horizontal/vertical wheel factors; shared carousels accept horizontal trackpad motion or Shift+wheel, leaving ordinary vertical wheel input to the page. Modal sheets handle wheel input when a child has not consumed it, including over non-scrollable sheet content.

The native desktop player bar and caption chrome still live in `desktopApp`; selecting desktop interaction conventions does not port those components to Android. Android caption customization requires its own caption-inset and system-button handling.


### Collection loading and lyrics entry

Collection loading placeholders contain no real artwork. Their cover dimensions follow the compact, medium (160.dp) and wide (360.dp) collection headers, so opening a collection cannot briefly display a window-sized image. Browse placeholders use the loaded media grid's adaptive columns and spacing.

Remote playlist save actions stay visible after a successful save and expose their checked state; editable and local playlists retain their existing edit controls. Artist details use theme foreground colors over the header gradient's theme surface.

Desktop lyrics read the playback StateFlow's current value on entry. The shared list initializes again when timed lyrics first arrive, and its first alignment is immediate; subsequent playback scrolling retains its animation.


## Troubleshooting

- "Resource not found" on desktop usually means the file is under `jvmMain/resources` instead of `desktopMain/resources`, or the path's case does not match.
- Protobuf or codec errors: `./gradlew :shared:desktopTest` regenerates, compiles and exercises the codec.
- Stale configuration cache: `./gradlew clean build --no-configuration-cache`.
- ktlint: CI only checks and never formats. Run `./gradlew <module>:ktlintFormat` (or `ktlint --format` on the files you changed) locally, and review the result.

## Git conventions

- Branches: `feat/`, `fix/`, `ref/`, `docs/`, `chore/` plus a short description.
- Commits: `type(scope): description`, for example `fix(player): resolve playback stuttering`. Translation sync commits use `chore(l10n):`, which the tester changelog skips.
- Never bump `appVersion` in a feature change. Version bumps trigger releases; see [releasing.md](releasing.md).

## Playback observation

The Standard seek-slider style retains the stored `SliderStyle.DEFAULT` value. It calls Material 3 `Slider` without thumb, track, color or size overrides. Track thickness and custom buffer overlays apply only to the other styles: the stock Slider has no buffered-progress API. Playback buffering and seek state are unchanged.

Keep lyrics and seek controls on the precise position streams. List screens use `PlaybackController.listState` (song ID and playing state); timer displays can use `Flow<Long>.wholeSecondPosition()` (milliseconds rounded down to the displayed second, with no sampling delay). Integrations settings pass the position source to the Discord preview and read precise position on explicit refresh, so other settings pages do not subscribe to ticks.

Lyrics, including fullscreen subtitles, use the shared frame clock between position samples. Drift correction projects a sample to the current frame using its measured age and playback speed before comparing positions. Paused and cast playback follow the supplied positions without extrapolation; no fixed latency compensation is added. Positive per-song lyrics offsets advance highlighting, and seeking subtracts the same offset.

`PlaybackControllerPlayerSession` uses one upstream collector to maintain all field snapshots, even without UI subscribers. Android scrobbling observes `AndroidPlaybackPlayer.playbackInstanceId` and queue requests instead of position ticks; queue and instance updates can arrive in either order.

### Queue checkpoints

Queue persistence stores song metadata once, with canonical occurrence and displayed-order indices. Equal songs remain separate queue occurrences. The persistence serializer reads the old `displayedItems`/`originalItems` format too; it does not change the Listen Together or Device Connect wire format.

A full snapshot includes a revision and a fallback index/position. Position, current index and repeat changes write only a small checkpoint tied to that revision. Writers commit the snapshot first, then the checkpoint; restore ignores a checkpoint from another revision. A process exit between replacements therefore leaves a complete old or new queue. Desktop routes both values to separate atomic blob files, coalesces blob writes on its settings worker, and includes pending values in explicit/shutdown flushes. Failed writes remain pending and explicit flush reports failures.

Desktop restores metadata and the saved position without resolving a stream or preparing a decoder. The first play prepares media and applies the pending position; paused seeks update it. iOS captures queue references on Main and serializes on a background writer, with pause and background checkpoints. Validate process death during queue changes, shuffled duplicate occurrences, paused seek/resume, and remote transport updates on devices when changing this path.

## Settings persistence

`Settings` registers every preference's portable type at construction, but loads its value only on first access. Compose state holders are created eagerly so first-read observers receive the first write notification. Migrations still run first; the Apple Music artwork and library sort direction compatibility defaults still read their source preferences during construction. Reads, writes and restore refreshes use a per-preference lock. Failed writes leave the cached value unchanged.

Backup export reads persisted keys directly, including preferences never accessed by the UI. Import and rollback retain the platform batch/flush paths and refresh only values already loaded. Unread values load the restored storage on first access. Retired portable keys remain validated and migrated as before. Blob preferences retain their existing uncached read behavior and desktop coalesced writer.

Desktop restore failures roll settings back to the exact previous snapshot, including removing keys introduced by the failed import. Desktop backups reject destinations resolving to the live database or its SQLite sidecars before touching those files.

Blocked-content lists and lookup sets are cached against all five source strings, so direct edits, backup restores and account changes invalidate them without relying on notification counters. Home transformations share one filter snapshot. Settings blocklist row registrations reuse these immutable lists; search still includes their entries, and changes to the source settings remain observable.
