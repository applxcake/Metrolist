# Distribution packaging

The stable release workflow generates package-manager recipes after it publishes the release. It downloads the published files again and verifies their SHA-256 hashes against `SHA256SUMS`. Retries therefore use the bytes already published, even if the retried build produced different bytes.

The generator rejects draft releases, prereleases, missing files, empty files, duplicate checksum entries and checksum mismatches. It writes a new output directory only after validating the inputs. It never overwrites an existing output directory.

## Release assets

These names come from [release.yml](../.github/workflows/release.yml) and its reusable desktop jobs. Every URL uses `https://github.com/MetrolistGroup/Metrolist-KMP/releases/download/vVERSION/`.

| Recipe | Release asset |
| --- | --- |
| WinGet, x64 | `metrolist-installer-windows-x64-VERSION.exe` |
| Homebrew, Apple Silicon | `metrolist-desktop-macos-arm64-VERSION.dmg` |
| Homebrew, Intel | `metrolist-desktop-macos-x64-VERSION.dmg` |
| Nix and offline Flatpak, x86_64 | `metrolist-desktop-linux-x64-VERSION.AppImage` |
| Nix and offline Flatpak, aarch64 | `metrolist-desktop-linux-arm64-VERSION.AppImage` |

The repository has no published stable assets yet. The checked-in `.in` files are templates, not installable manifests. Do not replace their tokens with guessed versions or hashes. Generate concrete recipes from the first published stable release.

## Generate recipes

Run from the repository root with an authenticated GitHub CLI. Set `tag` to an existing stable release tag.

```bash
mkdir -p build
gh release view "$tag" --repo MetrolistGroup/Metrolist-KMP \
  --json tagName,isDraft,isPrerelease,url,publishedAt,body,assets > build/release.json
gh release download "$tag" --repo MetrolistGroup/Metrolist-KMP \
  --dir build/distribution-assets --pattern SHA256SUMS \
  --pattern 'metrolist-installer-windows-*.exe' \
  --pattern 'metrolist-desktop-linux-*.AppImage' \
  --pattern 'metrolist-desktop-macos-*.dmg'
python3 scripts/generate_distribution.py \
  --assets build/distribution-assets --release build/release.json \
  --output build/distribution
```

The release workflow retains the generated `distribution-recipes` artifact for 30 days. Release cleanup deletes only the intermediate `release-*` artifacts.

### WinGet

[`packaging/winget/`](../packaging/winget/) contains a version manifest, a default-locale manifest and an installer manifest. Generated files use WinGet's `manifests/m/MetrolistGroup/Metrolist/VERSION/` layout.

The installer is the release-bound MetrolistManager executable, not the portable ZIP. Its pinned source supports `--silent --launch=false` and registers the per-user `Metrolist` uninstall key with display name `Metrolist Desktop`. The manifest uses those values for unattended installation and installed-package matching. It does not request elevation or purge user data.

