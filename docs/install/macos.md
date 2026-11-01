# Install on macOS

## Requirements and download

Use macOS 15 or later, the supported baseline in the [project README](../../README.md). The [packaging workflow](../../.github/workflows/reusable-desktop-macos.yml) builds on macOS 15 for both architectures. The Gradle packaging configuration does not declare a separate minimum macOS version, so this guide does not claim compatibility with older systems.

Open Apple menu, About This Mac. Choose `arm64` if it lists an Apple chip, or `x64` if it lists an Intel processor. Download the matching `metrolist-desktop-macos-ARCH-VERSION.dmg` through [the project's download channels](README.md#get-the-package). The app includes its Java runtime.

## Install and verify

1. Compare the DMG's [SHA-256 digest](README.md#verify-a-download).
2. Open the DMG and drag Metrolist into Applications.
3. Eject the disk image and open Metrolist from Applications.
4. The package is unsigned. If macOS says the developer cannot be verified, and you trust the verified download, open System Settings, Privacy & Security. Click Open Anyway for Metrolist, then confirm Open. Follow [Apple's instructions](https://support.apple.com/en-us/102445). Keep Gatekeeper enabled.
5. Check the installed version in settings, play a song and confirm audible playback. If you use an account, complete sign-in and reopen the app to check that the session remains available.

## Update

Export a [backup](README.md#before-updating-or-uninstalling), then quit Metrolist. Download and verify the new DMG for the same chip. Copy its app to Applications and replace the old copy. macOS builds link to releases in settings; they do not install updates automatically.

## Uninstall

Quit Metrolist and move Metrolist from Applications to the Trash. This removes the app but can leave downloaded music, settings, caches and credentials. Sign out before removal if you want to clear the saved session. See [credential storage](../desktop.md#credentials-and-settings-files) before removing any remaining data. Do not reset the whole Keychain to uninstall this app.

## Common problems

If macOS reports a damaged app, download the matching DMG again and recheck its checksum. Treat a malware warning separately from an unidentified-developer warning; do not bypass it using the first-launch steps.

For an immediate exit, collect the [application log](../desktop.md#logs-and-profiling). [Issue #508](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/508) records startup failures in b3 and a report that rc0 resolved them. Check a newer build before deleting your library.

[Issue #761](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/761) describes a startup failure after a Keychain reset. Current credential handling preserves an unreadable secrets file as a backup and starts signed out. Sign in again if this happens. A locked Keychain is different: unlock it and allow recovery before discarding credentials. See the [credential reference](../desktop.md#credentials-and-settings-files).
