#!/usr/bin/env python3
"""Generate app/src/main/assets/met_activities.json.

Source: 2024 Adult Compendium of Physical Activities (https://pacompendium.com), category
pages read on 2026-12-14. Codes and MET values are copied from the site; names are shortened
for display and keywords are added so typed or spoken descriptions can be matched.

Citation: Herrmann SD, Willis EA, Ainsworth BE, et al. 2024 Adult Compendium of Physical
Activities: a third update of the energy costs of human activities.
J Sport Health Sci. 2024;13(1):6-12.

Usage: python3 scripts/build_met_activities.py
Each row: (code, MET, display name, category, extra keywords). Words in the display name are
also matched, so keywords only need synonyms, colloquial terms and intensity words.
"""
import json
from pathlib import Path

ROWS = [
    # Walking
    ("17160", 3.5, "Walking for pleasure", "Walking", ["walk", "stroll", "leisurely", "wander"]),
    ("17270", 4.0, "Walking to work or class", "Walking", ["walk", "commute", "work", "school", "office"]),
    ("17190", 3.8, "Walking, moderate pace (2.8–3.4 mph)", "Walking", ["walk", "moderate", "normal", "average"]),
    ("17200", 4.8, "Walking, brisk (3.5–3.9 mph)", "Walking", ["walk", "brisk", "exercise", "power", "quick"]),
    ("17220", 5.5, "Walking, very brisk (4.0–4.4 mph)", "Walking", ["walk", "very brisk", "fast", "power walk"]),
    ("17230", 7.0, "Walking, very, very brisk (4.5–4.9 mph)", "Walking", ["walk", "race walk", "very fast"]),
    ("17165", 3.0, "Walking the dog", "Walking", ["walk", "dog", "dogs"]),
    ("17100", 3.8, "Walking with a pushchair or children", "Walking", ["walk", "pram", "pushchair", "stroller", "buggy", "kids", "children"]),
    ("17302", 4.3, "Nordic walking", "Walking", ["walk", "nordic", "poles"]),
    ("17352", 3.5, "Treadmill walking, slow (2.5–2.9 mph)", "Walking", ["treadmill", "walk", "slow"]),
    ("17358", 4.8, "Treadmill walking, brisk (3.5–3.9 mph)", "Walking", ["treadmill", "walk", "brisk"]),
    ("17361", 5.8, "Treadmill walking, very brisk (4.0–4.4 mph)", "Walking", ["treadmill", "walk", "fast", "very brisk"]),
    ("17367", 8.3, "Treadmill walking, very fast (5.0–5.5 mph)", "Walking", ["treadmill", "walk", "very fast"]),
    ("17131", 6.8, "Stair climbing", "Walking", ["stairs", "steps", "climb", "stair"]),
    ("17134", 9.3, "Stair climbing, fast", "Walking", ["stairs", "steps", "climb", "stair", "fast"]),
    ("17070", 3.5, "Walking down stairs", "Walking", ["stairs", "descend", "down"]),
    # Running
    ("12010", 6.0, "Jog/walk combination", "Running", ["jog", "walk", "couch to 5k", "c25k", "run walk"]),
    ("12020", 7.5, "Jogging", "Running", ["jog", "jogging"]),
    ("12025", 4.8, "Jogging on the spot", "Running", ["jog", "in place", "spot"]),
    ("12028", 6.5, "Running, 13 min/mile (4 mph)", "Running", ["run", "slow", "very slow"]),
    ("12029", 7.8, "Running, slow (4.3–4.8 mph)", "Running", ["run", "slow", "easy"]),
    ("12050", 9.3, "Running, 10 min/mile (6 mph)", "Running", ["run", "10 min mile", "moderate", "10k"]),
    ("12060", 10.5, "Running, 9 min/mile (6.7 mph)", "Running", ["run", "9 min mile"]),
    ("12080", 11.8, "Running, 8 min/mile (7.5 mph)", "Running", ["run", "8 min mile", "fast"]),
    ("12090", 12.0, "Running, 7.5 min/mile (8 mph)", "Running", ["run", "fast"]),
    ("12120", 14.8, "Running, 6 min/mile (10 mph)", "Running", ["run", "very fast", "race"]),
    ("12130", 16.8, "Running, 5.5 min/mile (11 mph)", "Running", ["run", "sprint", "very fast"]),
    ("12145", 10.5, "Running", "Running", ["run", "running", "ran", "parkrun"]),
    ("12170", 15.0, "Running up stairs", "Running", ["run", "stairs", "steps"]),
    ("12200", 13.3, "Running a marathon", "Running", ["marathon", "race", "run"]),
    # Cycling
    ("01010", 4.0, "Cycling, leisurely (<10 mph)", "Cycling", ["cycle", "bike", "bicycle", "leisurely", "slow", "easy"]),
    ("01011", 6.8, "Cycling to or from work", "Cycling", ["cycle", "bike", "bicycle", "commute", "work"]),
    ("01014", 7.0, "Cycling", "Cycling", ["cycle", "bike", "bicycle", "biking", "ride"]),
    ("01015", 4.3, "Cycling, easy pace", "Cycling", ["cycle", "bike", "easy", "gentle"]),
    ("01016", 7.0, "Cycling, moderate pace", "Cycling", ["cycle", "bike", "moderate"]),
    ("01017", 9.0, "Cycling, vigorous pace", "Cycling", ["cycle", "bike", "vigorous", "hard", "fast"]),
    ("01030", 8.0, "Cycling, 12–13.9 mph", "Cycling", ["cycle", "bike", "road"]),
    ("01040", 10.0, "Cycling, 14–15.9 mph, fast", "Cycling", ["cycle", "bike", "road", "fast"]),
    ("01050", 12.0, "Cycling, 16–19 mph, racing", "Cycling", ["cycle", "bike", "racing", "race", "very fast"]),
    ("01009", 8.5, "Mountain biking", "Cycling", ["mountain", "mtb", "bike", "trail"]),
    ("01080", 6.8, "E-bike, without assistance", "Cycling", ["ebike", "e-bike", "electric bike"]),
    ("01200", 6.8, "Exercise bike", "Cycling", ["stationary", "exercise bike", "static bike", "indoor", "turbo", "peloton"]),
    ("01220", 6.0, "Exercise bike, 90–100 W", "Cycling", ["stationary", "exercise bike", "watts"]),
    ("01270", 9.0, "Spin class", "Cycling", ["spin", "spinning", "rpm", "class", "peloton"]),
    ("01305", 8.8, "Cycling intervals (HIIT)", "Cycling", ["cycle", "bike", "hiit", "intervals"]),
    # Gym and exercise
    ("02000", 7.3, "Aerobics", "Exercise", ["aerobics", "aerobic", "workout"]),
    ("02005", 4.8, "Aerobics, low impact", "Exercise", ["aerobics", "low impact"]),
    ("02006", 8.0, "Aerobics, high impact", "Exercise", ["aerobics", "high impact", "step"]),
    ("02020", 7.5, "Calisthenics, vigorous (press-ups, burpees)", "Exercise", ["calisthenics", "pushups", "press ups", "sit ups", "pull ups", "jumping jacks", "star jumps", "burpees", "battle ropes"]),
    ("02034", 3.5, "Circuit training, light", "Exercise", ["circuit", "circuits", "light"]),
    ("02040", 7.5, "Circuit training", "Exercise", ["circuit", "circuits", "kettlebell", "kettlebells", "crossfit"]),
    ("02048", 5.0, "Cross-trainer (elliptical), moderate", "Exercise", ["elliptical", "cross trainer", "crosstrainer"]),
    ("02049", 9.0, "Cross-trainer (elliptical), vigorous", "Exercise", ["elliptical", "cross trainer", "vigorous", "hard"]),
    ("02050", 6.0, "Weightlifting, vigorous", "Exercise", ["weights", "weightlifting", "lifting", "powerlifting", "bodybuilding", "heavy"]),
    ("02054", 3.5, "Weight training", "Exercise", ["weights", "weight training", "resistance", "lifting", "strength", "gym", "dumbbells"]),
    ("02057", 6.5, "Bodyweight exercises, high intensity", "Exercise", ["bodyweight", "squats", "lunges", "crunches"]),
    ("02060", 5.5, "Gym workout", "Exercise", ["gym", "health club", "workout"]),
    ("02062", 7.8, "Fitness class", "Exercise", ["class", "fitness class", "bootcamp", "boot camp", "conditioning"]),
    ("02064", 3.8, "Home exercise", "Exercise", ["home workout", "exercise", "video"]),
    ("02068", 11.0, "Skipping (jump rope)", "Exercise", ["skipping", "skip", "jump rope", "rope"]),
    ("02070", 7.3, "Rowing machine, vigorous", "Exercise", ["rowing", "rower", "erg", "ergometer", "row", "vigorous"]),
    ("02071", 5.0, "Rowing machine, moderate (<100 W)", "Exercise", ["rowing", "rower", "erg", "row", "moderate"]),
    ("02073", 11.0, "Rowing machine, 150–199 W", "Exercise", ["rowing", "rower", "erg", "hard"]),
    ("02074", 14.0, "Rowing machine, 200 W or more", "Exercise", ["rowing", "rower", "erg", "very hard"]),
    ("02105", 2.8, "Pilates", "Exercise", ["pilates", "reformer"]),
    ("02150", 2.3, "Yoga, Hatha", "Exercise", ["yoga", "hatha", "gentle"]),
    ("02153", 8.0, "Yoga, high intensity", "Exercise", ["yoga", "power yoga", "ashtanga", "hot yoga", "intense"]),
    ("02185", 2.7, "Yoga, Vinyasa", "Exercise", ["yoga", "vinyasa", "flow"]),
    ("02210", 7.0, "HIIT, moderate", "Exercise", ["hiit", "intervals", "high intensity"]),
    ("02214", 11.0, "HIIT, vigorous (Tabata, burpees)", "Exercise", ["hiit", "tabata", "burpees", "mountain climbers", "vigorous"]),
    ("02310", 6.5, "Zumba", "Exercise", ["zumba", "dance fitness"]),
    ("02101", 2.3, "Stretching", "Exercise", ["stretch", "stretching", "mobility", "cool down"]),
    # Dancing
    ("03010", 5.0, "Ballet, modern or jazz dance class", "Dancing", ["ballet", "modern", "dance", "class"]),
    ("03014", 4.8, "Tap dancing", "Dancing", ["tap", "dance"]),
    ("03030", 5.5, "Ballroom dancing, fast", "Dancing", ["ballroom", "dance", "fast", "jive", "quickstep"]),
    ("03040", 3.0, "Ballroom dancing, slow", "Dancing", ["ballroom", "dance", "waltz", "foxtrot", "slow", "tango", "rumba"]),
    ("03042", 6.0, "Social dancing (waltz, swing, cha-cha)", "Dancing", ["dance", "dancing", "swing", "cha cha", "social"]),
    ("03031", 9.8, "Dancing, vigorous (club, folk, line, ceilidh)", "Dancing", ["dance", "dancing", "club", "disco", "folk", "line dancing", "ceilidh", "irish"]),
    ("03078", 4.5, "Jazz dancing", "Dancing", ["jazz", "dance"]),
    ("03090", 4.8, "Salsa dancing", "Dancing", ["salsa", "dance", "bachata"]),
    # Sports
    ("15020", 7.0, "Badminton, competitive", "Sports", ["badminton", "competitive", "match"]),
    ("15030", 5.5, "Badminton, social", "Sports", ["badminton", "social"]),
    ("15040", 8.0, "Basketball, game", "Sports", ["basketball", "game", "match"]),
    ("15055", 7.5, "Basketball", "Sports", ["basketball", "hoops"]),
    ("15210", 8.0, "American football, competitive", "Sports", ["american football", "gridiron"]),
    ("15255", 4.5, "Golf", "Sports", ["golf"]),
    ("15265", 4.3, "Golf, walking and carrying clubs", "Sports", ["golf", "walking", "carrying"]),
    ("15290", 3.5, "Golf, using a buggy", "Sports", ["golf", "buggy", "cart"]),
    ("15350", 7.8, "Hockey (field)", "Sports", ["hockey", "field"]),
    ("15360", 8.0, "Ice hockey", "Sports", ["ice hockey"]),
    ("15460", 8.0, "Lacrosse", "Sports", ["lacrosse"]),
    ("15520", 10.0, "Racquetball, competitive", "Sports", ["racquetball"]),
    ("15533", 8.0, "Rock or mountain climbing", "Sports", ["climbing", "climb", "rock", "mountain", "mountaineering"]),
    ("15534", 8.8, "Bouldering", "Sports", ["bouldering", "boulder", "climbing"]),
    ("15537", 5.8, "Rock climbing, easy to moderate", "Sports", ["climbing", "climbing wall", "indoor climbing", "easy"]),
    ("15550", 12.3, "Skipping, fast (120–160 skips/min)", "Sports", ["skipping", "jump rope", "fast"]),
    ("15552", 8.3, "Skipping, slow", "Sports", ["skipping", "jump rope", "slow"]),
    ("15560", 8.3, "Rugby, competitive", "Sports", ["rugby", "union", "league", "match"]),
    ("15562", 6.3, "Touch rugby", "Sports", ["rugby", "touch", "tag"]),
    ("15591", 7.5, "Rollerblading", "Sports", ["rollerblading", "inline skating", "roller skating", "skating"]),
    ("15605", 9.5, "Football (soccer), competitive", "Sports", ["football", "soccer", "match", "competitive"]),
    ("15610", 7.0, "Football (soccer), casual", "Sports", ["football", "soccer", "kickabout", "five a side", "5 a side", "casual"]),
    ("15615", 3.5, "Walking football", "Sports", ["walking football"]),
    ("15620", 5.0, "Softball, baseball or rounders", "Sports", ["softball", "baseball", "rounders"]),
    ("15652", 7.3, "Squash", "Sports", ["squash"]),
    ("15660", 4.0, "Table tennis", "Sports", ["table tennis", "ping pong"]),
    ("15675", 6.8, "Tennis", "Sports", ["tennis"]),
    ("15676", 8.0, "Tennis, competitive", "Sports", ["tennis", "competitive", "match"]),
    ("15685", 4.5, "Tennis, doubles", "Sports", ["tennis", "doubles"]),
    ("15690", 8.0, "Tennis, singles", "Sports", ["tennis", "singles"]),
    ("15720", 3.0, "Volleyball, casual", "Sports", ["volleyball", "casual"]),
    ("15725", 8.0, "Beach volleyball", "Sports", ["volleyball", "beach"]),
    ("15457", 7.3, "Kickboxing", "Sports", ["kickboxing", "boxing", "martial arts"]),
    # Water
    ("18240", 5.8, "Swimming, front crawl, slow", "Water", ["swim", "swimming", "swam", "lengths", "laps", "front crawl", "freestyle", "slow", "leisurely"]),
    ("18230", 9.8, "Swimming, front crawl, fast", "Water", ["swim", "swimming", "lengths", "laps", "front crawl", "freestyle", "fast", "vigorous"]),
    ("18290", 8.0, "Swimming, front crawl, medium", "Water", ["swim", "swimming", "lengths", "crawl", "medium"]),
    ("18255", 4.8, "Swimming, backstroke", "Water", ["swim", "backstroke"]),
    ("18260", 10.3, "Swimming, breaststroke (training)", "Water", ["swim", "breaststroke", "training"]),
    ("18350", 3.5, "Treading water", "Water", ["treading water", "tread", "pool"]),
    ("18355", 5.5, "Aqua aerobics", "Water", ["aqua aerobics", "water aerobics", "aquafit", "aqua"]),
    ("18358", 7.5, "Aqua aerobics, high intensity", "Water", ["aqua aerobics", "water aerobics", "aqua", "intense"]),
    ("18366", 9.8, "Water jogging / aqua running", "Water", ["aqua jogging", "water running", "aqua running"]),
    ("18224", 6.5, "Stand-up paddleboarding", "Water", ["paddleboard", "paddleboarding", "sup", "paddle"]),
    ("18100", 5.0, "Kayaking or canoeing", "Water", ["kayak", "kayaking", "canoe", "canoeing", "paddle"]),
    ("18440", 10.3, "Aqua cycling", "Water", ["aqua cycling", "aqua spin"]),
    # Winter
    ("19075", 7.0, "Skiing", "Winter", ["ski", "skiing"]),
    ("19150", 4.3, "Downhill skiing or snowboarding, light", "Winter", ["ski", "skiing", "snowboard", "downhill", "light", "easy"]),
    ("19160", 6.3, "Downhill skiing or snowboarding, moderate", "Winter", ["ski", "skiing", "snowboard", "downhill", "piste"]),
    ("19170", 8.0, "Downhill skiing or snowboarding, vigorous", "Winter", ["ski", "skiing", "snowboard", "downhill", "vigorous", "hard"]),
    ("19201", 7.5, "Snowboarding", "Winter", ["snowboard", "snowboarding"]),
    ("19080", 6.8, "Cross-country skiing, slow", "Winter", ["cross country", "nordic", "ski", "slow"]),
    ("19090", 8.5, "Cross-country skiing, moderate", "Winter", ["cross country", "nordic", "ski", "langlauf"]),
    ("19100", 11.3, "Cross-country skiing, vigorous", "Winter", ["cross country", "nordic", "ski", "fast", "vigorous"]),
    ("19020", 5.5, "Ice skating, gentle", "Winter", ["ice skating", "skating", "skate", "gentle"]),
    ("19030", 7.0, "Ice skating", "Winter", ["ice skating", "skating", "skate"]),
    ("19180", 7.0, "Sledging", "Winter", ["sledge", "sledging", "sled", "toboggan"]),
    ("19190", 5.3, "Snowshoeing", "Winter", ["snowshoe", "snowshoeing"]),
    ("19252", 5.3, "Shovelling snow", "Winter", ["snow", "shovel", "shovelling", "shoveling"]),
    ("19254", 7.5, "Shovelling snow, vigorous", "Winter", ["snow", "shovel", "shovelling", "vigorous", "heavy"]),
    # Home
    ("05030", 3.3, "Housework / cleaning", "Home", ["housework", "cleaning", "clean", "tidying", "chores", "dusting"]),
    ("05010", 3.3, "Sweeping floors", "Home", ["sweep", "sweeping", "floor"]),
    ("05021", 3.5, "Mopping", "Home", ["mop", "mopping", "floor"]),
    ("05022", 3.3, "Cleaning windows", "Home", ["windows", "window cleaning"]),
    ("05020", 3.5, "Heavy cleaning (washing the car, garage)", "Home", ["car", "wash car", "garage", "heavy cleaning"]),
    ("05130", 3.5, "Scrubbing floors or bathroom", "Home", ["scrub", "scrubbing", "bathroom", "bath"]),
    ("05043", 3.0, "Vacuuming", "Home", ["vacuum", "vacuuming", "hoover", "hoovering"]),
    ("05035", 3.3, "Kitchen work (cooking and clearing up)", "Home", ["kitchen", "cooking", "dishes", "clearing up"]),
    ("05049", 3.5, "Cooking", "Home", ["cook", "cooking", "baking", "food prep"]),
    ("05041", 2.0, "Washing up", "Home", ["washing up", "dishes", "wash dishes"]),
    ("05070", 1.8, "Ironing", "Home", ["iron", "ironing"]),
    ("05092", 4.0, "Laundry", "Home", ["laundry", "washing", "clothes"]),
    ("05100", 3.0, "Making beds, changing sheets", "Home", ["bed", "beds", "sheets", "linen"]),
    ("05060", 3.3, "Food shopping", "Home", ["shopping", "groceries", "supermarket"]),
    ("05120", 5.8, "Moving furniture or boxes", "Home", ["moving", "furniture", "boxes", "carrying", "house move"]),
    ("05150", 9.0, "Carrying boxes or furniture upstairs", "Home", ["moving", "upstairs", "boxes", "furniture", "carrying"]),
    ("05180", 5.8, "Playing actively with children", "Home", ["playing", "children", "kids", "running around"]),
    ("05186", 3.5, "Childcare (dressing, bathing, feeding)", "Home", ["childcare", "baby", "children", "kids", "bathing", "feeding"]),
    # Garden
    ("08245", 3.8, "Gardening", "Garden", ["garden", "gardening", "allotment", "planting"]),
    ("08095", 5.5, "Mowing the lawn (walking)", "Garden", ["mow", "mowing", "lawn", "grass", "cutting grass"]),
    ("08125", 4.5, "Mowing with a power mower", "Garden", ["mow", "mowing", "lawn", "power mower", "petrol mower"]),
    ("08110", 6.0, "Mowing with a hand mower", "Garden", ["mow", "mowing", "lawn", "hand mower", "push mower"]),
    ("08100", 2.5, "Mowing with a ride-on mower", "Garden", ["mow", "ride on", "riding mower", "tractor"]),
    ("08160", 4.0, "Raking leaves or lawn", "Garden", ["rake", "raking", "leaves"]),
    ("08050", 5.0, "Digging", "Garden", ["dig", "digging", "spade", "compost", "composting"]),
    ("08052", 7.3, "Digging, vigorous", "Garden", ["dig", "digging", "heavy", "vigorous"]),
    ("08240", 4.5, "Weeding", "Garden", ["weed", "weeding", "hoeing"]),
    ("08230", 4.0, "Watering the garden", "Garden", ["water", "watering", "hose"]),
    ("08020", 6.5, "Chopping or splitting logs", "Garden", ["chop", "chopping", "wood", "logs", "axe"]),
    ("08261", 4.0, "Yard or garden work", "Garden", ["yard", "garden work", "outdoor jobs", "hedge", "trimming"]),
    ("08200", 6.0, "Shovelling (snow or earth)", "Garden", ["shovel", "shovelling", "shoveling"]),
]


def main() -> None:
    codes = [r[0] for r in ROWS]
    assert len(codes) == len(set(codes)), "duplicate code"
    out = {
        "source": "2024 Adult Compendium of Physical Activities, https://pacompendium.com",
        "citation": (
            "Herrmann SD, Willis EA, Ainsworth BE, et al. 2024 Adult Compendium of Physical "
            "Activities: a third update of the energy costs of human activities. "
            "J Sport Health Sci. 2024;13(1):6-12."
        ),
        "activities": [
            {"code": c, "met": m, "name": n, "category": cat, "keywords": kw}
            for c, m, n, cat, kw in ROWS
        ],
    }
    path = Path(__file__).resolve().parent.parent / "app/src/main/assets/met_activities.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(out, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"Wrote {len(ROWS)} activities to {path}")


if __name__ == "__main__":
    main()
