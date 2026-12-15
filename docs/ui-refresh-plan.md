# UI refresh plan

Status: done (0.1.16 to 0.1.23, 15 December 2026). Not done: deleting from a meal's own screen still asks for confirmation (Undo there would need the Today screen); the home-screen widget remains optional. Mockups:
[Meal Tracker UI refresh mockups](https://claude.ai/artifact/3bx3Dy8QMKMynUxEivaoto) (eight phone screens,
numbered 1–8 below). Tracked in Beads under the "UI refresh" epic.

The aim is a calmer, more modern app that is quicker to log with, while keeping every feature, the
pastel section colours and the sideways Today cards.

## What's dated today

| Area | Now | Why it matters |
|---|---|---|
| Buttons and navigation | Text-only buttons everywhere ("Back", "Backup", "Profile", "Delete"); no icons at all | Slower to scan; looks like a prototype; wide text buttons crowd small screens |
| Getting around | Five full-width coloured text tabs, plus Backup and Profile in the top bar; History only via a button on a card | Tabs clip at large font sizes; settings are scattered; no obvious home for trends |
| Logging | A different button on each card, each opening a full screen | Five places to learn; logging a waist or heart rate takes several taps and a screen change |
| Days | Today only; past days through History → day list | Easy to log against the wrong day; the "everything moved to yesterday" confusion |
| Text | Explanations as sentences on the cards (e.g. the waist-to-height advice, the calorie breakdown) | Cards get long; the numbers that matter are harder to spot |
| Lists | "Delete" buttons on every row; confirmation dialogs | Visual clutter; modern apps use swipe or long-press with Undo |
| Meal flow | One long screen whose content changes; instructions as numbered text | Hard to tell where you are; the total and Save scroll out of view |
| History | Four stacked charts on one long page | Lots of scrolling; one chart at a time with a metric switch reads better on a phone |

## Proposed changes

### 1. Navigation and structure (mockups 1, 7, 8)
- **Navigation bar** at the bottom with three places: **Today**, **Trends** (today's History screen) and
  **Settings**. Removes Backup/Profile from the top bar and the History button from the card.
- **Settings screen** (8): grouped list (You: profile and goal, units; Connections: AI app, fitness band;
  Your data: backup; Help: AI link test, band data check, user guide) with status chips such as
  "Connected" and "On". The AI link test moves off the History card.
- Icons throughout (Material Symbols, rounded), always with a text label or a TalkBack description.
  Back arrows replace "Back".

### 2. Today screen (mockups 1, 2, 5)
- Keep the sideways cards. Replace the five text tabs with **icon chips**, the current card's chip
  labelled ("Meals"), so the row never clips; neighbouring cards peek in at both edges.
- **Day switcher**: "‹ Monday 14 December ›" under the title, a **week strip** with a dot on days that
  have entries, and a calendar button. Today's cards then work for any day (they reuse the Day screen's
  data), which also gives a direct way to add a forgotten meal to yesterday.
- **One Log button** (3): a floating button opening a menu of everything that can be logged (meal from
  a photo, describe a meal, activity, weight, waist, resting heart rate), always for the day shown.
  The per-card buttons go, except the Meals card's three quick starts (Photo, Describe, By hand).
- **Calories card** (2): the ring stays; a status chip ("On track", "Over by 120 kcal"); a "where
  today's calories came from" bar (protein, carbs, fat: data the AI already returns); the breakdown
  folds into a "How your target is worked out" row that expands.
- **Weight card** (5): trend chip ("−0.4 kg this week"), a 30-day sparkline, the progress bar with an
  estimated date ("about 12 weeks, early March"), and the waist in a tile with a **waist-to-height
  gauge** (marker against the 0.5 line); the advice moves behind an info button.
- **Activity card**: same pattern: today's activities, then resting heart rate with a 7-day sparkline.
- Big numbers with smaller units ("640 kcal", "86.0 kg"), tabular figures so they don't jump.

### 3. Logging (mockups 3, 4, 6)
- **Quick entry sheet** (4) for weight, waist and resting heart rate: a bottom sheet instead of a full
  screen, with the value large as you type or speak, a unit switch, a big microphone button, a date chip
  ("Today ▾"), the previous value for comparison, and one Save button. The full lists of past entries
  stay, reached from Trends or by tapping the card.
- **Swipe to delete with Undo** for meals, activities and readings; no confirmation dialogs. (0.1.24: on the Today cards, touch and hold instead, because a row's swipe clashed with
  swiping between cards; swipe stays in the list screens.)
- **Meal flow** (6) as three visible steps (Photo or description → Ask Claude/ChatGPT → Check and save).
  On the review step: what the AI read off the scale as a chip on the photo, gram steppers (− 250 g +)
  that update kcal, confidence in words ("Sure", "Fairly sure", "Guess: check it") with a coloured dot,
  "+ Add a food", the AI's full answer folded away, and a **bottom bar that keeps the total and
  Save meal in view**.

### 4. Trends (mockup 7)
- Period as a segmented control (30 days, 90 days, 1 year, All) and **one chart at a time** chosen
  with metric chips (Weight, Calories, Waist, Resting heart rate), with a headline figure
  ("86.0 kg, −1.9 kg in 30 days").
- Summary tiles below: average eaten, days logged, waist change, average resting heart rate.
- The day list stays as the table view, each row showing weight, waist and heart rate.

### 5. Polish and accessibility
- Motion: the ring and bars animate to new values; numbers count; the Log menu and sheets use the
  standard Material motion; predictive back.
- Haptics on save and on swipe-to-delete.
- Check at 200% font size (chips and card headers must not clip), with TalkBack, and in dark mode;
  extend `scripts/check_theme_contrast.py` to the new chip and gauge colours.
- Empty states that say what to do ("No meals yet. Tap Photo to start").

### Later (optional)
- A **home-screen widget** (kcal left, Log meal button) and a Quick Settings tile for logging a meal.

## What stays the same
All features and data; the pastel section colours and their meanings; the sideways cards; no internet
permission; the AI hand-over; backup. Only layout, navigation and controls change.

## Order of work

Each step is a 0.1.x development release, with tests and previews updated as it goes.

| Step | Contents | Size | Risk |
|---|---|---|---|
| 1 | Icons, number/unit typography, back arrows, empty states | S | Low |
| 2 | Navigation bar, Settings screen, AI link test and band check moved | M | Low: routes change, screens don't |
| 3 | Swipe to delete with Undo everywhere | S | Low |
| 4 | Quick entry sheet for weight, waist and heart rate | M | Medium: replaces three entry screens' forms |
| 5 | Log button and menu; Meals card quick starts; per-card buttons removed | M | Medium: muscle memory changes |
| 6 | Today cards redesign: icon chips, Calories split and status, Weight sparkline and gauge, Activity heart rate | L | Medium |
| 7 | Day switcher and week strip (Today works for any day) | M | Medium: touches every card's data |
| 8 | Meal flow steps and review layout | M | Medium |
| 9 | Trends: one chart at a time, tiles | M | Low |
| 10 | Motion, haptics, accessibility and dark-mode pass; overview picture and user guide | M | Low |

## Decisions (15 December 2026)
1. Navigation bar (Today, Trends, Settings) replaces the top-bar text buttons: **yes**.
2. One Log button replaces the per-card buttons; the Meals card keeps its three quick starts: **yes**.
3. Today works for any day via the week strip: **yes**.
4. Protein/carbs/fat split on the Calories card: **yes**.
