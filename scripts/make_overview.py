"""Builds docs/images/overview.png: the five Today cards with captions, for new users.

Render the previews first, then run with a Python that has Pillow:
  android --no-metrics preview render "?:app" --fqn=app.mealtracker.ui.home.HomeScreenKt.HomePreview --output=<dir>
  python scripts/make_overview.py <dir>/app/mealtracker/ui/home/HomeScreenKt docs/images/overview.png
"""
import sys, textwrap
from PIL import Image, ImageDraw, ImageFont
src, out = sys.argv[1], sys.argv[2]
R = '/usr/share/fonts/truetype/roboto/unhinted/RobotoTTF/'
def f(style, size): return ImageFont.truetype(R + f'Roboto-{style}.ttf', size)
BG = (250, 247, 242); INK = (33, 30, 28); MUTED = (95, 90, 85)
files = [f'{src}/HomePreview_ac5de255_4294936f_{i}.png' for i in range(5)]
shots = [Image.open(p).convert('RGB') for p in files]
# Accent colour of each card = its selected tab (sampled from the render).
acc = []
for i, s in enumerate(shots):
    # find the darkest saturated pixel along the tab row
    y = 280; best = None
    for x in range(0, s.width, 4):
        p = s.getpixel((x, y))
        sat = max(p) - min(p)
        if sat > 60 and sum(p) < 400 and (best is None or sum(p) < sum(best)): best = p
    acc.append(best or INK)
pastel = [s.getpixel((200, 520)) for s in shots]

W_SHOT, GAP = 440, 44
cols = 5; W = cols * W_SHOT + (cols + 1) * GAP
scaled = [s.resize((W_SHOT, round(s.height * W_SHOT / s.width)), Image.LANCZOS) for s in shots]
H_SHOT = max(s.height for s in scaled)
HEAD, CAP, FLOW, FOOT = 210, 300, 330, 110
H = HEAD + CAP + H_SHOT + FLOW + FOOT
im = Image.new('RGB', (W, H), BG); d = ImageDraw.Draw(im)

d.text((GAP, 50), 'Meal Tracker', font=f('Bold', 72), fill=INK)
d.text((GAP, 140), 'The Today screen is five cards. Swipe sideways, or tap the coloured tabs, to move between them.',
       font=f('Regular', 34), fill=MUTED)

titles = ['Meals', 'Calories', 'Activity', 'Weight', 'History']
caps = [
    'Snap your plate (a kitchen scale in the photo is read too), or type or speak a description. Claude or ChatGPT estimates the calories.',
    'What you can still eat today. The target comes from your height, weight, age and goal, plus today\'s activity. Each step is shown.',
    'Type or say what you did, e.g. "40 minutes brisk walking", or tap a preset. Band steps, workouts and resting heart rate come in too.',
    'Type or say your weight (kg, lb or stone) and waist (cm or inches). See progress to your target and your waist-to-height ratio.',
    'Weight, calories, waist and resting heart rate over 30 days. Tap a chart for 90 days, a year or all time, and every day\'s meals.',
]
for i in range(cols):
    x = GAP + i * (W_SHOT + GAP); y = HEAD
    r = 30
    d.ellipse((x, y, x + 2 * r, y + 2 * r), fill=acc[i])
    n = str(i + 1); fn = f('Bold', 34)
    tw = d.textlength(n, font=fn); d.text((x + r - tw / 2, y + 9), n, font=fn, fill='white')
    d.text((x + 2 * r + 16, y + 6), titles[i], font=f('Bold', 44), fill=acc[i])
    ty = y + 84
    for line in textwrap.wrap(caps[i], 33):
        d.text((x, ty), line, font=f('Regular', 27), fill=INK); ty += 36
    # screenshot with a rounded frame
    s = scaled[i]; sy = HEAD + CAP
    mask = Image.new('L', s.size, 0); ImageDraw.Draw(mask).rounded_rectangle((0, 0, s.width - 1, s.height - 1), 36, fill=255)
    shadow = (x - 3, sy - 3, x + s.width + 3, sy + s.height + 3)
    d.rounded_rectangle(shadow, 39, fill=(215, 208, 200))
    im.paste(s, (x, sy), mask)

# How a meal is logged
fy = HEAD + CAP + H_SHOT + 60
d.text((GAP, fy), 'Logging a meal', font=f('Bold', 44), fill=INK)
steps = ['Take a photo, or type or speak what you ate',
         'The app sends it to Claude or ChatGPT on your phone',
         'Copy the answer and come back to Meal Tracker',
         'Check the foods and portions; fix anything',
         'Saved. Today\'s calories update straight away']
bw = (W - 2 * GAP - 4 * 50) / 5; by = fy + 80; bh = 150
for i, t in enumerate(steps):
    bx = GAP + i * (bw + 50)
    d.rounded_rectangle((bx, by, bx + bw, by + bh), 28, fill=pastel[0] if i in (0, 4) else (235, 230, 224))
    d.text((bx + 24, by + 18), str(i + 1), font=f('Bold', 34), fill=acc[0])
    ty = by + 18
    for line in textwrap.wrap(t, 26):
        d.text((bx + 70, ty + 4), line, font=f('Medium', 28), fill=INK); ty += 38
    if i < 4:
        ax = bx + bw + 10; ay = by + bh / 2
        d.polygon([(ax, ay - 14), (ax + 30, ay), (ax, ay + 14)], fill=MUTED)

# Footer
fy2 = H - FOOT + 20
d.line((GAP, fy2 - 20, W - GAP, fy2 - 20), fill=(220, 214, 206), width=2)
d.text((GAP, fy2), 'Everything stays on your phone: the app has no internet access, and it backs itself up to a folder you choose.',
       font=f('Regular', 30), fill=MUTED)
d.text((GAP, fy2 + 42), 'All figures shown are made-up examples.', font=f('Italic', 26), fill=MUTED)
im.save(out, optimize=True)
print(im.size, acc)
