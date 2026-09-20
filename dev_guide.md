# Metrolist Developer Guide

This guide provides comprehensive information for developers contributing to Metrolist, a Kotlin Multiplatform YouTube Music client.

## Table of Contents

- [Project Overview](#project-overview)
- [Architecture](#architecture)
- [Development Setup](#development-setup)
- [Building and Running](#building-and-running)
- [Project Structure](#project-structure)
- [Key Features](#key-features)
- [Resource Management](#resource-management)
- [Common Tasks](#common-tasks)
- [Troubleshooting](#troubleshooting)

## Project Overview

Metrolist is a third-party YouTube Music client built with Kotlin Multiplatform (KMP). It supports:

- **Android**: Native Android app using Jetpack Compose
- **Desktop**: Cross-platform desktop app using Compose for Desktop

The project follows Material 3 design guidelines and emphasizes performance, battery efficiency, and maintainability.

## Architecture

### Kotlin Multiplatform Structure

```
Metrolist-KMP/
├── androidApp/              # Android application module
│   ├── src/main/            # Android-specific sources
│   │   ├── kotlin/          # Kotlin source files
│   │   └── res/             # Android resources
│   └── build.gradle.kts     # Android build configuration
│
├── desktopApp/              # Desktop application module
│   ├── src/JvmMain/     # Desktop-specific sources (KMP)
│   │   ├── kotlin/          # Desktop Kotlin sources
│   │   └── resources/       # Desktop resources
│   └── build.gradle.kts     # Desktop build configuration
│
├── shared/                  # Common multiplatform module
│   └── src/commonMain/      # Shared Kotlin code
│       └── kotlin/          # Shared business logic, models, etc.
│
├── listenTogetherProto/     # JVM protobuf generation module
│
└── metroproto/              # Protobuf definitions
    └── listentogether.proto # ListenTogether protocol definitions
```

### Module Responsibilities

- **androidApp**: Android UI, platform-specific features, Android lifecycle management
- **desktopApp**: Desktop UI, desktop-specific features, window management
- **shared**: Business logic, data models, API clients, database (shared between platforms)
- **listenTogetherProto**: Protobuf generation for the shared JVM source sets
- **shared**: Listen Together protocol models and wire codec in `jvmSharedMain`
- **metroproto**: Protocol Buffer definitions for network communication

## Development Setup

### Prerequisites

- **JDK**: Eclipse Temurin 25
- **Android SDK**: For Android development (if building Android); runtime requires Android 9 (API 28) or newer
- **GStreamer**: For desktop audio playback. Linux development runs and distro packages use the
  system runtime; only AppImage builds bundle it. macOS package builds use the official universal
  runtime installed at `/Library/Frameworks/GStreamer.framework`; Homebrew remains supported for
  local runs.

Gradle's daemon criteria and module toolchains select Temurin 25, including test
launchers and the JDK used to run and package desktop. Set the IDE Gradle JVM to
Temurin 25 as well. For a custom installation location, use Gradle's
`org.gradle.java.installations.paths`; `compose.desktop.javaHome` is no longer used.
Java/Kotlin bytecode targets remain 21 for Android/shared compatibility. Compact
object headers are not enabled by default.

Release packaging uses ProGuard 7.10.0 for Java 25 and Kotlin 2.4 support. When the
selected JDK has no `jmods` directory, `:desktopApp:extractProguardJdkClasses` uses
that JDK's `jimage` tool to prepare shrinker library inputs under
`desktopApp/build/proguard/`; these are not bundled with the app. The existing
`:desktopApp:verifyReleaseDistributableJars` gate also verifies that the packaged
runtime is Java 25; the toolchain selection enforces Eclipse Temurin.

### IDE Configuration

Recommended IDEs:

- **Android Studio**: For Android-focused development
- **IntelliJ IDEA**: For desktop or multiplatform development

## Building and Running

### Build Commands

```bash
# Android debug build
./gradlew :androidApp:assembleDebug

# Desktop build
./gradlew :desktopApp:build

# Run desktop app
./gradlew :desktopApp:run

# Build an unsigned, self-contained macOS DMG (run on macOS)
./gradlew :desktopApp:packageReleaseDmg
```

### Android performance profiling

The `benchmark` build uses release R8/resource shrinking and the local debug signing
key. It is **not debuggable**, but allows shell profiling on Android 10+. Its package
ID is `com.metrolist.music.benchmark`, so it does not replace debug or release installs.
It uses the release no-op network inspector and skips Sentry build-time uploads.
As with release builds, configured Lyprio URLs must use HTTPS; use
`-PLYPRIO_BASE_URL=<https-endpoint>` to override a local development URL without editing settings.

```bash
./gradlew :androidApp:assembleBenchmark
adb -s <device-serial> install -r androidApp/build/outputs/apk/benchmark/androidApp-benchmark.apk
adb -s <device-serial> shell am start -n com.metrolist.music.benchmark/com.metrolist.android.MainActivity
adb -s <device-serial> shell dumpsys meminfo com.metrolist.music.benchmark
```

Complete onboarding on the device before measuring. Compare cold home, audio playback,
repeated track changes, and background idle using the same content and settings.
Include app-owned WebView renderer processes in the memory totals. Record PSS, RSS,
swap, and Java/native/graphics categories separately; do not compare Java heap alone
with another app's total memory. Disable active allocation recording for baseline
measurements, and record whether a profiler was attached. Keep recordings local and
uncommitted because heap dumps and traces can contain account or media data.

Device measurements and optimization comparisons live in
[`stuff/android-performance.md`](stuff/android-performance.md).

Record the installed app's ART compilation state alongside frame measurements.
A raw `adb install` can leave the package in `verify` mode even when R8 is enabled;
this is not equivalent to a profile-compiled installation. App-specific Home/player
rules are bundled in `androidApp/src/main/baseline-prof.txt`, alongside library profiles.
For a separate profile-compiled run, install the bundled profile and compile it:

```bash
adb shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE \
  -n com.metrolist.music.benchmark/androidx.profileinstaller.ProfileInstallReceiver
adb shell am force-stop com.metrolist.music.benchmark
adb shell cmd package compile -f -m speed-profile com.metrolist.music.benchmark
```

Do not attribute the difference between `verify` and `speed-profile` runs solely to
source changes. See [Android's Baseline Profile guide](https://developer.android.com/topic/performance/baselineprofiles/manually-create-measure).

### Build AppImage

Copy and paste these commands from the repository root to build an AppImage in `dist/Metrolist.AppImage`:

```bash
chmod +x gradlew scripts/build_appimage.sh && ./scripts/build_appimage.sh
```

### Build Outputs

- **Android APK**: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`
- **Desktop JAR**: `desktopApp/build/libs/`
- **AppImage**: `dist/Metrolist.AppImage`
- **macOS DMG**: `desktopApp/build/compose/binaries/main-release/dmg/`

### Clean Build

```bash
./gradlew clean
```

### Checking All Modules

```bash
./gradlew check

# Unit tests and Kotlin style checks used by CI
./gradlew :androidApp:testDebugUnitTest :shared:testAndroidHostTest :shared:desktopTest :androidApp:ktlintCheck :shared:ktlintCheck :desktopApp:ktlintCheck :listenTogetherProto:ktlintCheck
```

### Optional Live InnerTube Client Tests

The shared module includes opt-in desktop tests that exercise every declared `YouTubeClient` profile against live InnerTube responses. These tests are skipped during normal builds unless explicitly enabled.

Provide the same token text exported by the app's token login screen, base64-encoded, through `INNERTUBE_TOKEN_BASE64` in the environment or in `local.properties`.

The client matrix and benchmark test two normal, two explicit, and two kids music URLs. Live runs print the current client, content type, stream URL/video ID, iteration, response status, audio format counts, and timing as they progress. They wait at least 10 seconds between stream probes and at least 20 seconds between client/type groups; higher values can be set with `-DinnerTubeStreamDelaySeconds=<seconds>` and `-DinnerTubeGroupDelaySeconds=<seconds>`.

```bash
# Per-client player response matrix; fails only when a stream has no usable client by default
./gradlew :shared:desktopTest --tests com.metrolist.shared.youtube.innertube.LiveInnerTubeClientMatrixTest -DrunLiveInnerTubeClientTests=true

# Optional strict mode: fail on every individual client/stream incompatibility too
./gradlew :shared:desktopTest --tests com.metrolist.shared.youtube.innertube.LiveInnerTubeClientMatrixTest -DrunLiveInnerTubeClientTests=true -DfailLiveInnerTubeClientFailures=true

# Signed-in read-only repository parser smoke suite
./gradlew :shared:desktopTest --tests com.metrolist.shared.youtube.innertube.LiveYouTubeRepositorySmokeTest -DrunLiveInnerTubeClientTests=true

# Per-client player request benchmark; failed first probes are reported once and skip remaining iterations
./gradlew :shared:desktopTest --tests com.metrolist.shared.youtube.innertube.LiveInnerTubeClientBenchmarkTest -DrunLiveInnerTubeClientBenchmarks=true -DinnerTubeBenchmarkIterations=5

# Actual audio playback matrix; every catalog client plays three URLs for 90 seconds with forward/backward seeks
./gradlew :shared:desktopTest --tests com.metrolist.shared.youtube.innertube.LiveInnerTubePlaybackMatrixTest -DrunLiveInnerTubePlaybackMatrix=true
```

Benchmark reports are written under `shared/build/reports/live-innertube/`.

The playback matrix runs SABR clients first, waits at least 20 seconds between every client/URL case, and writes a sanitized HAR-compatible trace to `shared/build/reports/live-innertube/client-playback-matrix.har.json`. It uses the suite's normal, explicit, and kids URLs by default. Supply exactly three distinct YouTube URLs with `-DinnerTubePlaybackUrls=<url1>,<url2>,<url3>`, or scope a follow-up run with `-DinnerTubePlaybackClientFilter=<client1>,<client2>` and `-DinnerTubePlaybackStreamOrdinalFilter=<1,2,3>`. Per-client playback failures are reported without stopping the matrix unless `-DfailLiveInnerTubeClientFailures=true` is set.

Web SABR needs a video-bound GVS token minted from a current webpage attestation challenge. Android and desktop pair the challenge with `EVENT_ID` from the same YouTube page before initializing BotGuard; the video-bound token is used only in the SABR streamer context, while profiles that require player attestation mint a separate visitor-bound token. Desktop advertises `WEBPAGE_ATTESTATION` only while its hidden app-owned WebView runtime is mounted; systems without a supported embedded WebView retain generic sidecar tokens only. External-provider development remains available by passing both `-DinnerTubePoTokenProviderUrl=http://127.0.0.1:<port>` and `-DinnerTubePoTokenProviderCapabilities=WEBPAGE_ATTESTATION` (or the corresponding environment variables). Metrolist accepts only declared Web capabilities and rejects non-loopback and HTTPS override URLs.

The retained SABR catalog contains six end-to-end validated automatic fallbacks: `ANDROID_VR_SABR`, `WEB_REMIX_SABR`, `WEB_SABR`, `TVHTML5_SIMPLY_SABR`, `MWEB_SABR`, and `WEB_SAFARI_SABR`. `ANDROID_VR_SABR` is a signed-out normal-song fallback. `WEB_REMIX_SABR` passed normal, made-for-kids, and age-restricted playback without a PO token. The remaining Web SABR profiles require compatible webpage attestation before automatic selection. The 2026-08-13 Android playback benchmark disabled every profile that passed none of its normal, made-for-kids, and age-restricted cases: `TVHTML5`, `WEB_SAFARI`, `VISIONOS_SABR`, `TVHTML5_SABR`, `ANDROID`, `ANDROID_SABR`, `IOS`, `IOS_SABR`, `IPADOS`, `TVHTML5_SIMPLY_EMBEDDED_PLAYER`, `ANDROID_MUSIC`, and `ANDROID_CREATOR`.

## Project Structure

### Source Set Organization

#### Android (`androidApp/src/main/`)

```
androidApp/src/main/
├── kotlin/com.metrolist.android/
│   ├── MainActivity.kt
│   ├── ui/                    # UI components and screens
│   │   ├── components/
│   │   ├── screens/
│   │   └── theme/
│   ├── data/                  # Data layer
│   │   ├── database/
│   │   ├── repository/
│   │   └── models/
│   ├── playback/              # Music playback logic
│   └── utils/                 # Utility functions
│
└── res/                       # Android resources
    ├── values/
    │   ├── strings.xml        # All English strings
    │   ├── colors.xml
    │   └── themes.xml
    ├── drawable/
    ├── mipmap/
    └── layout/
```

#### Desktop (`desktopApp/src/jvmMain/`)

```
desktopApp/src/jvmMain/
├── kotlin/com/metrolist/desktop/
│   ├── Main.kt                # Application entry point
│   ├── ui/
│   │   ├── components/
│   │   ├── screens/
│   │   └── theme/
│   ├── listentogether/        # ListenTogether feature
│   │   ├── ListenTogetherClient.kt
│   │   ├── ListenTogetherManager.kt
│   │   └── ListenTogetherServers.kt
│   └── state/                 # App state management
│
└── resources/                 # Desktop resources
    ├── logo.svg
    ├── logo.png
    ├── logo.ico
    ├── logo.icns
    ├── font/
    └── darwin-aarch64/
```

#### Shared (`shared/src/commonMain/`)

```
shared/src/commonMain/
└── kotlin/com/metrolist/shared/
    ├── listentogether/         # Shared ListenTogether code
    │   └── network/
    │       └── Protocol.kt     # Shared protocol definitions
    ├── data/                   # Shared data layer
    ├── models/                 # Shared data models
    ├── utils/                  # Shared utilities
    └── ...
```

### Dependency Graph

```
androidApp ──depends on──► shared
desktopApp   ──depends on──► shared
shared       ──depends on──► listenTogetherProto
```

Both platform modules depend on the shared module for common business logic and data models.

## Key Features

### ListenTogether

Collaborative music playback feature allowing multiple users to listen together in real-time.

#### Architecture

- **Protocol Buffers**: Used for efficient network message serialization
- **WebSocket**: Real-time communication protocol
- **Client-Server Model**: One host, multiple guests

#### Protocol Files

```
metroproto/
└── listentogether.proto       # Protocol Buffer definitions
```

The proto file defines:

- Message types for all client-server communication
- Data structures for room state, user info, track info
- Playback action types

#### Generated Code

The `listenTogetherProto` module uses the protobuf Gradle plugin to generate Java classes consumed by the codec in `shared`.

Generated files are placed in:

```
listenTogetherProto/build/generated/sources/proto/main/java/
```

#### Protocol Classes (Kotlin)

Shared Kotlin protocol data classes live in:

```
shared/src/commonMain/kotlin/com/metrolist/shared/listentogether/network/Protocol.kt
```

These include:

- `TrackInfo`: Song metadata
- `UserInfo`: User in a room
- `RoomState`: Current state of a listening room
- Various payload classes for messages
- `MessageTypes` and `PlaybackActions` constants

**Important**: When modifying the proto definitions, update the corresponding Kotlin data classes to maintain consistency.

### Music Playback

- **Android**: Uses ExoPlayer for media playback
- **Desktop**: Uses GStreamer for media playback

## Resource Management

### Desktop Resources

All desktop resources **must** be placed in:

```
desktopApp/src/desktopMain/resources/
```

**Do NOT use** `src/jvmMain/resources/` - the desktop target uses the `desktopMain` source set.

#### Supported Resource Types

- **Images**: `.png`, `.svg`, `.ico`, `.icns`
- **Fonts**: `.ttf`, `.otf`
- **Native libraries**: Platform-specific `.dll`, `.so`, `.dylib` files

#### Resource Access in Compose Desktop

Use Compose resource APIs:

```kotlin
// For images
val painter = painterResource("logo.svg")

// For icons
Icon(painter = painterResource("icon.png"), contentDescription = "Icon")
```

### Android Resources

Follow standard Android resource organization for platform resources. Localized strings are shared with desktop:

```
androidApp/src/main/res/
├── values/
│   ├── colors.xml
│   └── themes.xml
├── drawable/
├── mipmap-xxxhdpi/
└── ...
```

### Shared Resources

Shared resources (for Android and desktop) are placed in:

```
shared/src/commonMain/composeResources/
├── values/strings.xml       # All English strings
└── values-*/strings.xml     # Localized strings
```

Android includes this directory in its resource set, so both Android `R.string` references and Compose Multiplatform `Res.string` references use the same files.

## Common Tasks

### Adding a New Preference

1. **Define the key** in `PreferenceKeys.kt`:

```kotlin
val myPreferenceKey = booleanPreferencesKey("myPreference")
```

2. **Add to Preferences class** in `Preferences.kt`:

```kotlin
var myPreference by rememberPreference(myPreferenceKey, defaultValue = true)
```

3. **Use in UI**:

```kotlin
val prefs = getPreferences()
Switch(
    checked = prefs.myPreference,
    onCheckedChange = { prefs.myPreference = it }
)
```

### Adding a New String

Add all strings to:

```
shared/src/commonMain/composeResources/values/strings.xml
```

**Do not** modify other language files (translations are managed separately).

Imported Android locale files are generated with `python3 scripts/import_official_translations.py`.
Update `TRANSLATION_ATTRIBUTION.md` to the source revision before refreshing them.

### Adding Desktop-Specific Code

Place desktop-specific code in:

```
desktopApp/src/desktopMain/kotlin/
```

Use the package:

```kotlin
package com.metrolist.desktopApp
```

### Adding Shared Code

Place shared code in:

```
shared/src/commonMain/kotlin/
```

This code must be platform-agnostic and compile for both Android and Desktop targets.

### Working with Protocol Buffers

1. **Update proto file** in `metroproto/listentogether.proto`
2. **Regenerate classes**: The build will automatically regenerate Java classes
3. **Update Kotlin data classes** in `shared/.../listentogether/network/Protocol.kt`
4. **Update MessageCodec** in `shared/src/jvmSharedMain` if message mapping changes

## Troubleshooting

### Common Issues

#### "Resource not found" errors

- Ensure resources are in `desktopApp/src/desktopMain/resources/` (not `jvmMain`)
- Verify resource paths match exactly (case-sensitive)

#### Protobuf compilation errors

- Check that proto file syntax is valid
- Run `./gradlew :shared:desktopTest` to regenerate, compile, and verify the protocol codec

#### Import resolution issues

- Use shared protocol classes: `com.metrolist.shared.listentogether.network.*`
- Use the shared codec: `com.metrolist.listentogether.codec.MessageCodec`
- Avoid mixing imports from different modules for the same types

#### Build cache issues

```bash
# Clean and rebuild
./gradlew clean build

# Or invalidate configuration cache
./gradlew clean build --no-configuration-cache
```

#### Desktop app won't start

- Check that resources are in `desktopMain/resources/`
- Verify the main class is set correctly in `desktopApp/build.gradle.kts`:
  ```kotlin
  mainClass = "com.metrolist.desktopApp.MainKt"
  ```
- Use `./gradlew :desktopApp:run` (not `desktopRun`)

#### ktlint formatting issues

```bash
# Check what's wrong
./gradlew :androidApp:ktlintCheck :shared:ktlintCheck :desktopApp:ktlintCheck :listenTogetherProto:ktlintCheck

# Formatting is intentionally not auto-applied by CI. Review and run the formatter locally only
# after deciding that the changes are appropriate.
./gradlew :androidApp:ktlintFormat :shared:ktlintFormat :desktopApp:ktlintFormat :listenTogetherProto:ktlintFormat
```

### Getting Help

- Review existing code patterns before implementing new features
- Check the project's git history for similar implementations
- Ask human contributors for clarification on requirements

## Version Control

### Branch Naming

- `feat/description` - New features
- `fix/description` - Bug fixes
- `ref/description` - Refactoring
- `docs/description` - Documentation
- `chore/description` - Maintenance tasks

### Commit Messages

Format: `type(scope): description`

Examples:

- `feat(ui): add dark mode support`
- `fix(player): resolve playback stuttering`
- `ref(network): simplify API client`

### Before Submitting

1. Build succeeds: `./gradlew build`
2. Code is formatted: `./gradlew ktlintFormat`
3. No lint errors: `./gradlew :androidApp:lintDebug`
4. Tested on target platform
5. Version is NOT bumped (done by core team)

## License

Metrolist is licensed under GPL-3.0. See the project repository for full license details.
