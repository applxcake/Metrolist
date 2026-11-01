# Install on Windows

## Requirements and download

Use 64-bit Windows 10 or later on an x64 PC. The [startup check](../../desktopApp/src/jvmMain/kotlin/com/metrolist/desktop/utils/DesktopPlatformSupport.kt) rejects Windows builds below 10240. The [Windows packaging workflow](../../.github/workflows/reusable-desktop-windows.yml) builds x64 packages and includes the Java runtime and a self-contained login helper. You do not need to install Java or the .NET SDK.

Login uses Microsoft's [WebView2 Runtime](https://developer.microsoft.com/en-us/microsoft-edge/webview2/). Install its Evergreen x64 runtime if it is missing.

Read [download availability](README.md#get-the-package) first. The stable workflow builds an EXE installer and a portable ZIP. Tester announcements supply the ZIP. No MSI is published by these workflows.

## Install and verify

1. Download the package for your channel and compare its [SHA-256 digest](README.md#verify-a-download).
2. For a stable EXE installer, run `metrolist-installer-windows-x64-VERSION.exe` and follow its installation prompts. It needs access to the matching GitHub release to download the app. The manager creates a Start Menu shortcut and can create a desktop shortcut.
3. For the portable ZIP, choose Extract All and keep the entire extracted directory together. Run `Metrolist.exe` inside that directory. Running it inside the ZIP or copying only the EXE leaves required files behind. You can pin the executable to Start or the taskbar.
4. Open Metrolist, check the version in settings and play a song. If you use an account, open sign-in and confirm the login window works.

The [installer pinned by the release workflow](https://github.com/MetrolistGroup/MetrolistManager/blob/d8bbb0cc7acfbae6615998569f7aeb629f732833/README.md) installs under `%LOCALAPPDATA%\Programs\Metrolist`. Its `app` directory holds the application; its `manager` directory holds the updater and installation record.

## Update

For a manager installation, use the update check in Metrolist's settings. For a portable installation, quit Metrolist, verify the newer ZIP and extract it into a new directory. Launch the new copy and update any shortcuts. Keep the old directory until you have checked the new version and your library.

The manager replaces its `app` directory during repair or update. Keep music and backups outside that directory. If an update stops after removing the old app, rerun the manager to repair it.

## Uninstall

Export a [backup](README.md#before-updating-or-uninstalling), then quit Metrolist. For a manager installation, select Metrolist Desktop in Windows Settings, Apps and choose Uninstall. The manager also provides this PowerShell command:

```powershell
& "$env:LOCALAPPDATA\Programs\Metrolist\manager\MetrolistManager.exe" uninstall
```

For a portable installation, delete its extracted directory and any shortcuts you created. Application data and music outside that directory can remain.

## Common problems

If Windows blocks the download or launch, confirm its source and checksum before deciding whether to allow that file. A matching checksum does not certify the app as safe. Do not disable Windows security globally.

If login cannot create a browser window, check that WebView2 Runtime is installed and that the extracted package still includes the login helper. Use the [desktop log](../desktop.md#logs-and-profiling) to report a continuing failure.

[Issue #924](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/924) reports that a portable tester build lacks Start Menu integration. Pin the extracted app manually, or use the manager installer when a stable release supplies it. A portable ZIP does not register itself as an installed application.
