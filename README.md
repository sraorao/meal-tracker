# Meal Tracker

A personal, local-first Android app for estimating meal calories from photos (including kitchen-scale readings), logging activities and weight by text or voice, and tracking progress towards a target weight.

- Meal photos are analysed by the **Claude** or **ChatGPT** app already installed on the phone, using a share-and-paste-back round trip. The app itself has no internet permission.
- Workouts, steps and resting heart rate recorded on a fitness band can be read from Android's Health Connect (read-only), e.g. via Gadgetbridge.
- All data stays on the phone. Backup and restore use a single folder you can copy to a new phone.

![The six Today cards and how a meal is logged](docs/images/overview.png)

**How to use it:** [docs/user-guide.md](docs/user-guide.md).

See [docs/PLAN.md](docs/PLAN.md) for the full design and roadmap. Progress is tracked with [Beads](https://github.com/steveyegge/beads): run `bd ready` to see what to work on next.

Status: alpha (0.2.x, from 15 December 2026). The app has first-run setup, the calorie target and its breakdown, meal logging via Claude or ChatGPT (photo and/or spoken or typed description) or by hand, weight, waist and resting heart rate logging, notes of how you feel, activity logging (by text or speech, plus default activities), single-folder backup and restore, automatic backup, and history with weight, calorie, waist and heart rate charts.

## Installing on your phone

1. On the phone, sign in to GitHub in the browser and open the repository's **Releases** page.
2. Download `MealTracker-vX.Y.Z.apk` from the latest release.
3. Open the downloaded file. The first time, Android asks you to allow your browser to *install unknown apps*: allow it, then go back and tap **Install**.
4. To update, install a newer release over the old one. Your data is kept.

## Moving to a new phone

1. On the old phone: Settings → **Backup**. If automatic backup is on, `MealTracker-backup-latest` in its folder is already up to date; otherwise use **Save a copy to…** and choose a folder (inside Downloads, for example), which creates `MealTracker-backup-YYYY-MM-DD`. Either has `manifest.json`, `data.json`, `settings.json` and `photos/`.
2. Copy that folder to the new phone (USB cable to a computer, SD card or USB stick).
3. On the new phone, install Meal Tracker. On the first screen, tap **Moving from another phone? Restore a backup** and choose the copied folder (or the folder containing it).

Restoring replaces everything in Meal Tracker on that phone. If you put the backup in a cloud folder such as Google Drive, it is uploaded there.

## Building

```bash
scripts/setup_android_sdk.sh                        # once: Android SDK into ~/Android/Sdk
mamba create -n meal-tracker -c conda-forge openjdk=21   # once: JDK 21
scripts/build_install.sh                            # test, build, install on USB-connected phone
```

### Publishing a release

1. Bump `versionCode` (by 1) and `versionName` in `app/build.gradle.kts`. During development only the last number changed (0.1.1, 0.1.2, …); 0.2.0 was the first alpha, and alpha updates change only the last number (0.2.1, 0.2.2, …).
2. Move the `[Unreleased]` notes in `CHANGELOG.md` into a `## [X.Y.Z] - date` section, and commit.
3. Run `scripts/release.sh`. It builds, signs and checks the APK, tags `vX.Y.Z`, pushes, and creates the GitHub Release.

The signing key is `~/.android/meal-tracker-release.jks`, and its passwords are in `~/.android/meal-tracker-signing.properties`. Neither is in the repository. **Back both up somewhere safe**: without them, a new version can't be installed over the old one, and you would have to uninstall (losing data unless you have a backup folder).

To see screens without a phone, render the `@Preview` functions to PNG: `source scripts/env.sh && android --no-metrics preview list "?:app"`, then `android --no-metrics preview render "?:app" --fqn=<name> --output=<dir>`.

To build by hand: `source scripts/env.sh && ./gradlew test assembleDebug`. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Picking up work in a new session

```bash
bd ready                         # unblocked tasks
bd show <id>                     # details and acceptance criteria
bd update <id> --status in_progress
bd close <id>                    # when done; note it in CHANGELOG.md
```
