# ChampCalc

『Pokémon Champions（ポケモンチャンピオンズ）』レギュレーション M-D に対応した、Android ネイティブのオフライン・ダメージ計算アプリです。

## 主な特徴

- **Pokémon Champions（Reg M-D）準拠の計算エンジン**
  - シングル / ダブル（範囲技 0.75 倍・単体当て切替）対応
  - **SP システム**（各ステータス `0..32`、合計最大 `66`、`実数値 = floor((2 × 種族値 + 31) / 2) + 5 + SP` / HP は `+ 60 + SP`）および実数値直接入力・性格補正・ランク補正
  - 4096 スケール丸め・天候・フィールド・壁・急所・メガシンカ・レギュレーション M-D 固有の特性・技調整に対応
- **加算タイムライン（複数ターン・複合ダメージキュー）**
  - 複数の攻撃や定数ダメージ・回復（ステルスロック、すなあらし、やけど、しおづけ、たべのこし、オボンのみ等）をキューに追加し、正確な乱数畳み込みで累計撃破率と残 HP 範囲を算出
- **直感的な残 HP% ゲージ & 逆算**
  - 防御側 HP% ゲージをドラッグ操作でき、表示 HP% から整数 HP 範囲を逆算して確定・乱数判定に反映
- **Material 3 Expressive UI & オフライン完結**
  - 攻撃（Warm Coral）・防御（Cool Azure）・場/その他（Fresh Sage）の色分けレイアウト、固定ボトム結果バーによる片手親指ファースト操作
  - バンドル済みオフラインスプライト（ポケモン・どうぐ）とマスター JSON により、通信不要で瞬時に動作
- **マイパーティ & 計算履歴（Room）**
  - よく使う育成個体（SP 配分・性格・特性・持ち物・技）の保存・ワンタップ呼び出し、計算結果の履歴保存とテキスト共有に対応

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
  - 環境変数 `JAVA_HOME` を Android Studio JBR に設定してください（例: Windows の場合 `C:\Users\<USER>\AppData\Local\Programs\android-studio\jbr`）。
- **Android SDK**（API 37 / `platforms;android-37` および `build-tools;37.0.0`）
- プロジェクトルートに `local.properties`（Git 管理外）を作成し、SDK パスを指定:
  ```properties
  sdk.dir=C\:\\path\\to\\Android\\Sdk
  ```

### ユニットテストの実行

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

### Debug APK のビルド & 実機インストール

```powershell
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

### オフラインスプライトの再取得（任意）

スプライト PNG は `app/src/main/assets/sprites/` に同梱済みですが、マスターデータ追加時に以下のスクリプトで再取得・検証できます（Python 3 + Pillow 推奨）。

```powershell
python scripts/fetch_sprites.py
```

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

## 免責事項・クレジット

- 本アプリ（ChampCalc）は個人開発の**非公式ファンメイドツール**です。株式会社ポケモン・任天堂株式会社・株式会社クリーチャーズ・株式会社ゲームフリークとは一切関係ありません。
- ポケットモンスター・ポケモン・Pokémon は任天堂・クリーチャーズ・ゲームフリークの登録商標です。
- オフラインスプライトの取得元（オープンなコミュニティリポジトリ）:
  - [Pokémon Showdown](https://play.pokemonshowdown.com/sprites/)
  - [PokeAPI/sprites](https://github.com/PokeAPI/sprites)
  - [msikma/pokesprite](https://github.com/msikma/pokesprite)
