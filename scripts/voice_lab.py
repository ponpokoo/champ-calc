"""Local ASR correction experiment. Only reads the app's assets. No microphone or network."""
import argparse
import csv
import json
import random
import re
import time
import unicodedata
from functools import lru_cache
from pathlib import Path

import numpy as np
import torch
from rapidfuzz import process
from rapidfuzz.distance import Levenshtein
from sudachipy import dictionary
from torch import nn
from torch.nn import functional as F

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets/data"
OUT = ROOT / "build/voice-lab/results"
OUT.mkdir(exist_ok=True, parents=True)
SEED = 1701
WIDTH = 24
torch.set_num_threads(4)
tokenizer = dictionary.Dictionary().tokenizer()


def load(name):
    return json.loads((ASSETS / f"{name}.json").read_text(encoding="utf8"))


def normalize(s):
    s = unicodedata.normalize("NFKC", s).lower()
    return "".join(chr(ord(c) - 96) if "ァ" <= c <= "ヶ" else c for c in s if not c.isspace())


@lru_cache(None)
def reading(text):
    # Only convert strings containing kanji. Keep unknown kana in their original order.
    if re.search("[一-龯]", text):
        text = "".join(t.reading_form() or t.surface() for t in tokenizer.tokenize(text))
    return re.sub(r"[()・]", "", normalize(text))


def master():
    legal = {e["pokemonId"] for e in load("pokemon_champions_overlay")["entries"] if e["legalInCurrentReg"]}
    species = [x for x in load("pokemon_base")["pokemon"] if not legal or x["id"] in legal]
    excluded = set(("counter mirror_coat metal_burst comeuppance fissure horn_drill guillotine "
                    "sheer_cold super_fang ruination endeavor final_gambit beat_up").split())
    moves = [x for x in load("moves")["moves"] if x["category"] != "STATUS"
             and x.get("specialRule") != "HP_HALVING" and x["id"] not in excluded]
    return species, moves


P, M = master()
DATA = P + M
NAMES = [x["nameJa"] for x in DATA]
assert len(set(NAMES)) == len(DATA)
BASE = [reading(s) for s in NAMES]
ALIASES = [(q, NAMES.index(n)) for q, n in load("voice-aliases").items() if n in NAMES]
KEYS = [sorted({normalize(k) for k in [x["nameJa"], x["nameEn"], *x["searchKeys"]]
                if len(normalize(k)) >= 2 and not re.fullmatch("[a-z]{1,2}", normalize(k))}) for x in DATA]
FLAT = [k for group in KEYS for k in group]
STARTS = np.cumsum([0] + list(map(len, KEYS[:-1])))
# No held-out words are used to construct the training alphabet.
ALPHABET = ["<pad>", "<unk>"] + [chr(i) for i in range(0x3041, 0x3097)] + list("ー♂♀0123456789abcdefghijklmnopqrstuvwxyz")
INDEX = {c: i for i, c in enumerate(ALPHABET)}
CONFUSIONS = ("あぁ", "いいーぃ", "うぅー", "えぇい", "おぉうー", "かが", "きぎ", "くぐ", "けげ",
              "こご", "さざ", "しすじ", "すず", "せぜ", "そぞ", "たでだ", "ちじ", "つっず", "てで",
              "とど", "ぬるむ", "ねれ", "はばぱ", "ひびぴ", "ふぶぷ", "へべぺ", "ほぼぽ",
              "らな", "りい", "るう", "れえ", "ろの", "やゃ", "ゆゅ", "よょ", "んむ")


def mutate(s, rng, edits):
    for _ in range(edits):
        i = rng.randrange(len(s))
        choices = [c for g in CONFUSIONS if s[i] in g for c in g if c != s[i]]
        r = rng.random()
        if r < .2 and len(s) > 3:
            s = s[:i] + s[i + 1:]
        elif r < .4:
            s = s[:i] + rng.choice("ーっいうん") + s[i:]
        else:
            s = s[:i] + rng.choice(choices or "あいうえおかるすとん") + s[i + 1:]
    return s


