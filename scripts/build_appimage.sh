#!/usr/bin/env bash

set -euo pipefail

root_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
app_image="$root_dir/dist/Metrolist.AppImage"
app_dir="$root_dir/desktopApp/build/compose/binaries/main/app/Metrolist"
tools_dir="$root_dir/tools"
appimagetool="$tools_dir/appimagetool.AppImage"

mkdir -p "$app_dir"

# Download appimagetool if missing
if [[ ! -f "$appimagetool" ]]; then
    echo "Downloading appimagetool..."
    mkdir -p "$tools_dir"
    wget -q --show-progress "https://github.com/AppImage/AppImageKit/releases/download/continuous/appimagetool-x86_64.AppImage" -O "$appimagetool"
    chmod +x "$appimagetool"
    echo "appimagetool downloaded successfully"
fi

cat >"$app_dir/AppRun" <<'EOF'
#!/bin/sh
exec "$APPDIR/bin/Metrolist" "$@"
EOF
chmod +x "$app_dir/AppRun"

./gradlew :desktopApp:createAppImageLocal --no-daemon "$@"

if [[ -f "$app_image" ]]; then
  chmod +x "$app_image"
fi
