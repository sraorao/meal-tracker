# Meal Tracker: Android calorie app plan

## Context

You want a personal Android app that:
- estimates meal calories from photos, which sometimes include a kitchen-scale reading
- uses the Claude or ChatGPT app already on the phone, as you choose
- accepts typed or spoken meal descriptions, activities and weight
- shows today's calorie requirement, calories eaten, target weight and progress
- keeps all data on the phone, with a single-folder backup and restore for moving to a new phone

`meal_tracker/` is empty and isn't a git repository. Beads `bd` 1.2.2 and JDK 21 are installed. Only `platform-tools` (adb) is in `/usr/lib/android-sdk`, so the Android SDK must be installed.

**Decisions made**
- **AI link: share, then paste back.** Meal Tracker sends the photo and a prepared prompt to the chosen app. You copy the reply and return; Meal Tracker reads it from the clipboard, a share-back or a paste box. There is no API key and **no INTERNET permission**. Only the photo and prompt you send through Claude or ChatGPT leave the phone.
- **Git:** run `git init` in `meal_tracker/` and add a `CHANGELOG.md`. Beads tracks the work across sessions.

## Stack

- Kotlin, Jetpack Compose and Material 3. A single `app` module; `minSdk 26`, `targetSdk 35`, `compileSdk 37.1` (required by current AndroidX libraries).
- Room for records, DataStore for settings, and kotlinx.serialization for the AI reply and backup JSON.
- The system camera via `ACTION_IMAGE_CAPTURE` and a FileProvider, so the app needs no CAMERA permission. Gallery photos come through the Photo Picker.
- Android `SpeechRecognizer` with `EXTRA_PREFER_OFFLINE`, using the on-device recogniser on Android 13+. The only runtime permission is RECORD_AUDIO.
- Manual dependency injection with one `AppContainer`, because the app is small.
- Build with the Gradle wrapper (Gradle 9.9.4, AGP 9.5.3, Kotlin 2.4.21) on the command line. The SDK goes into `~/Android/Sdk` via `scripts/setup_android_sdk.sh` (cmdline-tools, `platforms/android-37.1`, `build-tools/37.0.0`, installed with `android --no-metrics`). The JDK is OpenJDK 21 from the `meal-tracker` conda env; `source scripts/env.sh` sets `JAVA_HOME` and `ANDROID_HOME`. Android Studio is optional.

## Key designs

### 1. AI round trip (`ai/`)
1. You take or pick a photo and can add a typed or spoken note, such as "chicken curry, bowl on scale". A meal can also be text only.
2. `PromptBuilder` writes a prompt asking the AI to:
   - identify the foods and estimate their portions
   - **read any digital scale display and use that weight in preference to a visual estimate** (subtracting the tare or bowl if you mention one)
   - finish with one fenced JSON block:
   ```json
   {"meal_name":"…","scale_reading_g":null,"items":[{"name":"…","grams":0,"kcal":0,"protein_g":0,"carbs_g":0,"fat_g":0,"confidence":"low|med|high"}],"total_kcal":0,"notes":"…"}
   ```
3. `AiSharer` sends `ACTION_SEND` with `EXTRA_STREAM` (the photo URI) and `EXTRA_TEXT` (the prompt). `setPackage` targets `com.anthropic.claude` or `com.openai.chatgpt`, and the manifest lists both in `<queries>`. The prompt is also copied to the clipboard, in case the other app ignores `EXTRA_TEXT`.
4. The reply comes back by any of these routes:
   - **Clipboard:** when Meal Tracker regains focus with a meal pending, it reads the clipboard; Android 10+ allows a focused app to do this.
   - **Share-in:** an `ACTION_SEND text/plain` intent filter receives a reply you share to Meal Tracker.
   - **Paste box:** you paste the reply by hand.
5. `ReplyParser` takes the first valid JSON object. If there is none, it looks for a line such as "Total: N kcal". You then see a **review screen** where you can edit the items before saving. The raw reply is stored with the meal.

### 2. Calorie engine (`domain/`; plain Kotlin, unit-tested)
- **Basal metabolic rate (BMR):** Mifflin–St Jeor, using sex, age (from date of birth), height and the latest weight.
- **Daily requirement:** BMR × 1.2 (sedentary baseline) plus the net kcal of today's logged activities.
- **Activity kcal:** (MET − 1) × weight in kg × hours. Subtracting 1 avoids counting resting energy twice.
- **Intake target:** requirement minus a deficit set by your chosen weight-loss rate (0.25, 0.5 or 0.75 kg a week, at 7700 kcal/kg). The target never falls below a floor (default 1200 kcal) and shows a warning when it reaches it. It switches to a maintenance or gain surplus when your target weight is reached or is higher.
- **Weight progress:** (start − current) / (start − target), drawn as a bar. The current weight is the latest entry, optionally shown with a 7-day average.

### 3. Activities (`activity/`)
- `assets/met_activities.json` holds about 150 entries from the Compendium of Physical Activities, each with synonyms (walk, brisk walk, cycling, gardening and so on).
- **Default activities:** presets with a name, MET, duration and days of the week. They are logged automatically on matching days, and any can be added with one tap.
- **Free text or speech:** `ActivityTextParser` reads the duration (for example "45 min", "1.5 hours", "an hour", "half an hour"). It matches the activity by keyword and fuzzy search against the table. A confirm sheet shows its best match and lets you change it, pick from the list, or enter MET or kcal yourself.

