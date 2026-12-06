#!/usr/bin/env python3
"""
Fetch and validate offline Pokémon & Item PNG sprites for 『Pokémon Champions』 Damage Calculator.

Sources (free/open community sprite repositories):
  - Pokémon: Pokémon Showdown (HOME / DEX) -> PokeAPI/sprites (HOME / default)
  - Items:   PokeAPI/sprites (items) -> msikma/pokesprite (items-outline)

Outputs:
  - app/src/main/assets/sprites/pokemon/<pokemon_id>.png
  - app/src/main/assets/sprites/items/<item_id>.png
"""

from __future__ import annotations

import concurrent.futures
import io
import json
import sys
import urllib.error
import urllib.request
from pathlib import Path
from typing import Dict, List, Optional, Tuple

try:
    from PIL import Image  # type: ignore
    HAS_PILLOW = True
except ImportError:
    HAS_PILLOW = False

REPO_ROOT = Path(__file__).resolve().parent.parent
DATA_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "data"
POKEMON_OUT_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "sprites" / "pokemon"
ITEM_OUT_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "sprites" / "items"

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
USER_AGENT = "PokeChampCalcSpriteFetcher/1.0"
POKEMON_MAX_DIM = 128

# Explicit PokeAPI form IDs for classic Megas & regional/battle forms
POKEAPI_FORM_IDS: Dict[str, int] = {
    "latias_mega": 10062,
    "latios_mega": 10063,
    "lucario_mega": 10059,
    "garchomp_mega": 10058,
    "absol_mega": 10057,
    "salamence_mega": 10089,
    "charizard_mega_x": 10034,
    "charizard_mega_y": 10035,
    "kangaskhan_mega": 10039,
    "metagross_mega": 10076,
    "mawile_mega": 10052,
    "gengar_mega": 10038,
    "gardevoir_mega": 10051,
    "scizor_mega": 10046,
    "gyarados_mega": 10041,
    "tyranitar_mega": 10049,
    "indeedee_f": 10186,
    "ursaluna_bloodmoon": 10272,
    "ninetales_alola": 10104,
}

# Explicit Showdown sprite slugs where naming differs from simple underscore->hyphen
SHOWDOWN_SLUG_OVERRIDES: Dict[str, List[str]] = {
    "porygon_z": ["porygonz", "porygon-z"],
    "porygon2": ["porygon2"],
    "indeedee_f": ["indeedee-f"],
    "ursaluna_bloodmoon": ["ursaluna-bloodmoon"],
    "ninetales_alola": ["ninetales-alola"],
    "charizard_mega_x": ["charizard-megax"],
    "charizard_mega_y": ["charizard-megay"],
    "raichu_mega_x": ["raichu-megax", "raichu-mega-x"],
    "raichu_mega_y": ["raichu-megay", "raichu-mega-y"],
    "lucario_mega_z": ["lucario-megaz", "lucario-mega-z"],
    "garchomp_mega_z": ["garchomp-megaz", "garchomp-mega-z"],
    "absol_mega_z": ["absol-megaz", "absol-mega-z"],
    "meowstic_mega": ["meowstic-mmega"],
    "meowstic_f_mega": ["meowstic-fmega"],
    "tatsugiri_mega": ["tatsugiri-curlymega"],
    "tatsugiri_droopy_mega": ["tatsugiri-droopymega"],
    "tatsugiri_stretchy_mega": ["tatsugiri-stretchymega"],
}

# Explicit PokeAPI/pokesprite item slug overrides where community repo naming differs from internal item_id
ITEM_SLUG_OVERRIDES: Dict[str, List[str]] = {
    "dragoniteite": ["dragoninite", "dragoniteite"],
    "excadrillite": ["excadrite", "excadrillite"],
    "golisopodite": ["golisopite", "golisopodite"],
    "baxcaliburite": ["baxcalibrite", "baxcaliburite"],
}

POKESPRITE_SUBDIRS = [
    "hold-item",
    "berry",
    "mega-stone",
    "gem",
    "plate",
    "evo-item",
    "battle-item",
    "other",
]


def is_valid_png(data: bytes) -> bool:
    return len(data) > 64 and data.startswith(PNG_SIGNATURE)


def download_bytes(url: str, timeout: float = 12.0) -> Optional[bytes]:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            if resp.status != 200:
                return None
            data = resp.read()
            return data if is_valid_png(data) else None
    except (urllib.error.URLError, urllib.error.HTTPError, TimeoutError, OSError):
        return None


def optimize_png(data: bytes, max_dim: Optional[int]) -> bytes:
    if not HAS_PILLOW or max_dim is None:
        return data
    with Image.open(io.BytesIO(data)) as img:
        img = img.convert("RGBA")
        if img.width > max_dim or img.height > max_dim:
            img.thumbnail((max_dim, max_dim), Image.Resampling.LANCZOS)
        out = io.BytesIO()
        img.save(out, format="PNG", optimize=True)
        return out.getvalue()


def showdown_slugs_for(entry: dict) -> List[str]:
    pid = entry["id"]
    if pid in SHOWDOWN_SLUG_OVERRIDES:
        return SHOWDOWN_SLUG_OVERRIDES[pid]
    if pid.endswith("_mega"):
        base = pid[:-5].replace("_", "")
        return [f"{base}-mega"]
    return [pid.replace("_", "-"), pid.replace("_", "")]


