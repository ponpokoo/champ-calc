# 計算画面と技の仕様

単発ダメージの入力と、各技に共通する計算条件をまとめる。連続する攻撃・定数ダメージ・回復の扱いは[加算キュー仕様書](queue-spec.md)を参照。

## 計算画面

選んだ技を1回使った結果を表示する。攻撃側と防御側のステータス、ランク、持ち物、特性に加え、天候、フィールド、味方の特性を計算に反映する。防御側のHPバーで計算開始時のHPを指定する。定数ダメージを選んだ場合は開始HPから技の前に一度だけ適用し、適用後のHPで技を計算する。連続技やおやこあいは全ヒットを含めて技1回として計算する。

確定数の計算と表示は現行どおりとする。計算画面には定数ダメージ欄を置き、手動回復は加算キューで指定する。

### 個別の技の扱い

計算対象外の技はパーティ・図鑑のデータに残す。計算画面の技候補から除外する。

| 系統 | 計算対象外の技 |
| --- | --- |
| 受けたダメージを返す | カウンター、ミラーコート、メタルバースト、ほうふく |
| 一撃必殺 | じわれ、つのドリル、ハサミギロチン、ぜったいれいど |
| 現在HPを直接扱う | いかりのまえば、カタストロフィ、がむしゃら、いのちがけ、いたみわけ |
| 別の技を呼び出す | ねごと、まねっこ、さいはい |
| パーティの参加メンバーで威力・回数が変わる | ふくろだたき |

