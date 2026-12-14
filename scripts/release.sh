#!/usr/bin/env bash
# Build a signed release APK and publish it as a GitHub Release.
#
# Usage: scripts/release.sh            (version taken from versionName in app/build.gradle.kts)
#
# Before running: bump versionCode and versionName in app/build.gradle.kts, add a
# CHANGELOG.md section for the version, and commit. The script refuses to run with
# uncommitted changes, an existing tag, or an APK that requests INTERNET permission.
set -euo pipefail
cd "$(dirname "$0")/.."
source scripts/env.sh

VERSION=$(sed -n 's/^ *versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
TAG="v$VERSION"
SIGNING="${MEAL_TRACKER_SIGNING:-$HOME/.android/meal-tracker-signing.properties}"
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)

[[ -n "$VERSION" ]] || { echo "Could not read versionName" >&2; exit 1; }
[[ -f "$SIGNING" ]] || { echo "Signing properties not found: $SIGNING" >&2; exit 1; }
[[ -z "$(git status --porcelain -- . ':!.beads')" ]] || { echo "Commit your changes first" >&2; exit 1; }
git rev-parse -q --verify "refs/tags/$TAG" >/dev/null && { echo "Tag $TAG already exists; bump versionName" >&2; exit 1; }

./gradlew clean test assembleRelease -PmealTrackerSigning="$SIGNING"
SRC=app/build/outputs/apk/release/app-release.apk
OUT=app/build/outputs/apk/release/MealTracker-$TAG.apk
cp "$SRC" "$OUT"

"$BT/apksigner" verify "$OUT" || { echo "APK is not signed" >&2; exit 1; }
if "$BT/aapt2" dump permissions "$OUT" | grep -q 'android.permission.INTERNET'; then
  echo "Privacy check failed: APK requests INTERNET permission" >&2; exit 1
fi
echo "Privacy check passed: no INTERNET permission."

# Release notes: this version's CHANGELOG section, if present.
NOTES=$(awk -v v="$VERSION" '$0 ~ "^## \\[" v "\\]" {f=1; next} f && /^## \[/ {exit} f' CHANGELOG.md)
[[ -n "$NOTES" ]] || NOTES="Meal Tracker $TAG"
NOTES+=$'\n\n**Install:** open this page on your phone, download the APK below, and allow your browser to install unknown apps when asked.'

git tag -a "$TAG" -m "Meal Tracker $TAG"
git push origin HEAD "$TAG"
gh release create "$TAG" "$OUT" --title "Meal Tracker $TAG" --notes "$NOTES"
echo "Published $TAG"
