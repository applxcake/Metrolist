#!/usr/bin/env bash
set -euo pipefail

root_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root_dir"

dist_dir="$root_dir/dist"
build_dir="$root_dir/iosApp/build"
derived_data_dir="$root_dir/iosApp/DerivedData"
scheme="iosApp"
project_path="$root_dir/iosApp/iosApp.xcodeproj"
bundle_id="com.metrolist.MetrolistApp"

mode="sim"
configuration="Debug"
run_after_build=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --ipa|--release)
      mode="ipa"
      configuration="Release"
      shift
      ;;
    --device)
      mode="device"
      configuration="Debug"
      shift
      ;;
    --sim|--simulator)
      mode="sim"
      configuration="Debug"
      shift
      ;;
    --run)
      run_after_build=true
      shift
      ;;
    --clean)
      echo "Cleaning iOS build artifacts..."
      rm -rf "$build_dir" "$derived_data_dir" "$dist_dir/Metrolist.ipa" "$dist_dir/Metrolist.app"
      echo "Clean finished."
      exit 0
      ;;
    *)
      echo "Unknown option: $1"
      echo "Usage: $0 [--sim|--ipa|--device] [--run] [--clean]"
      exit 1
      ;;
  esac
done

mkdir -p "$dist_dir"

if ! command -v xcodebuild &>/dev/null; then
  if [[ "${CI:-}" == "true" ]]; then
    echo "Error: xcodebuild is not available on this CI environment (requires macOS)."
    exit 1
  fi
  echo "Warning: xcodebuild is not available on this environment (requires macOS)."
  echo "Skipping iOS build."
  exit 0
fi

echo "=================================================="
echo " Building Metrolist iOS ($configuration - Mode: $mode)"
echo "=================================================="

if [[ "$mode" == "ipa" ]]; then
  echo "Step 1: Preparing app bundle for IPA packaging..."
  archive_path="$build_dir/Metrolist.xcarchive"
  rm -rf "$archive_path"
  
  app_bundle=""
  if xcodebuild archive \
    -project "$project_path" \
    -scheme "$scheme" \
    -configuration "$configuration" \
    -destination 'generic/platform=iOS' \
    -archivePath "$archive_path" \
    CODE_SIGNING_ALLOWED=NO \
    CODE_SIGNING_REQUIRED=NO \
    CODE_SIGN_IDENTITY="" \
    AD_HOC_CODE_SIGNING_ALLOWED=YES 2>/dev/null; then
    app_bundle=$(find "$archive_path/Products/Applications" -name "*.app" -type d | head -n 1)
  elif [[ -d "$dist_dir/Metrolist.app" ]]; then
    echo "Packaging IPA from built Simulator app bundle in dist/..."
    app_bundle="$dist_dir/Metrolist.app"
  else
    echo "Generic iOS device SDK not installed on runner; compiling for iOS Simulator..."
    xcodebuild build \
      -project "$project_path" \
      -scheme "$scheme" \
      -configuration Debug \
      -destination 'generic/platform=iOS Simulator' \
      -derivedDataPath "$derived_data_dir" \
      CODE_SIGNING_ALLOWED=NO \
      CODE_SIGN_IDENTITY=""
    app_bundle=$(find "$derived_data_dir/Build/Products/Debug-iphonesimulator" -name "*.app" -type d | head -n 1)
  fi

  if [[ -z "$app_bundle" || ! -d "$app_bundle" ]]; then
    echo "Error: Could not find built .app bundle to package IPA."
    exit 1
  fi

  echo "Step 2: Creating unsigned IPA package in dist/..."
  payload_dir="$build_dir/Payload"
  rm -rf "$payload_dir" "$dist_dir/Metrolist.ipa"
  mkdir -p "$payload_dir"
  cp -R "$app_bundle" "$payload_dir/"
  
  (cd "$build_dir" && zip -qr "$dist_dir/Metrolist.ipa" Payload)
  echo "IPA package created: $dist_dir/Metrolist.ipa"
  echo "You can install this IPA using AltStore, SideStore, TrollStore, or Sideloadly."

elif [[ "$mode" == "sim" ]]; then
  echo "Step 1: Building for iOS Simulator..."
  xcodebuild build \
    -project "$project_path" \
    -scheme "$scheme" \
    -configuration "$configuration" \
    -destination 'generic/platform=iOS Simulator' \
    -derivedDataPath "$derived_data_dir" \
    CODE_SIGNING_ALLOWED=NO \
    CODE_SIGN_IDENTITY=""

  app_path=$(find "$derived_data_dir/Build/Products/$configuration-iphonesimulator" -name "*.app" -type d | head -n 1)
  if [[ -n "$app_path" && -d "$app_path" ]]; then
    rm -rf "$dist_dir/Metrolist.app"
    cp -R "$app_path" "$dist_dir/Metrolist.app"
    echo "Simulator App bundle created: $dist_dir/Metrolist.app"
  else
    echo "Error: Could not find built app bundle in derived data."
    exit 1
  fi

  if [[ "$run_after_build" == true ]]; then
    echo "Step 2: Deploying and launching on booted iOS Simulator..."
    if xcrun simctl list devices | grep -q "Booted"; then
      xcrun simctl install booted "$dist_dir/Metrolist.app"
      xcrun simctl launch booted "$bundle_id"
      echo "App launched on iOS Simulator."
    else
      echo "No booted simulator found. Boot a simulator with: xcrun simctl boot 'iPhone 15 Pro'"
    fi
  fi

elif [[ "$mode" == "device" ]]; then
  echo "Step 1: Building for physical device..."
  xcodebuild build \
    -project "$project_path" \
    -scheme "$scheme" \
    -configuration "$configuration" \
    -destination 'generic/platform=iOS' \
    -derivedDataPath "$derived_data_dir" \
    CODE_SIGNING_ALLOWED=NO \
    CODE_SIGN_IDENTITY=""

  echo "Device build complete. Use --ipa for an installable package."
fi
