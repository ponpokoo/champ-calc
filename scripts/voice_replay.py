"""Generate text-only command replays for the JVM parser, without touching app data."""
import csv
import json
import random
import re

import numpy as np
import onnxruntime as ort
from rapidfuzz.distance import Levenshtein
from voice_readings import match

from voice_lab import (ALIASES, BASE, FLAT, NAMES, NEGATIVE, OUT, P, encode,
                       normalize, samples, reading, phonetic)

config = ort.SessionOptions()
config.intra_op_num_threads = 1
session = ort.InferenceSession(str(OUT / "cnn.onnx"), config, providers=["CPUExecutionProvider"])
vectors = np.load(OUT / "candidates.npy")
gates = json.loads((OUT / "report.json").read_text())["gates"]
# Match unambiguous, long anchors only. Never treat a short nickname inside an error as a boundary.
species = set(map(normalize, NAMES[:len(P)]))
moves = set(map(normalize, NAMES[len(P):])) | {"地震"}
known = set(FLAT)
stat = r"(?:[habcds](?:[+-]?\d{1,3})|hp\d{1,3}%|ステロ|鉢巻|ハチマキ|図太い|陽気)"
conditions = re.compile(normalize(stat))
protected = re.compile(r"[0-9+%−-]|なし|攻撃|防御|相手|しーるど|ぶれーど|ふぉるむ|[xy♂♀]")
starts = sorted(species, key=len, reverse=True)
verbs = sorted(moves, key=len, reverse=True)


def locate(text):
    # Keep stat/condition spans separate; only one unknown span is allowed.
    chunks = [t for t in conditions.split(normalize(text)) if t]
    if not chunks:
        return
    line = "".join(chunks)
    for verb in verbs:
        if line.count(verb) != 1:
            continue
        left, right = line.split(verb)
        if left in species and right not in species:
            return right, "species"
        if right in species and left not in species:
            return left, "species"
    first = next((s for s in starts if line.startswith(s)), None)
    last = next((s for s in starts if line.endswith(s)), None)
    if first and last and len(line) > len(first) + len(last):
        return line[len(first):-len(last)], "move"


def repair(text, mode):
    source = normalize(text)
    location = locate(text)
    if not location:
        return text
    q, role = location
    if not q or q in known or source.count(q) != 1 or protected.search(q):
        return text
    if mode == "compact":
        start, end = (0, len(P)) if role == "species" else (len(P), len(BASE))
        resolved = match(q, start, end)
        if resolved and not protected.search(normalize(resolved)) and "(" not in resolved:
            return source.replace(q, resolved, 1)
        return text
    if len(q) < 4:
        return text
    if mode != "reading" and not re.fullmatch("[ぁ-ゖー]+", q):
        return text
    query = reading(q) if mode == "reading" else q
    if not re.fullmatch("[ぁ-ゖー]+", query):
        return text
    if mode == "edit":
        scores = np.array([-float(Levenshtein.distance(q, name)) for name in BASE])
    else:
        ids = encode([query]).numpy()
        scores = vectors @ session.run(None, {"chars": ids})[0][0]
    if role == "species":
        scores[len(P):] = -np.inf
    else:
        scores[:len(P)] = -np.inf
    best, second = np.argsort(-scores)[:2]
    minimum, gap = (-2, 1) if mode == "edit" else gates["cnn"]
    if scores[best] < minimum or scores[best] - scores[second] < gap:
        return text
    if protected.search(normalize(NAMES[best])) or "(" in NAMES[best]:
        return text
    if mode in ("guard", "edit"):
        if min(len(q), len(BASE[best])) < 5 or q.startswith("めが"):
            return text
        if role == "species" and P[best]["formType"] != "BASE":
            return text
        if q[:2] != BASE[best][:2] and q[-2:] != BASE[best][-2:]:
            return text
    if Levenshtein.distance(phonetic(query), phonetic(BASE[best])) > 2:
        return text
    return source.replace(q, NAMES[best], 1)


