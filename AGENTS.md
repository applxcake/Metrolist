## Modules

| Module | Purpose |
|--------|---------|
| `androidApp` | Android app |
| `desktopApp` | Desktop app (`desktopMain` source set) |
| `listenTogetherCodec` | Shared JVM protobuf generation and Listen Together codec |
| `shared` | Shared KMP code (`commonMain`) |
| `metroproto` | Protobuf definitions - **do not modify** |

Desktop resources go in `desktopApp/src/desktopMain/resources/` (not `jvmMain`).

## AI constraints

- Do **not** commit, push, merge, or rewrite git history unless a human explicitly asks
- Do **not** bump app version
- Build before requesting review; ask humans when requirements are unclear
- Match existing code style; comment only non-obvious logic
- Do **not** use hardcoded English (`"en"`) or country (`"US"`) defaults. Always derive locale from system locale, user settings, or resource directories. Never silently fall back to English.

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

Optional live InnerTube client tests/benchmarks live in `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/`; they require a local `INNERTUBE_TOKEN_BASE64` value and only run with `-DrunLiveInnerTubeClientTests=true` or `-DrunLiveInnerTubeClientBenchmarks=true`. The live client matrix uses normal/explicit/kids stream samples, prints progress, waits at least 10s between stream probes and 20s between client/type groups, and strict per-client failure is opt-in with `-DfailLiveInnerTubeClientFailures=true`.

Fix compile errors before finishing. Ask a human for device/emulator testing help.

## Gotchas

**Compose resources (Android):** Use `stringResource()`, `colorResource()`, `painterResource()` - not `LocalContext.current` for resource lookups. Use `LocalResources.current` if direct `Resources` access is needed. Use `ExperimentalMaterial3Api`/`ExperimentalMaterial3ExpressiveApi` opt-ins when needed.

**Preferences:** Define keys in `PreferenceKeys.kt`, access via `Settings.shared.<name>`.

**ListenTogether / protobuf:** Proto files live in `metroproto/`, shared protocol models live in `shared/.../listentogether/network/Protocol.kt`, and protobuf generation plus the codec live in `listenTogetherCodec`. Keep them in sync when touching protocol code.

**Strings:** Edit only `androidApp/src/main/res/values/strings.xml` (English-US).

**Style:** Always format code with `ktlint --format` before committing.
