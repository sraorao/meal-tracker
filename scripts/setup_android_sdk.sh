#!/usr/bin/env bash
# Install the Android SDK command-line toolchain needed to build Meal Tracker.
# No Android Studio required. Safe to re-run: existing components are skipped.
#
# Usage: scripts/setup_android_sdk.sh
# Env overrides:
#   ANDROID_SDK_ROOT  install location        (default: ~/Android/Sdk)
#   PLATFORM          SDK platform to install (default: android-37.1, matches compileSdk)
#   BUILD_TOOLS       build-tools version     (default: 37.0.0)
#
# Packages are installed with Google's `android` CLI (the successor to sdkmanager)
# using --no-metrics, so no usage data is sent to Google.
set -euo pipefail

SDK="${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}"
PLATFORM="${PLATFORM:-android-37.1}"
BUILD_TOOLS="${BUILD_TOOLS:-37.0.0}"
REPO_URL="https://dl.google.com/android/repository"

command -v curl >/dev/null && command -v unzip >/dev/null || { echo "curl and unzip are required" >&2; exit 1; }

mkdir -p "$SDK"
ANDROID_CLI="$SDK/cmdline-tools/latest/bin/android"

if [[ ! -x "$ANDROID_CLI" ]]; then
  echo "Finding latest command-line tools..."
  ZIP=$(curl -fsSL "$REPO_URL/repository2-3.xml" \
        | grep -o 'commandlinetools-linux-[0-9]*_latest.zip' \
        | sort -t- -k3 -n | tail -1)
  [[ -n "$ZIP" ]] || { echo "Could not find command-line tools in Google's repository index" >&2; exit 1; }
  TMP=$(mktemp -d)
  trap 'rm -rf "$TMP"' EXIT
  echo "Downloading $ZIP..."
  curl -fL --progress-bar -o "$TMP/$ZIP" "$REPO_URL/$ZIP"
  unzip -q "$TMP/$ZIP" -d "$TMP"
  mkdir -p "$SDK/cmdline-tools"
  rm -rf "$SDK/cmdline-tools/latest"
  mv "$TMP/cmdline-tools" "$SDK/cmdline-tools/latest"
fi
[[ -x "$ANDROID_CLI" ]] || { echo "This cmdline-tools release has no 'android' CLI; update the script" >&2; exit 1; }

cli() { "$ANDROID_CLI" --no-metrics --sdk="$SDK" "$@" </dev/null; }

echo "Installing platform-tools, platforms/$PLATFORM, build-tools/$BUILD_TOOLS..."
cli sdk install "platform-tools" "platforms/$PLATFORM" "build-tools/$BUILD_TOOLS"

echo
echo "Installed:"
cli sdk list 2>/dev/null | grep -E '^\s*(platforms|build-tools|platform-tools|cmdline-tools)' || true
cat <<EOF

Done. To build, run:  source scripts/env.sh && ./gradlew assembleDebug
(scripts/env.sh sets ANDROID_HOME=$SDK and the JDK from the meal-tracker conda env.)
EOF
