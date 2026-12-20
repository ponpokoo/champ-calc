package com.pokechamp.calc.ui.components

enum class VoiceGuideSectionId(
    val chipLabel: String,
    val title: String
) {
    ORDER("基本・順番", "話す順番"),
    STATS("能力値・性格", "能力値と性格"),
    ITEMS("持ち物", "持ち物"),
    ABILITIES("特性", "特性"),
    MOVES("技の威力・回数", "技の威力と回数"),
    FORMS("フォルム", "フォルム"),
    TROUBLESHOOTING("困ったとき", "困ったとき")
}

data class VoiceGuideIntro(
    val headline: String,
    val firstExample: String,
    val firstExampleCaption: String,
    val steps: List<String>
)

data class VoiceGuideRow(
    val primary: String,
    val secondary: String,
    val isSpeechPrimary: Boolean = false
)

data class VoiceGuideStatReading(
    val symbol: String,
    val statName: String,
    val reading: String
)

data class VoiceGuideFaq(
    val question: String,
    val answer: String
)

sealed interface VoiceGuideBlock {
    data class LeadText(val text: String) : VoiceGuideBlock
    data class SubHeading(val text: String) : VoiceGuideBlock
    data class SpeechExample(
        val phrase: String,
        val caption: String? = null
    ) : VoiceGuideBlock
    data class ExampleRows(
        val rows: List<VoiceGuideRow>
    ) : VoiceGuideBlock
    data class StatReadingGrid(
        val pairs: List<Pair<VoiceGuideStatReading, VoiceGuideStatReading>>
    ) : VoiceGuideBlock
    data class TwoColumnTable(
        val leftHeader: String,
        val rightHeader: String,
        val rows: List<Pair<String, String>>
    ) : VoiceGuideBlock
    data class ChipGroup(
        val label: String,
        val items: List<String>
    ) : VoiceGuideBlock
    data class BulletList(
        val items: List<String>
    ) : VoiceGuideBlock
    data class NoteBox(val text: String) : VoiceGuideBlock
    data class FaqList(val items: List<VoiceGuideFaq>) : VoiceGuideBlock
}

data class VoiceGuideSection(
    val id: VoiceGuideSectionId,
    val blocks: List<VoiceGuideBlock>
)

object VoiceInputGuideCatalog {

    val intro = VoiceGuideIntro(
        headline = "マイクを押して、攻撃するポケモン・技・相手を続けて話します。",
        firstExample = "ガブリアス　じしん　アシレーヌ",
        firstExampleCaption = "まずはこの一言で試してください",
        steps = listOf(
            "画面下の中央にあるマイクをタップします。初回は音声モデル（約91 MiB）をダウンロードし、マイクの使用を許可します。その後はオフラインで使えます。",
            "起動音が鳴るか「話しかけてください」と表示されたら、例のように話します。空白は言葉の区切りで、途中で長く黙ると入力が終わります。",
            "話し終わると計算画面に反映されます。「認識内容の調整」が出たら候補を確認して「反映」を押します。"
        )
    )

