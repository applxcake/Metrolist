## Mandatory instruction loading and compliance

- Before any repository work, read this entire file and every applicable ancestor and nested `AGENTS.md`. Do not rely on excerpts, summaries, prior-session memory or skill selection. Discover nested instructions before modifying files in their scope.
- Read all documents required by the applicable instructions in full before the affected action. Follow their relevant references; do not treat linked requirements as optional. After context compaction or an instruction change, reread the applicable instructions before resuming work.
- These rules apply to every task, including planning, implementation, review, commits and publication. Follow every applicable requirement; do not skip checks, silently invent exceptions, weaken rules or change instructions to justify a prohibited action.
- If instructions conflict with higher-priority instructions, a required document cannot be read, or a required action cannot be completed, stop the affected action and report the exact conflict or blocker. Ask for clarification when needed. Do not claim compliance or successful verification without evidence.
- Before publishing, verify the complete change against all applicable requirements. Keep required verification failures visible and do not treat unavailable checks as passing.

## Modules

| Module                | Purpose                                                                             |
| --------------------- | ----------------------------------------------------------------------------------- |
| `androidApp`          | Android app                                                                         |
| `desktopApp`          | Desktop app (`jvmMain` Kotlin; `src/desktopMain/resources/` for native resources)   |
| `listenTogetherProto` | JVM protobuf generation; the Listen Together codec is in `shared` (`jvmSharedMain`) |
| `shared`              | Shared KMP (`commonMain`; `jvmSharedMain` HTTP/SABR; `desktopMain` FFmpeg)           |
| `metroproto`          | Protobuf definitions - **do not modify**                                            |
| `opusDecoder`         | Media3 libopus decoder (vendored 1.11.1 Java/JNI) + `libopus` submodule (v1.6.1); `buildOpusJni` is a cacheable task, ARM ABIs only |

InnerTubeX is maintained in a separate GitHub repository and consumed as an external dependency.

Desktop resources go in `desktopApp/src/desktopMain/resources/` (not `jvmMain`).

Non-obvious repository behavior, CI checks, release rules and subsystem notes are in [`docs/`](docs/README.md). Read the relevant page before changing build, packaging, CI, strings or Listen Together code, and update it when you change that behavior.

## AI constraints

- Do **not** commit, push, merge, or rewrite git history unless a human explicitly asks
- Never force push to `main`, including with `--force-with-lease`. There are no exceptions. On other shared or PR branches, use additional commits; force pushes require an extreme case, a concrete reason and explicit human authorization.
- Prefer a PR over a direct push to the target branch, including when write permissions allow direct pushes. Permission to write is not permission to bypass review.
- Do **not** bump app version
- Build before requesting review; ask humans when requirements are unclear
- Match existing code style; comment only non-obvious logic
- Do **not** use hardcoded English (`"en"`) or country (`"US"`) defaults. Always derive locale from system locale, user settings, or resource directories. Never silently fall back to English.

## Contribution scope and ownership

- Each PR must solve one problem or implement exactly one feature. Include only implementation, tests, resources and documentation necessary for that outcome. Split unrelated fixes, refactors and cleanup into separate contributions.
- Before starting work, check the canonical issue's assignees, description, comments, timeline and linked PRs. Apply the same checks to issues in external repositories and follow cross-repository references. An issue number alone does not identify an external issue.
- Leave an issue alone if anyone is assigned, a PR is associated or pointed to, or discussion identifies an existing implementation effort. Do not claim it, remove assignees, pressure contributors or force a takeover. Inactivity, a draft or a closed linked PR does not by itself authorize taking over.
- Search existing PRs by issue references, symptoms and intended behavior, not just titles. If a PR already solves exactly the same problem or implements the same feature, leave it to the contributor who opened it first. Do not publish a competing implementation or disguise duplication by changing the title or repository.
- Related work in the same subsystem is not automatically a duplicate. Establish that outcomes differ before proceeding. If overlap or ownership is unclear, leave the overlapping work untouched and report the relevant links. Failed or incomplete lookups do not establish availability.
- Respect and credit existing implementation, research and diagnosis. Preserve attribution, provenance and license notices. Do not present another person's work as your own, fabricate co-authorship or rewrite their history.
- Recheck issue availability and equivalent PRs immediately before publication. If conflicting work appears, preserve local changes and stop publication of the duplicate. Do not close or alter someone else's PR. Posting comments, changing assignments or contributing to their branch requires appropriate authorization.
- Before publication, inspect the complete diff against the intended remote base and confirm the single outcome. Preserve unrelated work separately without discarding another contributor's changes.

