# Meal Tracker

A personal, local-first Android app for estimating meal calories from photos (including kitchen-scale readings), logging activities and weight by text or voice, and tracking progress towards a target weight.

- Meal photos are analysed by the **Claude** or **ChatGPT** app already installed on the phone, using a share-and-paste-back round trip. The app itself has no internet permission.
- All data stays on the phone. Backup and restore use a single folder you can copy to a new phone.

See [docs/PLAN.md](docs/PLAN.md) for the full design and roadmap. Progress is tracked with [Beads](https://github.com/steveyegge/beads): run `bd ready` to see what to work on next.

Status: v0.1.0 is a placeholder screen; features are not yet implemented.

## Installing on your phone

1. On the phone, sign in to GitHub in the browser and open the repository's **Releases** page.
2. Download `MealTracker-vX.Y.Z.apk` from the latest release.
3. Open the downloaded file. The first time, Android asks you to allow your browser to *install unknown apps*: allow it, then go back and tap **Install**.
4. To update, install a newer release over the old one. Your data is kept.

## Building

```bash
scripts/setup_android_sdk.sh                        # once: Android SDK into ~/Android/Sdk
mamba create -n meal-tracker -c conda-forge openjdk=21   # once: JDK 21
scripts/build_install.sh                            # test, build, install on USB-connected phone
```

### Publishing a release

1. Bump `versionCode` (by 1) and `versionName` in `app/build.gradle.kts`.
2. Move the `[Unreleased]` notes in `CHANGELOG.md` into a `## [X.Y.Z] - date` section, and commit.
3. Run `scripts/release.sh`. It builds, signs and checks the APK, tags `vX.Y.Z`, pushes, and creates the GitHub Release.

The signing key is `~/.android/meal-tracker-release.jks`, and its passwords are in `~/.android/meal-tracker-signing.properties`. Neither is in the repository. **Back both up somewhere safe**: without them, a new version can't be installed over the old one, and you would have to uninstall (losing data unless you have a backup folder).

To build by hand: `source scripts/env.sh && ./gradlew test assembleDebug`. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Picking up work in a new session

```bash
bd ready                         # unblocked tasks
bd show <id>                     # details and acceptance criteria
bd update <id> --status in_progress
bd close <id>                    # when done; note it in CHANGELOG.md
```
