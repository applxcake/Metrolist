# Arch package handoff

[PR #388 by kairosci](https://github.com/MetrolistGroup/Metrolist-KMP/pull/388) owns the `metrolist-git` recipe, its desktop file and Arch build verification. This directory does not duplicate or modify that recipe.

The distribution generator emits `aur/release.json` with the stable version, public release URLs and verified Linux AppImage SHA-256 hashes. A future binary recipe can consume that metadata after its maintainer agrees on the package name and ownership. The source recipe's `pkgver()` follows Git history, so stable asset updates must not replace it.

Do not publish to AUR until the source repository is public and the recipe author has agreed to the handoff. Generate `.SRCINFO` with `makepkg --printsrcinfo` in the accepted recipe checkout before publishing. This lane does not push to AUR.
