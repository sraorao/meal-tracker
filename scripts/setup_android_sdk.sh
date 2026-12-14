#!/usr/bin/env bash
# Install the Android SDK command-line toolchain needed to build Meal Tracker.
# No Android Studio required. Safe to re-run: existing components are skipped.
#
# Usage: scripts/setup_android_sdk.sh
# Env overrides:
#   ANDROID_SDK_ROOT  install location        (default: ~/Android/Sdk)
#   PLATFORM          SDK platform to install (default: android-36)
#   BUILD_TOOLS       build-tools version     (default: 36.0.0)
set -euo pipefail

SDK="${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}"
PLATFORM="${PLATFORM:-android-36}"
BUILD_TOOLS="${BUILD_TOOLS:-36.0.0}"
REPO_URL="https://dl.google.com/android/repository"

command -v java >/dev/null || { echo "Java (JDK 17+) is required" >&2; exit 1; }
command -v curl >/dev/null && command -v unzip >/dev/null || { echo "curl and unzip are required" >&2; exit 1; }

mkdir -p "$SDK"
SDKMANAGER="$SDK/cmdline-tools/latest/bin/sdkmanager"

if [[ ! -x "$SDKMANAGER" ]]; then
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

echo "Accepting SDK licences..."
yes | "$SDKMANAGER" --no-metrics --sdk_root="$SDK" --licenses >/dev/null || true

echo "Installing platform-tools, platforms;$PLATFORM, build-tools;$BUILD_TOOLS..."
"$SDKMANAGER" --no-metrics --sdk_root="$SDK" --install \
  "platform-tools" "platforms;$PLATFORM" "build-tools;$BUILD_TOOLS"

echo
echo "Installed:"
"$SDKMANAGER" --no-metrics --sdk_root="$SDK" --list_installed 2>/dev/null | grep -E '^\s*(platform|build-tools|cmdline)' || true
cat <<EOF

Done. Add these lines to ~/.bashrc (or equivalent):
  export ANDROID_HOME="$SDK"
  export PATH="\$ANDROID_HOME/cmdline-tools/latest/bin:\$ANDROID_HOME/platform-tools:\$PATH"
EOF
