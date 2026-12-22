#!/usr/bin/env python3
"""Builds the keyboard's lexicon (words + next words, new Uzbek alphabet) and its report.

Sources, downloaded into data/ (git-ignored, see README.md):
  data/uz-crawl/*.parquet   tahrirchi/uz-crawl (Apache-2.0): telegram_blogs + 2 news shards
  data/uz-news/*.parquet    MLDataScientist/Uzbek_news_dataset (CC BY 4.0)
  ../adaptive_touch_sim/out/tokens.txt   Common Voice sentences (CC0), from build_lexicon.py

Writes android/app/src/main/assets/lexicon/uz.bin (format: SUGGESTIONS_PLAN.md) and REPORT.md.
Needs pyarrow and numpy. Usage: python3 build.py [--keep-tokens] [--reuse-tokens]
"""
import argparse
import collections
import glob
import hashlib
import math
import multiprocessing
import os
import re
import shutil
import struct

import numpy as np
import pyarrow.parquet as pq

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, "data")
TOKENS = os.path.join(DATA, "tokens")
ASSET = os.path.join(HERE, "..", "..", "android", "app", "src", "main", "assets", "lexicon", "uz.bin")
COMMON_VOICE = os.path.join(HERE, "..", "adaptive_touch_sim", "out", "tokens.txt")

VOCAB_SIZE = 60_000
MIN_COUNT = 5
NEXT_PER_WORD = 8
MIN_BIGRAM = 3
MAX_LENGTH = 24
CAPITAL_SHARE = 0.8
# Identical sentences at least this long are boilerplate or reposts: only the first one counts.
DEDUPE_TOKENS = 6
# People type chat, not news: the conversational sources count this many times when words and next
# words are ranked. The minimum counts stay in real occurrences.
CHAT_WEIGHT = 3
CHAT_MARK = "-chat"

BREAK = "|"
TUTUQ = "ʼ"
ALPHABET = set("abdefghijklmnopqrstuvxyzöğşç" + TUTUQ)
VOWELS = set("aeiouö")
NO_VOWEL_WORDS = {"mln", "mlrd", "trln"}
ONE_LETTER_WORDS = {"u"}

APOSTROPHES = str.maketrans({c: "'" for c in "‘’ʻʼ`´ʹ′ʽ"})
SENTENCES = re.compile(r"(?<=[.!?…])\s+|[\r\n]+")
CYRILLIC = re.compile(r"[Ѐ-ӿ]")
INVISIBLE = re.compile(r"[­​-‏⁠﻿]")
JUNK_CHUNK = re.compile(r"\d|@|#|://|www\.|\w\.(?:uz|com|ru|net|org|me|tv)\b", re.IGNORECASE)
WORD = re.compile(r"[^\W\d_](?:[^\W\d_]|')*")
OG = re.compile(r"([OoGg])'")
SH = re.compile(r"[Ss][Hh]")
CH = re.compile(r"[Cc][Hh]")
FOUR = re.compile(r"(.)\1\1\1")
# Foreign words that keep their own spelling ("Google Chrome", "school") must not end up in the
# list as "Çrome": the keyboard would then force that on whoever types the name. The patterns are
# ones no Uzbek word starts with ("sçyot" and "asosçi" stay).
FOREIGN = re.compile(r"^(?:chr|sch(?:oo|ol|mi|ar|we|ne|ri|ul)|tech|deutsch)", re.IGNORECASE)
# English words that the sh / ch rule would turn into something that looks like a word.
FOREIGN_WORDS = {"she", "shop", "share", "shift", "shot", "short", "cash", "chip", "chrome",
                 "change", "champions", "michael", "english", "fashion"}
OG_NEW = {"O": "Ö", "o": "ö", "G": "Ğ", "g": "ğ"}


def to_new(word):
    """Old Latin -> new alphabet, keeping the case. [word] has ASCII apostrophes only."""
    word = OG.sub(lambda m: OG_NEW[m.group(1)], word)
    word = word.replace("'", TUTUQ)
    word = SH.sub(lambda m: "Ş" if m.group(0)[0] == "S" else "ş", word)
    return CH.sub(lambda m: "Ç" if m.group(0)[0] == "C" else "ç", word)