### 4. Weight entry
You type or say a weight such as "72.4", "seventy-two point four kilos" or "11 stone 6". `WeightParser` handles kg, lb and stone with pounds, and the app stores kg. A units setting chooses metric or imperial for display.

### 5. Data (`data/`)
- **Room tables:** `weight_entry`, `meal`, `meal_item`, `activity_preset` and `activity_entry`.
  - A `meal` holds its time, photo path, description, totals, macros, source app and raw reply.
  - An `activity_entry` holds its time, text, MET, minutes, kcal and an optional preset id.
- **DataStore:** the profile (sex, date of birth, height, start weight and date, target weight, rate, floor, units) and the chosen AI app.
- **Photos:** a private `filesDir/photos/` folder.
- **Manifest privacy settings:** `android:allowBackup="false"` and `dataExtractionRules` that exclude everything, so nothing goes to Google cloud backup. There is **no `INTERNET` permission**.

### 6. Backup and restore (`backup/`)
- **Export:** you choose a folder with the Storage Access Framework tree picker, and the app writes `MealTracker-backup-YYYY-MM-DD/`. It contains:
  - `manifest.json`: app version, schema version, export time and record counts
  - `data.json`: every table
  - `settings.json`: profile and preferences
  - `photos/`
- **Import:** you pick that folder. The app checks the manifest and schema version (with a migration hook), shows what will be restored, and replaces the data in one transaction.
- JSON is used instead of copying the SQLite file: it can be read by a person and still loads after a schema change.

### 7. Screens (`ui/`)
- **Onboarding/Profile**
- **Today** dashboard: the requirement, eaten, remaining and a calorie bar; activities; a weight card with a target progress bar; buttons to add a meal, activity or weight
- **Add meal:** photo, note, send to AI, then review
- **Activity log**, **Weight log**, **History** (day list; trend charts in the polish phase)
- **Settings:** AI app, units, defaults, backup and restore

### Project layout
```text
meal_tracker/
  app/src/main/java/<pkg>/{data,domain,ai,activity,speech,backup,ui}/
  app/src/main/assets/met_activities.json
  app/src/test/...           unit tests for the parsers, calorie engine and backup round trip
  scripts/setup_android_sdk.sh, scripts/build_install.sh
  docs/PLAN.md               this plan, committed
  CHANGELOG.md  README.md  AGENTS.md  .beads/
```

## Beads setup (first implementation step)

1. `git init`, a `.gitignore` for Gradle, Android and `local.properties`, `CHANGELOG.md`, `README.md`, and `docs/PLAN.md`.
2. Run `bd init --prefix mt --non-interactive`. Then create one epic per phase below, with child tasks (`--parent`) and blocking dependencies (`bd dep add`). Each task's acceptance criteria come from this plan.
3. Each session follows the same routine:
   - Start with `bd ready`.
   - Claim a task with `bd update <id> --status in_progress`.
   - Commit with the bead id in the subject, such as `Add ReplyParser (mt-12)`.
   - Finish with `bd close <id>`.
   - Add an entry to `CHANGELOG.md` for each completed task.

| Epic | Tasks (in dependency order) | Blocked by |
|---|---|---|
| E0 Setup | repo, docs and Beads; SDK setup script; a Gradle Compose skeleton that builds and installs | none |
| E1 **Spike: AI handoff** | test image and text sharing to the Claude and ChatGPT apps on your phone (is `EXTRA_TEXT` kept? does `setPackage` work?); test reading the clipboard on return and share-in; record the findings in `docs/` | E0 |
| E2 Data and profile | Room schema and DAOs; DataStore settings; onboarding/profile screen | E0 |
| E3 Calorie engine | BMR, requirement, target and progress functions with unit tests | E2 |
| E4 Input helpers | speech-recognition wrapper; `WeightParser` with tests; weight entry screen | E2 |
| E5 Meals | photo capture and pick; `PromptBuilder`; `AiSharer`; reply intake (clipboard, share-in, paste); `ReplyParser` with tests; review/edit and save; meal list with edit and delete | E1, E2, E4 |
| E6 Activities | MET asset; `ActivityTextParser` with tests; default presets with automatic logging; activity log UI | E3, E4 |
| E7 Dashboard | Today screen; progress bars; history and trend charts | E3, E5, E6 |
| E8 Backup and restore | export; import; round-trip test; manifest privacy flags | E2, E5 |
| E9 Release | privacy check (no INTERNET); signed release APK; README user guide | all |

E1 runs early because how the AI apps respond to shared content decides the design of E5.

## Verification
- **Unit tests:** `./gradlew test` covers the calorie engine, `ReplyParser` (sample Claude and ChatGPT replies, including malformed ones), `WeightParser`, `ActivityTextParser` and the backup export/import round trip.
- **Build:** `./gradlew assembleDebug`, then `adb install` on your phone with USB debugging (`scripts/build_install.sh`).
- **Manual end-to-end checks on the phone:**
  1. Photograph a meal on a scale, send it to Claude, copy the reply and return. The review screen should show the scale grams and kcal. Repeat with ChatGPT.
  2. Log a meal by voice only.
  3. Say an activity ("forty minutes brisk walking") and check the kcal against a hand calculation.
  4. Say a weight and check that the progress bar updates.
  5. Export a backup, uninstall and reinstall the app (or install it on a second device), restore, and check that all records, photos and settings return.
- **Privacy:** `aapt2 dump permissions app-release.apk` should show no `android.permission.INTERNET`.
