# Checks and CI

Run the commands for each platform your change affects. Changes to common code require Android, desktop and iOS verification.

## Platform checks

```bash
# Android
./gradlew :androidApp:assembleDebug :androidApp:lintDebug :androidApp:testDebugUnitTest :shared:testAndroidHostTest :androidApp:ktlintCheck

# Desktop and shared
./gradlew :desktopApp:build :shared:desktopTest :shared:ktlintCheck :listenTogetherProto:ktlintCheck

# Shared iOS tests, on macOS with Xcode
./gradlew :shared:iosSimulatorArm64Test
```

Run debug verification separately from release packaging. Shared `BuildConfig.DEBUG` depends on requested task names, so adding a release task disables logging that some backend tests expect.

`:desktopApp:build` includes desktop ktlint and backend tests, but not shared tests. `:shared:desktopTest` also runs `:shared:testServerWithoutReflection`; that task owns three embedded-server suites and removes them from the general test filter to avoid duplicate runs. To select one of those suites, use `:shared:testServerWithoutReflection --tests <suite>`.

Android lint uses `androidApp/lint-baseline.xml`. Translation and resource checks cannot see all shared Compose accessors, so lint disables `MissingTranslation`, `MissingQuantity`, `PluralsCandidate` and `UnusedResources`.

Live YouTube tests are opt-in and never run in CI. See [InnerTube live tests](innertube.md#live-tests).

## Repository scripts

Run the relevant tests when changing scripts, translations, hooks or packaging:

```bash
python3 scripts/check_compose_resource_escapes.py
python3 scripts/test_compose_resource_escapes.py
python3 scripts/test_hooks.py
python3 scripts/test_ktlint_autofix.py
python3 scripts/test_build_ios.py
python3 scripts/test_build_appimage.py
python3 .github/actions/upload-desktop-sentry/test_verify_metadata.py
python3 .github/tests/test_desktop_launcher.py
python3 scripts/test_import_official_translations.py
python3 -m unittest discover -s scripts -p 'test_collect_android_apks.py'

# Not run in CI
python3 scripts/test_find_unused_strings.py
python3 -m unittest scripts/test_tester_release_version.py
```

The escape check rejects Android-only `\'` and `%%`, which Compose renders literally. Translation import and pruning are described in [strings.md](strings.md). Dictionary verification commands are in [japanese-romanization.md](japanese-romanization.md#verification).

## Pre-commit hook

Enable both hooks with `./scripts/setup-hooks.sh` in each checkout. Python 3 must be on `PATH`.

`pre-commit` runs `git diff --cached --check`, then validates changed `shared/src/commonMain/composeResources/values*/strings.xml` files from the Git index. It rejects malformed XML and Android-only `\'` or `%%` escapes. Unstaged edits do not affect the result; deleted files are skipped. It never formats, stages, stashes or discards work. Builds and formatting checks remain separate.

## Commit-message hook

`commit-msg` requires a Conventional Commit subject in the form `<type>[optional scope][!]: <description>`, with a nonempty description and no trailing period or whitespace. Allowed types are `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`, `chore` and `revert`. Bodies and footers are allowed.

The check is strict. Git-generated `fixup!`, `squash!`, `amend!` and plain merge/revert subjects are rejected too. The hook reports an error without rewriting the message.

`scripts/test_hooks.py` exercises both hooks in a temporary repository, including partial staging and alternate indexes, without committing or touching the real worktree.

## Automatic ktlint fixes

`Fix ktlint` runs after every push to `main`. It uses the standalone ktlint formatter with the repository's `.editorconfig`, without evaluating Gradle or requiring an Android SDK. Its pinned version must match `build.gradle.kts`; update the version in `scripts/ktlint_autofix.py` and the download version and SHA-256 in the workflow together. The checksum comes from the upstream release asset. A single formatter process checks tracked `.kt`/`.kts` files, including existing formatting issues. Deleted or untracked files, build output and `metroproto` are excluded.

The workflow adds a `style: apply ktlint formatting` commit to `main` only when formatting changes files. A clean tree produces no commit and no push. Non-autocorrectable violations fail the job without pushing a partial correction. A changed remote head skips publication so a newer push can handle formatting; pushes never force and do not bypass branch protection. The existing build and ktlint verification jobs remain enabled.

The workflow uses `GITHUB_TOKEN` with contents write and actions write permissions. A push made with that token does not trigger another push workflow, which prevents formatting loops. After an actual correction, it explicitly dispatches Android, desktop, iOS and repository verification on `main`. No extra token is needed. Dispatches are not sent for an unchanged tree. See [GitHub's workflow trigger rules](https://docs.github.com/en/actions/how-tos/write-workflows/choose-when-workflows-run/trigger-a-workflow).

The Android, desktop and repository workflows accept manual dispatches. The iOS workflow's `build-ipa` dispatch input defaults to true to retain manual IPA packaging; autofix passes false to run verification only.

Run `python3 scripts/test_ktlint_autofix.py` to exercise file selection, staging, idempotence, stale checkouts and remote heads, conditional pushes, symlinks, non-autocorrectable failures and formatter version alignment using temporary Git repositories and a local bare remote. Set `KTLINT_JAR` to the standalone formatter path to include the real formatter integration, which checks `.editorconfig`, literal file paths and idempotence. The autofix workflow runs that integration after verifying the download.


## Packaging failures

Normal build tasks run their integrity checks automatically. If one fails, inspect its diagnostic rather than bypassing it:

- Android string generation rejects referenced keys missing from the shared catalog. APK verification requires the Compose `strings.commonMain.cvr` asset.
- Desktop checks require compiled application classes, readable JARs, the correct platform's natives and the Java 25 runtime with its CDS archive and launcher options. They reject removed QuickJS, reflection and pinyin dependencies. See [desktop.md](desktop.md) and [kotlin-reflect.md](kotlin-reflect.md).
- Kuromoji checks reject bundled dictionary payloads or changed vendored engine assets. See [japanese-romanization.md](japanese-romanization.md).

The platform workflow YAML files under `.github/workflows/` define triggers and the full check lists.

macOS runners cost far more than Linux runners. Pull requests therefore compile the iOS Kotlin targets on Linux, and the macOS simulator job runs on a pull request only when it touches iOS sources, iOS build scripts or workflows, or shared Gradle configuration. Pushes to `main`, manual runs and releases always run the macOS job. Pull requests verify desktop on Linux x64 only; pushes to `main` also verify Linux arm64. Verification jobs use Ubuntu 26.04 runners, while Linux AppImage packaging stays on Ubuntu 24.04 so the AppImages keep its older glibc baseline. Documentation-only changes do not trigger every platform build.

## CI cache rules

Preserve these rules when changing workflows:

- Verification builds use `-Pmetrolist.sourceRevision=` to avoid invalidating Kotlin compilation on every commit. Published packages retain the real revision. On iOS, clear it only for backend tests, not the Xcode archive.
- Give each distinct task graph its own `prepare-ci-gradle` cache scope. Android debug and release, and iOS tests and packaging, must not overwrite each other's caches.
- Do not persist the configuration cache for builds that read credentials during configuration. Release Android and desktop packaging use `--no-configuration-cache` to avoid serializing secrets into a cache entry.
- Pull requests may restore caches but must not save them. Keep native cache keys specific to runner architecture, OS and toolchain. iOS caches `~/.konan` separately; test and packaging jobs must both pass.
- Release Android skips `lintVitalRelease` with `-x` because debug verification already runs lint. Do not replace this with `checkReleaseBuilds = false`, which unregisters the task.

Measure cache changes on hosted runners with cold and repeated warm runs. Local timings do not establish CI speedups.