def command(q, i, j):
    if i < len(P):
        return (f"ガブリアスA182地震{q}H32" if j % 2 else f"{q}A32地震アシレーヌH32")
    return f"ガブリアスA182{q}アシレーヌH32"


def rows():
    _, split = samples()
    for tag, data in [("unseen", split["unseen"]), ("alias", ALIASES),
                      ("clean", [(name, i) for i, name in enumerate(NAMES)])]:
        for j, (q, i) in enumerate(data):
            yield tag, command(q, i, j), command(NAMES[i], i, j)
    # Additional stress test: adjacent swaps, absent from the corruption generator.
    rng = random.Random(505)
    for j, i in enumerate(sorted({i for _, i in split["unseen"]})):
        word = BASE[i]
        indices = [k for k in range(len(word)-1) if word[k] != word[k+1]]
        if indices:
            k = rng.choice(indices)
            q = word[:k] + word[k:k+2][::-1] + word[k+2:]
            if q not in known:
                yield "swap", command(q, i, j), command(NAMES[i], i, j)
    for q in NEGATIVE:
        yield "negative", q, "-"
        yield "negative", f"ガブリアス地震{q}", "-"
        yield "negative", f"ガブリアス{q}アシレーヌ", "-"
    # Manually authored kanji spellings not drawn from the sound-alike dictionary.
    for q, name in [
        ("花吹雪", "はなふぶき"), ("花びらの舞", "はなびらのまい"),
        ("燕返し", "つばめがえし"), ("噛み付く", "かみつく"),
        ("穴を掘る", "あなをほる"), ("切り裂く", "きりさく"),
        ("泥棒", "どろぼう"), ("雷の牙", "かみなりのキバ"),
        ("電磁砲", "でんじほう"), ("神通力", "じんつうりき"),
        ("大憤激", "だいふんげき"), ("暴れる", "あばれる"),
        ("山嵐", "やまあらし"), ("砂地獄", "すなじごく"),
        ("氷の息吹", "こおりのいぶき"), ("岩石砲", "がんせきほう"),
        ("恨み辛み", "うらみつらみ"), ("のし掛かり", "のしかかり"),
    ]:
        assert name in NAMES and normalize(q) not in known and q not in dict(ALIASES)
        yield "kanji", f"ガブリアス{q}アシレーヌ", f"ガブリアス{name}アシレーヌ"
    # Separate diagnostic after choosing the guard. Not used to change the gate.
    for q in ("どうだった だいじょうぶ ちょっとまって やりなおして さっきのやつ いったんやめて "
              "もういちど きこえてる ちがうかも だめーじは くらいかな みえてますか "
              "そのままで これでどう がんばって いまなんじ まってください やっぱりなし "
              "おねがいします おつかれさま").split():
        yield "extra_negative", f"ガブリアス地震{q}", "-"
        yield "extra_negative", f"ガブリアス{q}アシレーヌ", "-"
    for text in ["ガブリアス A+2 A32 ディレガルド H32 シールド フォルム ステロ",
                 "ガブリアス A32 ハチマキ アス レール エイジ32 B32 図太い",
                 "ガブリアス A182 A200 地震 アシレーヌ",
                 "ガブリアス 地震 ギルガルド", "ガブリアス 地震 アシレーヌ 不明"]:
        yield "hold", text, "-"
    for q in ("アスレール", "アシレーム", "アスレーム", "アシレーノ", "アチレーヌ", "アシレル"):
        yield "example", f"ガブリアス A182 地震 {q} H32", "ガブリアス A182 地震 アシレーヌ H32"


if __name__ == "__main__":
    with (OUT / "commands.tsv").open("w", encoding="utf8", newline="") as f:
        writer = csv.writer(f, delimiter="\t")
        for tag, text, expected in rows():
            writer.writerow([tag, text, expected, *(repair(text, m) for m in ("kana", "reading", "guard", "edit", "compact"))])