## Pull requests

- When a PR fixes an issue, always reference it in the PR body with `fixes: #<issue>` or `resolves: #<issue>`. When an issue is associated with the PR but is not resolved by it, use `related to: #<issue>`.
- Only when pushing without a PR, put the issue reference in the commit message instead, using the same keywords. When there is a PR, keep the reference in the PR body.
- Keep the PR body to a few lines of plain prose, without lists. Answer only what was solved and why, plus any required issue reference. Omit emphatic claims, filler, boilerplate, generic claims, and unnecessary commentary. If the user explicitly requests an empty body, leave it empty.
- Keep both PR bodies and commit messages clean, factual, and accurate to the actual changes. Never invent work performed, test results, or issue resolutions.

## Code quality constraints

- **No hardcoded strings.** Never hardcode user-facing strings or UI text in Kotlin code. Always extract strings into `shared/src/commonMain/composeResources/values/strings.xml` and access them via `stringResource(Res.string.<key>)` or `pluralStringResource(Res.plurals.<key>, ...)`. All user-facing strings must be localized across supported languages.
- **No hardcoded fallback values.** Never use hardcoded language codes (e.g. `"en"`, `"de"`, `"it"`, `"es"`) as fallbacks or defaults. Derive locale-specific values from resource directories, system locale, or user settings at runtime.
- **No placeholders or workarounds.** Do not introduce placeholder values, hardcoded fallback strings, or workaround hacks. If a value depends on configuration, resolve it properly from settings or resources.
- **No hardcoded lists of supported languages.** Never hardcode `listOf("en", "de", "es", "it")` or similar. Derive bundled languages dynamically from the `composeResources/values*/` directory structure.
- **No inline fully qualified class names.** Always use proper `import` statements. Never write `com.metrolist.shared.viewmodels.UserPlaylist` inline; import it and use `UserPlaylist`.
- **No foreign strings in resource files.** Each `values-XX/strings.xml` must contain only text in language XX. The base `values/strings.xml` must contain only English. Never mix languages across resource files (e.g. no Italian in `values/strings.xml`, no English in `values-it/strings.xml`).
- **Desktop homepage sections:** Do not show library or locally-sourced sections on the desktop home page. Personalized API recommendation sections and Speed Dial are allowed, but filter out all `FEmusic_library*` browse IDs and library/local-only sections.
- **Content language must respect user settings.** When `contentLanguage` or `contentCountry` is set to `SYSTEM`, use the JVM system locale. When set to a specific code, use that code. Never silently fall back to English.
- **Shared strings:** Android and desktop string resources live only in `shared/src/commonMain/composeResources/values*/strings.xml`. Desktop uses `com.metrolist.shared.generated.resources.Res`; Android gets a generated subset containing only the keys it references (see `docs/strings.md`).

## Build & test

```bash
./gradlew :androidApp:assembleDebug   # Android APK -> androidApp/build/outputs/apk/debug/
./gradlew :desktopApp:build           # Desktop
./gradlew :desktopApp:run             # Run desktop app
```

The full per-platform check list that CI runs is in `docs/checks.md`. Live InnerTube tests are opt-in and never run in CI; see `docs/innertube.md`.

Fix compile errors before finishing. Ask a human for device/emulator testing help.

When you modify a feature, you must also update its corresponding tests so they stay in sync with the new behavior. Do not leave tests passing against the old implementation.

Tests must cover only core/backend logic. Do not add or maintain UI tests or trivial tests.

## Gotchas

**Compose resources (Android):** Use `stringResource()`, `colorResource()`, `painterResource()` - not `LocalContext.current` for resource lookups. Use `LocalResources.current` if direct `Resources` access is needed. Use `ExperimentalMaterial3Api`/`ExperimentalMaterial3ExpressiveApi` opt-ins when needed.

**Preferences:** Define keys in `PreferenceKeys.kt`, access via `Settings.shared.<name>`.

**ListenTogether / protobuf:** Proto files live in `metroproto/`, protobuf generation lives in `listenTogetherProto`, and shared protocol models plus the JVM codec live in `shared`. iOS uses the hand-written `PortableMessageCodec`. Keep all of them in sync when touching protocol code (see `docs/listen-together.md`).

**Strings:** Edit only `shared/src/commonMain/composeResources/values/strings.xml` for English strings. Android and desktop share this catalog; do not recreate platform-local string catalogs.

**Style:** Always format code with `ktlint --format` before committing.