    val sections: List<VoiceGuideSection> = listOf(
        VoiceGuideSection(
            id = VoiceGuideSectionId.ORDER,
            blocks = listOf(
                VoiceGuideBlock.LeadText(
                    "持ち物や特性はポケモン名の後、回数や威力は技名の直後に続けます。技は最後に回してもかまいません。"
                ),
                VoiceGuideBlock.ExampleRows(
                    rows = listOf(
                        VoiceGuideRow(
                            primary = "両方に持ち物を指定",
                            secondary = "サーフゴー　メガネ　ゴールドラッシュ　カイリュー　チョッキ"
                        ),
                        VoiceGuideRow(
                            primary = "そうだいしょう（味方2体ひんし）",
                            secondary = "ドドゲザン　そうだいしょう2　ハチマキ　ドゲザン　ガブリアス"
                        ),
                        VoiceGuideRow(
                            primary = "相手のHPと防御を実数値で指定してから技を言う",
                            secondary = "ガブリアス　アシレーヌ　エイチ187　ビー115　じしん"
                        ),
                        VoiceGuideRow(
                            primary = "相手の性格を名前より先に言う",
                            secondary = "ガブリアス　じしん　相手　ずぶとい　アシレーヌ"
                        )
                    )
                ),
                VoiceGuideBlock.NoteBox(
                    "新しく音声入力するときは、毎回ポケモン2体と技をまとめて話します。持ち物だけの変更や、天候・壁・急所・ステルスロックの指定は計算画面で操作してください。前の計算で設定した場の条件も確認しましょう。"
                )
            )
        ),
        VoiceGuideSection(
            id = VoiceGuideSectionId.STATS,
            blocks = listOf(
                VoiceGuideBlock.LeadText(
                    "ゲームのステータス画面に表示される実数値での指定がおすすめです。SPの振り方が分からなくてもそのまま指定できます。"
                ),
                VoiceGuideBlock.SpeechExample(
                    phrase = "ガブリアス　エー182　じしん　アシレーヌ",
                    caption = "攻撃182なら「エー ひゃくはちじゅうに」と読みます"
                ),
                VoiceGuideBlock.StatReadingGrid(
                    pairs = listOf(
                        VoiceGuideStatReading("H", "HP", "エイチ") to VoiceGuideStatReading("C", "特攻", "シー"),
                        VoiceGuideStatReading("A", "攻撃", "エー") to VoiceGuideStatReading("D", "特防", "ディー"),
                        VoiceGuideStatReading("B", "防御", "ビー") to VoiceGuideStatReading("S", "素早さ", "エス")
                    )
                ),
                VoiceGuideBlock.SubHeading("ランクも指定するとき"),
                VoiceGuideBlock.LeadText(
                    "ランク補正前の実数値に続けて、同じ能力の記号と「プラス」または「マイナス」をはっきり発音します。ランクは−6〜＋6で指定でき、HPには指定できません。"
                ),
                VoiceGuideBlock.SpeechExample(
                    phrase = "ガブリアス　エー182　エー プラス1　じしん　アシレーヌ",
                    caption = "「エー1」は攻撃にSPを1振る指定になります"
                ),
                VoiceGuideBlock.SubHeading("SP・性格と初期値"),
                VoiceGuideBlock.BulletList(
                    items = listOf(
                        "符号のない数字は、33以上なら実数値、0〜32ならSPとして扱います（「エー32」＝32振り、「エー0」＝無振り）。同じ能力に実数値とSPは併用できません。",
                        "性格は「いじっぱり」「ようき」「ひかえめ」などゲーム内の名前で指定できます。実数値に届かない場合やSP合計が66を超える場合は確認が出ます。",
                        "省略した場合、攻撃側はA・C各32（ほか0）、防御側はすべて0、性格は補正なしから始まります。攻撃側で使わない側を減らすときは「シー0」などを足してください。"
                    )
                )
            )
        ),
        VoiceGuideSection(
            id = VoiceGuideSectionId.ITEMS,
            blocks = listOf(
                VoiceGuideBlock.LeadText(
                    "正式名と、表にある短い呼び方を使えます。短い名前で聞き間違いが続くときは正式名で試してください。"
                ),
                VoiceGuideBlock.TwoColumnTable(
                    leftHeader = "持ち物",
                    rightHeader = "短い呼び方",
                    rows = listOf(
                        "こだわりハチマキ" to "ハチマキ",
                        "こだわりメガネ" to "メガネ",
                        "いのちのたま" to "たま",
                        "とつげきチョッキ" to "チョッキ",
                        "たつじんのおび" to "おび",
                        "しんかのきせき" to "きせき",
                        "いかさまダイス" to "ダイス",
                        "ノーマルジュエル" to "ジュエル",
                        "半減きのみ" to "半減",
                        "タイプ強化" to "タイプきょうか",
                        "持ち物なし" to "もちものなし"
                    )
                ),
                VoiceGuideBlock.NoteBox(
                    "「タイプ強化」は技の威力を1.2倍にします。「半減きのみ」は効果ばつぐんの技と等倍のノーマル技が対象です。個別の道具名を覚えずに使えます。"
                ),
                VoiceGuideBlock.SubHeading("はたきおとす"),
                VoiceGuideBlock.ExampleRows(
                    rows = listOf(
                        VoiceGuideRow(
                            primary = "マスカーニャ　はたきおとす　カイリュー",
                            secondary = "取り外せる「持ち物あり」で威力1.5倍",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "マスカーニャ　はたきおとす　持ち物なし　カイリュー",
                            secondary = "持ち物なしで通常威力",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "マスカーニャ　はたきおとす　メガフシギバナ",
                            secondary = "必要なメガストーンを保持（通常威力）",
                            isSpeechPrimary = true
                        )
                    )
                ),
                VoiceGuideBlock.NoteBox(
                    "この初期値は音声入力限定です。相手に道具を指定した場合は、その道具で計算します。"
                )
            )
        ),
        VoiceGuideSection(
            id = VoiceGuideSectionId.ABILITIES,
            blocks = listOf(
                VoiceGuideBlock.LeadText(
                    "指定を省くと通常の計算画面と同じ初期特性が選ばれます。シングルとダブルで異なる場合があります。"
                ),
                VoiceGuideBlock.ExampleRows(
                    rows = listOf(
                        VoiceGuideRow(
                            primary = "そうだいしょう2",
                            secondary = "登場時にひんしだった味方の数を0〜5で指定",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "もうか・げきりゅう・しんりょく・むしのしらせ",
                            secondary = "名前を言うと発動（技の残りHPとは別に指定）",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "こんじょう・アナライズ",
                            secondary = "名前を言うと発動",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "もらいび / もらいび発動",
                            secondary = "特性のみ選択 / 「発動」付きで炎技の強化もオン",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "マルチスケイル・マルスケ",
                            secondary = "特性を選択（HP満タン時に軽減）",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "特性なし・マルスケなし・マルチスケイルなし",
                            secondary = "その側の特性を解除",
                            isSpeechPrimary = true
                        )
                    )
                ),
                VoiceGuideBlock.ChipGroup(
                    label = "このほか名前で指定できる特性",
                    items = listOf(
                        "てきおうりょく",
                        "ちからもち",
                        "テクニシャン",
                        "きれあじ",
                        "ちからずく",
                        "かたやぶり",
                        "サンパワー",
                        "てんねん"
                    )
                ),
                VoiceGuideBlock.SpeechExample(
                    phrase = "ガブリアス　げきりん　カイリュー　マルスケなし"
                )
            )
        ),
        VoiceGuideSection(
            id = VoiceGuideSectionId.MOVES,
            blocks = listOf(
                VoiceGuideBlock.LeadText(
                    "数字は普通に読みます。「おはかまいり2」は「おはかまいり に」、「4回」は「よんかい」です。"
                ),
                VoiceGuideBlock.ExampleRows(
                    rows = listOf(
                        VoiceGuideRow(
                            primary = "おはかまいり2",
                            secondary = "味方がひんしになった回数（0〜100）",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "ふんどのこぶし3",
                            secondary = "攻撃を受けた回数（0〜6）",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "はきだす2",
                            secondary = "たくわえた回数（0〜3）",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "アシストパワー140 / つけあがる100",
                            secondary = "技の威力（20〜860）",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "ふんか50パーセント",
                            secondary = "攻撃側の残りHPの割合（1〜100%）",
                            isSpeechPrimary = true
                        ),
                        VoiceGuideRow(
                            primary = "じたばた 残り1",
                            secondary = "攻撃側の残りHPの実数値（1〜最大HP）",
                            isSpeechPrimary = true
                        )
                    )
                ),
                VoiceGuideBlock.ChipGroup(
                    label = "残りHPを指定できる5技（割合・実数値どちらも可、省略時は満タン）",
                    items = listOf(
                        "しおふき",
                        "ふんか",
                        "ドラゴンエナジー",
                        "じたばた",
                        "きしかいせい"
                    )
                ),
                VoiceGuideBlock.SpeechExample(
                    phrase = "コータス　ふんか50パーセント　ガブリアス"
                ),
                VoiceGuideBlock.SubHeading("威力を2倍にする"),
                VoiceGuideBlock.LeadText(
                    "「たたりめ にばい」のように、技名に「2倍」を付けます。"
                ),
                VoiceGuideBlock.ChipGroup(
                    label = "対応する13技",
                    items = listOf(
                        "たたりめ",
                        "ひゃっきやこう",
                        "ベノムショック",
                        "どくばりセンボン",
                        "からげんき",
                        "じだんだ",
                        "やけっぱち",
                        "ゆきなだれ",
                        "ダメおし",
                        "しっぺがえし",
                        "うっぷんばらし",
                        "りんしょう",
                        "きまぐレーザー"
                    )
                ),
                VoiceGuideBlock.NoteBox(
                    "「からげんき2倍」は、計算画面の2倍指定と同じく、通常は攻撃側をどく状態にして計算します。"
                ),
                VoiceGuideBlock.SubHeading("連続技のヒット数"),
                VoiceGuideBlock.SpeechExample(
                    phrase = "ガブリアス　ダイス　スケイルショット4回　カイリュー"
                ),
                VoiceGuideBlock.ExampleRows(
                    rows = listOf(
                        VoiceGuideRow(
                            primary = "2〜5回（省略時 5回）",
                            secondary = "スケイルショット、つららばり、タネマシンガン、ロックブラスト、みずしゅりけん、ミサイルばり、スイープビンタ、ボーンラッシュ"
                        ),
                        VoiceGuideRow(
                            primary = "1〜3回（省略時 3回）",
                            secondary = "トリプルアクセル"
                        ),
                        VoiceGuideRow(
                            primary = "1〜10回（省略時 10回）",
                            secondary = "ネズミざん"
                        )
                    )
                ),
                VoiceGuideBlock.NoteBox(
                    "いかさまダイスを持つと、2〜5回技とネズミざんは4回以上です。スキルリンクが有効なら2〜5回技は5回固定です。ほかの固定回数技は本来の回数を使います。"
                )
            )
        ),
        VoiceGuideSection(
            id = VoiceGuideSectionId.FORMS,
            blocks = listOf(
                VoiceGuideBlock.LeadText(
                    "名前だけでは候補が複数あるときは、フォルムや性別まで続けて話します。"
                ),
                VoiceGuideBlock.ExampleRows(
                    rows = listOf(
                        VoiceGuideRow(
                            primary = "メガシンカ",
                            secondary = "メガゲンガー / メガリザードン エックス / メガリザードン ワイ"
                        ),
                        VoiceGuideRow(
                            primary = "フォルム",
                            secondary = "ギルガルド シールド / ギルガルド ブレード"
                        ),
                        VoiceGuideRow(
                            primary = "性別",
                            secondary = "イダイトウ オス / イダイトウ メス"
                        )
                    )
                ),
                VoiceGuideBlock.SpeechExample(
                    phrase = "イダイトウ オス　てきおうりょく　おはかまいり2　カイリュー"
                )
            )
        ),
        VoiceGuideSection(
            id = VoiceGuideSectionId.TROUBLESHOOTING,
            blocks = listOf(
                VoiceGuideBlock.FaqList(
                    items = listOf(
                        VoiceGuideFaq(
                            question = "候補が出る・数値が違う",
                            answer = "「認識内容の調整」で発話全体と数字を確認してください。別の候補を選ぶか、攻撃・技・防御を個別に選び直して「反映」を押します。持ち物や回数が違う場合は「話し直す」も使えます。"
                        ),
                        VoiceGuideFaq(
                            question = "途中で入力が終わる・何度も聞き返される",
                            answer = "約1.2秒の無音で話し終わりと判定します。まずはポケモン2体と技だけで試し、細かい条件は計算画面で足してください。加算キューの行を編集中はマイクが表示されません。"
                        ),
                        VoiceGuideFaq(
                            question = "読み上げが聞こえない",
                            answer = "設定の「音声入力」で「計算結果の読み上げ」「音声操作の案内」「マイク起動音」を個別に切り替えられます。端末のメディア音量も確認してください。マナー・サイレント時はイヤホンやヘッドホンを使ってください。\n音声入力が確定すると「確定1発」「乱数2発、12.5パーセント」のように読み上げます（確率を読むのは乱数1発・2発のみ）。手入力で条件を変えたときや、一部の特殊な撃破判定では読み上げません。"
                        )
                    )
                )
            )
        )
    )
}
