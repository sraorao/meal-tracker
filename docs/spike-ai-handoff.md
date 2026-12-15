# Spike: handing meals to Claude and ChatGPT (E1, mt-czx)

Meal Tracker has no internet access. It sends the meal photo and a written request to the
Claude or ChatGPT app on the phone, and the answer has to come back by one of three routes.
This spike checks, on a real phone, which parts of that work before meal logging (E5) is built.

## What v0.1.4 adds for the test

Today screen → **Meals** card → **AI link test**.

1. **Meal:** take a photo with the camera or choose one, and/or type or say a description.
   The photo sent is a copy: upright, at most 2048 px on the long side, re-encoded as JPEG,
   so it carries no location or other metadata.
2. **Send:** to Claude, ChatGPT, or the system share sheet. Two switches:
   - *Put the request in the message box*: adds the request as `EXTRA_TEXT` to the photo share.
   - *Also copy the request to the clipboard*: so it can be pasted if the app ignores `EXTRA_TEXT`.
3. **Get the answer back**, by any of:
   - **Clipboard:** copy the whole answer in the AI app and come back. Meal Tracker reads the
     clipboard when it resumes and again when its window regains focus (Android 10+ only allows
     reads with focus), and logs which worked. **Read clipboard now** retries by hand.
   - **Share:** use the AI app's Share on the answer and pick Meal Tracker.
   - **Paste box:** paste the answer in by hand.
4. The answer is read by `ReplyParser` and shown (total, items, scale reading).
5. Tick what you saw in the AI app, then **Copy report** or **Share report**.

The top of the screen also shows, for each AI app, its version and whether its manifest says
it accepts shared photos and text.

## Test steps

For **Claude**, then **ChatGPT**:

1. Photo of a plate on a kitchen scale, with a description such as "the plate weighs 450 g".
   Both switches on. Send.
2. Note whether the photo arrived and whether the request was already in the message box.
   If not, paste it.
3. When the answer arrives, copy it (the app's copy button on the message) and switch back
   to Meal Tracker with the recent-apps button or Back.
4. Send again, and this time use **Share** on the answer → Meal Tracker.
5. Send once with *Put the request in the message box* off.
6. Try once with **Share sheet** as the target.
7. Tick the boxes, then copy or share the report and send it back for this document.

## Findings

### Run 1: 2026-12-14, Claude, Android 16 (SDK 36)

Report from v0.1.4:

```text
Claude: version 1.261211.51; takes photos: yes, takes text: yes
ChatGPT: not installed
18:12:45  Photo from camera: 1536×2048, 752.1 KB
18:13:05  Sent to Claude: photo yes, prompt in intent yes, prompt copied yes
18:13:49  clipboard (on resume): empty or not readable
18:13:49  clipboard (on window focus): 180 chars → JSON: 0 kcal
18:14:53  clipboard (button): 180 chars → JSON: 0 kcal
18:15:17  paste box: 180 chars → JSON: 0 kcal
Seen in Claude: photo arrived; prompt NOT in the message box; had to paste the prompt.
Answer copied with the code block copy button. Test photo was a lawn (no food), so 0 kcal is correct.
Share of the reply to Meal Tracker: user could not find a share option.
```

| Question | Claude | ChatGPT |
|---|---|---|
| App version | 1.261211.51 | not installed |
| Accepts a shared photo (`setPackage`)? | Yes | |
| Request in `EXTRA_TEXT` appears in the message box? | **No**: dropped when a photo is shared | |
| Clipboard readable on resume / on focus? | **Resume: no. Focus: yes** (Android 16) | |
| Answer includes the JSON block? | Yes. Copied with the code block's copy button (180 characters, JSON only); 0 kcal is correct, as the test photo was a lawn | |
| Share of the answer to Meal Tracker offered? | No share option found; not needed | |
| Shared answer arrives intact (JSON included)? | Not tested | |
| Scale reading read correctly? | Read as 43 g in run 2 (to be confirmed against the display) | |

### Run 2: 2026-12-14, Claude, food on a kitchen scale (v0.1.4)

```text
20:42:52  Photo from camera: 1536×2048, 485.5 KB
20:43:07  Sent to Claude: photo yes, prompt in intent yes, prompt copied yes
20:43:41  clipboard (on resume): empty or not readable
20:43:41  clipboard (on window focus): still holds our prompt (reply not copied yet)
20:44:06  clipboard (on resume): empty or not readable
20:44:06  clipboard (on window focus): 309 chars → JSON: 161 kcal, 1 item, scale 43 g
20:44:15  paste box: 309 chars → JSON: 161 kcal, 1 item, scale 43 g
Seen in Claude: photo arrived; prompt not in the message box; had to paste it.
```

- The whole round trip worked: the code-block copy was picked up automatically on return.
- Returning before copying the answer was recognised correctly ("still holds our prompt"),
  and the next return picked up the answer.
- Claude reported a scale reading of 43 g. Whether this matches the display is to be confirmed by the user.
- Confirms run 1: the clipboard can never be read on resume, but always can on focus.

### What this settles

- Sharing the photo straight to Claude with `setPackage` works.
- Claude ignores `EXTRA_TEXT` alongside an image, so the request must go on the clipboard and
  the user pastes it. Meal Tracker should say so at the moment of sending.
- The clipboard can be read when the window regains focus, but not at `ON_RESUME`. E5 reads it on focus.

- Copying just the code block works well: the JSON is all the app needs.

## Decisions for E5

1. **Always copy the request to the clipboard** when sending, and say so: "Paste the request in
   Claude, then copy the code block of the answer and come back." `EXTRA_TEXT` is still sent,
   in case another app or version uses it.
2. **Read the clipboard when the window regains focus** (not on resume). The paste box stays
   as a fallback. The share-in route stays, but nothing depends on it.
3. **An answer with 0 kcal and no items means "no food found"**: show that clearly instead of
   offering to save a 0 kcal meal.
4. **Support both Claude and ChatGPT.** ChatGPT is untested because it isn't installed; it uses
   the same routes, and the AI link test screen stays in the app so it can be checked later.
   *Checked on the phone, 15 December 2026:* ChatGPT works, and more smoothly than Claude. The
   photo and request arrive already filled in, and the copied answer is read from the clipboard
   as soon as Meal Tracker is back in front, with nothing to paste.
