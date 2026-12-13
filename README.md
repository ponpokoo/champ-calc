# ChampCalc

ChampCalc は『Pokémon Champions（ポケモンチャンピオンズ）』のレギュレーション M-D に対応する、Android 向けの非公式ダメージ計算アプリです。Android 8.0（API 26）以上で動作します。計算に使うデータと画像はアプリに同梱しており、ダメージ計算やデータの保存はオフラインで使えます。

## 主な機能

- **ダメージ計算** — シングル・ダブルに対応。SP 配分（各ステータス最大 32、合計最大 66）または実数値を入力し、性格、ランク、持ち物、特性、メガシンカ、天候、壁、急所などを指定できます。ダメージ範囲、確定数、乱数ごとのダメージ、計算過程を確認できます。技は習得技に絞り込めます。
- **残り HP の指定** — 防御側の HP バーで残り HP を指定できます。割合で入力した場合は、表示上の HP% に対応する整数 HP の範囲を求めて撃破判定に反映します。
- **加算キュー** — 攻撃、定数ダメージ、回復を順番に並べ、防御側の残り HP と累計撃破率を計算できます。各攻撃は追加時の計算条件を保持し、行の並べ替えや無効化に応じて結果を更新します。
- **マイポケモン・マイパーティ** — 育成個体や構築を保存し、計算の攻撃側・防御側に呼び出せます。ポケソルや Pokémon Showdown の構築テキストも取り込めます。
- **計算履歴** — 結果の保存・ピン留め・テキスト共有に対応しています。保存した計算条件は計算画面に呼び戻せます。
- **音声・テキストでまとめて入力** — 「ガブ A200 地震 鉢巻 ステロ アシレーヌ H187 B115」のように話すと、読み取れた条件が明確なら自動で計算します。初回は攻撃側・技・相手が必須です。音声入力モードでは認識した項目が順に埋まり、条件が揃うと仮計算を表示します。発話終了後は「攻撃」「防御」「場」のマイクから条件を追加でき、「通常表示へ」で確定した条件を引き継ぎます。音声認識は Android の認識サービスを使い、端末の設定によって通信が必要な場合があります。手入力でも同じ機能を使えます。

天候や特性の発動など、対戦中の条件は手動で指定します。加算キューでは、各手順の乱数に応じた防御側の HP を次の手順へ引き継ぎます。

下部のタブで、ダメージ計算・計算履歴・パーティを切り替えられます。選択中のタブをもう一度押すと、パーティ詳細では一覧へ、一覧や計算画面では先頭へ戻ります。Android の戻る操作では、詳細を開いていれば閉じ、タブの最上位では直前に表示していたタブへ戻ります。

## 配布について

今後の GitHub Releases ではデバッグ APK を配布しません。ソースコードから動作を確認する場合は、手元でデバッグ APK をビルドしてください。 [ローカルでのビルド手順](#ローカルでのデバッグ-apk-のビルドとインストール)

不具合や要望は GitHub Issues で受け付けています。 [GitHub Issues](https://github.com/ponpokoo/champ-calc/issues)

## 技術スタック

| カテゴリ | 採用技術 |
|---|---|
| 言語 | Kotlin `2.4.21` |
| UI | Jetpack Compose（BOM `2026.09.00`）、Material 3 `1.5.0` Expressive、`androidx.graphics:graphics-shapes` |
| ビルド / SDK | Android Gradle Plugin `9.4.1`、`compileSdk = 37`、`targetSdk = 37`、`minSdk = 26` |
| データ永続化 | Room `2.8.5`（KSP `2.3.6`）、DataStore Preferences `1.3.0`、kotlinx.serialization |
| テスト | JUnit 4 + JUnit 5（Jupiter + Vintage Engine）、kotlinx-coroutines-test |

## ビルド・テスト手順

### 前提条件

- **JDK 21 以上**（Android Studio 同梱の JBR を推奨）
  - コマンドラインからビルドする場合は、環境変数 `JAVA_HOME` に JDK の場所を指定します。
- **Android SDK**（API 37 / `platforms;android-37` および `build-tools;37.0.0`）
- プロジェクトルートの `local.properties`（Git 管理外）に SDK のパスを指定します。

  ```properties
  sdk.dir=C\:\\path\\to\\Android\\Sdk
  ```

### ユニットテストの実行

GitHub Actions では、`main` への push と `main` を対象とするプルリクエストで単体テストを実行します。

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

### ローカルでのデバッグ APK のビルドとインストール

実機またはエミュレーターを接続し、プロジェクトルートで実行します。`adb` は Android SDK Platform-Tools に含まれます。

```powershell
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

### オフラインスプライトの再取得（任意）

スプライト PNG は `app/src/main/assets/sprites/` に同梱済みですが、マスターデータ追加時に以下のスクリプトで再取得・検証できます（Python 3 + Pillow 推奨）。

```powershell
python scripts/fetch_sprites.py
```

## 開発ドキュメント

- [計算画面と加算キューの仕様](docs/damage-calculation-and-queue-spec.md)
- [音声入力の仕様](docs/voice-input-spec.md)
- [マスターデータ・スプライトの取得元と更新手順](docs/data-and-sprite-sources.md)
- [開発ガイド](AGENTS.md)

## ディレクトリ構成

```text
app/src/main/
  ├── assets/data/        # オフラインマスター JSON（ポケモン・技・特性・持ち物・Reg M-D オーバーレイ）
  ├── assets/sprites/     # バンドル済みポケモン・どうぐ PNG スプライト
  └── java/com/pokechamp/calc/
      ├── domain/         # ステータス・ダメージ・HP%逆算・タイムライン・ベンチマーク計算エンジン
      ├── data/           # マスター JSON ローダー・Room DB（パーティ / 計算履歴）・DataStore
      └── ui/             # Material 3 Expressive テーマ・計算画面・パーティ画面・共有フォーマッタ
scripts/                  # スプライト取得・検証スクリプト (fetch_sprites.py)
docs/                     # 設計・計算仕様ドキュメント
```

## ライセンス

本リポジトリのオリジナルのソースコードは [MIT License](LICENSE) の下で公開しています。

同梱しているスプライト画像（Pokémon Showdown / PokeAPI / msikma/pokesprite 由来）、ゲームのデータ・名称・商標などの第三者の素材や権利は各権利者に帰属し、MIT License の適用対象外です。

ChampCalc は個人開発のファンメイドツールであり、株式会社ポケモン、任天堂株式会社、株式会社クリーチャーズ、株式会社ゲームフリークとは一切関係ありません。ポケットモンスター・ポケモン・Pokémon は任天堂・クリーチャーズ・ゲームフリークの登録商標です。
