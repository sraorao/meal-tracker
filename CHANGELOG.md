# Changelog

All notable changes to this project are documented here.

## [Unreleased]

## [0.2.2] - 2026-12-26

Alpha update.

### Fixed
- 2026-12-26: **New day while the app is open** (GitHub #1): if Meal Tracker stayed open in the background overnight, Today could stay on the day before and entries could only be added there until the app was closed and restarted. The date is now checked whenever the app comes back into view and while it is open, and Today, Trends, the entry sheets and the Activities screen move to the new day (automatic activities and band data included). A past day picked on purpose stays, and anything half entered keeps the day it was started on.
- 2026-12-26: **Keyboard when adding a meal** (GitHub #1): tapping outside the text box hides the keyboard, and the page can be scrolled above it, so the Claude and ChatGPT buttons can be reached.

## [0.2.1] - 2026-12-22

Alpha update.

### Added
- 2026-12-22: **Feeling** card on the Today screen (rose, between Activity and Weight; also in the Log menu): note how you feel **physically** and **mentally** by typing, speaking or tapping common words such as "Bloated" or "Calm". Several entries a day, each with its time; touch and hold one to edit or delete it, with Undo. Days with an entry get a dot on the week strip and are listed in Trends, where opening the day shows them. Feelings are included in backups (older backups still restore) and are never sent to Claude or ChatGPT.

### Changed
- 2026-12-22: Database and backup layout version 4 (`feeling_entry`); existing data is kept. A backup made by this version can't be restored by 0.2.0 or earlier.
- 2026-12-22: The Today screen's card tabs are slightly narrower so that six fit, and the current card's name shrinks to fit at large text sizes. The overview picture shows all six cards.

## [0.2.0] - 2026-12-15

**First alpha.** No changes to the app since 0.1.24; this marks it as ready for everyday use and
wider trying-out. It covers everything in 0.1.0 to 0.1.24: meals from a photo or description
estimated by Claude or ChatGPT (or entered by hand), the daily calorie target and its workings,
activities (typed, spoken, defaults and from a fitness band), weight, waist and resting heart
rate, trends, any day on the Today screen, and backup to a folder, with no internet access.

### Checked
- 2026-12-15: The ChatGPT round trip works on the phone, and is the smoother of the two: the photo and request arrive filled in, and the copied answer is picked up as soon as Meal Tracker is back in front.

## [0.1.24] - 2026-12-15

Development release.

### Fixed
- 2026-12-15: Swiping between the Today cards could delete a meal or activity if the swipe started on it. On the Today cards, rows are now deleted by **touch and hold** (a buzz, then a small menu: Edit and Delete for meals, Delete for activities), with Undo as before; a sideways swipe there only changes card. Swipe to delete stays in the list screens (weigh-ins, waist, heart rate, activities), where nothing else swipes sideways.

## [0.1.23] - 2026-12-15

UI refresh, step 10 (the last). Development release.

### Changed
- 2026-12-15: **Motion**: the calorie ring fills and its number counts to new values; the weight progress bar slides. **Haptics** when saving a meal or reading. **Predictive back** (Android 14 and later shows where Back will go).
- 2026-12-15: **Large text** (checked at 200%): card titles and their chips, the chart keys and the protein/carbs/fat names wrap onto another line instead of being squeezed, and the Meals card's quick-start labels shrink to fit.
- 2026-12-15: The "Fairly sure" confidence dot is a darker amber, for contrast; `scripts/check_theme_contrast.py` now covers the newer colour pairings.
- 2026-12-15: The overview picture (`docs/images/overview.png`) shows the new design.

## [0.1.22] - 2026-12-15

UI refresh, step 9. Development release.

### Changed
- 2026-12-15: **Trends** shows one chart at a time: the period as a segmented switch (30 days, 90 days, 1 year, All) and chips for Weight, Calories, Waist and Resting heart rate. Above the chart, the latest value large with its change over the period ("86.3 kg, −1.4 kg in 30 days"); below it, four tiles (average eaten, days logged, waist change, average resting heart rate); then the day list as before.

## [0.1.21] - 2026-12-15

UI refresh, step 8. Development release.

### Changed
- 2026-12-15: **Adding a meal** shows three steps at the top (photo or description, ask Claude/ChatGPT, check and save; "AI skipped" when entered by hand).
- 2026-12-15: **Checking a meal**: a larger photo with the scale reading on it; **−** and **+** beside each food's grams (5, 10 or 25 g steps), recalculating its calories; the AI's confidence in words with a coloured dot; a bin icon to remove a food; "+ Add a food"; the AI's whole answer folded away at the end; and a bar at the bottom that keeps the **total and Save meal** in view.
- 2026-12-15: Large figures are read by TalkBack as one ("565 kcal").

## [0.1.20] - 2026-12-15

UI refresh, step 7. Development release.

### Added
- 2026-12-15: **Any day on the Today screen**: a week strip under the title (a dot on days with records), ‹ › to step a day, a calendar to pick any day and **Today** to come back. The cards show the chosen day as it was (its meals and activities; weight, waist and heart rate as of then; the target worked out for that day), and everything logged from the Log button or the Meals card's quick starts goes to that day. The Activities screen shows and logs for the day it was opened from.

## [0.1.19] - 2026-12-15

UI refresh, step 6. Development release.

### Changed
- 2026-12-15: **Card switcher**: icon chips instead of five text tabs; the current card's chip is filled and named, so the row no longer clips at large font sizes.
- 2026-12-15: **Calories card**: an "On track" or "Over by … kcal" chip; **where today's calories came from**, a bar split into protein, carbs and fat (from the AI's estimates; it says how many meals it covers when some have none); the target's breakdown folds away under "How your target is worked out".
- 2026-12-15: **Weight card**: the week's change in the 7-day average as a chip ("−0.5 kg this week"), a 30-day line of weigh-ins, the goal date in words ("about 12 weeks (early March 2027)"), and the waist-to-height ratio as a gauge against the 0.5 line, with the advice behind an info button.
- 2026-12-15: **Activity card**: a 30-day line of resting heart rate.

## [0.1.18] - 2026-12-15

UI refresh, step 5. Development release.

### Changed
- 2026-12-15: **One Log button** on the Today screen, opening a menu of everything that can be logged: meal from a photo, describe a meal, meal by hand, activity, weight, waist, resting heart rate. Back or a tap outside closes it.
- 2026-12-15: The Meals card's **Add meal** is now three quick starts: **Photo** (opens the camera straight away), **Describe** (opens with the description field ready) and **By hand** (straight to entering calories). The other cards' Log buttons are gone; their empty messages say to tap Log.

## [0.1.17] - 2026-12-15

UI refresh, steps 3 and 4. Development release.

### Changed
- 2026-12-15: **Swipe to delete, with Undo**: meals and activities on the Today cards, activities, weigh-ins, waist measurements and heart rates on their screens. The Delete buttons are gone; Undo puts the entry back exactly as it was (a deleted meal's photo is kept until Undo has passed; a deleted band reading is allowed back if undone). TalkBack offers a Delete action instead of the swipe.
- 2026-12-15: **Quick entry panel** for weight, waist and resting heart rate: Log weight, Log waist and Log heart rate open a panel over the Today screen with the value shown large as you type or speak, your last reading, a unit switch (kg / lb / st & lb, or cm / inches) for a bare number, a date chip and one Save button. The full lists are a tap away ("All weigh-ins").
- 2026-12-15: Tapping a weigh-in or reading in a list (pencil icon) edits it, as before.

## [0.1.16] - 2026-12-15

UI refresh, steps 1 and 2 (see `docs/ui-refresh-plan.md`). Development release.

### Changed
- 2026-12-15: **Navigation bar** at the bottom: Today, Trends (the History screen, renamed) and Settings. Backup and Profile have left the Today screen's top bar, and the AI link test has left the History card.
- 2026-12-15: **Settings screen**: profile and goal, units, AI app, fitness band, backup (with its status) and Help (AI link test, band data check), each showing its current setting. **Fitness band** has its own screen as well as its place under Log activity.
- 2026-12-15: **Icons**: the app's own line icons (back arrows instead of "Back", navigation, settings rows). Large figures show their unit smaller ("640 kcal", "86 kg") with digits that don't jump as they change.

### Added
- 2026-12-15: UI refresh proposal (`docs/ui-refresh-plan.md`) with mockups: navigation bar, Settings screen, one Log button, quick entry sheets, day switcher, redesigned cards, meal review layout and Trends. Not implemented yet.

## [0.1.15] - 2026-12-15

Waist and resting heart rate. Development release.

### Added
- 2026-12-15: **Waist measurements** on the Weight card: latest measurement, change since the first, and waist-to-height ratio against the usual 0.5 guide. **Log waist** takes typed or spoken measurements in cm or inches ("36 and a half inches").
- 2026-12-15: **Resting heart rate** on the Activity card. Typed or spoken (**Log heart rate**), or from the band through Health Connect: the band's own resting heart rate if it records one, otherwise worked out from the day's heart rate readings (lowest 30-minute average). One per day for the last 7 days, refreshed when the app opens; your own reading takes priority that day, and editing or deleting a band reading stops it coming back. Two new read-only Health Connect permissions (heart rate, resting heart rate), with an **Allow** button under From your band.
- 2026-12-15: **Charts**: waist (with half your height as a guide line) and resting heart rate (daily values and 7-day average) on the History screen, and on the Today History card once there are readings. The day list shows each day's waist and resting heart rate. **Check band data** shows heart rate per day.
- 2026-12-15: Database schema 3 (two new tables, upgraded automatically); backups include waist and heart rate readings, and older backups still restore.
- 2026-12-15: Overview picture for new users (`docs/images/overview.png`, shown in the README): the five Today cards with captions and the steps for logging a meal, made by `scripts/make_overview.py` from the Today screen previews. The previews now show all five cards and an example band-steps entry.

## [0.1.14] - 2026-12-15

Automatic backup. Development release.

### Added
- 2026-12-15: **Automatic backup**: choose a folder once (Backup → **Choose folder**) and Meal Tracker keeps `MealTracker-backup-latest` there up to date a few seconds after every entry or change: meals, weights, activities, default activities, settings and photos. Only new photos are copied each time; deleted ones are removed. The Backup screen shows the folder, when it last backed up and any problem, with **Back up now**, **Change folder** and **Turn off**.
- 2026-12-15: **Change folder** moves the backup: written to the new folder first, then removed from the old one (and the app gives up its access to the old folder).
- 2026-12-15: Each install has its own id, recorded in its backups. Automatic backup won't overwrite a backup made by another install (for example a new, empty install pointed at the old phone's folder) unless you choose **Replace it**. After a restore the app carries on as the install that made the backup, so its folder can be reused.
- 2026-12-15: 146 unit tests.

### Changed
- 2026-12-15: **Back up now** is now **Save a copy to…**: an extra dated copy anywhere you choose, such as a USB stick or a cloud folder.
- 2026-12-15: Restore prefers `MealTracker-backup-latest` when given the folder holding several backups.

## [0.1.13] - 2026-12-15

Development release.

### Changed
- 2026-12-15: The Today screen opens on the Meals card; Calories is second. (mt-3ke)
- 2026-12-15: The History card on the Today screen shows the weight and calorie charts for the last 30 days, each on its own white card. Tap a chart (or **All history and charts**) for the History screen. The charts on the Today screen don't respond to dragging, so swiping between cards still works.

## [0.1.12] - 2026-12-14

Development release.

### Fixed
- 2026-12-14: An AI answer whose JSON is cut off part-way (copied before the AI finished, or truncated) only gave its first item, e.g. the oats but not the milk. The cut-off block is now closed off and read in full; the notes on the review screen say the answer was cut off so you can check the items. The AI link test report says "(cut off, repaired)".
- 2026-12-14: 139 unit tests.

## [0.1.11] - 2026-12-14

A more colourful interface. Development release; all features unchanged.

### Changed
- 2026-12-14: Pastel colours, one per part of the app: peach for calories, mint for meals, lavender for activity, blue for weight, yellow for history, on a warm cream background (dark mode has deep versions of each). Text on every colour meets WCAG AA contrast; `scripts/check_theme_contrast.py` checks it. The colours no longer follow the phone's wallpaper. (mt-3ke)
- 2026-12-14: The Today screen is a row of cards you swipe sideways, with coloured tabs at the top: Calories (a ring showing what's left), Meals (with photo thumbnails), Activity, Weight, and History (with the AI link test).
- 2026-12-14: Activities, Add meal, Weight, History and Day screens take their section's colours. History charts stay on a plain white card, which their colours were checked against.
- 2026-12-14: Rounder cards and bolder headings.

## [0.1.10] - 2026-12-14

Band steps count as activity. Development release.

### Added
- 2026-12-14: Steps from the band (via Health Connect) above a daily level, 5,000 by default, are counted as walking: (3.5 − 1) MET × weight × steps ÷ 100 minutes. One entry per day ("Steps: 8,784 (3,784 above 5,000)"), updated whenever the app is opened; the last 7 days are kept up to date. (mt-0vz)
- 2026-12-14: **Count steps as activity** switch and **Change daily level** under From your band.
- 2026-12-14: 136 unit tests.

### Changed
- 2026-12-14: Steps taken during band workouts you've added aren't counted again; deleting a day's steps entry stops that day being counted.

## [0.1.9] - 2026-12-14

Workouts from a fitness band, through Health Connect. Development release.

### Added
- 2026-12-14: **From your band** on the Activities screen: workouts from the last 7 days in Health Connect (e.g. Honor Band 5 → Gadgetbridge → Health Connect), each with Meal Tracker's calorie estimate and the band's own. **Add**, **Add with band's kcal** or **Ignore**; each workout is offered once, and activities already logged that day are flagged to avoid counting twice. (mt-0vz)
- 2026-12-14: Workout types and speeds are matched to Compendium activities (e.g. a 6 km/h walk is "Walking, brisk").
- 2026-12-14: Today's steps are shown for information; they aren't added to the allowance, which already includes everyday moving about.
- 2026-12-14: **Check band data** screen: steps, active calories, workouts and their source app for each of the last 7 days, with a copyable report.
- 2026-12-14: Health Connect privacy page explaining what is read and why.
- 2026-12-14: 131 unit tests, including upgrading a version 1 database and restoring a version 1 backup.

### Changed
- 2026-12-14: Database schema version 2 (band workout id on activities, list of ignored workouts), upgraded automatically. Backups include ignored workouts; backups from earlier versions still restore.
- 2026-12-14: Read-only Health Connect permissions (exercise, steps, active and total calories, distance), asked for only when you tap Connect. Still no internet permission.

## [0.1.8] - 2026-12-14

Missed automatic activities, and a user guide. Development release.

### Added
- 2026-12-14: Automatic default activities are filled in for days the app wasn't opened (up to 31 days back), when it is next opened. (mt-n23.5)
- 2026-12-14: User guide, `docs/user-guide.md`, linked from the README: first run, meals, activities, weight, history, how the numbers are worked out, backup and moving phones, troubleshooting. (mt-c1m.2)
- 2026-12-14: 121 unit tests.

### Fixed
- 2026-12-14: Deleting an automatic activity entry (e.g. on a day you didn't cycle) no longer brings it back the next time the app opens: each day's automatic activities are now added once.

## [0.1.7] - 2026-12-14

History and charts. Development release.

### Added
- 2026-12-14: History screen (Today → History and charts) with 30 days / 90 days / 1 year / All. (mt-xey.2)
  - Weight chart: weigh-ins as dots, their 7-day average as a line (broken where there's no weigh-in in the window), and the target weight as a labelled dashed line.
  - Calories chart: eaten per day against that day's target (dashed); for ranges longer than a month, one bar per week showing the average per logged day.
  - Tap or drag on either chart to read a day's (or week's) values above it.
  - Day list, newest first: eaten against target, weigh-in and activity calories. Tap a day to see its meals (tap one to edit), activities and weigh-ins, or to add a forgotten meal for that day.
- 2026-12-14: Past days' targets are worked out from that day's weight (the latest weigh-in on or before it) and activities, with the current profile and goal.
- 2026-12-14: Chart colours come from a palette checked for colour-blind separation and contrast in light and dark mode; charts carry a spoken description for screen readers.
- 2026-12-14: 119 unit tests.

## [0.1.6] - 2026-12-14

Backup and restore. Development release.

### Added
- 2026-12-14: Back up (Today → Backup): saves all meals with their photos, weights, activities, default activities and settings into a new folder `MealTracker-backup-YYYY-MM-DD` (then `-2`, `-3` the same day) inside a folder you choose: `manifest.json` (written last; app and schema version, time, counts), `data.json`, `settings.json` and `photos/`. Readable JSON rather than a copy of the database file. (mt-az7.1)
- 2026-12-14: Restore: choose the backup folder or the folder holding it (the newest backup is used); see when it was made, by which version, and what it contains; confirm to replace everything. Backups from a newer app version are refused with an explanation. The data is replaced in one database transaction and photos are staged first, so a damaged backup leaves the phone unchanged. Only photos referenced by meals, with plain file names, are copied in. (mt-az7.2)
- 2026-12-14: Restore is offered on the first-run screen, for setting up a new phone.
- 2026-12-14: Round-trip tests: export from one "phone", restore onto another with leftover data, and compare every table, the settings and the photos; same-day naming; wrong, newer or unreadable backups; a broken backup changes nothing. 113 unit tests. (mt-az7.3)
- 2026-12-14: README section on moving to a new phone.

## [0.1.5] - 2026-12-14

Meal logging. Development release.

### Added
- 2026-12-14: Add meal: take or choose a photo and/or type or say what you ate, pick Claude or ChatGPT, and send. The AI app opens with the photo and the request is copied for you to paste (Claude ignores text sent with a photo, as found in the AI link test). Step-by-step guidance while you're in the AI app. (mt-ffr.1, mt-ffr.2)
- 2026-12-14: The answer comes back when you return to Meal Tracker: the clipboard is read once the screen has focus. Also by Read clipboard, a paste box, or sharing the answer to Meal Tracker. An answer with no food (0 kcal) is reported instead of being saved. (mt-ffr.4)
- 2026-12-14: Review before saving: meal name, date, scale reading, each food with grams and kcal (changing the grams rescales that food's kcal and macros), add or remove foods, total, notes. Or enter calories yourself without an AI. (mt-ffr.5)
- 2026-12-14: Saved meals keep their photo (the downscaled copy, in the app's private folder), your description and the AI's full answer. Today screen lists today's meals with times and calories, and they count towards Eaten; tap one to edit or delete it. (mt-ffr.6)
- 2026-12-14: A meal in progress (photo, description, chosen app, answer) survives Android closing the app in the background while you're in the AI app.
- 2026-12-14: The chosen AI app is remembered for next time. The AI link test screen stays available at the bottom of the Today screen.
- 2026-12-14: Meals logged for an earlier date are timed at noon on that day.
- 2026-12-14: 106 unit tests.

## [0.1.4] - 2026-12-14

AI link test. Development release.

### Added
- 2026-12-14: AI link test screen (Today → Meals → AI link test): take or choose a photo and/or describe the meal, send it to Claude, ChatGPT or the share sheet (switches for putting the request in the message box and copying it to the clipboard), get the answer back from the clipboard, a share to Meal Tracker, or a paste box, see what was understood, tick what happened in the AI app, and copy or share a test report. Shows each AI app's version and whether it accepts shared photos and text. Test steps in `docs/spike-ai-handoff.md`. (mt-czx.4)
- 2026-12-14: Request writer: asks the AI to identify foods and portions, read any kitchen scale display in preference to a visual estimate (subtracting a stated bowl or plate weight), and end with one JSON block of items, grams, kcal and macros. (mt-ffr.2)
- 2026-12-14: Answer reader: finds the JSON block even after copying has changed it (curly quotes, trailing commas, numbers written as "450 kcal" or "400-500"), accepts common alternative field names, totals the items if no total is given, flags totals that disagree with the items, skips the example in the request itself, and otherwise falls back to a "Total: N kcal" line. (mt-ffr.3)
- 2026-12-14: Meal Tracker appears as a Share target for text, so an AI answer can be shared straight back to it.
- 2026-12-14: Photos sent to an AI app are a downscaled copy (at most 2048 px, upright), re-encoded so they carry no location or other metadata; they are shared with a one-off read permission through a file provider limited to two cache folders.
- 2026-12-14: 92 unit tests.

## [0.1.3] - 2026-12-14

Activities. Development release.

### Added
- 2026-12-14: Activity table of 170 everyday activities with MET values from the 2024 Adult Compendium of Physical Activities (Herrmann et al., J Sport Health Sci 2024), generated by `scripts/build_met_activities.py` with display names and search keywords. (mt-n23.1)
- 2026-12-14: Activity text parser: reads durations ("40 min", "1.5 hours", "an hour and a half", "half an hour", spoken numbers) and matches the rest to the table with stemming, typo tolerance, and extra weight for intensity words (brisk, hard, competitive…), so "forty minutes brisk walking" gives Walking, brisk, 40 min. (mt-n23.2)
- 2026-12-14: Activities screen: type or say an activity, confirm or change the match (suggestions or a searchable list), adjust minutes, or enter kcal yourself; see the calories before adding; today's list with delete. (mt-n23.4)
- 2026-12-14: Default activities: name, activity type, minutes and days of the week; add with one tap, or log automatically on chosen days (once per day, when the app is opened). (mt-n23.3)
- 2026-12-14: Today screen shows today's activities and their calories, which raise the day's requirement; Log activity button.
- 2026-12-14: 67 unit tests.

## [0.1.2] - 2026-12-14

Calorie maths, weight logging, and speech input. Development release.

### Added
- 2026-12-14: Calorie engine: Mifflin–St Jeor BMR; requirement = BMR × 1.2 + net activity kcal ((MET − 1) × kg × hours); intake target = requirement ∓ rate × 7700 / 7, never below the minimum. Loss or gain is decided from the start weight, so overshooting a loss target switches to maintenance (within 0.5 kg counts as reached). Weight progress fraction, kg to go and weeks to go. (mt-6zz.1)
- 2026-12-14: Today screen shows the intake target, eaten and remaining calories with a bar, a line-by-line breakdown, and a weight card with a progress bar from start to target and a Log weight button.
- 2026-12-14: Weight screen: type or say a weight, see how it was understood (e.g. "= 11 st 6 lb (72.6 kg)"), pick the date, save; history with change from the previous entry; tap to edit, or delete. (mt-ibu.3)
- 2026-12-14: Weight parser for typed and spoken weights in kg, lb or stone and pounds, including number words ("seventy two point four kilos", "eleven stone six", "a hundred and sixty five and a half pounds"), comma decimals, and numbers within sentences. Implausible values (outside 30–300 kg) are rejected. (mt-ibu.2)
- 2026-12-14: Speech input: a microphone button on text fields. It uses the phone's on-device recogniser when available, and otherwise asks the standard recogniser to work offline. The microphone permission is requested the first time it is tapped. (mt-ibu.1)
- 2026-12-14: 50 unit tests (calorie engine, parsers, weight and Today view models).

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
