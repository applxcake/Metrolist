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
- Audio uses GStreamer. Linux development runs and distro packages use the system runtime, and only the AppImage bundles it. macOS package builds use the official universal runtime at `/Library/Frameworks/GStreamer.framework`. Homebrew GStreamer still works for local runs.
- `./gradlew :desktopApp:packageReleaseDmg` on macOS builds an unsigned, self-contained DMG under `desktopApp/build/compose/binaries/main-release/dmg/`.
- `./scripts/build_appimage.sh` builds `dist/Metrolist.AppImage`. For Linux ARM64 prerequisites and WebKitGTK defaults, see [linux-desktop.md](linux-desktop.md). For Flatpak, see [flatpak.md](flatpak.md).
- Sidecar binaries (`bgutil-ytdlp-pot-provider-rs`, `metro-wv2-helper.exe`) are gitignored under `desktopApp/src/desktopMain/resources/{linux,macos,windows}/`. When present, `generateSidecarChecksums` writes their SHA-256 into the packaged resources.
- Desktop logs are covered in [desktop-logging.md](desktop-logging.md).

### Windows login helper

On Windows, login uses an external C# WebView2 helper to extract cookies reliably. Install the .NET 8.0 SDK and run `metro-wv2-helper/build_helper.bat`. It publishes a self-contained single-file `win-x64` build and copies `metro-wv2-helper.exe` to `desktopApp/src/desktopMain/resources/windows/`.

## Android specifics

- Android 9 (API 28) is the minimum runtime.
- Releases ship one universal APK. ABI splits are intentionally unsupported, and `scripts/collect_android_apks.py` renames AGP's output to the filename that installed updaters recognize.
- Android excludes `kotlin-reflect` from its runtime classpaths. Read [kotlin-reflect.md](kotlin-reflect.md) before touching the embedded Ktor server or upgrading Ktor.
- Debug APKs are about 4.5x larger than release. Do not compare debug sizes. See [android-apk-size.md](android-apk-size.md).

### Performance profiling

The `benchmark` build type uses release R8 and resource shrinking with the local debug signing key. It is **not debuggable**, but it allows shell profiling on Android 10+. Its package ID is `com.metrolist.music.benchmark`, so it installs alongside debug and release. It uses the release no-op network inspector and skips Sentry uploads. As with release, Lyprio URLs must be HTTPS; pass `-PLYPRIO_BASE_URL=<https-endpoint>` to override a local URL.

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

For desktop memory, `scripts/metromem` launches an AppImage, attaches to a PID, or wraps `:desktopApp:run`. It samples memory across scripted stages and writes CSV logs under `$XDG_STATE_HOME/metrolist/memory-logs`. Run `scripts/metromem --help` for the modes.

## Shared code conventions

- Preferences: define keys in `shared/src/commonMain/kotlin/com/metrolist/shared/constants/PreferenceKeys.kt` and read them through `Settings.shared.<name>`.
- Strings: see [strings.md](strings.md). There is one shared catalog, and Android gets a generated subset of it.
- Listen Together protocol changes span three places. See [listen-together.md](listen-together.md#protocol).

## Troubleshooting

- "Resource not found" on desktop usually means the file is under `jvmMain/resources` instead of `desktopMain/resources`, or the path's case does not match.
- Protobuf or codec errors: `./gradlew :shared:desktopTest` regenerates, compiles and exercises the codec.
- Stale configuration cache: `./gradlew clean build --no-configuration-cache`.
- ktlint: CI only checks and never formats. Run `./gradlew <module>:ktlintFormat` (or `ktlint --format` on the files you changed) locally, and review the result.

## Git conventions

- Branches: `feat/`, `fix/`, `ref/`, `docs/`, `chore/` plus a short description.
- Commits: `type(scope): description`, for example `fix(player): resolve playback stuttering`. Translation sync commits use `chore(l10n):`, which the tester changelog skips.
- Never bump `appVersion` in a feature change. Version bumps trigger releases; see [releasing.md](releasing.md).
