# adaptive_touch_sim

Simulation for the "Aqlli bosish" (adaptive touch zones) feature, see `../../ADAPTIVE_TOUCH_PLAN.md`.
Nothing here is part of the apps.

## Lexicon source

Seed word list for the new Uzbek alphabet, built from the **Mozilla Common Voice Uzbek sentences
(CC0)**: <https://github.com/common-voice/common-voice/blob/main/server/data/uz/sentence-collector.txt>.
Words are transliterated from the old Latin alphabet (`oʻ→ö`, `gʻ→ğ`, `sh→ş`, `ch→ç`, other
apostrophes → `ʼ`), lowercased, filtered (letters of the new alphabet only, 2–24 letters, at least
one vowel, no digits) and the 12 000 most frequent words seen at least 3 times are kept.

## Commands

The raw corpus is not in the repo (`data/` is git-ignored). Download it once:

```bash
mkdir -p tools/adaptive_touch_sim/data && curl -o tools/adaptive_touch_sim/data/sentence-collector.txt https://raw.githubusercontent.com/common-voice/common-voice/main/server/data/uz/sentence-collector.txt
```

Build the lexicon (writes `lexicon_uz_new.tsv`, committed, and `out/tokens.txt`, git-ignored):

```bash
python3 tools/adaptive_touch_sim/build_lexicon.py
```

Run the A/B simulation (needs `out/tokens.txt`, so run the build first):

```bash
LAM=2 MASS=20000 N_TEST=10000 python3 tools/adaptive_touch_sim/sim.py table
python3 tools/adaptive_touch_sim/sim.py tune
```

Python 3 standard library only. `RESULTS.md` has the chosen constants and assumptions,
`results_table.txt` the full table.
