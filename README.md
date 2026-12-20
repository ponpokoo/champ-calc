# ChampCalc

『Pokémon Champions（ポケモンチャンピオンズ）』のレギュレーション M-D に対応する、Android 向けの非公式オフラインダメージ計算アプリです（Android 8.0 / API 26 以上）。

## 主な機能

- **[ダメージ計算](docs/damage-calculation-and-queue-spec.md)** — シングル・ダブル対応。SP 配分（各最大 32 / 合計最大 66）または実数値で計算し、ダメージ範囲・確定数・乱数内訳・計算過程を確認できます。
- **残り HP の指定** — 防御側の HP バーから実数値または割合（%）で開始 HP を指定できます。
- **[加算キュー](docs/queue-spec.md)** — 攻撃・定数ダメージ・回復を順に並べ、防御側の残り HP と累計撃破率を計算できます。
- **マイポケモン・マイパーティ** — 育成個体や構築を保存・呼び出しできます（ポケソル / Pokémon Showdown テキスト取込対応）。
- **計算履歴** — 結果の保存・ピン留め・テキスト共有・条件の呼び戻しに対応しています。
- **[音声入力ガイド](docs/voice-input-guide.md)** — 計算画面のマイクから「ガブリアス じしん アシレーヌ」のようにまとめて入力できます。初回のみ GitHub Releases から任意の音声モデル（約91 MiB）を取得します。認識は端末内で行い、録音は保存・送信しません。開発者向けの[音声入出力仕様書](docs/voice-input-spec.md)もあります。

## インストール・お問い合わせ

- **APK ダウンロード**: [GitHub Releases](https://github.com/ponpokoo/champ-calc/releases)
- **不具合報告・要望**: [GitHub Issues](https://github.com/ponpokoo/champ-calc/issues)

## ビルド・テスト

Android SDK（API 37）と JDK 21 以上を用意し、`local.properties` に `sdk.dir` を設定したうえで実行します。

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

## ライセンス

オリジナルのソースコードは [MIT License](LICENSE) の下で公開しています。

同梱しているスプライト画像（Pokémon Showdown / PokeAPI / msikma/pokesprite 由来）およびゲームのデータ・名称・商標などの権利は各権利者に帰属し、MIT License の対象外です。

ChampCalc は個人開発のファンメイドツールであり、株式会社ポケモン、任天堂株式会社、株式会社クリーチャーズ、株式会社ゲームフリークとは一切関係ありません。ポケットモンスター・ポケモン・Pokémon は任天堂・クリーチャーズ・ゲームフリークの登録商標です。
