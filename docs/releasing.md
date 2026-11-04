# Releasing

`appVersion` in `gradle.properties` controls releases. Only the core team changes it. Never change it as part of a feature or fix.

## Tester releases

`tester-release.yml` runs when a push to `main` changes `gradle.properties`. It can also be dispatched manually on `main` to retry an existing version, and the requested version must equal the current `appVersion`. Manual retries rebuild all packages from the selected `main` revision, including any release fixes made after the version bump; build metadata and the changelog record that revision. Re-run the original Actions run only when retaining its original source revision.

- It publishes only when `appVersion` has a suffix and moves forward. Use `MAJOR.MINOR.PATCH-suffix`, for example `14.0.0-rc2`. It skips plain `MAJOR.MINOR.PATCH` versions.
- "Forward" compares major, minor and patch numerically. Within the same base version, `-aN` and `-bN` order by channel then number. Any other changed suffix counts as a new build, since custom labels have no ordering. `scripts/test_tester_release_version.py` extracts `is_forward_version` from the workflow and tests it; update both together.
- The commit range starts at the previous forward version bump, so the changelog covers everything since the last tester build.
- Platform builds upload to a temporary `tester-package-staging` draft release. The workflow deletes it only after publication succeeds, retaining packages for "Re-run failed jobs" if publication fails. A new full run replaces the staging release. The publish job requires exactly seven assets: Android APK, Windows ZIP, Linux x64 and ARM64 AppImages, macOS ARM64 and x64 DMGs and iOS IPA. Both macOS jobs use Apple Silicon; x64 packaging runs Temurin 25 x64 under Rosetta.
- Release notes come from OpenRouter, using the commit subjects and bodies in the range minus `chore(l10n):` commits. The output must be 3 to 5 `- ` bullets under 3500 characters, with no links, mentions or code. If generation fails or the output breaks those rules, the workflow uses a fixed fallback line. Describe user-visible changes in commit bodies so the summary can include them.
- The workflow uploads packages, the full `git log` changelog, `build-info.json` and `SHA256SUMS` to Pixeldrain and verifies their checksums. It then notifies the tester and donor roles on Discord.

Required configuration: `OPENROUTER_API_KEY`, `PIXELDRAIN_API_KEY`, `DISCORD_TESTER_WEBHOOK_URL`, and the `DISCORD_TESTER_ROLE_ID`/`DISCORD_DONOR_ROLE_ID` variables, plus the signing, Sentry, Last.fm and Lyprio secrets used by the platform builds.

For tester and stable releases, set the repository variable `MACOS_X64_USE_INTEL_RUNNER=true` before starting a new run to build the x64 DMG on `macos-15-intel`. The fallback keeps the x64 JDK, architecture checks and asset name. Use [manual desktop package verification](desktop.md#macos-package-verification) to test packaging without dispatching a release.

## Stable releases

`release.yml` runs on `v*.*.*` tags.

- The tag must be exactly `vMAJOR.MINOR.PATCH` and must equal `appVersion`, so bump to a suffix-free version before tagging.
- Android release builds require signing credentials, Last.fm and Lyprio secrets, and verify the APK signature with `apksigner`.
- Android release builds keep class and method names (`-dontobfuscate`) but still optimize, so line numbers are encoded. The release publishes `Metrolist-KMP-mapping.txt`; run `retrace Metrolist-KMP-mapping.txt <crash-log>` (Android SDK command-line tools) to restore source lines. Crash log redaction keeps the `r8-map-id-…` frame tag that identifies the matching mapping.
- Windows also builds the pinned MetrolistManager installer and validates the portable payload with it.
- The workflow includes the unsigned iOS `Metrolist.ipa` alongside the Android and desktop packages, and collects assets and `SHA256SUMS` in a draft release, then publishes it. Re-running against a published release never changes it. That run succeeds only if every expected asset is already present.
- The workflow finalizes Sentry releases and deletes intermediate artifacts only after publication succeeds. Failed publication retains artifacts for "Re-run failed jobs", subject to their retention period.

After publication, the workflow downloads the published assets and generates checksummed WinGet, Homebrew, Nix and offline Flatpak recipes, plus AUR handoff metadata. It retains them as the `distribution-recipes` artifact. Optional draft PRs require a destination repository variable and `PACKAGING_PR_TOKEN`; see [distribution configuration](distribution.md#optional-external-proposals).

## Release notes and store metadata

- [`changelog.md`](changelog.md) holds the hand-written notes for stable releases. `release.yml` publishes the `---vX.Y.Z` entry matching the tag through `.github/scripts/parse_changelog.sh` and falls back to GitHub's generated notes when the version has no entry.
- Translated store listings for F-Droid/IzzyOnDroid come from the original Metrolist repository; only `en-US` describes the current feature set.
- F-Droid/IzzyOnDroid metadata lives in `fastlane/metadata/android/en-US/`, with per-version changelogs under `changelogs/<versionCode>.txt`.
- Before releasing KMP to stores, add phone screenshots to `fastlane/metadata/android/en-US/images/phoneScreenshots/` as `screenshot_<n>.png`, and add `images/featureGraphic.png`.

Windows portable archive install manifests declare `appVersion` as a Gradle input, so changing a version regenerates `install-manifest.json` even when its output already exists.
