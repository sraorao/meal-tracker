# Meal Tracker

A personal, local-first Android app for estimating meal calories from photos (including kitchen-scale readings), logging activities and weight by text or voice, and tracking progress towards a target weight.

- Meal photos are analysed by the **Claude** or **ChatGPT** app already installed on the phone, using a share-and-paste-back round trip. The app itself has no internet permission.
- All data stays on the phone. Backup and restore use a single folder you can copy to a new phone.

See [docs/PLAN.md](docs/PLAN.md) for the full design and roadmap. Progress is tracked with [Beads](https://github.com/steveyegge/beads): run `bd ready` to see what to work on next.

Status: skeleton app builds; features not yet implemented.

## Building

```bash
scripts/setup_android_sdk.sh                        # once: Android SDK into ~/Android/Sdk
mamba create -n meal-tracker -c conda-forge openjdk=21   # once: JDK 21
scripts/build_install.sh                            # test, build, install on USB-connected phone
```

To build by hand: `source scripts/env.sh && ./gradlew test assembleDebug`. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Picking up work in a new session

```bash
bd ready                         # unblocked tasks
bd show <id>                     # details and acceptance criteria
bd update <id> --status in_progress
bd close <id>                    # when done; note it in CHANGELOG.md
```
