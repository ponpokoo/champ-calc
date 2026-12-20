"""Build the HuBERT v4 CTC grammar with pyopenjtalk."""

import json
import re
import struct
from functools import lru_cache
from pathlib import Path

import pyopenjtalk as jt

root = Path(__file__).resolve().parents[1]
phones = [
    "PAD",
    "UNK",
    "SOS",
    "EOS",
    "a",
    "i",
    "u",
    "e",
    "o",
    "I",
    "U",
    "k",
    "g",
    "s",
    "z",
    "t",
    "d",
    "n",
    "h",
    "b",
    "p",
    "m",
    "y",
    "r",
    "w",
    "f",
    "j",
    "v",
    "N",
    "cl",
    "sh",
    "ch",
    "ts",
    "ky",
    "gy",
    "hy",
    "by",
    "py",
    "my",
    "ny",
    "ry",
    "fy",
    "ty",
    "dy",
    "kw",
    "gw",
    "pau",
    "sil",
]
data = root / "app/src/main/assets/data"


def load(file, key):
    return json.loads((data / (file + ".json")).read_text("utf8"))[key]


mons = load("pokemon_base", "pokemon")
moves = [m for m in load("moves", "moves") if m["category"] != "STATUS"]


@lru_cache(None)
def pronounce(s):
    s = s.replace("10まん", "じゅうまん")
    p = jt.g2p(s).replace("I", "i").replace("U", "u").replace("pau", "").split()
    return tuple(phones.index(t) for t in p)


def readings(s):
    p = pronounce(s)
    if not p:
        return set()
    alt = tuple(
        "o" if a == "u" and i and phones[p[i - 1]] == "o" else a
        for i, a in enumerate(phones[j] for j in p)
    )
    opts = {p, tuple(phones.index(x) for x in alt)}
    for q in opts.copy():
        if len(q) > 3 and q[-1] == q[-2] and q[-1] in range(4, 9):
            opts.add(q[:-1])
    return opts


edges = []
ends = []


def node():
    edges.append({})
    ends.append(set())
    return len(edges) - 1


roots = {k: node() for k in "PAMDQFSXYR"}


def add(start, s, word, after):
    for seq in readings(s):
        t = roots[start]
        for i in seq:
            if i not in edges[t]:
                edges[t][i] = node()
            t = edges[t][i]
        ends[t].add((word, roots[after]))


def kana(s):
    return "".join(chr(ord(c) + 96) if "ぁ" <= c <= "ゖ" else c for c in s)


# Emit the move separately so all moves with the same parameter share a suffix trie.
def parameter(move):
    rule = move.get("specialRule") or ""
    if rule in ("LAST_RESPECTS", "RAGE_FIST", "SPIT_UP", "STORED_POWER"):
        return rule
    if rule in ("HP_SCALING_USER", "LOW_HP_SCALING_USER"):
        return "hp"
    if rule.endswith("_DOUBLE") or rule in ("CHAINED_ROUND", "FICKLE_BEAM", "FACADE"):
        return "double"
    if rule == "KNOCK_OFF":
        return "item"
    if move["id"] == "population_bomb":
        return "ten"
    return {"VARIABLE_2_TO_5": "five", "TRIPLE_AXEL_SCALING": "three"}.get(move.get("hitRule"))


counters = ["", "イッカイ", "ニカイ", "サンカイ", "ヨンカイ", "ゴカイ", "ロッカイ",
            "ナナカイ", "ハチカイ", "キュウカイ", "ジュッカイ"]
for after in "DS":
    for kind in ("LAST_RESPECTS", "RAGE_FIST", "SPIT_UP", "STORED_POWER", "hp",
                 "double", "item", "three", "five", "ten"):
        start = kind + after
        roots[start] = node()
        if kind == "hp":
            for n in range(1, 101):
                add(start, str(n) + "パーセント", f"{n}%", after)
            remaining = "remaining" + after
            roots[remaining] = node()
            add(start, "ノコリ", "残り", remaining)
            for n in range(1, 401):
                add(remaining, str(n), str(n), after)
        elif kind == "double":
            add(start, "ニバイ", "2倍", after)
        elif kind == "item":
            add(start, "モチモノナシ", "持ち物なし", after)
        elif kind in ("three", "five", "ten"):
            lo, hi = {"three": (1, 3), "five": (2, 5), "ten": (1, 10)}[kind]
            for n in range(lo, hi + 1):
                add(start, counters[n], f"{n}回", after)
        else:
            lo, hi = {"LAST_RESPECTS": (0, 100), "RAGE_FIST": (0, 6),
                      "SPIT_UP": (0, 3), "STORED_POWER": (20, 860)}[kind]
            for n in range(lo, hi + 1):
                add(start, str(n), str(n), after)