def samples():
    # Split by family before generating corruptions. Keep all alias targets out of training.
    families = [("dex", x["dexNumber"]) for x in P] + [("move", x["id"]) for x in M]
    held = {families[i] for _, i in ALIASES}
    pool = sorted(set(families) - held)
    rng = random.Random(SEED)
    rng.shuffle(pool)
    valid, test = set(pool[:40]), set(pool[40:90])
    never = held | valid | test
    train_ids = [i for i, f in enumerate(families) if f not in never]
    used = set(FLAT) | set(BASE) | {reading(k) for k in FLAT} | {reading(q) for q, _ in ALIASES}
    splits = {"train": [], "valid": [], "unseen": []}
    for i, f in enumerate(families):
        if f in held:
            continue
        group = "valid" if f in valid else "unseen" if f in test else "train"
        count = 0
        for _ in range(200):
            q = mutate(BASE[i], rng, 1 + count % 2)
            if q not in used and len(q) >= 2:
                used.add(q)
                splits[group].append((q, i))
                count += 1
                if count >= 20:
                    break
    for i in train_ids:
        splits["train"].append((BASE[i], i))
    assert not set(train_ids) & {i for _, i in ALIASES + splits["unseen"] + splits["valid"]}
    assert not {q for q, _ in splits["train"]} & {reading(q) for q, _ in ALIASES}
    return train_ids, splits


def encode(strings):
    ids = torch.zeros((len(strings), WIDTH), dtype=torch.long)
    for row, s in enumerate(strings):
        ids[row, :len(s)] = torch.tensor([INDEX.get(c, 1) for c in s[:WIDTH]], dtype=torch.long)
    return ids


