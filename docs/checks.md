# Checks and CI

What runs automatically, what each check guards against, and how to reproduce it locally.

## Before you push

Run the checks for the platforms you touched. CI runs the same commands.

```bash
# Android
./gradlew :androidApp:assembleDebug :androidApp:lintDebug :androidApp:testDebugUnitTest :shared:testAndroidHostTest :androidApp:ktlintCheck

# Desktop and shared
./gradlew :desktopApp:build :shared:desktopTest :shared:ktlintCheck :listenTogetherProto:ktlintCheck

# Repository scripts (fast, no Gradle)
python3 scripts/check_compose_resource_escapes.py
python3 scripts/test_compose_resource_escapes.py
python3 scripts/test_hooks.py
python3 scripts/test_build_ios.py
python3 scripts/test_build_appimage.py
python3 .github/actions/upload-desktop-sentry/test_verify_metadata.py
python3 .github/tests/test_desktop_launcher.py
python3 scripts/test_import_official_translations.py
python3 -m unittest discover -s scripts -p 'test_collect_android_apks.py'

# Not wired into CI; run when touching these scripts or the tester version ordering
python3 scripts/test_find_unused_strings.py
python3 -m unittest scripts/test_tester_release_version.py
```

Run debug verification separately from release packaging: shared `BuildConfig.DEBUG` is derived from the requested task names, so adding a release task disables logging expected by some backend tests.

Android lint uses `androidApp/lint-baseline.xml`. It disables `MissingTranslation`, `MissingQuantity`, `PluralsCandidate` and `UnusedResources`, because lint cannot see the Compose Multiplatform accessors in `:shared`.

## Pre-commit hook

`.githooks/pre-commit` runs `git diff --cached --check` on the staged snapshot only. It never formats, stages or discards work. Enable it with `./scripts/setup-hooks.sh`. `scripts/test_hooks.py` exercises it in a temporary repository.

## Workflows

Verification workflows run on pushes to `main` and on pull requests against `main`, but only when files in their `paths` filters change. Each one cancels in-progress runs for the same PR or ref.

| Workflow | Runs | Checks |
| --- | --- | --- |
| `build-android.yml` | Changes to `shared/`, `androidApp/`, `opusDecoder/`, protobuf, Gradle or Android scripts | Compose escape check, APK collector tests, debug assemble, `lintDebug`, Android unit and host tests, `:androidApp:ktlintCheck`. Uploads the lint report on failure. |
| `build-desktop.yml` | Changes to `shared/`, `desktopApp/`, protobuf, Gradle, icon/AppImage/WebView scripts | Linux x64: `:desktopApp:build`, `:shared:desktopTest`, ktlint for `shared` and `listenTogetherProto`, and the AppImage, hook and escape script tests. Linux ARM64: `:desktopApp:assemble` with the Rust WebView build. |
| `build-ios.yml` | Changes to `iosApp/`, `shared/`, protobuf, Gradle, iOS scripts or release workflows; also manual | Escape check, `build_ios.sh` syntax and config tests, translation import tests, Swift syntax and `:shared:iosSimulatorArm64Test`. Manual runs also build an unsigned IPA in parallel. |
| `verify-repository-checks.yml` | Changes to hooks, workflows or the checked scripts | Script and hook tests only, on a 5-minute budget. |
| `tester-release.yml`, `release.yml` | Version bumps and tags | See [releasing.md](releasing.md). |

`:desktopApp:build` also runs desktop ktlint through `check`. CI explicitly runs `:shared:desktopTest`, which depends on `:shared:testServerWithoutReflection`. The general task excludes the three suites owned by the dedicated task, so every backend test runs once. `:desktopApp:build` alone does not run shared tests.

## Build-time verification gates

These are Gradle tasks that fail the build when a packaging invariant breaks. They are wired into the normal tasks, so you rarely call them directly.

