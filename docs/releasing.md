# Releasing

Releases are driven entirely by `appVersion` in `gradle.properties`. Only the core team bumps it. Feature and fix changes must never touch it.

## Tester releases

`tester-release.yml` runs when a push to `main` changes `gradle.properties`. It can also be dispatched manually to retry an existing version, and the requested version must equal the current `appVersion`.

- It publishes only when `appVersion` has a suffix (`MAJOR.MINOR.PATCH-suffix`, for example `14.0.0-rc2`) and the change moves the version **forward**. Plain `MAJOR.MINOR.PATCH` versions are skipped.
- "Forward" compares major, minor and patch numerically. Within the same base version, `-aN` and `-bN` order by channel then number. Any other changed suffix counts as a new build, since custom labels have no ordering. `scripts/test_tester_release_version.py` extracts `is_forward_version` from the workflow and tests it; update both together.
- The commit range starts at the previous forward version bump, so the changelog covers everything since the last tester build.
- Platform builds upload to a temporary `tester-package-staging` draft release, which is deleted at the end. The publish job requires exactly seven assets: Android APK, Windows ZIP, Linux x64 and ARM64 AppImages, macOS ARM64 and x64 DMGs and iOS IPA. The macOS x64 DMG is built on GitHub's `macos-15-intel` runner because Blacksmith has no Intel Macs.
- Release notes come from OpenRouter, using the commit subjects and bodies in the range minus `chore(l10n):` commits. The output must be 3 to 5 `- ` bullets under 3500 characters, with no links, mentions or code. If generation fails or the output breaks those rules, a fixed fallback line is used instead. Write commit bodies that describe user-visible changes, because that is what the summary draws on.
- Files, the full `git log` changelog, `build-info.json` and `SHA256SUMS` are uploaded to Pixeldrain with checksum verification. Testers are then pinged on Discord with the tester and donor roles.

Required configuration: `OPENROUTER_API_KEY`, `PIXELDRAIN_API_KEY`, `DISCORD_TESTER_WEBHOOK_URL`, and the `DISCORD_TESTER_ROLE_ID`/`DISCORD_DONOR_ROLE_ID` variables, plus the signing, Sentry, Last.fm and Lyprio secrets used by the platform builds.

## Stable releases

`release.yml` runs on `v*.*.*` tags.

- The tag must be exactly `vMAJOR.MINOR.PATCH` and must equal `appVersion`, so bump to a suffix-free version before tagging.
- Android release builds require signing credentials, Last.fm and Lyprio secrets, and verify the APK signature with `apksigner`.
- Windows also builds the pinned MetrolistManager installer and validates the portable payload with it.
- Assets are collected into a draft release with `SHA256SUMS` and then published. Re-running against an already published release never mutates it. The run succeeds only if every expected asset is already present.
- Sentry releases are finalized and intermediate artifacts are cleaned up afterwards.

## Release notes and store metadata

- [`changelog.md`](changelog.md) holds the hand-written notes for stable releases.
- F-Droid/IzzyOnDroid metadata lives in `fastlane/metadata/android/en-US/`, with per-version changelogs under `changelogs/<versionCode>.txt`.
- Before releasing KMP to stores, add proper phone screenshots to `fastlane/metadata/android/en-US/images/phoneScreenshots/` as `screenshot_<n>.png`, and add `images/featureGraphic.png`.

Windows portable archive install manifests declare `appVersion` as a Gradle input, so changing a version regenerates `install-manifest.json` even when its output already exists.
