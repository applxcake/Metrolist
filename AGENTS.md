## Modules

| Module                | Purpose                                                                             |
| --------------------- | ----------------------------------------------------------------------------------- |
| `androidApp`          | Android app                                                                         |
| `desktopApp`          | Desktop app (`desktopMain` source set)                                              |
| `listenTogetherProto` | JVM protobuf generation; the Listen Together codec is in `shared` (`jvmSharedMain`) |
| `shared`              | Shared KMP code (`commonMain`)                                                      |
| `metroproto`          | Protobuf definitions - **do not modify**                                            |

InnerTubeX is maintained in a separate GitHub repository and consumed as an external dependency.

Desktop resources go in `desktopApp/src/desktopMain/resources/` (not `jvmMain`).

## AI constraints

- Do **not** commit, push, merge, or rewrite git history unless a human explicitly asks
- Do **not** bump app version
- Build before requesting review; ask humans when requirements are unclear
- Match existing code style; comment only non-obvious logic
- Do **not** use hardcoded English (`"en"`) or country (`"US"`) defaults. Always derive locale from system locale, user settings, or resource directories. Never silently fall back to English.

## Code quality constraints

- **No hardcoded fallback values.** Never use hardcoded language codes (e.g. `"en"`, `"de"`, `"it"`, `"es"`) as fallbacks or defaults. Derive locale-specific values from resource directories, system locale, or user settings at runtime.
- **No placeholders or workarounds.** Do not introduce placeholder values, hardcoded fallback strings, or workaround hacks. If a value depends on configuration, resolve it properly from settings or resources.
- **No hardcoded lists of supported languages.** Never hardcode `listOf("en", "de", "es", "it")` or similar. Derive bundled languages dynamically from the `composeResources/values*/` directory structure.
- **No inline fully qualified class names.** Always use proper `import` statements. Never write `com.metrolist.shared.viewmodels.UserPlaylist` inline; import it and use `UserPlaylist`.
- **No foreign strings in resource files.** Each `values-XX/strings.xml` must contain only text in language XX. The base `values/strings.xml` must contain only English. Never mix languages across resource files (e.g. no Italian in `values/strings.xml`, no English in `values-it/strings.xml`).
- **Desktop homepage sections:** Do not show library, personal, or locally-sourced sections on the desktop home page. Filter out all `FEmusic_library*` browse IDs and any section whose title is user-specific (e.g. "Tracks"). The homepage should only show discovery/recommendation content from the API.
- **Content language must respect user settings.** When `contentLanguage` or `contentCountry` is set to `SYSTEM`, use the JVM system locale. When set to a specific code, use that code. Never silently fall back to English.
- **Shared strings:** Android and desktop string resources live only in `shared/src/commonMain/composeResources/values*/strings.xml`. Desktop uses `com.metrolist.shared.generated.resources.Res`; Android consumes the same directory through its resource set.

## Code quality constraints

- **No hardcoded fallback values.** Never use hardcoded language codes (e.g. `"en"`, `"de"`, `"it"`, `"es"`) as fallbacks or defaults. Derive locale-specific values from resource directories, system locale, or user settings at runtime.
- **No placeholders or workarounds.** Do not introduce placeholder values, hardcoded fallback strings, or workaround hacks. If a value depends on configuration, resolve it properly from settings or resources.
- **No hardcoded lists of supported languages.** Never hardcode `listOf("en", "de", "es", "it")` or similar. Derive bundled languages dynamically from the `composeResources/values*/` directory structure.
- **No inline fully qualified class names.** Always use proper `import` statements. Never write `com.metrolist.shared.viewmodels.UserPlaylist` inline; import it and use `UserPlaylist`.
- **No foreign strings in resource files.** Each `values-XX/strings.xml` must contain only text in language XX. The base `values/strings.xml` must contain only English. Never mix languages across resource files (e.g. no Italian in `values/strings.xml`, no English in `values-it/strings.xml`).
- **Desktop homepage sections:** Do not show library, personal, or locally-sourced sections on the desktop home page. Filter out all `FEmusic_library*` browse IDs and any section whose title is user-specific (e.g. "Tracks"). The homepage should only show discovery/recommendation content from the API.
- **Content language must respect user settings.** When `contentLanguage` or `contentCountry` is set to `SYSTEM`, use the JVM system locale. When set to a specific code, use that code. Never silently fall back to English.
- **Shared strings:** Android and desktop string resources live only in `shared/src/commonMain/composeResources/values*/strings.xml`. Desktop uses `com.metrolist.shared.generated.resources.Res`; Android consumes the same directory through its resource set.

## Build & test

```bash
./gradlew :androidApp:assembleDebug   # Android APK -> androidApp/build/outputs/apk/debug/
./gradlew :desktopApp:build           # Desktop
./gradlew :desktopApp:run             # Run desktop app

### Windows Login Helper
On Windows, the login uses an external C# helper to reliably extract cookies.
1. Install .NET 8.0 SDK.
2. Run `metro-wv2-helper/build_helper.bat`.
3. The resulting `.exe` will be copied to the `external/` folder automatically.
```

Optional live InnerTube client tests/benchmarks live in `shared/src/desktopTest/kotlin/com/metrolist/shared/youtube/innertube/`; they require a local `INNERTUBE_TOKEN_BASE64` value and only run with `-DrunLiveInnerTubeClientTests=true` or `-DrunLiveInnerTubeClientBenchmarks=true`. The live client matrix uses normal/explicit/kids stream samples, prints progress, waits at least 10s between stream probes and 20s between client/type groups, and strict per-client failure is opt-in with `-DfailLiveInnerTubeClientFailures=true`.

Fix compile errors before finishing. Ask a human for device/emulator testing help.

When you modify a feature, you must also update its corresponding tests so they stay in sync with the new behavior. Do not leave tests passing against the old implementation.

Tests must cover only core/backend logic. Do not add or maintain UI tests or trivial tests.

## Gotchas

**Compose resources (Android):** Use `stringResource()`, `colorResource()`, `painterResource()` - not `LocalContext.current` for resource lookups. Use `LocalResources.current` if direct `Resources` access is needed. Use `ExperimentalMaterial3Api`/`ExperimentalMaterial3ExpressiveApi` opt-ins when needed.

**Preferences:** Define keys in `PreferenceKeys.kt`, access via `Settings.shared.<name>`.

**ListenTogether / protobuf:** Proto files live in `metroproto/`, protobuf generation lives in `listenTogetherProto`, and shared protocol models plus the JVM codec live in `shared`. Keep them in sync when touching protocol code.

**Strings:** Edit only `shared/src/commonMain/composeResources/values/strings.xml` for English strings. Android and desktop share this catalog; do not recreate platform-local string catalogs.

**Style:** Always format code with `ktlint --format` before committing.
