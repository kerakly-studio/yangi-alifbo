#!/usr/bin/env python3
"""Common Voice (CC0) Uzbek sentences -> new-alphabet seed lexicon.

Reads data/sentence-collector.txt (not in the repo, see README.md) and writes
  lexicon_uz_new.tsv  the 12 000 most frequent words with counts (committed)
  out/tokens.txt      one sentence per line, new alphabet (simulator input, git-ignored)
and copies the lexicon to the Android app's assets (the keyboard reads it from there).
Old -> new: o'->ö g'->ğ sh->ş ch->ç, any other apostrophe -> ʼ (U+02BC).
"""
import collections, os, re, shutil, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ALPHABET = set("abdefghijklmnopqrstuvxyzöğşçʼ")  # 28 letters + tutuq, no w/c
APOS = "‘’ʻʼ'`´ʹ′ʽ"
SEED_SIZE = 12000
MIN_COUNT = 3  # rarer words are mostly typos and names
VOWELS = set("aeiouö")


def to_new(word: str) -> str:
    for a in APOS:
        word = word.replace(a, "'")
    word = re.sub(r"([og])'", lambda m: "ö" if m.group(1) == "o" else "ğ", word)
    word = word.replace("'", "ʼ")
    return word.replace("sh", "ş").replace("ch", "ç")


def sentence_words(line: str):
    out = []
    for raw in re.findall(r"[^\W\d_]+(?:['‘’ʻʼ`´ʹ′ʽ][^\W\d_]+)*", line.lower()):
        w = to_new(raw).strip("ʼ")
        if 2 <= len(w) <= 24 and all(c in ALPHABET for c in w) and any(c in VOWELS for c in w):
            out.append(w)
    return out


def main():
    src = os.path.join(HERE, "data", "sentence-collector.txt")
    os.makedirs(os.path.join(HERE, "out"), exist_ok=True)
    counts = collections.Counter()
    sentences = 0
    with open(src, encoding="utf-8") as f, open(os.path.join(HERE, "out", "tokens.txt"), "w", encoding="utf-8") as out:
        for line in f:
            words = sentence_words(line)
            if not words:
                continue
            sentences += 1
            counts.update(words)
            out.write(" ".join(words) + "\n")
    with open(os.path.join(HERE, "lexicon_uz_new.tsv"), "w", encoding="utf-8") as f:
        for w, c in counts.most_common(SEED_SIZE):
            if c < MIN_COUNT:
                break
            f.write(f"{w}\t{c}\n")
    assets = os.path.join(HERE, "..", "..", "android", "app", "src", "main", "assets")
    if os.path.isdir(assets):
        shutil.copyfile(os.path.join(HERE, "lexicon_uz_new.tsv"), os.path.join(assets, "lexicon_uz_new.tsv"))
    total = sum(counts.values())
    print(f"sentences={sentences} tokens={total} types={len(counts)}")
    top = counts.most_common(SEED_SIZE)
    print(f"top {SEED_SIZE} cover {sum(c for _, c in top) / total:.1%} of tokens")
    print("top 15:", [w for w, _ in counts.most_common(15)])
    print("ö/ğ/ş/ç share of tokens with them:",
          {ch: round(sum(c for w, c in counts.items() if ch in w) / total, 3) for ch in "öğşç"})


if __name__ == "__main__":
    sys.exit(main())
