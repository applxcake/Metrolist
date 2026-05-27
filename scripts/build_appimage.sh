#!/usr/bin/env bash

set -euo pipefail

root_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
app_image="$root_dir/dist/Metrolist.AppImage"
app_dir="$root_dir/composeApp/build/compose/binaries/main/app/Metrolist"

cat >"$app_dir/AppRun" <<'EOF'
#!/bin/sh
exec "$APPDIR/bin/Metrolist" "$@"
EOF
chmod +x "$app_dir/AppRun"

./gradlew :composeApp:createAppImageLocal --no-daemon "$@"

if [[ -f "$app_image" ]]; then
  chmod +x "$app_image"
fi