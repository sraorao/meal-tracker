# Meal Tracker user guide

Meal Tracker estimates the calories in your meals with the help of the Claude or ChatGPT app on
your phone, works out how much you need each day, and tracks your weight towards a target.
Everything is stored on the phone. The app has no internet access of its own.

The figures are estimates for personal use, not medical advice.

![The six Today cards and how a meal is logged](images/overview.png)

## First run

Fill in your sex, date of birth, height, current weight, starting weight, target weight and how
fast you want to lose (or gain) weight. Choose kg, lb or stone, and cm or feet and inches.
These are used only to work out your daily calorie target.

Moving from another phone? Tap **Moving from another phone? Restore a backup** instead
(see [Backup and moving phones](#backup-and-moving-phones)).

## Getting around

The bar at the bottom has three places: **Today** (the cards below), **Trends** (charts and every
day's records) and **Settings** (profile and goal, units, AI app, fitness band, backup, and the
checks under Help).

## The Today screen

The **Log** button at the bottom right of the Today screen is how you add anything: a meal (from
a photo, a description or by hand), an activity, your weight, waist or resting heart rate, or how you're feeling.

**Other days.** The strip of seven days under the title shows any of the last week (a dot marks
days with something logged); ‹ and › step a day at a time, and the calendar button picks any
day. The cards then show that day as it was (its meals and activities, and your weight, waist
and heart rate as of then), and **Log** adds to that day: handy for a forgotten meal. **Today**
at the top brings you back.

The Today screen is a row of coloured cards. Swipe sideways to move between them, or tap an icon
at the top (the current card's is named). Each part of the app keeps its card's colour on its own screens.

- **Meals** (mint): today's meals with their photos, and three quick starts: **Photo**,
  **Describe** and **By hand**.
- **Calories** (peach): a ring showing what's left of today's target, an "On track" or "Over by"
  chip, what you've eaten, where the calories came from (protein, carbs and fat, from the AI's
  estimates), and, folded away, how the target is worked out.
- **Activity** (lavender): today's activities, including band steps and workouts. Below them,
  your latest resting heart rate.
- **Feeling** (rose): how you feel physically and mentally, and the day's notes
  (see [How you feel](#how-you-feel)).
- **Weight** (blue): latest weigh-in, the week's change, a 30-day line, and progress towards your
  target with a rough date. Below it, your latest waist measurement, the change since your first,
  and your waist-to-height ratio on a gauge (tap the ⓘ for what it means).
- **History** (yellow): weight, calorie, waist and resting heart rate charts for the last 30 days
  (the last two once you have readings); tap one, or **Trends** in the bottom bar, for longer
  periods and day-by-day values.

## Logging a meal

1. Meals card → **Photo** (opens the camera straight away), **Describe** (type or say what you
   ate), or **By hand** (skip the AI and enter calories yourself). The **Log** button offers the
   same three.
2. **Take photo** or **Choose photo**, and/or say (microphone) or type what it is. A description
   alone is fine, e.g. "two slices of toast with butter and a mug of tea with milk".
   - Weighing it? Put the plate or bowl on a kitchen scale so the display is in the photo, and
     say what the empty bowl weighs ("the bowl weighs 160 g"). The AI is asked to read the
     display and subtract the bowl.
3. Choose **Claude** or **ChatGPT** and tap **Send**. The AI app opens with your photo. The request
   is copied for you.
4. In the AI app: long-press the message box, **Paste**, and send.
5. When the answer arrives, tap the **copy button on its code block** (the box of text at the end).
6. Switch back to Meal Tracker. The answer is read automatically. If not, tap **Read clipboard**,
   or paste it into the box.
7. Check the foods, grams and calories. The steps at the top show where you are (photo or
   description, asking the AI, checking). If the AI read a scale, its reading is shown on the
   photo. Use **−** and **+** (or type) to change a food's grams; its calories follow. How sure the
   AI was is shown beside each food ("Sure", "Fairly sure", "A guess: check it"). Add or remove
   foods and set the date; the AI's whole answer is folded away at the end. The total and
   **Save meal** stay at the bottom of the screen.

**Enter calories myself** skips the AI. Tap a meal on the Today screen (or on a day in History)
to edit it.

**Deleting.** On the Today cards, touch and hold a meal, activity or feeling, then choose **Delete** (the
cards themselves swipe sideways, so a swipe there only changes card). In the lists of weigh-ins,
waist measurements, heart rates and activities, swipe an entry sideways. Either way, **Undo** at
the bottom of the screen puts it back for a few seconds afterwards. (With TalkBack, use the
item's **Delete** action.) A meal can also be deleted from its own screen.

The photo kept with a meal is a smaller copy with no location data. Only the photo and request
you send go to Claude or ChatGPT, under that app's own terms.

## Activities

**Log** → **Activity**. Say or type what you did, e.g. "forty minutes brisk walking",
"cycled to work for half an hour" or "1.5 hours gardening". Check the match (or pick another
from the list), adjust the minutes, or enter calories yourself (e.g. from a gym machine), then **Add**.

**Default activities** are ones you do regularly, such as "Cycle to work, 25 min, Mon–Fri". Add them
with one tap, or switch on **Log automatically on these days**. Automatic ones are added
when you open the app, including any days you missed (up to a month). If you didn't do it one
day, delete that day's entry: it won't come back.

### Workouts from a fitness band

If your band's data reaches Android's **Health Connect** (for example Honor Band → Gadgetbridge →
Health Connect), Meal Tracker can offer the workouts you record on the band.

1. In Gadgetbridge: **Settings → External Integrations → Health Connect**, turn on the export,
   select your band, and turn on **Sync after device sync**.
2. In Meal Tracker: Settings → **Fitness band** (or **Log** → **Activity** → **From your band**) → **Connect to Health Connect**, and allow
   the permissions. Meal Tracker only reads; nothing leaves the phone.
3. Workouts from the last 7 days appear with two calorie figures: Meal Tracker's own (worked out
   like every other activity, from the workout type, speed where the band recorded distance,
   your weight and the time) and the band's. Tap **Add** to use Meal Tracker's figure,
   **Add with band's kcal** to use the band's, or **Ignore**. Each workout is offered once.
4. If you've already logged something by hand that day, it's shown in red so you don't count
   the same walk twice.

**Steps** count too. Your baseline allowance already covers everyday moving about, so only
steps above a daily level (5,000 to start with) are added, as walking: about 30 kcal per
1,000 steps for a 70 kg person, scaled to your weight. Each day gets one entry, "Steps: 8,784
(3,784 above 5,000)", which updates through the day whenever you open the app; the last 7 days
are kept up to date. Steps during band workouts you've added aren't counted again. Change the
level, or switch step counting off, under **From your band**. Deleting a day's steps entry
stops that day being counted.

If you count steps, don't also keep a default activity for your everyday walking, or it's
counted twice. **Check band data** lists what Meal Tracker can see in
Health Connect day by day, with a report you can copy.

## Weight

**Log** → **Weight** opens a panel from the bottom of the screen. Say (tap the
microphone) or type it: "72.4", "seventy-two point four kilos", "11 stone 6", "165 pounds". The
number shows large as the app understands it, with your last weigh-in beneath for comparison.
The **kg / lb / st & lb** switch says what a number on its own means; the date chip changes the
day if you're catching up. Then **Save weight**. **All weigh-ins** opens the full list, where you
can tap one to change it.

## Waist

**Log** → **Waist** (the same panel as for weight). Measure round your middle, level with your belly button,
after breathing out normally; the same time of day each time gives the fairest comparison.
Say or type it: "92", "92.5 cm", "36 inches", "thirty six and a half inches". A number on its
own is read in whichever of **cm / inches** is selected (at first, the unit your height is set in).

The card also shows your **waist-to-height ratio** (waist ÷ height). The usual advice (for
example from the UK's NICE) is to keep it below 0.5, i.e. your waist less than half your height.
Waist often keeps shrinking when the scales stall, so it's a useful second measure.

## Resting heart rate

Your resting heart rate is your pulse after sitting or lying still for a few minutes; first
thing in the morning is best. It tends to fall as fitness improves.

- **From your band:** if your band records heart rate and Gadgetbridge exports it to Health
  Connect, a reading for each of the last 7 days is added when you open the app. Allow the heart
  rate permissions under Settings → **Fitness band** (an **Allow** button appears there if
  they're missing). If the band stores its own resting heart rate, that's used; otherwise Meal
  Tracker works it out from the day's readings, as the lowest average over any 30 minutes
  (usually while you're asleep), and labels it "worked out from your band's readings".
- **By hand:** **Log** → **Resting heart rate**, and say or type it ("58", "fifty eight") in
  the panel that opens.
  A reading of your own takes priority over the band's for that day. Editing or deleting a band
  reading stops that day's band value being added again.

## How you feel

On the **Feeling** card (or **Log** → **Feeling**), type or say how you feel **Physically** and
**Mentally**, or tap the words under each box: tapping adds a word, tapping again takes it out.
Fill in either box or both, then **Save**.

Add as many notes a day as you like. Each keeps its time, so you can compare it with when you ate
(notes added to a past day are given midday). Touch and hold a note to edit or delete it. Text you
haven't saved is cleared when you change to another day.

Your notes stay on the phone and in your backups; they aren't included in what's sent to Claude
or ChatGPT.

## Trends

**Trends** in the bottom bar. Choose 30 days, 90 days, 1 year or All, then which chart to see:
**Weight**, **Calories**, **Waist** or **Resting heart rate**. Above the chart is the latest value
and how it changed over the period; below it, four figures for the period (average eaten on days
with meals, days logged, waist change, average resting heart rate), then a list of the days.

- **Weight:** dots are weigh-ins, the line is the 7-day average (it smooths out day-to-day
  water changes), the dashed line is your target.
- **Calories eaten:** bars against each day's target (dashed). Beyond a month, each bar is a
  week: the average per day you logged meals.
- **Waist:** your measurements, joined up, with half your height as a dashed line.
- **Resting heart rate:** dots are each day's value, the line is the 7-day average.
- Tap or drag on a chart to read a day's figures. Tap a day in the list to see its meals,
  activities, weigh-ins and how you felt, or to add a meal you forgot.

## How the numbers are worked out

- **Resting energy (BMR):** Mifflin–St Jeor equation, from sex, age, height and latest weight.
- **Daily living:** BMR × 1.2 (a day without logged exercise).
- **Activities:** (MET − 1) × weight in kg × hours. MET values come from the 2024 Adult
  Compendium of Physical Activities; the 1 is subtracted because resting energy is already counted.
- **Target intake:** requirement minus 7,700 kcal × your weekly rate ÷ 7 (e.g. 550 kcal a day
  for 0.5 kg a week), never below your minimum (1,200 kcal unless you change it). Once you reach
  your target weight, it switches to maintaining.
- **Progress:** how far you are from your starting weight towards your target.

## Backup and moving phones

**Automatic backup.** Settings → **Backup** → **Choose folder**, once. Android won't let apps use
the top of Downloads, Documents or the phone's storage, so choose or create a folder inside one
(e.g. Documents/Meal Tracker; a folder on an SD card survives losing the phone's own storage).
Meal Tracker keeps `MealTracker-backup-latest` there up to date with your records, settings
and meal photos, a few seconds after every entry or change. The Backup screen shows when it last
backed up, and any problem.

- **Change folder** moves the backup: it's written to the new folder, then removed from the old one.
- **Turn off** stops it; the last backup stays where it is.
- If the folder you choose already holds an automatic backup from another install of Meal
  Tracker (e.g. your old phone's), nothing is overwritten unless you choose **Replace it**. To
  get that data back instead, use **Restore** with that folder.

**An extra copy.** **Save a copy to…** writes a separate, dated `MealTracker-backup-<date>` to any
folder you choose, for example a USB stick or a cloud folder.

To move to a new phone, copy the backup folder across (USB cable, SD card or USB stick), install
Meal Tracker, and on the first screen tap **Moving from another phone? Restore a backup**. Choose
the folder (or the one containing it; the automatic backup is used if it's there, otherwise the
newest dated one). Restoring replaces everything in Meal Tracker on that phone. Then choose the
same folder for automatic backup and it carries on from there.

Android's own cloud backup is switched off for this app, so keep a backup folder if you
want to be able to recover your data. A backup put in a cloud folder (such as Google Drive) is
uploaded there.

## If something doesn't work

| Problem | Try |
|---|---|
| The answer isn't picked up when I come back | Make sure you copied the answer (not the request); tap **Read clipboard**, or paste it into the box. |
| "The clipboard still has the request" | You came back before copying the answer. Go back to the AI app and copy the code block. |
| "The answer found no food" | The AI saw nothing to eat. Retake the photo or add a description. |
| Claude or ChatGPT shows as "not installed" | Install it from the Play Store, or use the other one. |
| The microphone doesn't understand me | Speech uses the phone's own recogniser; check the phone's language settings, or type instead. |
| "Can't use this folder" when backing up | Choose or create a folder inside Downloads rather than Downloads itself. |
| No workouts under **From your band** | Workouts must be started on the band itself. Open **Check band data**: if steps show but no workouts, the band hasn't recorded any; if nothing shows, check Gadgetbridge has synced and exported (its Debug menu has **Trigger manual sync**). |
| No resting heart rate from the band | Open **Check band data**: it shows each day's resting heart rate and how many heart rate readings Health Connect has. If both are empty, turn on heart rate measuring for the band in Gadgetbridge and check heart rate is included in its Health Connect export. If there are a few readings but no resting rate, there aren't enough (it needs about a dozen in a day). |
| Installing an update says the app isn't compatible | Updates must be signed with the same key; see the README. Back up first. |

The **AI link test** (Settings → Help) checks the hand-over to Claude or ChatGPT
step by step and produces a report, which is useful if something changes in those apps.
