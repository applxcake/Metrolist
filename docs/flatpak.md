# Flatpak

Packaging files live in `flatpak/`. The app ID is `com.metrolist.desktop`, which matches the desktop bundle ID. Flatpak builds are local-only and are not run in GitHub Actions.

| File | Purpose |
| --- | --- |
| `com.metrolist.desktop.yaml` | Manifest that builds the current working tree with Gradle |
| `com.metrolist.desktop.desktop` | Desktop entry installed to `/app/share/applications` |
| `com.metrolist.desktop.metainfo.xml` | AppStream metadata; `@VERSION@` and `@DATE@` are substituted at build time |
| `com.metrolist.desktop.png` / `.svg` | 512x512 and scalable icons |

## How the build works

- The runtime is `org.gnome.Platform` 50, which provides WebKit2GTK for the login WebView and GStreamer.
- A pinned, SHA-256 checked Temurin 25 (x86_64 or aarch64) is unpacked to `/app/jdk` for the build. It is removed from the final app, because jpackage bundles its own runtime.
- The source is the local checkout (`path: ..`), so whatever is in your working tree is what gets built. Submodules must already be initialized.
- `./gradlew clean :desktopApp:verifyReleaseDistributableJars --no-build-cache --no-configuration-cache` builds and verifies the image under `desktopApp/build/compose/binaries/main-release/app/Metrolist`, which is then copied into `/app`.
- The launcher `/app/bin/com.metrolist.desktop` finds an X11 `DISPLAY` if none is set and defaults Skiko to OpenGL on Wayland. It also sets `GDK_BACKEND=wayland`, `MALLOC_ARENA_MAX=4` and `LC_NUMERIC=C`. Unlike the other Linux packages (see [linux-desktop.md](linux-desktop.md)), it **forces** `WEBKIT_DISABLE_DMABUF_RENDERER=1` and `WEBKIT_DISABLE_COMPOSITING_MODE=1` for the sandboxed WebView.
- The packaged launcher places its optional CDS archive under the sandbox-provided `$XDG_CACHE_HOME/metrolist`, outside read-only `/app`; see [desktop class-data sharing](development.md#desktop-class-data-sharing).
- `appVersion` from `gradle.properties` is written into the AppStream release, so the metainfo never goes stale.

The build uses `--share=network` so Gradle can download the wrapper, plugins and dependencies.

## Local build

```bash
make flatpak-deps           # org.gnome.Platform//50 and org.gnome.Sdk//50 from Flathub
make flatpak-install        # build and install for the current user
make flatpak-run-installed
make flatpak-bundle         # standalone com.metrolist.desktop.flatpak instead of installing
```

`make flatpak-run` runs from the build directory without installing. When bumping the GNOME runtime, update both the manifest and `FLATPAK_RUNTIME_VERSION` in the `Makefile`.

## Flathub

This manifest cannot be submitted to Flathub as-is. Flathub builds run without network access, so the Gradle dependencies would have to be vendored as manifest sources first. The local `dir` source would also have to be replaced by a pinned git or archive source.
