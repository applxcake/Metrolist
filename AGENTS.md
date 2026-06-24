# Metrolist — AI Agent Guide

Metrolist is a third-party YouTube Music client (Kotlin Multiplatform, Material 3 Expressive).

## Modules

| Module | Purpose |
|--------|---------|
| `androidApp` | Android app |
| `desktopApp` | Desktop app (`desktopMain` source set) |
| `shared` | Shared KMP code (`commonMain`) |
| `metroproto` | Protobuf definitions — **do not modify** |

Desktop resources go in `desktopApp/src/desktopMain/resources/` (not `jvmMain`).

## AI constraints

- Do **not** commit, push, merge, or rewrite git history unless a human explicitly asks
- Do **not** bump app version
- Build before requesting review; ask humans when requirements are unclear
- Match existing code style; comment only non-obvious logic

## Build & test

```bash
./gradlew :androidApp:assembleDebug   # Android APK → androidApp/build/outputs/apk/debug/
./gradlew :desktopApp:build           # Desktop
./gradlew :desktopApp:run             # Run desktop app
```

Fix compile errors before finishing. Ask a human for device/emulator testing help.

## Gotchas

**Compose resources (Android):** Use `stringResource()`, `colorResource()`, `painterResource()` — not `LocalContext.current` for resource lookups. Use `LocalResources.current` if direct `Resources` access is needed. Use `ExperimentalMaterial3Api`/`ExperimentalMaterial3ExpressiveApi` opt-ins when needed.

**Preferences:** Define keys in `PreferenceKeys.kt`, access via `Settings.shared.<name>`.

**ListenTogether / protobuf:** Proto files live in `metroproto/`. Protocol Kotlin classes are in `desktopApp/.../listentogether/Protocol.kt` — keep proto and Kotlin in sync when touching protocol code.

**Strings:** Edit only `androidApp/src/main/res/values/strings.xml` (English).
