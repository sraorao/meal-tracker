#!/usr/bin/env bash
# Build the debug APK, run unit tests, and install on a USB-connected phone (if any).
# Usage: scripts/build_install.sh [--no-install]
set -euo pipefail
cd "$(dirname "$0")/.."
source scripts/env.sh

[[ -f local.properties ]] || echo "sdk.dir=$ANDROID_HOME" > local.properties

./gradlew test assembleDebug
APK=app/build/outputs/apk/debug/app-debug.apk
echo "Built $APK"

[[ "${1:-}" == "--no-install" ]] && exit 0
if adb get-state >/dev/null 2>&1; then
  adb install -r "$APK"
  adb shell monkey -p app.mealtracker -c android.intent.category.LAUNCHER 1 >/dev/null
  echo "Installed and launched on $(adb shell getprop ro.product.model | tr -d '\r')"
else
  echo "No phone connected (enable USB debugging and run 'adb devices'). Skipping install."
fi
