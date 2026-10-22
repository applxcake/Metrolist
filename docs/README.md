# Metrolist developer docs

These docs cover what is not obvious from the code: repository behavior, checks, and the reasons behind decisions that look odd. Hard rules for contributors and agents are in [`AGENTS.md`](../AGENTS.md).

## Working in the repo

| Doc | Covers |
| --- | --- |
| [development.md](development.md) | First checkout, JDK 25 toolchain, desktop and Android specifics, profiling, git conventions |
| [checks.md](checks.md) | Pre-commit hook, CI workflows, build-time verification gates, CI cache policy |
| [releasing.md](releasing.md) | Tester and stable release pipelines, version rules, store metadata |
| [strings.md](strings.md) | Shared string catalog, generated Android subset, translation import and pruning |
| [test-fixtures.md](test-fixtures.md) | Provenance and regeneration of checked-in test media |

## Features and subsystems

| Doc | Covers |
| --- | --- |
| [audio-cache.md](audio-cache.md) | Direct playback capture, cache promotion, transfer cancellation and storage locking |
| [innertube.md](innertube.md) | Playback client catalog, PO tokens, live InnerTube tests |
| [device-connect.md](device-connect.md) | Controller clocks, queue revisions, compatibility and per-peer transport |
| [listen-together.md](listen-together.md) | Protocol pipeline, guest playback rules, invitation links |
| [artwork-backgrounds.md](artwork-backgrounds.md) | Cached artwork textures, shared background shader, fallbacks, and verification |
| [android-theming.md](android-theming.md) | System color roles, Samsung wallpaper palettes, and accessibility contrast |
| [direct-artwork.md](direct-artwork.md) | On-device animated artwork from Spotify, Apple Music and YouTube |
| [japanese-romanization.md](japanese-romanization.md) | Pinned Kuromoji dictionary download and verification on every platform |
| [desktop-mandarin.md](desktop-mandarin.md) | In-tree Mandarin table, its provenance and binary format |
| [desktop-logging.md](desktop-logging.md) | Desktop log location, rotation and sanitization |

## Platforms and packaging

| Doc | Covers |
| --- | --- |
| [linux-desktop.md](linux-desktop.md) | Linux ARM64 builds, WebKitGTK defaults |
| [flatpak.md](flatpak.md) | Flatpak manifest and local builds |
| [kotlin-reflect.md](kotlin-reflect.md) | Why kotlin-reflect is excluded and what would break that |
| [android-startup.md](android-startup.md) | Lazy playback binding, startup hydration gates, and bounded maintenance |
| [android-apk-size.md](android-apk-size.md) | Where APK bytes go and which levers are real |
| [hyprland-mpris.md](hyprland-mpris.md) | Hidden-workspace MPRIS latency on Hyprland (#345) |

## Project records

- [changelog.md](changelog.md): stable release notes
- [translation-attribution.md](translation-attribution.md): credits for imported translations
