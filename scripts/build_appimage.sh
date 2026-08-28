#!/usr/bin/env bash

set -euo pipefail

root_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
app_image="$root_dir/dist/Metrolist.AppImage"
tools_dir="$root_dir/tools"
appimagetool="$tools_dir/appimagetool.AppImage"
appimagetool_version="1.9.1"
appimagetool_sha256="ed4ce84f0d9caff66f50bcca6ff6f35aae54ce8135408b3fa33abfc3cb384eb0"

rm -f "$app_image"

if [[ -f "$appimagetool" ]] && ! printf '%s  %s\n' "$appimagetool_sha256" "$appimagetool" | sha256sum --check --status; then
    rm -f "$appimagetool"
fi

# Download appimagetool if missing
if [[ ! -f "$appimagetool" ]]; then
    echo "Downloading appimagetool..."
    mkdir -p "$tools_dir"
    curl --fail --location --silent --show-error \
        "https://github.com/AppImage/appimagetool/releases/download/$appimagetool_version/appimagetool-x86_64.AppImage" \
        --output "$appimagetool.tmp"
    printf '%s  %s\n' "$appimagetool_sha256" "$appimagetool.tmp" | sha256sum --check --status
    mv "$appimagetool.tmp" "$appimagetool"
    chmod +x "$appimagetool"
    echo "appimagetool downloaded successfully"
fi

printf '%s  %s\n' "$appimagetool_sha256" "$appimagetool" | sha256sum --check --status

./gradlew :desktopApp:clean :desktopApp:createAppImageLocal --no-daemon --no-build-cache --no-configuration-cache "$@"

if [[ -f "$app_image" ]]; then
  chmod +x "$app_image"
fi
