#!/usr/bin/env bash

set -euo pipefail

root_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
app_image="$root_dir/dist/Metrolist.AppImage"
tools_dir="$root_dir/tools"
appimagetool="$tools_dir/appimagetool.AppImage"

# Download appimagetool if missing
if [[ ! -f "$appimagetool" ]]; then
    echo "Downloading appimagetool..."
    mkdir -p "$tools_dir"
    wget -q --show-progress "https://github.com/AppImage/AppImageKit/releases/download/continuous/appimagetool-x86_64.AppImage" -O "$appimagetool"
    chmod +x "$appimagetool"
    echo "appimagetool downloaded successfully"
fi

./gradlew clean :desktopApp:createAppImageLocal --no-daemon --no-configuration-cache "$@"

if [[ -f "$app_image" ]]; then
  chmod +x "$app_image"
fi
