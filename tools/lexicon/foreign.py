#!/usr/bin/env python3
"""Builds the foreign-word guard of the automatic replacement: android/app/src/main/assets/lexicon/foreign.txt.

A word that is in neither the lexicon nor its new spelling may still be rewritten (`ishlayapmanmi` ->
`işlayapmanmi`) when the lexicon knows how it starts. English words must not be: `shop`, `check`,
`machine`, `Michael`, `don't`, `it's` keep their spelling. This list holds every English word (with its
inflections) that the sh / ch / o' / g' / apostrophe rule would change, lower case, one per line,
apostrophes as ASCII `'`. Possessives made by the affix rules (`dog's`) are left out, which halves the
file; contractions written in the dictionary itself (`it's`, `don't`) stay.

Source: SCOWL's Hunspell en_US dictionary (https://github.com/en-wl/wordlist, release assets
`hunspell-en_US-*.zip`; permissive licence, see its README_en_US.txt).

    curl -fL -o tools/lexicon/data/hunspell-en_US.zip \
      https://github.com/en-wl/wordlist/releases/download/rel-2026.02.25/hunspell-en_US-2026.02.25.zip
    unzip -o tools/lexicon/data/hunspell-en_US.zip -d tools/lexicon/data/hunspell-en_US
    python3 tools/lexicon/foreign.py
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "tools/lexicon/data/hunspell-en_US"
OUT = ROOT / "android/app/src/main/assets/lexicon/foreign.txt"

# Kept from build.py's own list: they must stay as they are whatever the dictionary says.
EXTRA = {"she", "shop", "share", "shift", "shot", "short", "cash", "chip", "chrome", "change", "champions",
         "michael", "english", "fashion", "whatsapp", "youtube", "chatgpt", "iphone", "push", "touch", "match",
         "chat", "check", "school", "tech", "coach", "sketch", "bash", "flash", "crash", "fresh", "smash",
         # Contractions the affix rules make with 's, which the loop below leaves out with the possessives.
         "it's", "that's", "he's", "she's", "let's", "what's", "there's", "here's", "who's", "where's",
         "how's", "i'm", "you're", "we're", "they're", "i've", "you've", "we've", "they've", "i'll",
         "you'll", "we'll", "i'd", "you'd", "can't", "won't", "don't", "isn't", "aren't", "wasn't", "didn't"}

APOSTROPHES = "'’ʼʻ‘`"


def parse_aff(path):
    rules = {}  # flag -> (kind, cross, [(strip, add, regex)])
    lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
    i = 0
    while i < len(lines):
        parts = lines[i].split()
        if len(parts) == 4 and parts[0] in ("SFX", "PFX") and parts[3].isdigit():
            kind, flag, cross, count = parts[0], parts[1], parts[2] == "Y", int(parts[3])
            entries = []
            for line in lines[i + 1:i + 1 + count]:
                p = line.split()
                strip = "" if p[2] == "0" else p[2]
                add = p[3].split("/")[0]
                add = "" if add == "0" else add
                cond = p[4] if len(p) > 4 else "."
                pattern = re.compile((cond + "$") if kind == "SFX" else ("^" + cond))
                entries.append((strip, add, pattern))
            rules[flag] = (kind, cross, entries)
            i += 1 + count
        else:
            i += 1
    return rules


def apply(word, rule):
    kind, _, entries = rule
    out = []
    for strip, add, pattern in entries:
        if not pattern.search(word):
            continue
        if kind == "SFX":
            if strip and not word.endswith(strip):
                continue
            out.append((word[:len(word) - len(strip)] if strip else word) + add)
        else:
            if strip and not word.startswith(strip):
                continue
            out.append(add + (word[len(strip):] if strip else word))
    return out


def expand(word, flags, rules):
    forms = {word}
    suffixed = []
    for f in flags:
        rule = rules.get(f)
        if rule and rule[0] == "SFX":
            for form in apply(word, rule):
                forms.add(form)
                if rule[1]:
                    suffixed.append(form)
    for f in flags:
        rule = rules.get(f)
        if rule and rule[0] == "PFX":
            forms.update(apply(word, rule))
            if rule[1]:
                for form in suffixed:
                    forms.update(apply(form, rule))
    return forms


def changes(word):
    """True when the old-to-new rule would rewrite the word."""
    w = word.lower()
    if "sh" in w or "ch" in w:
        return True
    return any(c in APOSTROPHES and i > 0 and w[i - 1].isalpha() for i, c in enumerate(w))


def main():
    aff = next(SOURCE.rglob("en_US.aff"), None)
    dic = next(SOURCE.rglob("en_US.dic"), None)
    if not aff or not dic:
        sys.exit(f"en_US.aff / en_US.dic not found under {SOURCE}")
    rules = parse_aff(aff)
    words = set()
    for line in dic.read_text(encoding="utf-8", errors="replace").splitlines()[1:]:
        if not line.strip():
            continue
        word, _, flags = line.partition("/")
        base = word.strip()
        for form in expand(base, flags.strip(), rules):
            if form != base and form.endswith("'s"):
                continue
            form = form.lower()
            for a in APOSTROPHES:
                form = form.replace(a, "'")
            if changes(form) and re.fullmatch(r"[a-z']+", form):
                words.add(form)
    words |= EXTRA
    OUT.write_text("\n".join(sorted(words)) + "\n", encoding="utf-8")
    print(f"{len(words)} words, {OUT.stat().st_size} bytes -> {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
