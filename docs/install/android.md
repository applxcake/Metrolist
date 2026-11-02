# Install on Android

## Requirements and download

The current [Android build configuration](../../androidApp/build.gradle.kts) sets Android 7.0 or later, API 24. Older tester builds may have different requirements. Download the single universal release APK listed in [downloads and verification](README.md). You do not need to choose an ABI split or install an APK bundle.

The release app ID is `com.metrolist.music.kmp`. Debug builds use `com.metrolist.music.debug` and do not update the release app. The separate Android app uses `com.metrolist.music`; its store listings are not KMP downloads.

## Install and verify

1. Download the APK and compare its [SHA-256 digest](README.md#verify-a-download).
2. Open the APK from your browser's downloads or the Files app.
3. If Android blocks the installation, open the permission screen it offers. On Android 8 or later, allow "Install unknown apps" for the browser or file manager you used. On Android 7, enable "Unknown sources" in Security settings for this installation.
4. Return to the APK and choose Install. After installation, turn that permission off if you no longer need it.
5. Open Metrolist KMP, complete onboarding and check its version in settings. Play a song and confirm that audio continues when you lock the screen. If you use an account, check that sign-in completes inside Metrolist.

## Android Auto

Tester and release APKs are sideloaded. Android Auto has its own **Unknown sources** setting for media apps installed outside a trusted source. Allowing your browser to install APKs does not enable this setting.

1. Open Metrolist KMP on the phone and finish onboarding. The app disables its playback services until onboarding is complete.
2. Open Android Auto settings on the phone. Expand **Version** near the bottom, tap **Version and permission info** ten times and accept the developer-mode prompt.
3. Open the overflow menu, choose **Developer settings** and enable **Unknown sources**.
4. Reconnect Android Auto, then check **Customize launcher** and enable **Metrolist KMP** if it is listed but unchecked. Debug builds appear separately as **Metrolist KMP Debug**.

Google documents this setting in [Test Android apps for cars](https://developer.android.com/training/cars/testing#unknown-sources). These steps apply to Android Auto projection from a phone; Android Automotive OS built into a car is a separate platform.

If Metrolist remains absent, report the phone model, Android and Android Auto versions, Metrolist version, APK source, installation method and whether it appears in **Customize launcher** after these steps. If the icon appears but browsing stays blank or loading, report that separately with the app's logs. Developers can check [service discovery](../android-startup.md#android-auto-discovery) before investigating playback.

## Update

Download the newer release APK from the same channel, verify it and open it over the existing installation. Android requires a compatible version code and the same signing identity. Keep a [backup](README.md#before-updating-or-uninstalling) before updating.

If Android reports a signature conflict, check whether the installed copy came from another signer or a local build. Repeated downloads cannot fix a signer mismatch. Do not uninstall your existing copy until you have exported the data you need.

## Uninstall

Open Android Settings, Apps, Metrolist KMP, then choose Uninstall. This removes the app's private library, settings and downloads. Check shared storage separately for files you exported there.

## Common problems

A package parsing error can mean a damaged download or an APK that requires a newer Android version. [Issue #590](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/590) reports this on Android 8 with older testers. Its Android 9 requirement describes those builds; the current source sets API 24. Check the release you downloaded and its checksum before retrying.

[Issue #893](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/893) reports a black onboarding screen in rc4, and [issue #273](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/273) reports an older build failing after an in-place update. These are app startup failures after installation. Try a newer build from your channel and report the version and device if the failure remains. Clearing storage or uninstalling destroys local data, so export a backup first when the app still opens.
