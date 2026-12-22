#!/usr/bin/env python3
"""A/B simulation of adaptive touch zones (ADAPTIVE_TOUCH_PLAN.md, sections 3 and 5).

A = today's hit test (TouchTuning shifts only). B = A + language shift of the boundary
between two neighbouring letter keys:
    sLang = clamp(sigma^2 / D * LAMBDA * g * r, +-MAX_LANG_SHIFT * w),  sigma = SIGMA * w
    r = ln((n_i + .5) / (n_j + .5)),  g = N / (N + 4),  N = n_i + n_j,  N < N_MIN -> 0
    boundary = clamp(b0 + sLang, m +- HARD_LIMIT * D)
Same formulas the apps will use. Pure Python 3, no dependencies.
"""
import bisect, collections, math, multiprocessing, os, random, sys

MAXS = float(os.environ.get('MAXS', '0.25'))
HERE = os.path.dirname(os.path.abspath(__file__))

# --- app constants (TouchTuning) ---------------------------------------------------------
H_SHIFT, V_SHIFT, CENTER_RAMP = 0.15, 0.10, 0.2
# --- keyboard geometry, qwerty_uz, dp: 360 wide, 10 units of 36, gap 6, rows 56 + 12 -------
PITCH, GAP, VIEW_W = 36.0, 6.0, 360.0
CAP_H, ROW_PITCH = 56.0, 68.0
ROWS = [
    (0.0, [("q", 1), ("ş", 1), ("e", 1), ("r", 1), ("t", 1), ("y", 1), ("u", 1), ("i", 1), ("o", 1), ("p", 1)]),
    (0.5, [("a", 1), ("s", 1), ("d", 1), ("f", 1), ("g", 1), ("h", 1), ("j", 1), ("k", 1), ("l", 1)]),
    (0.0, [("<shift>", 1.5), ("z", 1), ("x", 1), ("ç", 1), ("v", 1), ("b", 1), ("n", 1), ("m", 1), ("<bs>", 1.5)]),
]
TOOLBAR_CHARS = set("öğʼ")  # typed on the toolbar: exact touches, but part of the prefix


class Key:
    __slots__ = ("ch", "left", "right", "cx", "cy", "top", "bottom", "row")

    def __init__(self, ch, left, right, row):
        self.ch, self.left, self.right, self.row = ch, left, right, row
        self.cx = (left + right) / 2
        self.top = row * ROW_PITCH
        self.bottom = self.top + CAP_H
        self.cy = (self.top + self.bottom) / 2

    @property
    def width(self):
        return self.right - self.left


def build_keys():
    rows = []
    for r, (offset, spec) in enumerate(ROWS):
        x = offset * PITCH
        # first row of qwerty_uz has no offset; row 2 has 0.5 blank each side (edge keys own the edge)
        row = []
        for ch, units in spec:
            row.append(Key(ch, x + GAP / 2, x + units * PITCH - GAP / 2, r))
            x += units * PITCH
        rows.append(row)
    return rows


def static_boundaries(keys):
    """KeyHitTester.boundaries: midpoint of the gap + shift away from the middle."""
    center = VIEW_W / 2
    result = []
    for i in range(len(keys) - 1):
        a, b = keys[i], keys[i + 1]
        middle = (a.right + b.left) / 2
        boundary = middle
        if middle != center:
            u = min(abs(middle - center) / center, 1.0)
            ramp = min(u / CENTER_RAMP, 1.0)
            amount = H_SHIFT * min(a.width, b.width) * ramp * (1 - u)
            boundary += -amount if middle < center else amount
        if result:
            boundary = max(boundary, result[-1])
        result.append(boundary)
    return result


KEY_ROWS = build_keys()
BOUNDS = [static_boundaries(r) for r in KEY_ROWS]
MIDDLE = [[(r[i].right + r[i + 1].left) / 2 for i in range(len(r) - 1)] for r in KEY_ROWS]
DIST = [[r[i + 1].cx - r[i].cx for i in range(len(r) - 1)] for r in KEY_ROWS]
WIDTH = [[min(r[i].width, r[i + 1].width) for i in range(len(r) - 1)] for r in KEY_ROWS]
LETTER = [[not k.ch.startswith("<") for k in r] for r in KEY_ROWS]
KEY_OF = {k.ch: k for r in KEY_ROWS for k in r if not k.ch.startswith("<")}
REF_H = CAP_H


