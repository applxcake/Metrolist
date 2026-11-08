# Build performance

Measurements taken on November 4, 2026, before changing build logic. The local baseline is commit `7df8ba2d0beab88f9cffb020ea28ccc8348fc633`.

## Current compiler versions

For [issue #571](https://github.com/MetrolistGroup/Metrolist-KMP/issues/571), the build returns to Kotlin and Compose compiler 2.4.21 with AGP 9.5.0. It restores `kotlin.internal.incremental.enableUnsafeOptimizationsForMultiplatform=true` and the original KT-62686 guidance in `gradle.properties`. Fresh CI checkouts still compile non-incrementally. Clean `:shared` if a local build misbehaves after changing an expect/actual pair.

The later dependency updates remain, including Room 3.0.3 and KSP 2.3.13. [KSP2](https://github.com/google/ksp/blob/2.3.13/docs/ksp2.md) runs separately from the Kotlin compiler. The [Room 3 release notes](https://developer.android.com/jetpack/androidx/releases/room3#3.0.3) require KSP and Kotlin code generation. Kotlin 2.5's unnamed locals use ordinary expression statements instead. The sections below retain the historical measurements and compiler failures that led to this change.

### Edit builds after the downgrade

The November 8 check used `4f1f938c0` with Kotlin 2.4.21, AGP 9.5.0, Room 3.0.3, KSP 2.3.13 and the unnamed-local rewrites. A full shared desktop compile passed, including Room code generation. No later library version needed changing for that compile.

The host has a Ryzen 9 7950X3D and 30 GiB RAM. Each invocation used Gradle 9.8.2, Temurin 25.0.5 and the lane wrapper's two workers, 4 GB heap, 1 GB metaspace and in-process Kotlin. The wrapper stopped the daemon after each build. These samples did not pin CPU affinity. Both edit builds reused the configuration cache and disabled the build cache.

After priming each flag setting, the probe added the same unused private function to `commonMain/.../utils/TimeUtils.kt`. The probe preserved the file's existing functions and public API. The table uses Gradle profile totals and Kotlin build reports, excluding lock waiting.

| Private-function addition | Flag disabled | Flag enabled |
| --- | ---: | ---: |
| Gradle total | 97.670 s | 10.431 s |
| Shared Kotlin compilation | 86.902 s | 2.772 s |
| Kotlin lines analyzed | 287,185 | 31 |

Both builds passed. With the flag disabled, Kotlin reported `Incremental compilation might be incorrect (KT-62686)` and rebuilt shared sources. With it enabled, Kotlin compiled only the edited file. Removing the function with the flag enabled also passed, analyzing 29 lines in 2.549 seconds of shared compilation. The probe was removed before platform verification. These are single local samples, not CI measurements.

The timed commands used the lane wrapper with `:shared:compileKotlinDesktop --no-build-cache --no-scan --profile --info -Pkotlin.build.report.output=file --console=plain`, plus `-Pkotlin.internal.incremental.enableUnsafeOptimizationsForMultiplatform=false` or `true`. Logs, profiles and Kotlin reports are retained locally in `/tmp/fix571-kotlin-downgrade/`.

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

Both phases used the lane wrapper, Temurin 25, two workers, a 4 GB Gradle heap and in-process Kotlin. The wrapper stops daemons after each invocation. Dependencies were already downloaded. Clean runs deleted the affected modules' build directories. No-op means an unchanged second invocation.

The table uses Gradle profile totals, which include startup and exclude waiting for the lane lock. Wrapper wall time can be much larger: the baseline Android no-op invocation took 189.7s externally but only 5.275s in Gradle.

| Task | Mode | Before | After |
| --- | --- | ---: | ---: |
| `:androidApp:assembleDebug` | Clean, no build cache | 124.82s | 125.07s |
| `:androidApp:assembleDebug` | No-op, no build cache | 5.275s | 4.631s |
| `:desktopApp:compileKotlinJvm` | Clean, no build cache | 108.45s | 106.39s |
| `:desktopApp:compileKotlinJvm` | No-op, no build cache | 3.900s | 3.892s |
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

Kotlin's [release-cache options](https://kotlinlang.org/docs/native-improving-compilation-time.html#enable-caches-for-release-binaries) trade some compiler optimizations for build speed. The November 4 packaging changes left those settings alone and did not measure code-edit incremental compilation.

Read-only Sentry searches found no unresolved rc8 issues for `gradle` or `packaging`. The broad `build` search returned an iOS HTTP 503 event; its latest event showed a network-tracker stack, unrelated to build execution.

## Local edit regression in Kotlin 2.5

The November 6 investigation compares `a1190107c` with main at `8a2103ec9`. The report describes builds on a ThinkPad T480 increasing from about five minutes to over twenty minutes. Its task, RAM and whether the builds were clean or followed an edit are unknown, so these measurements cannot reproduce that machine's absolute times.

### Measurement conditions

The host has a Ryzen 9 7950X3D and 30 GiB RAM. Each build used Gradle 9.8.2, Temurin 25.0.5, `taskset -c 0-7`, nice level 19, the shared Gradle lock, and a new daemon for each invocation. The repository defaults supplied four workers, a 4 GiB Gradle heap, 1 GiB metaspace, Parallel GC and in-process Kotlin. The lane wrapper launched every build. Command shims for the benchmarks removed its worker, JVM and compiler-strategy overrides. The remaining measurements held `/tmp/metrolist-gradle.lock` for the whole batch and skipped nested acquisition. Logs confirmed four worker leases and eight available CPUs.

Each revision has a separate disposable worktree. The benchmark Gradle home shares downloaded dependencies, artifact transforms, native services, toolchains and wrapper distributions with the host cache, but has a separate daemon directory and no user `gradle.properties`. Artifact transforms and operating system file caches can affect first runs. Builds remain concurrent with unrelated host activity. Eight Ryzen cores do not reproduce a T480's four cores with SMT, storage or thermal limits. This lane did not impose a RAM cap; the separate memory investigation covers that case.

Every measured invocation used `--no-daemon --no-build-cache --no-scan --profile --info -Pkotlin.build.report.output=file`. GC logging added `-Xlog:gc*:file=<run>/gc.log:time,uptime,level,tags` to the checkout's JVM arguments. Times below come from Gradle profiles and exclude waiting for the shared lock. Task times overlap and must not be added to recover wall time.

Clean builds delete the five modules' build directories while retaining downloaded dependencies, transforms and configuration-cache entries. A body edit changes `getCurrentTimeMillis()` in `commonMain` to add `1L`. An ABI edit then adds a public overload with a `Long` parameter. Existing callers still compile. No-op means no source edit. These edits exist only in the benchmark worktrees.

### Kotlin boundary

`f3faebb04` has Kotlin 2.4.21, AGP 9.5.0 and the old incremental opt-in. `9b0b4bcc0` has Kotlin 2.5.0-Beta2, AGP 9.6.0-alpha02 and the replacement opt-in disabled. Both use Compose 1.13.0-beta02, KSP 2.3.13 and Room 2.8.5. Their common Kotlin source sizes are both 6.57 MiB.

| Desktop measurement | `f3faebb04` | `9b0b4bcc0` |
| --- | ---: | ---: |
| Clean build | 120.930 s | 114.680 s |
| Build after body edit | 21.514 s | 85.200 s |
| Shared Kotlin after body edit | 2.981 s | 75.760 s |
| KSP after body edit | 5.096 s | 4.354 s |
| Kotlin lines analyzed after body edit | 29 | 282,383 |

The build after the body edit became 3.96 times slower at this boundary. Clean compiler task time stayed close, at 73.51 versus 75.45 seconds. The Kotlin build report changes from one incremental iteration over 29 lines to `Incremental compilation might be incorrect (KT-62686)` and a full shared rebuild. This isolates most of the observed edit regression before Room 3 and the later preview-library changes.

The [Kotlin 2.5.0-Beta2 property definitions](https://github.com/JetBrains/kotlin/blob/v2.5.0-Beta2/libraries/tools/kotlin-gradle-plugin/src/common/kotlin/org/jetbrains/kotlin/gradle/plugin/PropertiesProvider.kt#L631-L666) give `kotlin.jvm.enableIncrementalCompilationOfCommonSources` a default of `false`. The [deprecated-property checker](https://github.com/JetBrains/kotlin/blob/v2.5.0-Beta2/libraries/tools/kotlin-gradle-plugin/src/common/kotlin/org/jetbrains/kotlin/gradle/plugin/diagnostics/checkers/GradleDeprecatedPropertyChecker.kt#L138-L145) retains the old `kotlin.internal.incremental.enableUnsafeOptimizationsForMultiplatform` name only for a deprecation error. Restoring the old property on Kotlin 2.5 does not restore incremental compilation. It requires the compiler downgrade described above.

The Room 3 migration is `4c35bbe4b`. The suggested `e09eb1ff0` revision adds backup tests, and `c62b0be5b` changes an iOS migration test. The original `a1190107c` baseline already uses Kotlin 2.4.21 and Compose 1.13.0-beta01. The later Compose change updates beta01 to beta02; it does not introduce Compose 1.13.

### Defaults at the compared revisions

All builds in this table passed. Times are seconds. Android uses `:androidApp:assembleDebug`; desktop uses `:desktopApp:compileKotlinJvm`.

| Target | Build state | `a1190107c` | `8a2103ec9` |
| --- | --- | ---: | ---: |
| Android | Clean, no build cache | 122.830 | 126.620 |
| Android | Common body edit | 12.173 | 98.530 |
| Android | Common ABI edit | 17.341 | 84.620 |
| Android | No-op | 4.736 | 4.962 |
| Desktop | Clean, no build cache | 101.950 | 112.220 |
| Desktop | Common body edit | 10.414 | 83.810 |
| Desktop | Common ABI edit | 15.711 | 84.060 |
| Desktop | No-op | 3.562 | 3.649 |

The Android clean column uses the warm repeat. The first main clean sample took 205.540 seconds with identical source and defaults. Shared artifact transforms, operating-system caches and host activity affect these first samples. The repeat and the desktop comparison do not reproduce a fourfold regression in clean builds. Warm clean builds increased by 3.1% on Android and 10.1% on desktop in these samples. Body edits became about eight times slower, while no-op times stayed close.

### Task graph and cache results

The measured Android debug builds do not run R8, lint, Sentry uploads, `generateRoomMigrationTestSchemas`, `generateOpusTestFixture`, desktop compilation or iOS compilation. Android's Sentry configuration explicitly ignores debug and benchmark build types. Room KSP runs in shared production source sets; `androidApp` does not apply KSP. The migration-schema and Opus generators belong to test sources.

Both revisions keep `buildOpusJni` up to date on unchanged builds. Current main also keeps it up to date after the body edit. Its declared cacheable inputs cover JNI sources, ABI and toolchain pins. No repeated native rebuild explains this edit regression. The configuration cache is reused on current main's no-op build, which takes 4.962 seconds versus 4.736 seconds on the historical revision. Both use Gradle 9.8.2 and the same configuration-cache property.

Main's Android body edit spends 88.399 of 98.530 seconds in shared Kotlin compilation and 4.580 seconds in KSP. Its GC pauses total 4.492 seconds. The first main clean sample spends 12.695 of 205.540 seconds in GC pauses. These samples show full recompilation rather than GC thrashing as the main edit cost. Common Kotlin sources also grew from 595 files and 5.73 MiB at `a1190107c` to 710 files and 6.68 MiB at `8a2103ec9`, which adds work to clean builds.

The public incremental option also enables JVM classpath metadata by default. [Kotlin PR 7638](https://github.com/JetBrains/kotlin/pull/7638) explains why common fragments need this metadata to avoid resolving platform declarations. Turning off `kotlin.internal.jvm.enableKmpClasspathMetadataForIncrementalCompilation` removes that correctness mechanism. It is not a safe replacement for testing the public option with its default metadata behavior.

### Replacement incremental option

The public option was tested on a fresh worktree of `8a2103ec9`, with its default classpath metadata enabled. The first desktop compile passed in 125.180 seconds. The same body edit passed in 13.400 seconds, including 4.234 seconds of shared Kotlin compilation. The subsequent ABI addition failed in 14.287 seconds at `:shared:compileKotlinDesktop` with `EXPECT_ACTUAL_IR_MISMATCH`.

The compiler reports incompatible parameter types for `com.metrolist.shared.api.lastfm.LastFM.MatchedArtist.<init>` between `<commonMain> for JVM` and `<Metrolist:shared> for JVM`. This is an ordinary common data class, and the probe only adds an overload in `TimeUtils.kt`. The ABI build with default settings passes with the same edited source. A fresh compile of that edited source with the option disabled also passed in 111.650 seconds. A successful sample with a body edit therefore does not establish that this option is usable for general development.

The Kotlin 2.5 investigation kept the replacement option disabled. No tested property change restored correct incremental compilation on that compiler. The current build uses Kotlin 2.4.21 with its original opt-in. Heap and GC tuning belongs to the separate investigation with RAM caps; GC pauses account for less than 7% of the reported default build samples here.

Raw commands, exit codes, Gradle profiles, Kotlin reports and GC logs are retained locally in `/mnt/work/projects/Metrolist-KMP-lanes/rc8-build-evidence/`. Setup failures, the initial run with two workers and cancelled lock requests are excluded from the tables. The repository change records the measurements and corrects build guidance.
