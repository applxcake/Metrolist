# Desktop reference

For a first build, follow [development.md](development.md). This page covers platform dependencies, packaging and support diagnostics. Desktop audio uses the FFmpeg libraries packaged by `shared`.

Horizontal trackpad gestures scroll carousels on desktop. Shift plus vertical wheel scrolling also scrolls a carousel; unmodified vertical wheel scrolling remains available to the surrounding page.

## Linux login and window integration

Embedded login requires GTK3, WebKitGTK 4.1 and JavaScriptCore. The app checks whether these libraries load before creating a WebView. Keep successful probe handles alive for the process lifetime. Unloading them can leave native background threads executing unmapped code.

Launchers default `WEBKIT_DMABUF_RENDERER_FORCE_SHM=1` to use shared-memory buffers for login and avoid GPU-buffer allocation failures. Explicit environment values win. Set it to `0` to restore WebKitGTK's default buffer transport. This does not disable the app's GPU renderer.

Custom title-bar dragging under AWT's X11 toolkit, including XWayland sessions, uses [`_NET_WM_MOVERESIZE`](https://specifications.freedesktop.org/wm-spec/latest/ar01s04.html) so the window manager handles moving and snapping. The Gradle runner and packages open `sun.awt` and `sun.awt.X11` for access to AWT's X11 connection. Other toolkits retain Compose's manual dragging where supported.

Cursor and scale discovery runs before AWT initialization with bounded process waits. `METROLIST_CURSOR_CONFIGURED=1` prevents repeating launcher queries in the JVM. Do not turn this into unbounded startup shell calls.

On GNOME, scale discovery reads Mutter's primary logical monitor scale. If no scale probe succeeds, the app leaves the toolkit density unchanged.

Hyprland visibility handling is in `desktopApp/src/jvmMain/kotlin/com/metrolist/desktop/window/HyprlandRenderVisibility.kt`. Test workspace changes, visible-window animation and actual audio-control latency on Hyprland when changing it. Backend tests cannot establish native presentation latency. Investigation history is associated with issue #345.

Linux MPRIS volume should update both the in-app slider and D-Bus readback. With the app running, check `playerctl -p metrolist volume 0.5`, then `playerctl -p metrolist volume`; the latter should report `0.5`.

## Fullscreen player and window placement

The player fullscreen button and Escape (when no dialog or overlay takes priority) use the same toggle. On Windows 10/11 the custom borderless window restores its previous style, frame and placement when leaving fullscreen. On macOS and Linux, entering player fullscreen records the current window placement, including native fullscreen; leaving returns to that placement. Exiting native fullscreen separately cancels the player's fullscreen state so Escape cannot reopen it. Quitting while maximized or fullscreen retains the previously saved floating window size for the next launch. Confirm native frame restoration on a Windows host after switching from both floating and maximized windows.

## Linux ARM64

Build on ARM64 with an ARM64 Temurin 25 JDK. Renaming an x64 artifact does not cross-compile it. Gradle builds the missing ARM64 Compose WebView native from pinned, checksum-verified Rust sources and packages it at JNA's `linux-aarch64` resource path.

On Ubuntu 24.04:

```sh
sudo apt-get install build-essential pkg-config libgtk-3-dev libwebkit2gtk-4.1-dev libxdo-dev rustup
rustup toolchain install 1.97.1 --profile minimal --no-self-update
./gradlew :desktopApp:build :shared:desktopTest
./scripts/build_appimage.sh
```

Other distributions need equivalent development packages for building and runtime libraries for login. Test interactive login, audio, tray integration and video on the target desktop environment.

## Native packages

```bash
./scripts/build_appimage.sh
# On macOS
./gradlew :desktopApp:packageReleaseDmg
```

The AppImage script writes `dist/Metrolist.AppImage`. The macOS task writes an unsigned, self-contained DMG under `desktopApp/build/compose/binaries/main-release/dmg/`.

Windows login uses the C# WebView2 helper. With the .NET 8.0 SDK installed, run `metro-wv2-helper/build_helper.bat`. It copies the self-contained `win-x64` helper to `desktopApp/src/desktopMain/resources/windows/`.

The Windows taskbar thumbnail controls use outlined ICO glyphs from `desktopApp/src/jvmMain/resources/` so they remain visible against light and dark previews. To regenerate the four icons, install Pillow 13.0.0 and run `python3 scripts/outline_taskbar_icons.py` from the repository root. The script preserves the white glyphs and can be rerun without expanding their outlines.