On Windows, run `winget validate --manifest PATH` against the generated version directory. Test a clean install, upgrade and uninstall before submitting to the community repository. See [Microsoft's manifest reference](https://learn.microsoft.com/windows/package-manager/package/manifest).

### Homebrew

[`packaging/homebrew/metrolist.rb.in`](../packaging/homebrew/metrolist.rb.in) selects the DMG and checksum by CPU architecture and installs `Metrolist.app`. Generated output belongs at `Casks/metrolist.rb` in a maintainer-owned tap. The cask preserves Gatekeeper and does not delete application data on uninstall.

On macOS, run `brew style --cask PATH` and `brew audit --cask --online TOKEN` in the configured tap, then test installation on both architectures. The DMGs are unsigned. Follow the [first-launch instructions](desktop.md#macos-first-launch) when macOS blocks launch. See the [Cask cookbook](https://docs.brew.sh/Cask-Cookbook).

### Arch Linux

[kairosci's PR #388](https://github.com/MetrolistGroup/Metrolist-KMP/pull/388) owns the `metrolist-git` source recipe and Arch verification workflow. This change does not add a second recipe. The generator provides `aur/release.json` with Linux asset URLs and hashes for an agreed future binary-package handoff. It does not update `pkgver()` in the Git recipe or publish to AUR. See [the handoff notes](../packaging/aur/README.md).

### Nix

[`flake.nix`](../flake.nix) builds Linux x86_64 and aarch64 packages from the matching AppImage through `appimageTools`. It pins nixpkgs to a commit and supplies GTK, WebKitGTK, Secret Service tools, D-Bus tools and ALSA plugins inside the runtime environment. Desktop integration comes from the AppImage.

The generator writes a complete flake tree under `build/distribution/nix/`, including `packaging/release.json` with fixed-output hashes. Use `nix build path:./build/distribution/nix` and `nix run path:./build/distribution/nix`. To use the root flake, copy the generated `release.json` to `packaging/release.json`. Before that file exists, evaluation reports the required generation command instead of using a fake hash or an unpinned latest release.

Test login, Secret Service storage, audio and desktop integration on NixOS for each architecture before publication. See [Nixpkgs AppImage packaging](https://nixos.org/manual/nixpkgs/stable/#sec-pkgs-appimageTools).

## Flatpak and Flathub

The existing [local source manifest](../flatpak/com.metrolist.desktop.yaml) still builds the checkout with Gradle and network access. It is for local development. The new [release manifest template](../packaging/flatpak/com.metrolist.desktop.json.in) fetches checksum-pinned AppImages through Flatpak sources, extracts the matching architecture and installs the existing launcher, desktop entry and icons. Its build commands require no network and do not run Gradle.

Generate the recipes first, then validate and build the release manifest:

```bash
flatpak-builder --show-manifest build/distribution/flatpak/com.metrolist.desktop.json
flatpak-builder-lint manifest build/distribution/flatpak/com.metrolist.desktop.json
appstreamcli validate --no-net build/distribution/flatpak/com.metrolist.desktop.metainfo.xml
desktop-file-validate build/distribution/flatpak/com.metrolist.desktop.desktop
flatpak-builder --user --install-deps-from=flathub --force-clean \
  build/flatpak-release build/distribution/flatpak/com.metrolist.desktop.json
```

The manifest uses GNOME 50. X11 and shared IPC support the AWT window and embedded WebKitGTK login, including through XWayland. DRI permits GPU rendering; PulseAudio permits playback; network access supports streaming and device discovery. Secret Service has one named D-Bus permission. MPRIS ownership is limited to the name used by `SystemMediaManager`. Downloads and Music retain directory access because the current file flows do not use portals. Neither manifest grants access to the whole home directory or session bus.

Generated metainfo uses the release publication date and the actual release notes. Put real desktop screenshots in [`packaging/flatpak/screenshots.json`](../packaging/flatpak/screenshots.json) as objects with `url` and `caption` fields. URLs must use HTTPS and remain publicly accessible. The first image becomes the default screenshot. An empty list means screenshots are unavailable; the generator does not substitute mobile screenshots or invented images.

The release recipe is not ready for Flathub submission. [Flathub requires source-available applications to build from source](https://docs.flathub.org/docs/for-app-authors/requirements#building-from-source), unless reviewers grant an exception. Before submission, complete these items:

- Publish a stable release and make all source and asset URLs publicly accessible.
- Supply desktop screenshots and validate their URLs with AppStream network checks.
- Replace the binary module with a pinned source build and a complete offline Gradle, Maven and Cargo source set, or obtain an explicit binary-build exception from Flathub. The local source manifest does not satisfy this requirement.
- Run `flatpak-builder-lint` on the manifest and finished repository, then test login, Secret Service, audio, local files, downloads, MPRIS and GPU rendering inside the sandbox on both architectures.
- Confirm ownership of the `com.metrolist.desktop` ID with Flathub reviewers. Do not change the installed app ID without a data-migration plan.

## Optional external proposals

Generation and artifact upload require no additional secret. External proposals run only when both the `PACKAGING_PR_TOKEN` secret and the corresponding repository variable exist. Missing configuration skips the steps.

| Configuration | Purpose |
| --- | --- |
| `PACKAGING_PR_TOKEN` secret | Fine-grained token with Contents and Pull requests write access to the configured destination repositories |
| `WINGET_REPOSITORY` variable | Maintainer-owned WinGet staging repository or fork, as `owner/repo` |
| `HOMEBREW_REPOSITORY` variable | Homebrew tap, as `owner/repo` |
| `NIX_REPOSITORY` variable | Repository for the generated flake, as `owner/repo` |
| `FLATPAK_REPOSITORY` variable | Flatpak packaging repository, as `owner/repo` |
| `FLATPAK_BINARY_EXCEPTION` variable | Set to `true` only after Flathub explicitly approves the binary-build exception |

The token must also be able to read the source repository's visibility. The proposal script refuses external writes while that repository is private. Flatpak additionally requires the exception flag and screenshots. AUR publishing remains with the author of PR #388; there is no AUR token or SSH-key consumer in this workflow.

The proposal script uses a shallow, sparse checkout of the generated recipe paths. It creates or updates `build/metrolist-VERSION` in the configured repository and opens a draft PR against its default branch. It never force-pushes or merges. A WinGet staging PR still needs a maintainer to submit it upstream. No direct push to a package repository's default branch occurs.

## Local checks

```bash
python3 scripts/test_distribution.py
python3 scripts/test_build_appimage.py
python3 .github/tests/test_release_workflows.py
python3 .github/tests/test_repository_checks.py
bash -n scripts/build_appimage.sh
shellcheck scripts/build_appimage.sh packaging/flatpak/com.metrolist.desktop
actionlint .github/workflows/release.yml .github/workflows/verify-repository-checks.yml
```

The AppImage wrapper accepts a `GRADLE` executable override, resolves its own repository root and rejects a successful Gradle exit without a nonempty AppImage. In a lane checkout, run `GRADLE=/mnt/work/projects/Metrolist-KMP-lanes/bin/gradlew-lane bash scripts/build_appimage.sh` so builds use the shared lock.
