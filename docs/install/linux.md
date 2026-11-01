# Install on Linux

## Requirements and download

The [release packaging workflow](../../.github/workflows/reusable-desktop-linux.yml) builds AppImages on Ubuntu 24.04 for `x64` and `arm64`. Use a compatible glibc-based distribution. The build does not set a distribution-wide minimum version or establish compatibility with every older glibc release. The package includes Java and FFmpeg.

Run `uname -m`. Choose `x64` for `x86_64`, or `arm64` for `aarch64`. Download the corresponding AppImage through [the project's download channels](README.md#get-the-package).

Your desktop session needs X11, or XWayland on Wayland. Login needs GTK3, WebKitGTK 4.1 and JavaScriptCore. Saved credentials need a Secret Service provider with an unlocked collection, plus `secret-tool` and `dbus-send`. Audio needs an ALSA default output connected to your audio server. Package names depend on the distribution; see [Linux login](../desktop.md#linux-login-and-window-integration), [credential storage](../desktop.md#credentials-and-settings-files) and [audio setup](../desktop.md#linux-audio-setup).

The current [startup check](../../desktopApp/src/jvmMain/kotlin/com/metrolist/desktop/utils/DesktopPlatformSupport.kt) refuses to run on Omarchy.

## Install and verify

1. Compare the AppImage's [SHA-256 digest](README.md#verify-a-download).
2. Move it to a directory you own and intend to keep, such as `~/Applications`.
3. In your file manager's properties, allow the file to execute as a program. Or open a terminal in that directory and run the following commands. Enter the downloaded filename at the prompt.

```sh
printf 'AppImage filename: '
read -r package
chmod u+x -- "$package"
"./$package"
```

4. Check the version in settings and play a song. Confirm audible output, not just a moving progress bar.
5. If you use an account, complete sign-in, quit and reopen the app. Confirm that the account remains signed in.

Run the AppImage as your normal user. The release workflows do not supply DEB, RPM or Flatpak downloads. Local Flatpak build instructions are in the [desktop reference](../desktop.md#flatpak).

## Update

Export a [backup](README.md#before-updating-or-uninstalling), then quit Metrolist. Download and verify the new AppImage for the same architecture, make it executable and launch it. Update any launcher or shortcut that points to the old filename. Keep the old file until you have checked the new installation. Linux settings link to releases; they do not replace the AppImage automatically.

## Uninstall

Quit Metrolist, delete the AppImage and remove any launcher you created. This leaves data outside the AppImage, including settings, credentials, caches and music. Sign out first if you want to remove the saved session. Keep backups and any downloaded music you want before clearing application data.

## Common problems

If playback advances without sound, check the ALSA connection to PipeWire or PulseAudio. Installing the distribution's PipeWire ALSA bridge resolved [issue #682](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/682#issuecomment-6138875398). On Arch Linux that package is `pipewire-alsa`. Other distributions can use different package names. Restart Metrolist after changing the audio setup.

If login fails or its window is blank, check the WebKitGTK 4.1 dependencies and XWayland session. [Issue #216](https://github.com/MetrolistGroup/metrolist-kmp-issues/issues/216) reports a login page that did not complete sign-in inside the app. Record whether the browser failed to open or opened but failed to return an account; these need different diagnostics.

If the app forgets sign-in after restart, check Secret Service, its unlocked collection and the two command-line tools above. Keep the [credential recovery rules](../desktop.md#credentials-and-settings-files) in mind before deleting settings.

For an AppImage mount or FUSE error, follow the [AppImage project's FUSE troubleshooting](https://docs.appimage.org/user-guide/troubleshooting/fuse.html) for your distribution. For any immediate exit, launch it from a terminal and collect the [application log](../desktop.md#logs-and-profiling) along with the terminal error.
