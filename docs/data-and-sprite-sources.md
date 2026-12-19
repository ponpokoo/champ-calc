# データ・スプライト取得元リファレンス

ChampCalc で使用しているマスターデータおよびオフラインスプライトの取得元・配置・更新手順をまとめた参照用ドキュメントです。

---

## 1. マスターデータの取得元とファイル構成

マスターデータはすべて `app/src/main/assets/data/` に同梱し、オフラインで読み込みます（定義元: [MasterDataSource.kt](../app/src/main/java/com/pokechamp/calc/data/master/MasterDataSource.kt)）。

| ファイル | 主な内容 | 参照元 |
|---|---|---|
| `pokemon_base.json` | ポケモン種族・種族値・タイプ・特性候補・メガシンカ情報 | [公式 M-D 参加一覧](https://web-view.app.pokemonchampions.jp/battle/pages/events/rs179440087330payxlf/ja/pokemon.html)、[Pokémon Showdown pokedex.ts](https://github.com/smogon/pokemon-showdown/blob/master/data/pokedex.ts) 等 |
| `pokemon_champions_overlay.json` | レギュレーション（M-D）固有の上書き・解禁可否・習得技（`learnableMoves`）・技使用率（`moveUsageSingle` / `moveUsageDouble`）・特性使用率（`abilityUsageSingle` / `abilityUsageDouble`） | 参加ポケモン: [公式 M-D 参加一覧](https://web-view.app.pokemonchampions.jp/battle/pages/events/rs179440087330payxlf/ja/pokemon.html)<br>習得技: [Pokémon Showdown Champions learnsets.ts](https://github.com/smogon/pokemon-showdown/blob/7aa073fb2e466ad984fa24619312f87e42543a46/data/mods/champions/learnsets.ts)<br>技・特性使用率: [Smogon Stats (2026-11 chaos)](https://www.smogon.com/stats/2026-11/chaos/)（取得日: `2026-12-09`、シングル: [`gen9championsbssregmc-1500.json`](https://www.smogon.com/stats/2026-11/chaos/gen9championsbssregmc-1500.json)、ダブル: [`gen9championsvgc2026regmc-1500.json`](https://www.smogon.com/stats/2026-11/chaos/gen9championsvgc2026regmc-1500.json)） |
| `moves.json` | 技マスタ（威力・分類・タイプ・接触/範囲等のフラグ） | ゲームデータ準拠（[Pokémon Showdown Champions moves.ts](https://github.com/smogon/pokemon-showdown/blob/master/data/mods/champions/moves.ts) 等） |
| `abilities.json` | 特性マスタ（ID・日本語/英語名・検索キー・説明） | ゲームデータ準拠（[Pokémon Showdown Champions abilities.ts](https://github.com/smogon/pokemon-showdown/blob/master/data/mods/champions/abilities.ts) / [abilities.ts](https://github.com/smogon/pokemon-showdown/blob/master/data/abilities.ts)） |
| `items.json` | 持ち物マスタ（ID・カテゴリ・対象タイプ・説明） | ゲームデータ準拠 |

なげつけるの威力は [Champions 育成考察Wiki](https://champions.pokewiki.net/なげつける) を優先し、未掲載の同梱道具は [Bulbapedia](https://bulbapedia.bulbagarden.net/wiki/Fling) の表を参照しています。道具を追加するときは、道具IDと威力を照合し、`domain/engine/FlingPower.kt` を更新してください。

にぎりつぶすの基礎威力は、`120 × 相手の残りHP ÷ 相手の最大HP` を五捨五超入して1〜120に収めます。端数が0.5を超えた場合に切り上げます。[ポケモンWiki「にぎりつぶす」の技の仕様](https://wiki.xn--rckteqa2e.com/wiki/にぎりつぶす#技の仕様)

> [!NOTE]
> `pokemon_champions_overlay.json` の `moveUsageSingle` / `moveUsageDouble` や今後の特性使用率データなど、外部集計から手動反映したデータについては、更新時に取得元 URL・取得日をこの表に追記してください。

---

## 2. オフラインスプライトの取得元

スプライト PNG はコミュニティのオープンリポジトリから取得してアプリに同梱しています。

### 取得元と優先順位

[scripts/fetch_sprites.py](../scripts/fetch_sprites.py) は以下の順で画像を探索し、最初に取得できた有効な PNG を保存します。

#### ポケモン（`app/src/main/assets/sprites/pokemon/<pokemon_id>.png`）
1. **Pokémon Showdown**（HOME → DEX）
   - `https://play.pokemonshowdown.com/sprites/home/<slug>.png`
   - `https://play.pokemonshowdown.com/sprites/dex/<slug>.png`
2. **PokeAPI/sprites**（HOME → default）
   - `https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/home/<pokeapi_id>.png`
   - `https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/<pokeapi_id>.png`

- ポケモン画像は最大辺 **128px**（`POKEMON_MAX_DIM = 128`）に縮小・最適化して保存されます（Pillow インストール時）。

#### どうぐ（`app/src/main/assets/sprites/items/<item_id>.png`）
1. **PokeAPI/sprites**
   - `https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/items/<slug>.png`
2. **msikma/pokesprite**（`items-outline` 配下を以下のサブディレクトリ順で探索）
   - `https://raw.githubusercontent.com/msikma/pokesprite/master/items-outline/<subdir>/<slug>.png`
   - 探索順: `hold-item` → `berry` → `mega-stone` → `gem` → `plate` → `evo-item` → `battle-item` → `other`

### スラッグ・ID の例外マッピング

内部 ID と外部リポジトリのファイル名が一致しないケースは [scripts/fetch_sprites.py](../scripts/fetch_sprites.py) 内の辞書で管理しています。

- `POKEAPI_FORM_IDS`: フォルム違い・メガシンカ等の PokeAPI ID マッピング
- `SHOWDOWN_SLUG_OVERRIDES`: `porygon_z`、`indeedee_f`、Z-A / Champions 新規メガ等の Showdown スラッグ例外
- `ITEM_SLUG_OVERRIDES`: `dragoniteite`、`excadrillite`、`golisopodite`、`baxcaliburite` 等のどうぐスラッグ例外

---

## 3. スプライトの再取得・検証手順

`pokemon_base.json` や `items.json` にエントリを追加したあとは、プロジェクトルートから以下を実行して一括取得・検証できます（Python 3 + Pillow 推奨）。

```powershell
python scripts/fetch_sprites.py
```

### アプリ側のフォールバック仕様

[SpriteAssetLoader.kt](../app/src/main/java/com/pokechamp/calc/ui/components/SpriteAssetLoader.kt) により、専用 PNG が存在しない場合も以下で補完されます。

- **ポケモン**: `sprites/pokemon/<species.id>.png` がない場合、`sprites/pokemon/<species.baseSpeciesId>.png` にフォールバック
- **どうぐ**: `sprites/items/<itemId>.png` がない場合、アイテムカテゴリに応じた Material Symbol アイコンを表示

---

## 4. 関連リンク・ライセンス記載箇所

- [README.md](../README.md)（免責事項・クレジット・ライセンス）
- [AppLicenseCatalog.kt](../app/src/main/java/com/pokechamp/calc/ui/settings/AppLicenseCatalog.kt)（アプリ内ライセンス表示用の取得元 URL 一覧）
- 参照リポジトリ:
  - [Pokémon Showdown Sprites](https://play.pokemonshowdown.com/sprites/)
  - [PokeAPI/sprites](https://github.com/PokeAPI/sprites)
  - [msikma/pokesprite](https://github.com/msikma/pokesprite)

## 音声入力の辞書とモデル

[音声入力仕様](voice-input-spec.md)にモデルの取得元、変換、配布手順を記載。表記ゆれは `app/src/main/assets/data/voice-aliases.json` で管理する。音素辞書は `app/src/main/assets/voice/grammar.bin` に同梱する。種族・技・別名を更新した際は pyopenjtalk を使える環境で `python scripts/hubert_grammar.py` を実行し、差分と音声入力テストを確認する。
