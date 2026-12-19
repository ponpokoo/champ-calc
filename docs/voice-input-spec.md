# ChampCalc 音声入力（試作）

## 使い方

計算画面のマイクから始める。初回のみ、利用者が「ダウンロード」を押すと GitHub Releases から HuBERT v4（約91 MiB）を取得する。マイクの許可を求めるのはモデルの検証後。通常計算にはダウンロードもマイク権限も不要。キューの行編集中はマイクを表示せず、音声による変更も受け付けない。

- 「ガブリアス じしん アシレーヌ」のように攻撃側・ダメージ計算可能な技・防御側をまとめて話す。技は2体目の後でもよい。
- 「ガブリアス ようき Aプラス2 じしん ヒードラン ずぶとい Bマイナス1」のように性格、能力値、ランクも指定できる。相手の性格を名前より先に言うときは「相手 ずぶとい ヒードラン」と区切る。
- ランクは−6〜＋6の指定値に設定する。能力値の数値は0〜32をSP、それより大きな値を実数値として扱う。指定した実数値に到達できない場合や合計SPの超過は確認を求める。
- 認識後は候補や手入力で修正できる。持ち物、場、単独の変更は手入力を使う。辞書外の発話は既知の語に置換される可能性がある。攻撃・防御・場を選択した場合は該当する入力先のみを編集する。
- 「通常表示へ」で確定した計算条件を引き継ぐ。未確定の下書きは破棄する。既存の[加算キュー](queue-spec.md)は変更しない。「ステロ」は単発計算の攻撃前に1回だけ適用する。

## 端末内での認識

16 kHz・モノラルの音声をメモリ内で処理し、約1.2秒の無音、停止操作、または最長25秒で区切る。録音ファイルは作成せず外部にも送信しない。バックグラウンド移行で受付を停止する。Android 標準の音声サービスへの切り替えは行わない。

ONNX Runtime CPU 4スレッドで推論し、音素列を辞書と照合する。探索幅256と512の最上位が異なる場合や候補が競合する場合は保留する。能力値記号と数字の双方に競合がある場合と、カタカナ語の語尾3文字以上が一致する場合は保留範囲を広げる。同じ記号が連続したままなら別の能力値への自動補正を避ける。語が競る場合は0.95倍・1.05倍の速度で再認識する。保留時は自動反映せず候補を表示する。

デバッグ版のみ「集計」から一時的な認識履歴を確認できる。書き出すJSONには認識文・候補が含まれる。音声は含まれない。対応端末の下限は未確定。

## モデル配布と更新

- [公開先](https://github.com/ponpokoo/champ-calc/releases/tag/voice-hubert-v4-1) の hubert-v4-int8.onnx は95,190,484バイト。SHA-256 は `9f165406271e0877f68657a5aa7b3b134483cbc91ecfc0386fb9b7af6b08e889`。
- [元の重み](https://huggingface.co/prj-beatrice/japanese-hubert-base-phoneme-ctc-v4/tree/f5fe07043bcb0b77a86faf72ac6d8fc1ae558f99) は Project Beatrice による rinna/japanese-hubert-base の追加学習版。Apache License 2.0。ONNX opset 17に変換し、行列積を動的INT8量子化、畳み込み重みをチャンネル別に8ビット化した。
- モデルはバックアップ対象外のアプリ専用領域に保存する。長さとSHA-256が一致した一時ファイルのみ採用する。次回もローカルで検証し、正常なら通信しない。アプリデータの削除・アンインストールで消える。
- モデルを更新するときは音素IDと辞書の互換性、実機精度を確認し、独立した新しいタグでモデル・ライセンス本文・変更内容を公開する。過去のタグは上書きしない。アプリ側の [VoiceModel.kt](../app/src/main/java/com/pokechamp/calc/data/voice/VoiceModel.kt) でURL、ファイル名、サイズ、ハッシュを更新する。配布済みのアプリが任意の最新版を自動で取得することはない。

## 録音60件の再測定

ローカルの .haas/phone/samples/ に cases.tsv と60件のPCMがある場合のみ実施できる。録音はGit管理外。通常ビルドには含めない。

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest -PhubertBenchmark=true
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
```

別IDの測定版（com.pokechamp.calc.benchmark）を開き、マイクからモデルを取得した後に次を実行する。

```powershell
adb shell am instrument -w -e threads 4 com.pokechamp.calc.benchmark.test/com.pokechamp.calc.ui.components.HubertBenchmark
adb exec-out run-as com.pokechamp.calc.benchmark cat files/bench4.tsv
```

正解・誤確定・保留を分けて照合する。調整に使用した録音での結果を、未評価の話者や他端末での精度として扱わない。測定後は測定専用アプリと録音入りテストAPKを端末から削除する。