| Task | Hooked into | Fails when |
| --- | --- | --- |
| `:androidApp:generateAndroidStrings` | Every Android variant's resources | Android code or XML references an `R.string`/`R.plurals` key that is missing from the shared base catalog. See [strings.md](strings.md). |
| `:androidApp:verify{Debug,Release,Benchmark}ComposeResources` | Finalizes `assemble<Variant>` | The APK lacks the Compose `strings.commonMain.cvr` asset. |
| `:shared:verifyDesktopJarIntegrity` | `:desktopApp:build`, `createReleaseDistributable`, `packageRelease*` | The shared desktop JAR is missing compiled classes or has an unreadable entry. |
| `:desktopApp:verifyReleaseDistributableJars` | `assembleWindowsRelease`, `packageReleaseDmg`, `packageReleaseAppImage`, Flatpak build | The bundled runtime is not Java 25 or lacks the base CDS archive for compact object headers or the release launcher CDS options. Other failures: QuickJS JARs/classes/natives, kotlin-reflect or pinyin/nlp-common/heaven JARs come back, `mandarin.bin` or the Linux ARM64 WebView native is missing, SQLite/FFmpeg/JNA natives for another platform are bundled, the `ffmpeg`/`ffprobe` executables are bundled, enums used through `EnumMap` reflection lose `values()`, or compiled application classes are missing. |
| `:shared:verifyKuromojiPackaging` | `:shared:check` | The JVM Kuromoji JAR still contains dictionary `.bin` files or exceeds 1 MiB. See [japanese-romanization.md](japanese-romanization.md). |
| `:shared:verifyIosKuromojiPackaging` | `:shared:check`, every `compileKotlinIos*` | The vendored iOS engine or bootstrap hash changes, or a dictionary payload is bundled. |
| `:shared:testServerWithoutReflection` | `:shared:desktopTest` | The embedded server tests fail on a classpath where `ReflectionFactoryImpl` cannot load. See [kotlin-reflect.md](kotlin-reflect.md). |

## Script checks

- `scripts/check_compose_resource_escapes.py` rejects `\'` and `%%` in any `values*/strings.xml`. Android accepts them, but Compose desktop renders them literally. It runs first in every platform workflow, because it is far cheaper than a Gradle failure.
- `scripts/find_unused_strings.py` audits unused catalog keys. It runs as a dry run by default, and `--apply` prunes them. Any literal mention of a key name protects it, including comments and translation tables. It is not run in CI.
- `scripts/generate_material_symbols.py` regenerates and verifies the vendored Material Symbols icons from the upstream fonts.
- `node scripts/check-ios-kuromoji.mjs` verifies the pinned iOS Japanese dictionary and engine. See [japanese-romanization.md](japanese-romanization.md#verification).

## Live InnerTube tests

Opt-in tests that hit YouTube are described in [innertube.md](innertube.md#live-tests). They never run in CI.

## CI cache policy

These rules keep CI fast without skipping checks. Do not "simplify" them away.

- Verification-only builds pass `-Pmetrolist.sourceRevision=`. Without it, the generated `BuildConfig.SOURCE_REVISION` changes with every commit and invalidates shared Kotlin compilation and everything downstream. Desktop Sentry bundle metadata uses the same override. Published artifacts keep the real commit. iOS clears it only for the backend-test invocation, not the Xcode archive.
- `prepare-ci-gradle` requires a distinct `cache-scope` per job that builds a different task graph, such as Android debug and release or iOS tests and packaging. Jobs that share a scope overwrite each other's entry.
- The project-local configuration cache is persisted only for builds that read no credentials at configuration time. Release Android and desktop packaging run with `--no-configuration-cache`, because Gradle would serialize secrets into an unencrypted cache entry.
- Android release builds exclude `lintVitalRelease` with `-x`, because debug verification already runs `lintDebug`. Do not use `checkReleaseBuilds = false` instead, which unregisters the task entirely.
- ARM64 verification and AppImage packaging share the Rust WebView cache. It holds Cargo registry sources and target output, keyed on the build script, the action, runner architecture, Ubuntu release and native package versions.
- iOS caches `~/.konan` separately from Gradle User Home, keyed on Xcode, architecture and Gradle config. Test and package jobs have separate caches and run in parallel when an IPA is requested, so a test-only run cannot freeze an entry before the release caches are populated. Both jobs must pass. The IPA archive targets arm64 and skips Xcode's compiler index store; the existing plist and architecture checks still validate the package.
- Pull requests restore caches but never save them. Cache keys use no broad restore prefixes that could mix native toolchains.
- There is no `buildSrc`. Its ephemeral outputs invalidated the configuration cache on every CI run, so custom tasks are registered inline in the build scripts.

On 2026-10-10 the baselines were: Android about 4m 50s, desktop about 8m 15s (ARM64 is the slower leg), iOS about 6m 46s, and a full tester release about 21m with iOS IPA packaging on the critical path. When changing caching, compare one cold run and at least two warm runs against these numbers. Local builds cannot establish hosted-runner speedups.

Before the iOS job split, run 39596491964 (2026-10-21) verified iOS in 4m 23s, including 3m 21s for simulator tests. Tester run 36688680020 had a 20m 44s iOS job: 5m 50s of tests followed by 14m 11s of IPA packaging. Measure the split jobs on hosted runners before claiming a new baseline.

The desktop Sentry upload action scans all packaged JARs in one Python process and compares every `sentry-debug-meta.properties` entry byte-for-byte with the generated metadata. Missing identities, mismatches (including duplicate entries), and unreadable archives fail the upload. Its four fixture tests run in the repository-checks workflow.
