# Changelog

All notable changes to this project are documented here.

## [Unreleased]

## [0.1.0] - 2026-12-14

First installable release: a placeholder screen only. It confirms that downloading and installing from GitHub works on the phone.

### Added
- 2026-12-14: Private GitHub repository and `scripts/release.sh`, which builds a signed release APK, checks that it has no INTERNET permission, tags the version and uploads the APK to a GitHub Release. The signing key is kept in `~/.android`, outside the repository.
- 2026-12-14: Compose skeleton app (`app.mealtracker`): Gradle 9.9.4 wrapper, AGP 9.5.3, Kotlin 2.4.21, Compose BOM 2026.12.00, minSdk 26, targetSdk 35, compileSdk 37.1. Manifest has no INTERNET permission and opts out of cloud backup and device transfer.
- 2026-12-14: `scripts/env.sh` (JDK from the `meal-tracker` conda env plus Android SDK paths) and `scripts/build_install.sh` (test, build, install and launch over adb).
- 2026-12-14: `scripts/setup_android_sdk.sh` installs the Android SDK (cmdline-tools, platform-tools, android-37.1, build-tools 37.0.0) into `~/Android/Sdk`.
- 2026-12-14: Project plan (`docs/PLAN.md`), README, `.gitignore`, and Beads issue tracking with epics E0–E9.

### Fixed
- 2026-12-14: `setup_android_sdk.sh` now installs packages with `android --no-metrics`. The first version passed `--no-metrics` to `sdkmanager`, which rejects it, so its metrics were not actually disabled.
