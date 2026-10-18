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

## WebKitGTK buffer transport

All Linux desktop launches default to WebKitGTK shared-memory buffer transport (`WEBKIT_DMABUF_RENDERER_FORCE_SHM=1`) to avoid GPU-buffer allocation failures in embedded sign-in. Explicit environment values are preserved; set `WEBKIT_DMABUF_RENDERER_FORCE_SHM=0` to restore WebKitGTK's default transport selection. This does not disable compositing or the application's GPU renderer, but may add buffer-copy overhead. macOS and Windows renderer defaults are unchanged.

## CI coverage

CI validates native WebView loading and UniFFI signature checksums without opening a window, runs the desktop backend tests, builds the AppImage, and verifies the ARM64 launcher/JVM plus packaged JAR integrity. Interactive login, audio output, tray integration, and video still need device testing on the target desktop environment.
