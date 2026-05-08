# Working with Metrolist as an AI agent

Metrolist is a 3rd party YouTube Music client written in Kotlin. It follows material 3 design guidelines closely.

## Project Structure

The project uses Kotlin Multiplatform with the following modules:

- **androidApp**: Android-specific application code
- **composeApp**: Desktop application code
- **shared**: Common multiplatform code shared between Android and Desktop

### Key Directories

```
Metrolist-KMP/
├── androidApp/           # Android app module
├── composeApp/           # Desktop app module (KMP with desktopMain target)
│   ├── src/desktopMain/  # Desktop-specific Kotlin code
│   │   ├── kotlin/       # Desktop Kotlin sources
│   │   └── resources/    # Desktop resources (images, fonts, etc.)
│   └── build.gradle.kts  # Includes protobuf compilation setup
├── shared/               # Common multiplatform code
│   └── src/commonMain/   # Shared Kotlin code
└── metroproto/           # Protobuf definitions - DO NOT TOUCH
```

## Rules for working on the project

1. Always create a new branch for your feature work. Follow these naming conventions:
    - Bug fixes: `fix/short-description`
    - New features: `feat/short-description`
    - Refactoring: `ref/short-description`
    - Documentation: `docs/short-description`
    - Chores: `chore/short-description`
2. Branch descriptions should be concise yet descriptive enough to understand the purpose of the branch at a glance.
3. Always pull the latest changes from `main` before starting your work to minimize merge conflicts. ## BYPASSED FOR NOW
4. While working on your feature you should rebase your branch on top of the latest `main` at least once a day to ensure compatibility.
5. Commit names should be clear and follow the format: `type(scope): short description`. For example: `feat(ui): add dark mode support`. Including the scope is optional.
6. All string edits should be made to the `androidApp/src/main/res/values/strings.xml` file. Do not touch languages other than English.
7. You are to follow best practices for Kotlin and Android development.

## AI-only guidelines

1. You are NOT allowed to use the following commands:
    - You are not to commit, push, or merge any changes to any branch.
    - You should absolutely NOT use any commands that would modify the git history, do force pushes (except for rebases on your own branch), or delete branches without explicit instructions from a human.
2. Always follow the guidelines and instructions provided by human contributors.
3. Ensure the absolutely highest code quality in all contributions, including proper formatting, clear variable naming, and comprehensive comments where necessary.
4. Comments should be added only for complex logic or non-obvious code. Avoid redundant comments that simply restate what the code does.
5. Prioritize performance, battery efficiency, and maintainability in all code contributions. Always consider the impact of your changes on the overall user experience and app performance.
6. If you have any doubts ask a human contributor. Never make assumptions about the requirements or implementation details without clarification.
7. If you do not test your changes using the instructions in the next section, you will be faced with reprimands from human contributors and may be asked to redo your work. Always ensure that you test your changes thoroughly before asking for a final review.
8. You are absolutely **not allowed to bump the version** of the app in ANY way. Version bumps are only done by the core development team after manual review.

## Building and testing your changes

1. After making changes to the code, you should build the app to ensure that there are no compilation errors. Use the following commands from the root directory of the project:

**For Android:**
```bash
./gradlew :androidApp:assembleDebug
```

**For Desktop:**
```bash
./gradlew :composeApp:build
```

**To run the Desktop app:**
```bash
./gradlew :composeApp:run
```

2. If the build is not successful, review the error messages, fix the issues in your code, and try building again.
3. Once the build is successful, you can test your changes on an emulator or a physical device. Install the generated APK located at `androidApp/build/outputs/apk/debug/` and ask a human for help testing the specific features you worked on.

## ListenTogether / Protocol Layer

The ListenTogether feature uses Protocol Buffers for network communication. The setup includes:

### Protobuf Compilation

The `composeApp/build.gradle.kts` includes custom tasks for protobuf compilation:
- `generateProtobufClasses`: Generates Java classes from `.proto` files using `protoc`
- `compileProtobufClasses`: Compiles generated Java files to bytecode

Proto files are located in `metroproto/` directory.

### Protocol Classes

The composeApp module has local protocol classes in:
```
composeApp/src/desktopMain/kotlin/com/metrolist/composeApp/listentogether/Protocol.kt
```

These include:
- `TrackInfo`, `UserInfo`, `RoomState` - Core data models
- Various payload classes for network messages
- `MessageTypes` and `PlaybackActions` constants

**Important**: When modifying protocol-related code, ensure both the proto definitions and the Kotlin data classes stay in sync.

## Resource Management

### Desktop Resources

Desktop resources (images, fonts, etc.) must be placed in:
```
composeApp/src/desktopMain/resources/
```

**Not** in `src/jvmMain/resources/` - the desktop target uses `desktopMain` source set.

### Android Resources

Android resources follow standard Android project structure in `androidApp/src/main/res/`.

## Other notes
> [!WARNING]
> The following contain notes that are used in the Android app, Desktop client may differ and not use the following.

### Resource Access in Compose
When accessing resources in Jetpack Compose, **do not** use `LocalContext.current` to query resource values (e.g., `context.getString()`, `context.getColor()`, `context.resources.getDrawable()`). Changes to the Configuration object will not invalidate `LocalContext.current` reads, leading to stale values when the system configuration changes (e.g., locale, theme, orientation).

**Always use Compose resource APIs instead:**
- `stringResource()` for strings
- `colorResource()` for colors
- `painterResource()` for drawables/images

If you need direct `Resources` access, use `LocalResources.current` instead of `LocalContext.current.resources`.

This prevents the lint error:
```
Issue id: LocalContextGetResourceValueCall
```

### Preferences
If you want to make a preference when it's needed, you can edit PreferenceKeys.kt and add a preference, something like this:
```kotlin
// this is an example of the key being defined
val dynamicThemeKey = booleanPreferencesKey("dynamicTheme")
```

Then, on Preferences.kt in the same directory, you may put your preference on the Preferences class as a `MutableState<type of preferences key>` and then add the following code to the getPreferences function, which should look something like this:
```kotlin
// this is an example of rememberPreference being used
rememberPreference(DynamicThemeKey, true)
```

You may then access the Preferences using `getPreferences()` on a file, then you can use the preference however you want it.
This example shows a preference being used as well as it being used on a switch.
```kotlin
    val prefs = getPreferences()

    SettingsSubScreen(
        title = "Storage",
        onNavigateBack = onNavigateBack
    ) {
        Material3SettingsGroup(
            title = "Cache Management",
            items = listOf(
                Material3SettingsItem(
                    title = { Text("Enable song cache") },
                    description = { Text("Cache songs locally for faster playback and offline use") },
                    trailingContent = {
                        Switch(
                            // Use prefs.<insert preference name>.value in order to access it.
                            checked = prefs.enableSongCache.value,
                            onCheckedChange = { prefs.enableSongCache.value = it }
                        )
                    },
                    onClick = { prefs.enableSongCache.value = !prefs.enableSongCache.value }
                ),
            )
        )
    }
```