def pick_row(y):
    y = y - V_SHIFT * REF_H
    best, bd = 0, 1e9
    for i, r in enumerate(KEY_ROWS):
        d = max(r[0].top - y, 0, y - r[0].bottom)
        if d < bd:
            best, bd = i, d
    return best


class Params:
    def __init__(self, lam=1.0, sigma=0.20, max_shift=0.25, hard=0.30, n_min=3.0, k=4.0, min_prefix=1):
        self.lam, self.sigma, self.max_shift, self.hard = lam, sigma, max_shift, hard
        self.n_min, self.k, self.min_prefix = n_min, k, min_prefix


def resolve_a(x, y):
    row = pick_row(y)
    return row, bisect.bisect_right(BOUNDS[row], x)


def resolve_b(x, y, node, p):
    """node: dict next-char -> count for the typed prefix (None = unknown prefix)."""
    row = pick_row(y)
    bounds = BOUNDS[row]
    keys = KEY_ROWS[row]
    pos = bisect.bisect_right(bounds, x)
    if node is None:
        return row, pos
    mod = {}
    for k in (pos - 1, pos):
        if k < 0 or k >= len(bounds) or not (LETTER[row][k] and LETTER[row][k + 1]):
            continue
        ni = node.get(keys[k].ch, 0.0)
        nj = node.get(keys[k + 1].ch, 0.0)
        n = ni + nj
        if n < p.n_min:
            continue
        r = math.log((ni + 0.5) / (nj + 0.5))
        g = n / (n + p.k)
        w, d = WIDTH[row][k], DIST[row][k]
        s = (p.sigma * w) ** 2 / d * p.lam * g * r
        s = max(-p.max_shift * w, min(p.max_shift * w, s))
        b = bounds[k] + s
        m = MIDDLE[row][k]
        mod[k] = max(m - p.hard * d, min(m + p.hard * d, b))
    if not mod:
        return row, pos
    count = 0
    prev = -1e9
    for k, b0 in enumerate(bounds):
        b = max(mod.get(k, b0), prev)
        prev = b
        if x >= b:
            count += 1
    return row, count


def touch(ch, sx, sy, rng):
    """One simulated touch on key `ch`. Falls short of the middle, presses low (the very
    things TouchTuning compensates), plus Gaussian noise of sx key widths / sy row heights."""
    key = KEY_OF[ch]
    center = VIEW_W / 2
    u = min(abs(key.cx - center) / center, 1.0)
    inward = 0.10 * key.width * min(u / CENTER_RAMP, 1.0) * (1 - u)
    # falls short of the outer key: the touch lands on the side of the middle
    bias_x = inward if key.cx < center else -inward
    x = key.cx + bias_x + rng.gauss(0, sx * key.width)
    y = key.cy + V_SHIFT * CAP_H + rng.gauss(0, sy * CAP_H)
    return x, y


def build_model(weighted_words):
    """prefix -> {next char: weight}."""
    model = collections.defaultdict(lambda: collections.defaultdict(float))
    for word, c in weighted_words.items():
        for i, ch in enumerate(word):
            model[word[:i]][ch] += c
    return model


def run_words(words, model, p, sx, sy, rng):
    """Types each word with the same touches under A and B. Returns counters."""
    st = collections.Counter()
    for word in words:
        typed_a, typed_b = [], []
        ok_a = ok_b = True
        for ch in word:
            if ch in TOOLBAR_CHARS:
                typed_a.append(ch)
                typed_b.append(ch)
                continue
            x, y = touch(ch, sx, sy, rng)
            ra, ia = resolve_a(x, y)
            ca = KEY_ROWS[ra][ia].ch
            prefix = "".join(typed_b)
            node = model.get(prefix) if (model is not None and len(prefix) >= p.min_prefix) else None
            rb, ib = resolve_b(x, y, node, p)
            cb = KEY_ROWS[rb][ib].ch
            typed_a.append(ca)
            typed_b.append(cb)
            st["presses"] += 1
            a_ok, b_ok = ca == ch, cb == ch
            st["err_a"] += not a_ok
            st["err_b"] += not b_ok
            st["gain"] += (not a_ok) and b_ok
            st["harm"] += a_ok and (not b_ok)
            st["flips"] += ca != cb
            ok_a &= a_ok
            ok_b &= b_ok
        st["words"] += 1
        st["werr_a"] += not ok_a
        st["werr_b"] += not ok_b
    return st


