# Agent guide

Metrolist is a YouTube Music client for Android, desktop and iOS.

## One task per PR

- Keep each PR to one task or issue. Include all affected callers and platforms needed to complete it.
- Include necessary tests, strings and documentation. Leave unrelated features, refactors, formatting, dependency updates and opportunistic fixes out.
- Agree on separate changes for independent goals before implementing them. Ask about unclear behavior; do not invent requirements.
- Check `git status` first. Preserve existing work; never stage, revert or format unrelated files.
- Do not commit, push, open a PR, merge or rewrite history without explicit human approval. Do not change `appVersion` unless release work is explicitly authorized.

## Rejected features

Do not propose or implement these additions:

- Liquid Glass UI.
- Other streaming services as music-playback backends.
- Google Play Store publication or distribution support.
- Comment sections.
- YouTube Shorts.
- Music alarms.
- New-music notifications.
- Multiple queues.
- Listen Together profile pictures taken directly from local storage without uploading them.
- Floating navigation bars.
- Tizen TV support.
- A web/browser client.
- Audio visualizers.
- Custom app icons.

Explain this policy and ask for a maintainer decision before coding a rejected feature. Do not delete existing functionality. Playlist imports, artwork and scrobbling are separate from streaming backends.

## Modules

| Module | Work here for |
| --- | --- |
| `androidApp` | Android UI, lifecycle and playback integration. |
| `desktopApp` | Desktop UI and application integration. Kotlin is in `src/jvmMain/kotlin/`; resources belong in `src/desktopMain/resources/`. |
| `iosApp` | Swift/Xcode host. Shared iOS Kotlin is in `shared/src/iosMain/`. |
| `shared` | Reusable logic and UI in `commonMain`, JVM HTTP/SABR in `jvmSharedMain`, desktop FFmpeg in `desktopMain`. |
| `listenTogetherProto` | JVM protobuf generation. Models and codecs live in `shared`. |
| `metroproto` | Upstream protobuf schema submodule. Do not modify it here. |
| `opusDecoder` | Vendored Media3/libopus JNI decoder. `buildOpusJni` is cacheable and builds ARM ABIs only. |

InnerTubeX is an external dependency maintained in a separate repository.

Use [development.md](docs/development.md) for setup and the code map. Before build, packaging, CI, strings or protocol changes, read the relevant [reference](docs/README.md). Update it when behavior changes.

## Implementation rules

- Read the connected code and its callers first. Reuse existing components and patterns. Fix shared causes in shared code.
- Match existing style and use imports instead of inline fully qualified class names. Comment only non-obvious reasons.
- Do not add placeholder values, hardcoded fallback strings or workaround hacks. Resolve configuration from settings or resources and preserve validation and error handling.
- Define preference keys in `PreferenceKeys.kt`; access them through `Settings.shared.<name>`.
- On Android, use `stringResource()`, `colorResource()` and `painterResource()`, not `LocalContext.current` for lookups. Use `LocalResources.current` for direct access. Add `ExperimentalMaterial3Api` or `ExperimentalMaterial3ExpressiveApi` opt-ins when required.
- Desktop Home must exclude library/local-only sections and `FEmusic_library*` browse IDs. Personalized API recommendations and Speed Dial are allowed.
- Keep Listen Together's upstream schema, JVM generation, shared models and both codecs synchronized, including `PortableMessageCodec`. Follow [listen-together.md](docs/listen-together.md#protocol). Do not replace shared models with generated JVM types.

## Strings and locale

- Never hardcode user-facing Kotlin text. Add English to `shared/src/commonMain/composeResources/values/strings.xml` and use `stringResource(Res.string.<key>)` or `pluralStringResource(Res.plurals.<key>, ...)`.
- Desktop uses `com.metrolist.shared.generated.resources.Res`; Android generates its referenced subset. Do not create platform-local catalogs.
- Localize new strings across supported languages through [strings.md](docs/strings.md). Keep each locale catalog in its own language and the base catalog in English.
- Derive locale defaults and fallbacks from system locale, settings or resources. Never silently fall back to English or hardcode language or country defaults. Derive bundled languages from `composeResources/values*/`, never a hardcoded list.
- When `contentLanguage` or `contentCountry` is `SYSTEM`, use the JVM system locale. Otherwise use the selected code.

## Verify and report

- Update backend tests to cover the new behavior. Do not add or maintain coded UI tests or trivial tests.
- Build affected code and run relevant [checks](docs/checks.md) before review. Fix failures you introduce; report unrelated blockers without expanding scope.
- Format changed Kotlin with `ktlint --format`. Documentation-only edits need link checks and `git diff --check`, not an app rebuild.
- Live YouTube tests are opt-in and never run in CI. Ask for device or emulator testing when backend checks are insufficient.
- Review the final diff for unrelated changes, debug code and secrets. Report actual changes, commands, results and unverified behavior. Never invent verification.

## PRs and commits

- Use Conventional Commits for commits and PR titles, such as `fix(player): preserve queue position`. Name new branches `<type>/<short-kebab-case-description>`.
- Keep PR bodies to a few factual sentences without lists. Describe the actual change; omit filler and invented claims.
- Reference a fixed issue in the PR body with `fixes: #<issue>` or `resolves: #<issue>`. Use `related to: #<issue>` when it is not resolved.
- Keep issue references in the PR body, not the commit message. Only when pushing without a PR, put the reference in the commit message using the same keywords.
