# ChampCalc 開発ガイド

ChampCalc は Pokémon Champions の Android 向けオフラインダメージ計算アプリです。このガイドはリポジトリ全体に適用します。環境構築と実行手順は [README](README.md) を参照してください。

## 変更の進め方

- 作業前に既存の差分・実装・関連テストを確認し、ユーザーの変更を保持する。既存の処理や部品を再利用し、差分は依頼に必要な範囲に収める。
- `app/src/main/java/com/pokechamp/calc/` 配下では、計算と対戦モデルを `domain`、マスターデータ・Room・DataStore を `data`、画面と画面状態を `ui` に置く。画面状態と操作イベントは既存の ViewModel にまとめ、計算は Android に依存しない Kotlin の処理として実装する。
- 依存関係を変更するときは [Gradle バージョンカタログ](gradle/libs.versions.toml) に揃える。

## デザインと UI 実装

配色、タイポグラフィ、画面構成は Material 3 Expressive を前提に、変更する画面の現行実装とテーマ定義（`ui/theme`）に合わせてください。

- `ChampionsCalcTheme` と `ui/components` の既存部品を使う。色・文字スタイル・形はテーマから取得し、攻撃・防御・場の色は `LocalSectionToneScheme`、タイプ色は `LocalTypeColorScheme`、撃破判定と HP 帯は `LocalBattleSemanticColors` を使う。ダメージ値・HP%・確率など頻繁に更新される主要数値には、等幅数字を使う既存の文字スタイルを適用する。
- 計算画面では入力や補正を変えながら結果を見られる構成を保つ。主要操作は片手で届く画面下部に配置し、スクロール時も結果を確認できるようにする。
- 主要操作のタップ領域は最低 `48 × 48 dp` とする。アイコンだけの操作には読み上げ用のラベルを付ける。確定撃破・乱数撃破・タイプなどの状態は、色に加えてラベル・数値・形のいずれかでも識別できるようにする。
- 全画面のトップヘッダーは `AppTopHeaderBar`（`surfaceContainerHigh` 帯・高さ `48dp`）で揃え、下部タブバーと重複する戻るボタンは置かない。スリムなピルボタンは `Surface` 自体を `48dp` にせず、外側 `Box(48dp)`＋内側 `Surface(32dp)` の `SlimPillButton` でタップ領域と見た目を分離する。
- 削除・破棄などの破壊的操作は、赤く塗りつぶしたボタンや赤い塗りつぶしゴミ箱アイコンを避け、`ic_delete_outline`（`onSurfaceVariant`）や確認ダイアログの `error` 文字色 `TextButton` に抑える。条件チップ等で攻・防は `LocalSectionToneScheme` で色分けし、場の条件は無色（ニュートラル）とする。
- タイプ名はスペースが極端に狭い場合を除き略称を使わずフルネームで表示する。道具名・特性名など長くなりやすい項目は 3 列に詰め込まず、2 列＋`AutoShrinkSingleLineText` で見切れを防ぐ。
- 動きは既存テーマのモーション設定に揃える。独自のアニメーションでも端末のアニメーション無効設定を尊重する。

## 計算と保存データ

- 計算や対戦ルールを変更するときは、既存の計算エンジン（`domain/engine`）の実装と関連テストを確認する。変更に応じて 4096 スケールの丸め順、SP・HP% の境界、乱数分布や累計撃破率を検証する。
- 音声入力を変更するときは、[音声入力仕様](docs/voice-input-spec.md) と関連テスト（`VoiceCommandParserTest`）を確認する。
- マスターを変更するときは、`app/src/main/assets/data/` の JSON 間の ID 参照、レギュレーションの上書き、関連スプライトとの整合性を確認する。データと必要な画像をアプリに同梱し、オフラインで使えるようにする。外部データやスプライトを追加・更新した場合は、取得元・参照 URL・更新手順を [データ・スプライト取得元リファレンス](docs/data-and-sprite-sources.md) に記録する。
- 汎用アイテム `mega_stone_compatible`（「メガストーン（対応）」）はそのまま表示・保存せず、`MegaItemSync.resolveConcreteMegaStoneId` で種族対応の指定メガストーン（例：フシギバナイト）へ解決する。
- Room のスキーマ変更では、既存のパーティと計算履歴を保持するマイグレーションを追加し、`app/schemas/` のエクスポート済みスキーマを更新する。

## 検証と完了報告

- 計算・データ変更では `.\gradlew.bat :app:testDebugUnitTest` を実行する。UI・ビルド設定変更では `.\gradlew.bat :app:assembleDebug` を実行する。
- UI を変更した場合は、実機またはエミュレーターで変更した操作を試し、狭い画面や文字を拡大した状態で表示と操作性を確認する。現在はライトテーマ固定（ダークテーマは一時停止中）のため、ダークテーマを再開するときは両テーマで確認する。
- 完了報告には変更内容、実行した確認と結果を簡潔に記載する。
