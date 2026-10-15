# CI build performance

## Baseline

On 2026-10-10, successful verification runs took approximately:

| Workflow | Wall time | Main build step |
| --- | --- | --- |
| [Android](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/38089508042) | 4m 50s | 3m 57s |
| [Desktop](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/38089508029) | 8m 15s | x64 5m 19s; ARM64 6m 29s |
| [iOS](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/38089508038) | 6m 46s | backend tests and native compilation 5m 54s |

The [tester release](https://github.com/MetrolistGroup/Metrolist-KMP/actions/runs/38040348219) took 20m 54s. iOS was the critical path: backend tests took 5m 44s, followed by 11m 56s for IPA packaging. These are baseline measurements, not claimed savings.

## Cache policy

- Verification-only builds pass `-Pmetrolist.sourceRevision=`. Otherwise the generated shared `BuildConfig.SOURCE_REVISION` changes with every `GITHUB_SHA`, invalidating shared Kotlin compilation and downstream tasks even for unrelated edits. Desktop Sentry bundle metadata uses the same override so it does not invalidate verification test inputs either. Published Android artifacts and all release packages retain the default commit provenance. iOS clears it only for the backend-test invocation, not the later Xcode archive.
- ARM64 verification and AppImage packaging share the pinned Rust WebView compilation cache. Cache both Cargo's registry sources and target output so dependency sources do not have to be downloaded and rebuilt. The key includes the build script, preparation action, runner architecture, Ubuntu release and installed native compiler/library package versions. Cargo still checks inputs; no Gradle task is skipped explicitly.
- iOS caches `~/.konan`, which is outside the Gradle User Home cache. The key includes Xcode, architecture and Gradle dependency/build configuration. Test and package caches are separate so a test-only run cannot freeze an entry before optimized release library caches are populated.
- Desktop packaging uses the existing Gradle task-output cache. Configuration caching stays disabled for these credential-bearing packaging invocations. There is no reason to clean the desktop module on a fresh checkout before packaging.
- Pull requests restore native caches but cannot save them. Cache keys use no broad restore prefixes that could mix native toolchains. No tests, lint tasks, architecture builds, signing checks or package integrity checks were removed.

After publication, compare a cold run and at least two warm runs with the baseline. Native caches need a successful writable run before PRs benefit. Runner queue time, Kotlin source changes and iOS release linking still contribute to the total; local builds cannot establish hosted-runner speedups.