def valid(lower):
    if not 1 <= len(lower) <= MAX_LENGTH or (len(lower) == 1 and lower not in ONE_LETTER_WORDS):
        return False
    if not ALPHABET.issuperset(lower) or TUTUQ + TUTUQ in lower or lower[0] == TUTUQ:
        return False
    if len(lower) > 1 and not VOWELS.intersection(lower) and lower not in NO_VOWEL_WORDS:
        return False
    return not FOUR.search(lower)


def tokenize(sentence):
    """Words of one sentence in the new alphabet; BREAK wherever two words are not neighbours."""
    out = []

    def cut():
        if out and out[-1] != BREAK:
            out.append(BREAK)

    for chunk in sentence.split():
        if JUNK_CHUNK.search(chunk):
            cut()
            continue
        end = 0
        for match in WORD.finditer(chunk):
            if match.start() != end or end:
                cut()
            raw = match.group(0)
            end = match.end()
            quoted = raw.endswith("'") and raw[-2:-1].lower() not in ("o", "g")
            if quoted:
                raw = raw.rstrip("'")
            word = to_new(raw)
            foreign = FOREIGN.match(raw) or raw.lower() in FOREIGN_WORDS
            if not foreign and valid(word.lower()):
                out.append(word)
            else:
                cut()
            if quoted:
                cut()
        if end != len(chunk):
            cut()
    while out and out[-1] == BREAK:
        out.pop()
    return out


def extract(job):
    """One parquet row group -> a token file, one sentence per line, and the sentences' hashes."""
    index, path, group = job
    texts = pq.ParquetFile(path).read_row_group(group, columns=["text"]).column(0).to_pylist()
    hashes = []
    stats = collections.Counter()
    name = f"{index:05d}" + (CHAT_MARK if "telegram" in os.path.basename(path) else "")
    with open(os.path.join(TOKENS, name + ".txt"), "w", encoding="utf-8") as out:
        for text in texts:
            if not text:
                continue
            text = INVISIBLE.sub("", text).translate(APOSTROPHES)
            for sentence in SENTENCES.split(text):
                if CYRILLIC.search(sentence):
                    stats["cyrillic"] += 1
                    continue
                tokens = tokenize(sentence)
                if not tokens:
                    continue
                line = " ".join(tokens)
                out.write(line + "\n")
                if sum(t != BREAK for t in tokens) >= DEDUPE_TOKENS:
                    digest = hashlib.blake2b(line.lower().encode(), digest_size=8).digest()
                    hashes.append(int.from_bytes(digest, "little"))
                else:
                    hashes.append(0)
                stats["sentences"] += 1
    np.save(os.path.join(TOKENS, name + ".hash.npy"), np.array(hashes, dtype=np.uint64))
    return stats


def dedupe(files):
    """Writes a keep-mask per token file: long sentences count once over the whole corpus."""
    hashes = [np.load(f[:-4] + ".hash.npy") for f in files]
    everything = np.concatenate(hashes)
    keep = everything == 0
    _, first = np.unique(everything, return_index=True)
    keep[first] = True
    start = 0
    for f, h in zip(files, hashes):
        np.save(f[:-4] + ".keep.npy", keep[start:start + len(h)])
        start += len(h)
    return int((~keep).sum())


def lines(path):
    keep_path = path[:-4] + ".keep.npy"
    keep = np.load(keep_path) if os.path.exists(keep_path) else None
    with open(path, encoding="utf-8") as f:
        for i, line in enumerate(f):
            if keep is None or keep[i]:
                yield line.split()


def weight_of(path):
    return CHAT_WEIGHT if path.endswith(CHAT_MARK + ".txt") or path == COMMON_VOICE else 1


def count_words(path):
    counts = collections.Counter()
    linked = collections.Counter()  # occurrences behind another word: there a capital means something
    shapes = collections.Counter()  # those of them that are not all lower case
    for tokens in lines(path):
        previous = BREAK
        for token in tokens:
            if token != BREAK:
                lower = token.lower()
                counts[lower] += 1
                if previous != BREAK:
                    linked[lower] += 1
                    if token != lower:
                        shapes[token] += 1
            previous = token
    weight = weight_of(path)
    weighted = collections.Counter({w: c * weight for w, c in counts.items()})
    for counter in (linked, shapes):
        for key in counter:
            counter[key] *= weight
    return counts, weighted, linked, shapes


