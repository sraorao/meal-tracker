# Changelog

All notable changes to this project are documented here.

## [Unreleased]

## [0.1.1] - 2026-12-14

First-run setup and profile screen. Development release: versions stay at 0.1.x until the app is ready for alpha testing.

### Added
- 2026-12-14: First-run setup screen, also used as the editable Profile screen. It asks for units (kg, lb or st + lb; cm or ft + in), sex, date of birth, height, current and target weight, weekly rate, minimum daily intake, and Claude or ChatGPT (showing whether each is installed). Switching units converts values already typed; comma decimals are accepted; out-of-range values are flagged. Saving records the current weight as the first weight entry and the start of the goal. (mt-lnx.3)
- 2026-12-14: Placeholder Today screen showing current, target and start weight, with a Profile button.
- 2026-12-14: Unit conversion helpers (kg/lb/stone, cm/ft-in) and display formatting, with tests; 29 unit tests in total, including a test that drives the setup screen.
- 2026-12-14: Room database (schema v1, exported to `app/schemas/`) with tables `weight_entry`, `meal`, `meal_item`, `activity_preset` and `activity_entry`, and DAOs for daily totals, charts, preset auto-logging and backup. Records store the local calendar day (`epochDay`) as well as a timestamp, so days don't shift across time zones. (mt-lnx.1)
- 2026-12-14: Settings stored as one JSON document via DataStore (`settings.json`): profile (sex, date of birth, height), goal (start and target weight, weekly rate, kcal floor), units (kg/lb/stone, cm/ft-in) and the chosen AI app. Unknown fields are ignored and missing ones take defaults, so old and new backups both load. (mt-lnx.2)
- 2026-12-14: `MealTrackerApp` and `AppContainer` (manual dependency injection), with 15 unit tests covering the DAOs, settings and start-up wiring (Robolectric).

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