for kind, items in [("P", mons), ("M", moves)]:
    base = {kana(x["nameJa"]) for x in items}
    for x in items:
        name = x["nameJa"]
        variants = {name}
        for s in x["searchKeys"]:
            s = kana(s)
            if re.fullmatch("[ァ-ヴー]+", s) and (s == kana(name) or s not in base):
                if (
                    kind == "P"
                    and ("(" in name or name.startswith("メガ"))
                    and len(s) < len(name)
                    and not s.startswith("メガ")
                ):
                    continue
                variants.add(s)
        for s in sorted(variants):
            # P -> attacker A/M -> move D -> defender F/S
            #                   -> defender X/Y -> move S
            # Q and R mark an explicit defender before its name.
            paths = (
                [("P", "A"), ("D", "F"), ("Q", "F"), ("A", "X"), ("M", "X"), ("R", "X")]
                if kind == "P"
                else [("A", "D"), ("M", "D"), ("X", "S"), ("Y", "S")]
            )
            for start, after in paths:
                add(start, s, name, after)
                if kind == "M" and (suffix := parameter(x)):
                    add(start, s, name, suffix + after)

for start, after in [("A", "M"), ("X", "Y"), ("F", "S")]:
    add(start, "メガ", "メガ", after)
for start, after in [("A", "R"), ("M", "R"), ("D", "Q")]:
    for form in ["アイテ", "ボウギョガワ", "ウケ"]:
        add(start, form, "相手", after)

# Keep short aliases out of the opening species position.
items_spoken = {
    "こだわりハチマキ": ["ハチマキ"], "こだわりメガネ": ["メガネ"],
    "いのちのたま": ["タマ"], "とつげきチョッキ": ["チョッキ"],
    "タイプ強化": [], "たつじんのおび": ["オビ"], "半減きのみ": ["ハンゲン"],
    "しんかのきせき": ["キセキ"], "いかさまダイス": ["ダイス"],
    "ノーマルジュエル": ["ジュエル"], "持ち物なし": [],
}
abilities = ["もうか", "げきりゅう", "しんりょく", "むしのしらせ", "こんじょう",
             "もらいび", "もらいび発動", "アナライズ", "てきおうりょく", "ちからもち",
             "テクニシャン", "きれあじ", "ちからずく", "かたやぶり", "サンパワー",
             "マルチスケイル", "マルチスケイルなし", "マルスケ", "マルスケなし", "てんねん", "特性なし"]
spoken_readings = {
    "タイプ強化": "タイプキョウカ", "半減きのみ": "ハンゲンキノミ", "持ち物なし": "モチモノナシ",
    "もらいび発動": "モライビハツドウ", "特性なし": "トクセイナシ",
}
for start, after in [("A", "M"), ("M", "M"), ("X", "Y"), ("Y", "Y"), ("F", "S"), ("S", "S")]:
    for name in [*items_spoken, *abilities]:
        add(start, spoken_readings.get(name, kana(name)), name, after)
        for alias in items_spoken.get(name, []):
            add(start, alias, name, after)
    if start in "AM":
        for n in range(6):
            add(start, "ソウダイショウ" + str(n), f"そうだいしょう{n}", after)

stats = (root / "app/src/main/java/com/pokechamp/calc/domain/model/Stats.kt").read_text(
    "utf8"
)
natures = re.findall(
    r'^    [A-Z_]+\("([ぁ-ん]+)",',
    stats.split("enum class Nature(")[1].split(";")[0],
    re.MULTILINE,
)
assert len(natures) == 25
letters = {
    "H": ["エイチ", "エッチ", "エーチ"],
    "A": ["エー", "エイ"],
    "B": ["ビー"],
    "C": ["シー"],
    "D": ["ディー"],
    "S": ["エス"],
}
names = {
    "A": "コウゲキ",
    "B": "ボウギョ",
    "C": "トクコウ",
    "D": "トクボウ",
    "S": "スバヤサ",
}
for starts, after in [
    ("P", "P"),
    ("AM", "M"),
    ("D", "D"),
    ("Q", "Q"),
    ("R", "R"),
    ("XY", "Y"),
    ("FS", "S"),
]:
    number = "number" + after
    rank = "rank" + after
    roots[number] = node()
    roots[rank] = node()
    for start in starts:
        for nature in natures:
            add(start, kana(nature), nature, after)
        for key, forms in letters.items():
            for form in forms:
                add(start, form, key, number)
            if key == "H":
                continue
            for form in forms + [names[key]]:
                add(start, form + "ランク", key, rank)

            add(start, names[key], key, rank)
    for n in range(401):
        add(number, str(n), str(n), after)
    # Keep invalid 7-9 audible so the parser can reject them instead of clipping to 6.
    for n, reading in enumerate(
        ["ゼロ", "イチ", "ニ", "サン", "ヨン", "ゴ", "ロク", "ナナ", "ハチ", "キュウ"]
    ):
        for sign, spoken in [("+", "プラス"), ("-", "マイナス")]:
            for source in [number, rank]:
                add(source, spoken + reading, sign + str(n), after)


def write(path):
    with path.open("wb") as f:

        def integer(n):
            f.write(struct.pack(">i", n))

        for key in "PFS":
            integer(roots[key])
        integer(len(edges))
        for edge in edges:
            arcs = []
            for c, u in sorted(edge.items()):
                if edges[u]:
                    arcs.append((c, u, ""))
                for word, target in sorted(ends[u]):
                    arcs.append((c, target, word))
            integer(len(arcs))
            for c, u, word in arcs:
                integer(c)
                integer(u)
                b = word.encode()
                integer(len(b))
                f.write(b)


if __name__ == "__main__":
    write(root / "app/src/main/assets/voice/grammar.bin")