VOCAB = {}


def init_vocab(vocab):
    VOCAB.update(vocab)


def count_pairs(path):
    pairs = []
    for tokens in lines(path):
        previous = None
        for token in tokens:
            current = VOCAB.get(token.lower()) if token != BREAK else None
            if previous is not None and current is not None:
                pairs.append((previous << 16) | current)
            previous = current
    keys, counts = np.unique(np.array(pairs, dtype=np.int64), return_counts=True)
    return keys, counts, counts * weight_of(path)


def merge_pairs(parts):
    keys = np.concatenate([p[0] for p in parts])
    unique, inverse = np.unique(keys, return_inverse=True)
    sums = [np.bincount(inverse, weights=np.concatenate([p[i] for p in parts])).astype(np.int64) for i in (1, 2)]
    return unique, sums[0], sums[1]


def utf16_key(word):
    return word.encode("utf-16-be")


def write_asset(words, display, counts, following):
    text = bytearray()
    lengths = bytearray()
    for w in words:
        encoded = display[w].encode()
        lengths.append(len(encoded))
        text += encoded
    freq = np.array([min(65535, round(math.log(counts[w]) * 2048)) for w in words], dtype="<u2")
    next_counts = bytes(len(following[i]) for i in range(len(words)))
    flat = np.array([n for i in range(len(words)) for n, _ in following[i]], dtype="<u2")
    os.makedirs(os.path.dirname(ASSET), exist_ok=True)
    with open(ASSET, "wb") as f:
        f.write(struct.pack("<4sHHIII", b"UZLX", 1, 0, len(words), len(text), len(flat)))
        f.write(lengths)
        f.write(text)
        f.write(freq.tobytes())
        f.write(next_counts)
        f.write(flat.tobytes())
    return os.path.getsize(ASSET), len(flat)


NEXT_PROBES = ["men", "sen", "biz", "assalomu", "rahmat", "qayerda", "bugun", "ertaga",
               "nima", "qaçon", "yaxşi", "iltimos", "xudo", "uyga", "işda"]
PREFIX_PROBES = ["ya", "qa", "ras", "bug", "öz"]


