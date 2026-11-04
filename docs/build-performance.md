# Build performance

Measurements taken on November 4, 2026, before changing build logic. The local baseline is commit `7df8ba2d0beab88f9cffb020ea28ccc8348fc633`.

## Tester releases

Read-only `gh run list` and `gh run view --json jobs,createdAt,updatedAt,url,headSha` supplied the workflow, job and step timings. Job logs supplied task names and cache results. No workflow was dispatched.

| Run | Workflow wall time | macOS Intel job | macOS Intel build step | iOS IPA build step |
| --- | ---: | ---: | ---: | ---: |
| [rc6](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/40978678192) | 21m05s | 18m20s | 15m49s | 13m44s |
| [rc7](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/41214867558) | 26m19s | 24m03s | 21m22s | 16m17s |
| [rc8 retry](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/41550790862) | 20m37s | 17m38s | 15m33s | 13m35s |

The critical path in all three successful runs is prepare, staging, macOS Intel packaging, publication, Sentry finalization, then staging cleanup. Platform jobs already run in parallel. iOS testing and packaging also run in parallel.

The other rc8 build steps took 6m43s for Android, 4m59s for Windows, 5m06s for Linux x64, 8m49s for Linux ARM64 and 4m25s for macOS ARM64. The iOS test step took 3m54s.

The [first rc8 run](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/41548090929) failed in Windows `:desktopApp:jvmTest`. Both streaming tests in `DownloadStreamingTest` failed at line 101. Publication stayed skipped. The retry succeeded; this change keeps those tests.

Gradle User Home and Kotlin/Native caches restored successfully in rc8. Release jobs already write caches. Packaging does not clean first, Android release skips the separately checked vital lint task, and Android debug does not run R8. The AppImage task delegates to the application directory before the custom packer runs; the log does not show two AppImage compression passes.

## Changes

- `PatchDmgAppearanceTask` updates the background, Finder layout and volume icon in one mounted image. This reduces `hdiutil convert` calls from four to two and attach/detach cycles from two to one. It retains UDRW and ULMO formats, the artwork, Finder settings, final file icon, detach retries and mount-retention behavior. Mocked-tool tests verify the sequence and failure paths. Hosted after timings and the real Finder result remain unverified.
- Android string catalogs and shared Compose accessors use Gradle's build cache. A cache-restore comparison found all 153 generated files identical before and after. An isolated test restores the Android catalog in another checkout and compares every byte.
- iOS native cache keys include build and dependency metadata so dependency changes can save updated caches. Restores stay within the same OS, architecture, Kotlin, Xcode and test/package scope. The previous toolchain-only key seeds the first updated entry. Pull requests still cannot save caches.
- Windows restores NuGet packages keyed by OS, architecture, the SDK configuration and project dependencies. It keeps the helper tests and publish command. It does not restore compiled helper outputs.

Signing, Sentry uploads, checksums, asset names and `appVersion` stay unchanged. Configuration-cache persistence remains disabled for credential-bearing builds. Release packaging keeps `--no-configuration-cache`.

## macOS x64 packaging on Apple Silicon

The first Apple Silicon [hosted run](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/41834318270), at `faae6fec0`, took 17m18s in "Build macOS DMG". It ran Gradle and Kotlin compilation on Temurin 25 x64 under Rosetta. The build succeeded, but verification rejected `ComposeNativeTray`'s `darwin-aarch64/libMacTray.dylib`, even though the same JAR contains its x86_64 counterpart. This result does not establish a speedup over the Intel runner.