| 技 | 計算上の扱い |
| --- | --- |
| ちきゅうなげ、ナイトヘッド | タイプ無効を判定したうえでLv.50の固定50ダメージ。 |
| なげつける | 攻撃側の道具から威力を決める。投げられる道具がなければ技ダメージは0。道具の消費と投げた道具の追加効果は処理しない。 |
| はきだす | 「たくわえる」の0〜3回を連続技と同じ形式で選択する。0回は技ダメージ0、1〜3回は威力100・200・300。 |
| アシストパワー、つけあがる | 威力20〜860の直接入力。 |
| ふんどのこぶし、おはかまいり | 被弾回数・味方のひんし回数を連続技と同じ形式で選択する。 |
| きまぐレーザー | 技名横の「×2」ボタンで威力80と160を切り替え、選んだ威力で撃破率を計算する。 |
| ソーラービーム、ソーラーブレード | 雨・砂嵐・雪で威力半減。メガソーラーと、雨でのばんのうがさによる例外を適用する。 |
| フライングプレス | 技のタイプとひこうの相性を組み合わせる。 |
| のしかかり、ドラゴンダイブ、フライングプレス、ヒートスタンプ、ヘビーボンバー、サンダーダイブ、じしん、なみのり、うずしお | 防御側の定数ダメージの下に、選んだ技に対応する「ちいさくなる」「あなをほる」「ダイビング」を表示する。オンにすると最終ダメージ補正に2倍を適用する。 [Pokémon Champions 技一覧](https://www.serebii.net/pokemonchampions/moves.shtml) · [Pokémon Showdown の計算処理](https://github.com/smogon/pokemon-showdown/blob/7aa073fb2e466ad984fa24619312f87e42543a46/data/moves.ts) |
| ボディプレス | 攻撃側の「防御」を入力する。 |
| イカサマ | 攻撃側カードの「攻撃(防御側)」で、防御側の攻撃を入力する。 |
| サイコショック、サイコブレイク | 攻撃側の「特攻」と防御側の「防御」を入力する。 |
| シェルアームズ | 自動・物理・特殊から選ぶ。自動では能力値とランクから物理・特殊の基礎ダメージを比較し、同値では特殊を使う。物理では攻撃と防御、特殊では特攻と特防を入力する。物理は接触技として扱う。 |
| ドラゴンアロー | シングルは2ヒット。ダブルは相手1体への1・2ヒットを選択でき、初期値は1。 |
| ネズミざん | 命中した回数を1〜10から選択する。いかさまダイス有効時は4〜10。初期値は10で、撃破率は指定した回数を前提とする。 |
| ポルターガイスト | 相手の持ち物の有無にかかわらず、技が成立した場合のダメージを計算する。 |
| アイアンローラー | フィールドの有無にかかわらず、技が成立した場合のダメージを計算する。フィールドの消去は手動で指定する。 |
| ふいうち、はやてがえし、ゲップ、きあいパンチ、とっておき、ねこだまし、であいがしら | 技が成立した場合のダメージを計算する。成立条件の入力欄は設けない。 |
| いびき | 攻撃側の状態にかかわらず、通常の攻撃技としてダメージを計算する。 |

## 加算キュー

「+ キュー追加」で現在の攻撃を追加する。タブ操作、個体の同期、行の上書き、開始HP、きのみ、履歴の仕様と検証例は[加算キュー仕様書](queue-spec.md)にまとめている。

## 検証と実装の参照先

- 計算画面の表示と操作は [CalcScreen.kt](../app/src/main/java/com/pokechamp/calc/ui/calc/CalcScreen.kt) を参照。
- [CalcViewModel.kt](../app/src/main/java/com/pokechamp/calc/ui/calc/CalcViewModel.kt) が操作を受け付け、画面状態を更新する。[CalcViewModelTest.kt](../app/src/test/java/com/pokechamp/calc/ui/calc/CalcViewModelTest.kt) で入力変更、キューの独立性、履歴の復元を検証する。
- 初期値・種族・技候補は [CalcBattleInputs.kt](../app/src/main/java/com/pokechamp/calc/ui/calc/CalcBattleInputs.kt)、特性・持ち物・フォルムは [CalcSideEdits.kt](../app/src/main/java/com/pokechamp/calc/ui/calc/CalcSideEdits.kt)、技ごとの入力条件は [CalcMoveConditions.kt](../app/src/main/java/com/pokechamp/calc/ui/calc/CalcMoveConditions.kt) を参照。
- [CalcRecalculation.kt](../app/src/main/java/com/pokechamp/calc/ui/calc/CalcRecalculation.kt) では通常の入力変更時に条件を更新して単発計算を行う。[CalcHistoryRestore.kt](../app/src/main/java/com/pokechamp/calc/ui/calc/CalcHistoryRestore.kt) からスナップショットを復元するときは保存済みの条件で再計算する。
- 単発計算は [DamageCalculator.kt](../app/src/main/java/com/pokechamp/calc/domain/engine/DamageCalculator.kt) が結果を組み立て、[KoSummaryCalculator.kt](../app/src/main/java/com/pokechamp/calc/domain/engine/KoSummaryCalculator.kt) が撃破までの攻撃回数と HP 境界による判定の差を求める。天候・フィールドの影響の表示は [EnvironmentImpacts.kt](../app/src/main/java/com/pokechamp/calc/domain/engine/EnvironmentImpacts.kt) を参照。
- 単発計算とキューの各攻撃は [DamageRollCalculator.kt](../app/src/main/java/com/pokechamp/calc/domain/engine/DamageRollCalculator.kt) で同じ手順で16通りの乱数を計算する。技のタイプと威力は [MovePowerResolver.kt](../app/src/main/java/com/pokechamp/calc/domain/engine/MovePowerResolver.kt)、攻撃・防御の実数値補正は [StatModifierCalculator.kt](../app/src/main/java/com/pokechamp/calc/domain/engine/StatModifierCalculator.kt)、タイプ一致や半減きのみなどの補正は [DamageModifiers.kt](../app/src/main/java/com/pokechamp/calc/domain/engine/DamageModifiers.kt) を参照。
- 計算エンジンの既存テストは [DamageCalculatorTest.kt](../app/src/test/java/com/pokechamp/calc/domain/DamageCalculatorTest.kt) を参照。
