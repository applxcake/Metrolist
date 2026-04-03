# Metrolist Contributing Guide

Now, before contributing, you must have least have:
- Basic knowledge of Kotlin/Jetpack Compose
- Knowledge of how ADB works (Only really knowing how to install an APK)
- Read the AGENTS.md file and the AI Policy

It's also recommended to format your code, making it readable, and putting spaces in between lines if needed.

You may make your branch name something like:

- Bug fixes: `fix/short-description`
- New features: `feat/short-description`
- Refactoring: `ref/short-description`
- Documentation: `docs/short-description`
- Chores: `chore/short-description`

You may also pull the latest changes coming from `main` before starting development.

## Prerequisites for development
- JDK 21
- Android platform tools (if you don't have a keystore already)
- protobuf-compiler v3.21 or newer

## Basic setup

This has been tested on Linux, but should work on other platforms with some adjustments.

```bash
git clone https://github.com/MetrolistGroup/Metrolist
cd Metrolist
git submodule update --init --recursive
cd app
bash generate_proto.sh
cd ..
[ ! -f "app/persistent-debug.keystore" ] && keytool -genkeypair -v -keystore app/persistent-debug.keystore -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" || echo "Keystore already exists."
./gradlew :app:assembleFossDebug
ls app/build/outputs/apk/foss/debug/app-foss-debug.apk
```

### GitHub Secrets Configuration

This project uses GitHub Secrets to securely store API keys for building releases. To set up the secrets:

1. Go to your GitHub repository settings
2. Navigate to **Settings** → **Secrets and variables** → **Actions**
3. Add the following repository secrets:
    - `LASTFM_API_KEY`: Your LastFM API key
    - `LASTFM_SECRET`: Your LastFM secret key

4. Get your LastFM API credentials from: https://www.last.fm/api/account/create

**Note:** These secrets are automatically injected into the build process via GitHub Actions and are not visible in the source code.

## Other notes

> [!WARNING]
> The following contain notes that are used in the Android app, Desktop client may differ and not use the following.

If you wanted to create a settings item you may use Material3SettingsGroup, like this:
```kotlin
Material3SettingsGroup(
    title = "<insert the title of the group here>",
    items = listOf(
        // "title" is mandatory, other parameters are optional
        // more parameters can be used, see Material3SettingsItem's class for more info.
        Material3SettingsItem(
            title = { Text("hello!") },
            icon = Icons.Outlined.Info
        )
    )
)
```
You can also use Material3MenuGroup/Material3MenuItem if you want to make a menu, it acts almost identical as Material3SettingsGroup.

If you want to make a preference when it's needed, you can edit PreferenceKeys.kt and add a preference, something like this:
```kotlin
val dynamicThemeKey = booleanPreferencesKey("dynamicTheme")
```

Then, on Preferences.kt in the same directory, you may put your preference on the Preferences class as a `MutableState<type of preferences key>` and then add the following code to the getPreferences function, which should look something like this:
```kotlin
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
