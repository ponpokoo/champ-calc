"""Build the optional HuBERT v5 CTC grammar with pyopenjtalk."""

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

for start, after in [("A", "M"), ("X", "Y"), ("F", "S")]:
    add(start, "メガ", "メガ", after)
for start, after in [("A", "R"), ("M", "R"), ("D", "Q")]:
    for form in ["アイテ", "ボウギョガワ", "ウケ"]:
        add(start, form, "相手", after)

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
    write(root / ".haas/phone/model/grammar.bin")