class Encoder(nn.Module):
    def __init__(self, kind):
        super().__init__()
        self.emb = nn.Embedding(len(INDEX), 64, padding_idx=0)
        self.kind = kind
        if kind == "cnn":
            self.filters = nn.ModuleList(nn.Conv1d(64, 64, k, padding=k // 2) for k in (3, 5, 7))
            self.head = nn.Linear(192, 96)
        else:
            self.pos = nn.Parameter(torch.randn(1, WIDTH, 64) * .1)
            self.layers = nn.ModuleList(nn.TransformerEncoderLayer(
                64, 4, 128, dropout=0, batch_first=True) for _ in range(2))
            self.head = nn.Linear(64, 96)

    def forward(self, ids):
        h = self.emb(ids)
        if self.kind == "cnn":
            h = h.transpose(1, 2)
            pooled = torch.cat([f(h).relu().amax(-1) for f in self.filters], dim=1)
        else:
            h = h + self.pos
            for layer in self.layers:
                h = layer(h, src_key_padding_mask=ids == 0)
            pooled = h.masked_fill((ids == 0).unsqueeze(-1), 0).sum(1) / (ids != 0).sum(1, keepdim=True).clamp_min(1)
        return F.normalize(self.head(pooled), dim=-1)


def train(kind, train_ids, splits, epochs):
    torch.manual_seed(SEED)
    model = Encoder(kind)
    opt = torch.optim.AdamW(model.parameters(), lr=.002)
    examples = splits["train"]
    data = encode([q for q, _ in examples])
    labels = torch.tensor([i for _, i in examples])
    refs = encode(BASE)
    val = encode([q for q, _ in splits["valid"]])
    expected = torch.tensor([i for _, i in splits["valid"]])
    best = -1
    path = OUT / (kind + ".pt")
    for epoch in range(epochs):
        model.train()
        # All queries in a batch compete against distinct clean names in the batch.
        for batch in torch.randperm(len(data)).split(128):
            targets, columns = labels[batch].unique(return_inverse=True)
            vec = model(torch.cat([data[batch], refs[targets]]))
            logits = vec[:len(batch)] @ vec[len(batch):].T / .07
            loss = F.cross_entropy(logits, columns)
            opt.zero_grad()
            loss.backward()
            opt.step()
        model.eval()
        with torch.no_grad():
            correct = ((model(val) @ model(refs).T).argmax(1) == expected).sum().item()
        if correct > best:
            best = correct
            torch.save(model.state_dict(), path)
        print(kind, epoch + 1, "validation", correct, "/", len(val), flush=True)
    model.load_state_dict(torch.load(path, weights_only=True))
    return model.eval()


def edit_scores(queries, convert):
    # Shortest edit distance per candidate (same tie handling as the JS diagnostic).
    distances = process.cdist([convert(q) for q in queries], [convert(k) for k in FLAT],
                              scorer=Levenshtein.distance, dtype=np.int32)
    shortest = np.minimum.reduceat(distances, STARTS, axis=1)
    length = np.array([max(1, len(convert(q))) for q in queries])[:, None]
    return 1 - shortest / length


def phonetic(text):
    # Approximate long vowels without a Pokémon-specific replacement table.
    return re.sub("([うくすつぬふむゆるぐずづぶぷゅおこそとのほもよろごぞどぼぽょ])う", r"\1ー",
                  reading(text)).replace("ぢ", "じ").replace("づ", "ず")


@torch.inference_mode()
def score(rows, models):
    queries = [q for q, _ in rows]
    result = {"raw": edit_scores(queries, normalize), "reading": edit_scores(queries, reading),
              "phonetic": edit_scores(queries, phonetic)}
    inputs = encode(list(map(reading, queries)))
    for kind, model in models.items():
        candidates = model(encode(BASE))
        result[kind] = (torch.cat([model(x) for x in inputs.split(128)]) @ candidates.T).numpy()
        result[kind + "_mix"] = .5 * result["phonetic"] + .5 * result[kind]
        raw = encode([re.sub(r"[()・]", "", normalize(q)) for q in queries])
        result[kind + "_no_reading"] = (torch.cat([model(x) for x in raw.split(128)]) @ candidates.T).numpy()
    # Oracle task label for a fair comparison with voice-candidate-baseline.mjs.
    for scores in result.values():
        for i, (_, target) in enumerate(rows):
            if 0 <= target < len(P):
                scores[i, len(P):] = -np.inf
            elif target >= len(P):
                scores[i, :len(P)] = -np.inf
    return result


def ranks(scores, expected):
    truth = scores[np.arange(len(scores)), expected]
    return (scores >= truth[:, None] - 1e-6).sum(1)


def top(scores):
    best = scores.argmax(1)
    pair = np.partition(scores, -2, axis=1)[:, -2:]
    return best, pair[:, 1], pair[:, 1] - pair[:, 0]


def calibrate(scores, expected):
    # Only validation examples are used. Neither unknown utterances nor aliases tune the gates.
    best, values, gaps = top(scores)
    options = [(0, 2., 2.)]
    for floor in np.arange(.5, 1.01, .025):
        for margin in np.arange(.025, .61, .025):
            passed = (values >= floor) & (gaps >= margin)
            if not (passed & (best != expected)).any():
                options.append((int(passed.sum()), floor, margin))
    return max(options)[1:]


NEGATIVE = ("今日は もう一回 えーっと ちょっと待って 考え中 お願いします さっきの どうしよう "
            "もういい ありがとう 何だっけ 明日メール キャンセル やり直し わからない おはよう "
            "えっとね いや違う そのまま 聞こえる 画面開いて 試して もう一度 これでいい "
            "ダメージ 計算して パーセント 次の試合 了解 何時 どれくらい たぶん 勝てるかな "
            "次は 調べて ちょっと こんにちは いまの これで 大丈夫").split()


def evaluate(models, splits):
    valid = splits["valid"]
    y = np.array([i for _, i in valid])
    gates = {k: calibrate(s, y) for k, s in score(valid, models).items()}
    rows = [("unseen", splits["unseen"]), ("alias", ALIASES),
            ("clean", [(name, i) for i, name in enumerate(NAMES)]),
            ("negative", [(s, -1) for s in NEGATIVE])]
    summary = {}
    with (OUT / "predictions.csv").open("w", newline="", encoding="utf-8-sig") as f:
        writer = csv.writer(f)
        writer.writerow(["set", "input", "reading", "expected", "method", "first", "rank", "score", "gap", "pass"])
        for split, cases in rows:
            expected = np.array([i for _, i in cases])
            summary[split] = {}
            for method, scores in score(cases, models).items():
                order = ranks(scores, expected) if split != "negative" else np.zeros(len(cases))
                best, values, gaps = top(scores)
                floor, margin = gates[method]
                passed = (values >= floor) & (gaps >= margin)
                stats = dict(n=len(cases), top1=int((order == 1).sum()),
                             top5=int(((order > 0) & (order <= 5)).sum()),
                             accepted=int(passed.sum()), wrong=int((passed & (best != expected)).sum()))
                summary[split][method] = stats
                print(split, method, *stats.values())
                for j, (q, label) in enumerate(cases):
                    writer.writerow([split, q, reading(q), NAMES[label] if label >= 0 else "",
                                     method, NAMES[best[j]], int(order[j]), values[j], gaps[j], int(passed[j])])
    (OUT / "report.json").write_text(json.dumps(dict(gates=gates, results=summary), indent=2), encoding="utf8")


def export_cnn(model):
    import onnxruntime as ort
    path = OUT / "cnn.onnx"
    sample = encode(["アスレール"])
    torch.onnx.export(model, sample, str(path), input_names=["chars"], output_names=["embedding"],
                      opset_version=17, dynamo=False)
    config = ort.SessionOptions()
    config.intra_op_num_threads = 1
    session = ort.InferenceSession(str(path), config, providers=["CPUExecutionProvider"])
    with torch.no_grad():
        refs = model(encode(BASE)).numpy()
    np.save(OUT / "candidates.npy", refs)
    (OUT / "vocab.json").write_text(json.dumps({"alphabet": ALPHABET, "candidates": NAMES},
                                                ensure_ascii=False), encoding="utf8")
    samples = encode([reading(q) for q, _ in ALIASES] + BASE)
    with torch.no_grad():
        ref = model(samples).numpy()
    def infer(ids):
        return session.run(None, {"chars": ids})[0]
    exported = np.concatenate([infer(x.numpy()) for x in samples.split(1)])
    error = abs(exported - ref).max()
    assert error < 1e-4
    times = []
    for x in samples.split(1):
        ids = x.numpy()
        start = time.perf_counter_ns()
        np.argmax(refs @ infer(ids)[0])
        times.append((time.perf_counter_ns() - start) / 1e6)
    info = dict(parameters=sum(p.numel() for p in model.parameters()), onnx_bytes=path.stat().st_size,
                index_bytes=(OUT / "candidates.npy").stat().st_size, max_error=float(error),
                pc_ms_p50=float(np.median(times)), pc_ms_p95=float(np.percentile(times, 95)))
    print(info)
    (OUT / "export.json").write_text(json.dumps(info, indent=2), encoding="utf8")


if __name__ == "__main__":
    args = argparse.ArgumentParser()
    args.add_argument("--reuse", action="store_true", help="reuse local model checkpoints")
    opts = args.parse_args()
    ids, splits = samples()
    print(len(ids), "train IDs", {k: len(v) for k, v in splits.items()})
    models = {}
    for name in ["cnn", "transformer"]:
        if opts.reuse:
            net = Encoder(name)
            net.load_state_dict(torch.load(OUT / (name + ".pt"), weights_only=True))
            models[name] = net.eval()
        else:
            models[name] = train(name, ids, splits, 12)
    evaluate(models, splits)
    export_cnn(models["cnn"])