The x64 DMG job defaults to `blacksmith-6vcpu-macos-15`, the same Apple Silicon runner as the arm64 job. Gradle, Kotlin compilation and ProGuard use the runner's native Temurin 25 JDK. The job passes `-Pmetrolist.desktop.arch=x86_64` to select x64 SQLite, FFmpeg, JNA, WebView and Skiko natives, and `-Pmetrolist.desktop.javaHome=<x64 JDK>` to select the packaging JDK. Compose's [application `javaHome`](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html#specifying-jdk-version) supplies jlink, jpackage and the bundled runtime. ProGuard uses the native toolchain separately. The build validates the packaging JDK's architecture instead of requiring an x64 Gradle JVM.

Compose also filters Skiko natives by the daemon's architecture. For macOS packages built on another architecture, the existing task that trims release JARs selects Skiko's target libraries and checksums. It preserves metadata and prefixes the JAR name with `metrolist-` so Compose packages those natives intact.

Gradle User Home cache keys include the runner OS, runner architecture and job matrix, including the target architecture. The x64 job uses strict matching to prevent restoration from the arm64 matrix job on the same host architecture. Its configuration-cache scope remains `desktop-macos-x64`, with persistence disabled.

CI mounts the final x64 DMG read-only and runs `file` and `lipo -archs` on its launcher, bundled `libjvm.dylib`, every loose `.dylib`/`.jnilib` and every such library inside packaged JARs. The launcher, runtime and loose libraries must contain only x86_64. A JAR may retain an arm64 native in an explicit architecture folder only when the same JAR contains the matching x64 path and that counterpart passes verification. Packaging still uses the existing DMG artwork and layout task and publishes `metrolist-desktop-macos-x64-<version>.dmg`.

Set the repository variable `MACOS_X64_USE_INTEL_RUNNER=true` to restore `macos-15-intel` for tester and stable releases. The reusable workflow also accepts `x64-use-intel-runner`. [Manual desktop verification](desktop.md#macos-package-verification) offers the same fallback without publishing a release.

This follow-up has no hosted timing result yet. Compare cold and warm manual runs on both runners before claiming a speedup. Check the actual Finder layout and test launch, playback and login on an Intel Mac. Read-only Sentry searches found no unresolved rc8 reports for `macos`, `dylib` or `packaging`.

## Local measurements

Both phases used the lane wrapper, Temurin 25, two workers, a 4 GB Gradle heap and in-process Kotlin. The wrapper stops daemons after each invocation. Dependencies were already downloaded. Clean runs deleted the affected modules' build directories. Incremental means an unchanged second invocation.

The table uses Gradle profile totals, which include startup and exclude waiting for the lane lock. Wrapper wall time can be much larger: the baseline Android incremental invocation took 189.7s externally but only 5.275s in Gradle.

| Task | Mode | Before | After |
| --- | --- | ---: | ---: |
| `:androidApp:assembleDebug` | Clean, no build cache | 124.82s | 125.07s |
| `:androidApp:assembleDebug` | Incremental, no build cache | 5.275s | 4.631s |
| `:desktopApp:compileKotlinJvm` | Clean, no build cache | 108.45s | 106.39s |
| `:desktopApp:compileKotlinJvm` | Incremental, no build cache | 3.900s | 3.892s |
| Catalog and accessor regeneration | Warm build cache, generated outputs deleted | 3.651s | 2.836s |

These are single samples. Uncached compilation shows no meaningful improvement. In the baseline Android profile, shared Kotlin compilation took 71.30s and Android Kotlin compilation took 20.53s. The cache change saves regeneration work; it does not change compiler optimizations.

The resource comparison ran `:androidApp:generateAndroidStrings :shared:generateResourceAccessorsForCommonMain --build-cache --no-scan --profile`. Each phase first populated caches with `--rerun-tasks`, then deleted the generated Android catalog, prepared Compose resources and common accessor directories. Before the change both generators executed again. After it both reported `FROM-CACHE`.

Reproduce the uncached measurements with:

```bash
export JAVA_HOME=/usr/lib/jvm/java-25-temurin
lane=/mnt/work/projects/Metrolist-KMP-lanes/bin/gradlew-lane
"$lane" :androidApp:clean :shared:clean :opusDecoder:clean :listenTogetherProto:clean --no-build-cache --no-scan --profile --console=plain
"$lane" :androidApp:assembleDebug --no-build-cache --no-scan --profile --console=plain
"$lane" :androidApp:assembleDebug --no-build-cache --no-scan --profile --console=plain
"$lane" :desktopApp:clean :shared:clean :listenTogetherProto:clean --no-build-cache --no-scan --profile --console=plain
"$lane" :desktopApp:compileKotlinJvm --no-build-cache --no-scan --profile --console=plain
"$lane" :desktopApp:compileKotlinJvm --no-build-cache --no-scan --profile --console=plain
```

Profiles and raw measurements from this session are in `/tmp/rc8-build-speed/`. They are local evidence, not repository files.

## Remaining verification

The next hosted release must compare cold and warm caches on each runner. No hosted after run was authorized, so local timings do not establish a CI speedup. macOS must verify both DMG variants, their background, positions, volume icon and final file icon. Windows and iOS packaging remain unverified here. Linux cannot verify the iOS Kotlin/Native link or Xcode archive.

Kotlin's [release-cache options](https://kotlinlang.org/docs/native-improving-compilation-time.html#enable-caches-for-release-binaries) trade some compiler optimizations for build speed. This change leaves those compiler settings alone. Code-edit incremental compilation was not measured.

Read-only Sentry searches found no unresolved rc8 issues for `gradle` or `packaging`. The broad `build` search returned an iOS HTTP 503 event; its latest event showed a network-tracker stack, unrelated to build execution.
