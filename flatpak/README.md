# Flatpak packaging

This directory contains everything needed to build and publish Metrolist as a Flatpak, either locally or from CI.

## Layout

The file com.metrolist.desktop.yaml is the Flatpak manifest, which builds the desktop app from source via Gradle. The file com.metrolist.desktop.desktop is the desktop entry installed to /app/share/applications. The file com.metrolist.desktop.metainfo.xml holds the AppStream metadata, whose version and date are filled in at build time. The files com.metrolist.desktop.png and com.metrolist.desktop.svg provide the 512x512 and scalable icons. The application ID is com.metrolist.desktop, matching the desktop app's bundle ID.

## How the build works

The manifest builds from source. A Temurin JDK 21 toolchain is extracted to /app/jdk and removed from the final runtime, since jpackage already bundles its own JRE. The repository is then cloned with submodules and packaged with the Gradle task :desktopApp:createReleaseDistributable, which produces a self-contained application image under desktopApp/build/compose/binaries/main-release/app/Metrolist.

That image is copied into /app, and a launcher wrapper at /app/bin/com.metrolist.desktop sets the Skiko, WebKit and GDK environment variables that must be present before the JVM starts. Finally the desktop entry, AppStream metadata and icons are installed.

The runtime is org.gnome.Platform version 48, which already provides WebKit2GTK for the login WebView and the core GStreamer plugins. The org.freedesktop.Platform.GStreamer extensions add the remaining proprietary codecs used by some YouTube Music streams.

The appVersion from gradle.properties is injected into the AppStream release element automatically during the build, so the metainfo never goes stale.

## Local build

Install the Flatpak tools, then install org.gnome.Platform version 48 and org.gnome.Sdk version 48 from Flathub. Build and install with flatpak-builder using the force-clean flag and the manifest in this directory, then run com.metrolist.desktop. To produce a standalone bundle instead of installing, build into a local repo and then run flatpak build-bundle to create com.metrolist.desktop.flatpak. Network access is required during the build so Gradle can fetch the wrapper, plugins and dependencies.

## Continuous integration

The workflow .github/workflows/build-flatpak.yml builds the bundle on every push or pull request that touches the relevant paths, uploads it as a workflow artifact, and attaches it to a GitHub release when a release is published. It runs in the ghcr.io/flathub-infra/flatpak-github-actions container tagged gnome-48, which already ships the GNOME 48 SDK and runtime.

## Submitting to Flathub

To publish on Flathub, mirror this flatpak directory into a flathub/com.metrolist.desktop repository keeping the manifest, desktop entry, metainfo and icons, then open a pull request against Flathub. The manifest already builds from source and uses only Flathub-hosted runtime extensions, so it matches the submission requirements.
