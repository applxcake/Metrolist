#!/usr/bin/env bash

# Exit on error
set -e

echo "Building latest Metrolist AppImage..."
nix-shell --run "./gradlew clean :desktopApp:createAppImageLocal --no-daemon --no-configuration-cache -Dorg.gradle.java.home=\$JAVA_HOME"

echo "Syncing build to haios configuration..."
# Target paths in your NixOS config
HAIOS_DIR="/home/lampu/haios/hjem/lampu/MetrolistSrc"
mkdir -p "$HAIOS_DIR/dist"
mkdir -p "$HAIOS_DIR/desktopApp/src/jvmMain/resources"

# Copy the binary and the icon
cp dist/Metrolist.AppImage "$HAIOS_DIR/dist/"
cp desktopApp/src/jvmMain/resources/logo.png "$HAIOS_DIR/desktopApp/src/jvmMain/resources/"

echo "Applying NixOS configuration"
cd /home/lampu/haios
sudo nixos-rebuild switch --flake .#lampetia

echo "Deployment complete! Metrolist is updated in your launcher."