def report(path, info, words, display, counts, following):
    index = {w: i for i, w in enumerate(words)}
    out = ["# Lug'at hisoboti", "", "`tools/lexicon/build.py` yozadi, qo'lda tahrirlanmaydi.", "", "## Hajm", ""]
    out += ["| Ko'rsatkich | Qiymat |", "| --- | --- |"]
    out += [f"| {name} | {value} |" for name, value in info]
    out += ["", "## Keyingi so'z (top 5)", "", "| So'z | Takliflar |", "| --- | --- |"]
    for probe in NEXT_PROBES:
        i = index.get(probe)
        nexts = [display[words[n]] for n, _ in following[i][:5]] if i is not None else []
        out.append(f"| {probe} | {', '.join(nexts) or '(lug`atda yo`q)'} |")
    out += ["", "## Tugallash (top 5)", "", "| Prefiks | Takliflar |", "| --- | --- |"]
    for probe in PREFIX_PROBES:
        found = sorted((w for w in words if w.startswith(probe)), key=lambda w: -counts[w])[:5]
        out.append(f"| {probe} | {', '.join(display[w] for w in found)} |")
    top = sorted(words, key=lambda w: -counts[w])
    out += ["", "## Eng ko'p 100 so'z", "", ", ".join(display[w] for w in top[:100])]
    out += ["", "## Chegaradagi so'zlar (eng kam uchraganlaridan 60 tasi, har 7-chi)", "",
            ", ".join(display[w] for w in top[-420::7])]
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(out) + "\n")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--keep-tokens", action="store_true", help="leave data/tokens/ behind")
    parser.add_argument("--reuse-tokens", action="store_true", help="skip the parquet files")
    args = parser.parse_args()
    sources = sorted(glob.glob(os.path.join(DATA, "uz-crawl", "*.parquet")) +
                     glob.glob(os.path.join(DATA, "uz-news", "*.parquet")))
    pool_size = max(1, multiprocessing.cpu_count() - 2)
    stats = collections.Counter()
    if not args.reuse_tokens:
        assert sources, "no parquet files in data/, see README.md"
        shutil.rmtree(TOKENS, ignore_errors=True)
        os.makedirs(TOKENS)
        jobs = [(path, g) for path in sources for g in range(pq.ParquetFile(path).num_row_groups)]
        jobs = [(i, path, g) for i, (path, g) in enumerate(jobs)]
        with multiprocessing.Pool(pool_size) as pool:
            for part in pool.imap_unordered(extract, jobs):
                stats.update(part)
    files = sorted(glob.glob(os.path.join(TOKENS, "[0-9]*.txt")))
    stats["duplicates"] = dedupe(files)
    if os.path.exists(COMMON_VOICE):
        files.append(COMMON_VOICE)
    else:
        print("WARNING: no Common Voice tokens; run tools/adaptive_touch_sim/build_lexicon.py first")

    raw, counts = collections.Counter(), collections.Counter()  # real and weighted occurrences
    linked, shapes = collections.Counter(), collections.Counter()
    with multiprocessing.Pool(pool_size) as pool:
        for r, c, l, s in pool.imap_unordered(count_words, files):
            raw.update(r)
            counts.update(c)
            linked.update(l)
            shapes.update(s)
    tokens = sum(raw.values())
    ranked = sorted(counts.items(), key=lambda e: (-e[1], e[0]))
    chosen = [w for w, _ in ranked if raw[w] >= MIN_COUNT][:VOCAB_SIZE]
    words = sorted(chosen, key=utf16_key)
    vocab = {w: i for i, w in enumerate(words)}

    capitals = collections.defaultdict(list)
    for shape, c in shapes.items():
        if shape.lower() in vocab:
            capitals[shape.lower()].append((c, shape))
    display = {w: w for w in words}
    for w, forms in capitals.items():
        if sum(c for c, _ in forms) >= CAPITAL_SHARE * linked[w]:
            display[w] = max(forms)[1]

    parts, merged = [], None
    with multiprocessing.Pool(pool_size, initializer=init_vocab, initargs=(vocab,)) as pool:
        for part in pool.imap_unordered(count_pairs, files):
            parts.append(part)
            if len(parts) >= 64:
                merged = merge_pairs(parts + ([merged] if merged else []))
                parts = []
    keys, seen, pair_counts = merge_pairs(parts + ([merged] if merged else []))
    frequent = seen >= MIN_BIGRAM
    keys, pair_counts = keys[frequent], pair_counts[frequent]
    first = keys >> 16
    order = np.lexsort((keys, -pair_counts, first))
    following = collections.defaultdict(list)
    for key, count in zip(keys[order].tolist(), pair_counts[order].tolist()):
        group = following[key >> 16]
        if len(group) < NEXT_PER_WORD:
            group.append((key & 0xFFFF, count))

    size, bigrams = write_asset(words, display, counts, following)
    covered = sum(raw[w] for w in words)
    info = [
        ("Gaplar", f"{stats['sentences']:,} (+ Common Voice)"),
        ("Tashlangan kirill gaplar", f"{stats['cyrillic']:,}"),
        ("Takroriy gaplar", f"{stats['duplicates']:,}"),
        ("Tokenlar", f"{tokens:,}"),
        ("Turli so'zlar (xom)", f"{len(counts):,}"),
        ("Lug'atdagi so'zlar", f"{len(words):,}"),
        ("Qamrov (tokenlar ulushi)", f"{covered / tokens:.1%}"),
        ("Eng kam uchragan so'z (marta)", f"{min(raw[w] for w in words):,}"),
        ("Suhbat manbalari vazni (Telegram, Common Voice)", f"×{CHAT_WEIGHT}"),
        ("Bosh harfli shakllar", f"{sum(display[w] != w for w in words):,}"),
        ("Bigramlar", f"{bigrams:,}"),
        ("Asset hajmi", f"{size / 1e6:.2f} MB ({size:,} bayt)"),
    ]
    report(os.path.join(HERE, "REPORT.md"), info, words, display, counts, following)
    if not args.keep_tokens:
        shutil.rmtree(TOKENS, ignore_errors=True)
    for name, value in info:
        print(f"{name}: {value}")


if __name__ == "__main__":
    main()
