"""Measure a compact pronunciation index. Never serialize or distribute the dictionary."""
import json
import re
import zlib
from collections import defaultdict
from functools import lru_cache

from sudachipy import dictionary

from voice_lab import BASE, NAMES, normalize


@lru_cache(None)
def build():
    # Only master spellings participate. Do not read voice aliases or evaluation pairs.
    parts = {w[i:j] for w in BASE for i in range(len(w)) for j in range(i + 2, len(w) + 1)}
    readings = defaultdict(set)
    db = dictionary.Dictionary()
    for word in db.entries():
        surface = word.surface()
        if not re.search("[一-龯]", surface) or len(surface) > 12:
            continue
        kana = normalize(word.reading_form())
        if kana in parts:
            readings[normalize(surface)].add(kana)
    return readings


def match(query, start, end):
    """Check if the exact candidate can be assembled from kana and lexicon readings."""
    index = build()
    if not re.search("[一-龯]", query) or len(query) > 24:
        return None
    chunks = []
    for pos, c in enumerate(query):
        options = [(pos + 1, c)] if "ぁ" <= c <= "ゖ" or c == "ー" else []
        for j in range(pos + 1, min(pos + 12, len(query)) + 1):
            options.extend((j, r) for r in index.get(query[pos:j], ()))
        chunks.append(options)

    def matches(name):
        @lru_cache(None)
        def walk(i, j):
            if i == len(query):
                return j == len(name)
            return any(name.startswith(sound, j) and walk(nxt, j + len(sound))
                       for nxt, sound in chunks[i])
        return walk(0, 0)

    hits = [i for i in range(start, end) if matches(BASE[i])]
    if len(hits) == 1 and len(BASE[hits[0]]) >= 4:
        return NAMES[hits[0]]
    return None


if __name__ == "__main__":
    from voice_lab import ALIASES, P

    table = build()
    raw = json.dumps({k: sorted(v) for k, v in sorted(table.items())}, ensure_ascii=False,
                     separators=(",", ":")).encode()
    print(len(table), "keys", len(raw), "bytes JSON", len(zlib.compress(raw)), "bytes zlib")
    pairs = []
    for alias, i in ALIASES:
        if re.search("[一-龯]", alias):
            bounds = (0, len(P)) if i < len(P) else (len(P), len(BASE))
            pairs.append((alias, NAMES[i], match(normalize(alias), *bounds)))
    print(len(pairs), "kanji aliases,", sum(b == c for _, b, c in pairs), "correct")
    print("wrong", [row for row in pairs if row[2] and row[1] != row[2]])