# ---------------- corpora and scenarios ----------------------------------------------------
def load_sentences():
    with open(os.path.join(HERE, "out", "tokens.txt"), encoding="utf-8") as f:
        return [line.split() for line in f]


def split_pools(sentences, seed=1):
    rng = random.Random(seed)
    idx = list(range(len(sentences)))
    rng.shuffle(idx)
    n = len(idx)
    seed_pool = [sentences[i] for i in idx[: n // 2]]
    user_pool = [sentences[i] for i in idx[n // 2: 3 * n // 4]]
    test_pool = [sentences[i] for i in idx[3 * n // 4:]]
    return seed_pool, user_pool, test_pool


def tokens(pool):
    return [w for s in pool for w in s]


def seed_counts(seed_pool, mass, size=12000):
    c = collections.Counter(tokens(seed_pool))
    top = c.most_common(size)
    total = sum(v for _, v in top)
    return {w: v * mass / total for w, v in top} if mass > 0 else {}


def scenario_streams(name, user_pool, test_pool, n_train, n_test, rng):
    """(train words, test words) for one simulated user."""
    ut, tt = tokens(user_pool), tokens(test_pool)
    if name == "matched":  # user writes like the corpus
        train = [rng.choice(ut) for _ in range(n_train)]
        test = [rng.choice(tt) for _ in range(n_test)]
    elif name == "personal":  # narrow personal vocabulary of 1500 words, Zipf weights
        vocab_counts = collections.Counter(ut).most_common(15000)
        vocab = [w for w, _ in rng.sample(vocab_counts, 1500)]
        weights = [1 / (i + 1) for i in range(len(vocab))]
        rng.shuffle(vocab)
        train = rng.choices(vocab, weights, k=n_train)
        test = rng.choices(vocab, weights, k=n_test)
    elif name == "flat":  # adversarial: every word type equally likely, rare words heavy
        types = sorted(set(tt))
        train = [rng.choice(types) for _ in range(n_train)]
        test = [rng.choice(types) for _ in range(n_test)]
    else:
        raise ValueError(name)
    return train, test


def cell(args):
    scenario, n_train, sigma_true, p, seed_mass, n_test, seed = args
    sentences = _SENT
    seed_pool, user_pool, test_pool = _POOLS
    rng = random.Random(seed)
    train, test = scenario_streams(scenario, user_pool, test_pool, n_train, n_test, rng)
    weights = collections.defaultdict(float)
    for w, c in seed_counts(seed_pool, seed_mass).items():
        weights[w] += c
    for w in train:
        weights[w] += 1.0
    model = build_model(weights) if weights else {}
    st = run_words(test, model if weights else None, p, sigma_true, 0.18, rng)
    return (scenario, n_train, sigma_true, seed_mass, p.lam, p.sigma, st)


_SENT = _POOLS = None


def init():
    global _SENT, _POOLS
    _SENT = load_sentences()
    _POOLS = split_pools(_SENT)



def golden(path):
    """Writes golden_cases.tsv: touches, prefix counts and the keys A and B pick. The Kotlin
    unit test (KeyHitTesterGoldenTest) reads it, so both implementations are held to the same
    inputs and outputs. Cases within 0.01 px of a decision edge are left out (float vs double)."""
    rng = random.Random(2026)
    variants = [
        Params(),                                    # the chosen constants
        Params(lam=1.0, max_shift=0.25, hard=0.30),
        Params(lam=3.0, max_shift=0.10, hard=0.30),  # max shift binds
        Params(lam=3.0, max_shift=0.50, hard=0.20),  # hard limit binds
        Params(lam=2.0, n_min=8.0, k=2.0),
    ]
    letters = [k.ch for r in KEY_ROWS for k in r if not k.ch.startswith("<")]
    levels = [0.0, 0.0, 0.3, 1.0, 2.0, 5.0, 20.0, 150.0, 2000.0]
    lines = ["# lam\tsigma\tmax_shift\thard\tn_min\tk\tx\ty\tcounts\tA\tB"]
    want = 700
    while len(lines) - 1 < want:
        p = rng.choice(variants)
        row = rng.randrange(3)
        bounds = BOUNDS[row]
        k = rng.randrange(len(bounds))
        x = bounds[k] + rng.gauss(0, 0.35 * DIST[row][k])
        y = KEY_ROWS[row][0].cy + rng.uniform(-30, 40)
        node = {}
        for ch in (KEY_ROWS[row][k].ch, KEY_ROWS[row][k + 1].ch):
            if not ch.startswith("<"):
                node[ch] = rng.choice(levels)
        for _ in range(rng.randrange(4)):
            node[rng.choice(letters)] = rng.choice(levels)
        probes = [(x + dx, y + dy) for dx in (-0.01, 0, 0.01) for dy in (-0.01, 0, 0.01)]
        ra = {resolve_a(px, py) for px, py in probes}
        rb = {resolve_b(px, py, node, p) for px, py in probes}
        if len(ra) != 1 or len(rb) != 1:
            continue
        (a_row, a_idx), (b_row, b_idx) = ra.pop(), rb.pop()
        if (a_row, a_idx) == (b_row, b_idx) and rng.random() > 0.15:
            continue  # keep mostly the cases where the language decides
        counts = ",".join(f"{ch}:{v!r}" for ch, v in sorted(node.items())) or "-"
        lines.append("\t".join([repr(p.lam), repr(p.sigma), repr(p.max_shift), repr(p.hard), repr(p.n_min), repr(p.k),
                                repr(x), repr(y), counts, KEY_ROWS[a_row][a_idx].ch, KEY_ROWS[b_row][b_idx].ch]))
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    changed = sum(1 for l in lines[1:] if l.split("\t")[-1] != l.split("\t")[-2])
    print(f"wrote {len(lines) - 1} cases, B differs from A in {changed}")


def pct(a, b):
    return 100.0 * a / b if b else 0.0


def main():
    mode = sys.argv[1] if len(sys.argv) > 1 else "table"
    if mode == "golden":
        return golden(os.path.join(HERE, "golden_cases.tsv"))
    n_test = int(os.environ.get("N_TEST", "6000"))
    init()
    pool = multiprocessing.Pool(os.cpu_count(), initializer=init)
    if mode == "tune":
        jobs = []
        for lam in (0.5, 1.0, 2.0, 3.0):
            for mass in (0, 1500, 6000, 20000, 60000):
                for scen, n in (("matched", 2000), ("personal", 2000), ("flat", 2000)):
                    for st in (0.20, 0.25, 0.30):
                        jobs.append((scen, n, st, Params(lam=lam, max_shift=MAXS), mass, n_test, 7))
        rows = pool.map(cell, jobs)
        agg = collections.defaultdict(collections.Counter)
        for scen, n, st, mass, lam, sg, c in rows:
            agg[(lam, mass, scen)].update(c)
        print("LAMBDA  seedMass  scenario   err_A%  err_B%  rel.gain%  harm%  gain%")
        for key in sorted(agg):
            c = agg[key]
            ea, eb = pct(c["err_a"], c["presses"]), pct(c["err_b"], c["presses"])
            print(f"{key[0]:>5}  {key[1]:>8}  {key[2]:<9}  {ea:6.2f}  {eb:6.2f}  {100*(ea-eb)/ea:8.1f}  "
                  f"{pct(c['harm'], c['presses']):5.2f}  {pct(c['gain'], c['presses']):5.2f}")
    else:
        lam = float(os.environ.get("LAM", "1.0"))
        mass = float(os.environ.get("MASS", "1500"))
        sig = float(os.environ.get("SIGMA_MODEL", "0.20"))
        p = Params(lam=lam, sigma=sig)
        jobs = [(scen, n, st, p, mass, n_test, 11)
                for scen in ("matched", "personal", "flat")
                for n in (0, 500, 2000, 10000)
                for st in (0.15, 0.20, 0.25, 0.30)]
        rows = pool.map(cell, jobs)
        print(f"LAMBDA={lam} SIGMA={sig} seed_mass={mass}  test words/cell={n_test}")
        print("scenario  trainN  sigma | letter err A%  B%  rel.gain% | word err A%  B% | gain%  harm%  flips%")
        for scen, n, st, mass_, lam_, sg, c in sorted(rows, key=lambda r: (r[0], r[1], r[2])):
            P = c["presses"]
            ea, eb = pct(c["err_a"], P), pct(c["err_b"], P)
            print(f"{scen:<8} {n:>6}  {st:4.2f}  | {ea:9.2f} {eb:6.2f} {100*(ea-eb)/ea:8.1f}  |"
                  f" {pct(c['werr_a'], c['words']):8.2f} {pct(c['werr_b'], c['words']):6.2f} |"
                  f" {pct(c['gain'], P):5.2f} {pct(c['harm'], P):6.2f} {pct(c['flips'], P):6.2f}")


if __name__ == "__main__":
    main()