Sidecar binaries under `desktopApp/src/desktopMain/resources/{linux,macos,windows}/` are gitignored. `generateSidecarChecksums` records checksums for those present during packaging.

### Flatpak

The manifest is `flatpak/com.metrolist.desktop.yaml`; the app ID is `com.metrolist.desktop`. Builds use the working tree, including uncommitted changes, and require initialized submodules.

```bash
make flatpak-deps
make flatpak-install
make flatpak-run-installed
make flatpak-bundle
```

`make flatpak-run` runs from the build directory without installing. The manifest uses GNOME Platform/SDK 50 and a pinned, checksum-verified Temurin 25. Update the manifest and `FLATPAK_RUNTIME_VERSION` in `Makefile` together when changing the runtime.

Flatpak permits network access for Gradle downloads and copies the verified jpackage image into `/app`. It forces `WEBKIT_DISABLE_DMABUF_RENDERER=1` and `WEBKIT_DISABLE_COMPOSITING_MODE=1` for the sandboxed WebView, unlike other Linux packages. The manifest is not ready for Flathub. Submission requires vendored dependencies and a pinned source instead of the local directory.

## Runtime and CDS cache

`desktopApp/build.gradle.kts` defines launcher options, including compact object headers. Packaging generates a matching Java 25 base CDS archive without running the app. ProGuard uses the toolchain's `jmods`, or extracts library inputs with `jimage` when needed; those inputs are not shipped.

Normal exit can create an optional `appcds-<bundle-id>.jsa` archive. Later launches reuse it. Cache directories are:

- Linux: `$XDG_CACHE_HOME/metrolist`, or `$HOME/.cache/metrolist` if XDG is absent or relative. Flatpak uses the sandbox's cache directory.
- macOS: `$HOME/Library/Caches/com.metrolist.desktop`.
- Windows: `%LOCALAPPDATA%/Metrolist/cache`.

Keep archives outside read-only app mounts. An absent or incompatible archive does not prevent startup. A corrupt archive may need deletion while the app is closed. An unwritable cache can produce a non-zero exit status when HotSpot tries to save it at shutdown. No application startup improvement has been measured.

## Credentials and settings files

Windows uses DPAPI, Linux uses Secret Service, and macOS encrypts its credential file with an AES-GCM key from Keychain. If secure storage is unavailable, Linux and macOS may save new credentials to owner-only `secrets.properties`, but an existing encrypted macOS file must never be replaced with plaintext. Linux deletes fallback credentials only after successful migration to secure storage; newer fallback values take precedence.

When Secret Service exists but its lookup fails while the keyring is locked or starting, Linux reads and writes the owner-only fallback file meanwhile and retries in the background; recovery merges those values into Secret Service. Once the lookup succeeds, desktop settings and the active session reload. If `secret-tool` or Secret Service is absent, the owner-only file fallback remains available.

If a macOS key no longer authenticates the file, startup preserves it as a unique owner-only `secrets.properties.*.bak` and continues without those credentials. Sign in again to create a new file. Keep the backup if the original Keychain might be restored; only the original key can decrypt it. A locked or unavailable Keychain must not trigger this recovery. Log paths and exception types, never credential values.

Write settings snapshots and blobs through bounded file streams into owner-only temporary files, then replace atomically. A whole-payload NIO write can retain a payload-sized native buffer. Preserve pending writes on failure and include them in explicit and shutdown flushes.

## Logs and profiling

Sanitized WARNING and ERROR records always go to `$XDG_STATE_HOME/metrolist/logs/app.log`, or `~/.local/state/metrolist/logs/app.log` without XDG. On Windows the default is `%USERPROFILE%\.local\state\metrolist\logs\app.log`. The logging preference enables lower-severity records. Rotation retains five archives in addition to the current file, each limited to 10 MiB.

Signed URLs, authorization and cookie headers, URL credentials and IP addresses must be sanitized before writing. Native termination may lose buffered records. Stream recovery reports to Sentry only after retries are exhausted; intermediate failures belong in the local playback log.

`scripts/metromem --help` describes AppImage, PID and Gradle profiling modes. Logs go under `$XDG_STATE_HOME/metrolist/memory-logs`. Keep dumps and traces local because they may contain private data.