def pokemon_candidate_urls(entry: dict) -> List[Tuple[str, str]]:
    pid = entry["id"]
    dex = entry["dexNumber"]
    form_type = entry.get("formType", "BASE")
    urls: List[Tuple[str, str]] = []

    # 1. Showdown HOME & DEX sprites (fast updates, includes Z-A / Champions Megas when available)
    for slug in showdown_slugs_for(entry):
        urls.append(("showdown-home", f"https://play.pokemonshowdown.com/sprites/home/{slug}.png"))
    for slug in showdown_slugs_for(entry):
        urls.append(("showdown-dex", f"https://play.pokemonshowdown.com/sprites/dex/{slug}.png"))

    # 2. PokeAPI HOME & default sprites
    pokeapi_id: Optional[int] = POKEAPI_FORM_IDS.get(pid)
    if pokeapi_id is None and form_type == "BASE":
        pokeapi_id = dex
    if pokeapi_id is not None:
        urls.append(("pokeapi-home", f"https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/home/{pokeapi_id}.png"))
        urls.append(("pokeapi-default", f"https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/{pokeapi_id}.png"))

    return urls


def item_candidate_urls(entry: dict) -> List[Tuple[str, str]]:
    iid = entry["id"]
    slugs = ITEM_SLUG_OVERRIDES.get(iid, [iid.replace("_", "-")])
    urls: List[Tuple[str, str]] = []
    for slug in slugs:
        urls.append(("pokeapi-item", f"https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/items/{slug}.png"))
    for slug in slugs:
        for sub in POKESPRITE_SUBDIRS:
            urls.append((f"pokesprite-{sub}", f"https://raw.githubusercontent.com/msikma/pokesprite/master/items-outline/{sub}/{slug}.png"))
    return urls


def fetch_pokemon_one(entry: dict) -> Tuple[str, bool, str, int]:
    pid = entry["id"]
    out_path = POKEMON_OUT_DIR / f"{pid}.png"
    for source_name, url in pokemon_candidate_urls(entry):
        raw = download_bytes(url)
        if raw is not None:
            optimized = optimize_png(raw, POKEMON_MAX_DIM)
            out_path.write_bytes(optimized)
            return (pid, True, source_name, len(optimized))
    return (pid, False, "missing", 0)


def fetch_item_one(entry: dict) -> Tuple[str, bool, str, int]:
    iid = entry["id"]
    out_path = ITEM_OUT_DIR / f"{iid}.png"
    for source_name, url in item_candidate_urls(entry):
        raw = download_bytes(url)
        if raw is not None:
            out_path.write_bytes(raw)
            return (iid, True, source_name, len(raw))
    return (iid, False, "missing", 0)


def main() -> int:
    POKEMON_OUT_DIR.mkdir(parents=True, exist_ok=True)
    ITEM_OUT_DIR.mkdir(parents=True, exist_ok=True)

    pokemon_entries = json.loads((DATA_DIR / "pokemon_base.json").read_text(encoding="utf-8"))["pokemon"]
    item_entries = json.loads((DATA_DIR / "items.json").read_text(encoding="utf-8"))["items"]

    print(f"Fetching sprites (Pillow resize={'ON' if HAS_PILLOW else 'OFF'})...")
    poke_results: List[Tuple[str, bool, str, int]] = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
        poke_results = list(pool.map(fetch_pokemon_one, pokemon_entries))

    item_results: List[Tuple[str, bool, str, int]] = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
        item_results = list(pool.map(fetch_item_one, item_entries))

    poke_ok = [r for r in poke_results if r[1]]
    poke_miss = [r for r in poke_results if not r[1]]
    item_ok = [r for r in item_results if r[1]]
    item_miss = [r for r in item_results if not r[1]]

    # Check baseSpeciesId fallback coverage for all Pokémon
    poke_by_id = {e["id"]: e for e in pokemon_entries}
    fallback_resolved = []
    unresolved_pokemon = []
    for pid, _, _, _ in poke_miss:
        base_id = poke_by_id[pid]["baseSpeciesId"]
        if (POKEMON_OUT_DIR / f"{base_id}.png").is_file():
            fallback_resolved.append((pid, base_id))
        else:
            unresolved_pokemon.append((pid, base_id))

    total_poke_bytes = sum(r[3] for r in poke_ok)
    total_item_bytes = sum(r[3] for r in item_ok)
    total_bytes = total_poke_bytes + total_item_bytes

    print(f"\n=== Pokémon Sprites ({len(pokemon_entries)} total) ===")
    print(f"  Dedicated PNGs:     {len(poke_ok)} ({total_poke_bytes / 1024:.1f} KB)")
    print(f"  Base-id fallbacks:  {len(fallback_resolved)} -> {[p for p, _ in fallback_resolved]}")
    print(f"  Unresolved:         {len(unresolved_pokemon)} -> {unresolved_pokemon}")

    print(f"\n=== Item Sprites ({len(item_entries)} total) ===")
    print(f"  Dedicated PNGs:     {len(item_ok)} ({total_item_bytes / 1024:.1f} KB)")
    print(f"  Missing (UI icon):  {len(item_miss)} -> {[r[0] for r in item_miss]}")

    print(f"\n=== Total Bundle Size: {total_bytes / 1024:.1f} KB ({total_bytes / (1024 * 1024):.2f} MB) ===")
    return 0 if not unresolved_pokemon else 1


if __name__ == "__main__":
    sys.exit(main())
