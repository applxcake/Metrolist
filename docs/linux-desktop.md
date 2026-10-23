# Linux desktop

## ARM64

Linux ARM64 builds use an ARM64 Temurin JDK 25 and produce `metrolist-desktop-linux-arm64-<version>.AppImage`. Build on the target architecture; changing an artifact filename does not cross-compile the application.

The pinned Compose WebView release does not bundle Linux ARM64 natives. Gradle builds its matching beta-02 Rust source with the upstream lockfile and packages the result at JNA's `linux-aarch64` resource path. The source archive is SHA-256 verified; Compose and the generated Kotlin bindings remain unchanged.

For native development on Ubuntu 24.04, install the WebView build prerequisites:

```sh
sudo apt-get install build-essential pkg-config libgtk-3-dev libwebkit2gtk-4.1-dev libxdo-dev rustup
rustup toolchain install 1.97.1 --profile minimal --no-self-update
./gradlew :desktopApp:build :shared:desktopTest
./scripts/build_appimage.sh
```

The AppImage uses the host's GTK3/WebKitGTK 4.1 and GStreamer runtime, as on Linux x64. Other distributions need the equivalent development packages when building and runtime packages when running.

Embedded sign-in probes WebKitGTK and JavaScriptCore by loading them before creating a WebView. A missing transitive system library is treated as an unavailable runtime, even if the WebKitGTK files exist, and displays the existing installation guidance instead of failing during WebView initialization. Successful probe handles remain strongly referenced for the process lifetime: unloading WebKitGTK or JavaScriptCore after their native constructors run can leave background threads executing unmapped code.

## WebKitGTK buffer transport

All Linux desktop launches default to WebKitGTK shared-memory buffer transport (`WEBKIT_DMABUF_RENDERER_FORCE_SHM=1`) to avoid GPU-buffer allocation failures in embedded sign-in. Explicit environment values are preserved; set `WEBKIT_DMABUF_RENDERER_FORCE_SHM=0` to restore WebKitGTK's default transport selection. This does not disable compositing or the application's GPU renderer, but may add buffer-copy overhead. macOS and Windows renderer defaults are unchanged.

## CI coverage

CI validates native WebView loading and UniFFI signature checksums without opening a window, runs the desktop backend tests, builds the AppImage, and verifies the ARM64 launcher/JVM plus packaged JAR integrity. Interactive login, audio output, tray integration, and video still need device testing on the target desktop environment.

## Window dragging

In Wayland sessions using AWT's XWayland toolkit, custom title-bar drags send [`_NET_WM_MOVERESIZE`](https://specifications.freedesktop.org/wm-spec/latest/ar01s04.html) through AWT's X11 connection after the drag threshold. The window manager owns snapping, restoring maximized windows and moving between monitors; pointer coordinates come from X11 rather than scaled Compose coordinates. The Gradle runner and native packages open `sun.awt` and `sun.awt.X11` for the AWT connection and lock access. Other toolkits retain the manual drag path.

## Bounded startup discovery

The Gradle runner and packaged wrapper query only missing cursor environment values. Each `gsettings` or `hyprctl` process has a two-second deadline (the shell wrapper permits one more second before a forced kill). Without `timeout`, the wrapper skips external discovery. Both launch paths mark completed discovery with `METROLIST_CURSOR_CONFIGURED=1`; the JVM does not repeat those queries, including failed ones. KDE cursor configuration is read once when values are still missing. Scale discovery remains before AWT initialization, with bounded process waits and output-reader joins.

Native distributions use a per-user [CDS cache](development.md#desktop-class-data-sharing), including AppImages; no cache is written inside the read-only app mount.
