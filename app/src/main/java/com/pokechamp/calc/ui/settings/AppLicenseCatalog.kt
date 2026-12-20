package com.pokechamp.calc.ui.settings

import com.pokechamp.calc.BuildConfig

data class AppVersionInfo(
    val versionName: String,
    val versionCode: Int
) {
    val displayText: String
        get() = "$versionName ($versionCode)"
}

data class LicenseCreditItem(
    val name: String,
    val licenseName: String,
    val copyrightOrSource: String,
    val descriptionJa: String,
    val licenseText: String? = null
)

object AppLicenseCatalog {

    fun currentVersion(
        versionName: String = BuildConfig.VERSION_NAME,
        versionCode: Int = BuildConfig.VERSION_CODE
    ): AppVersionInfo = AppVersionInfo(
        versionName = versionName,
        versionCode = versionCode
    )

    const val APP_NAME = "ChampCalc"
    const val APP_LICENSE_NAME = "MIT License"

    const val APP_LICENSE_TEXT = """MIT License

Copyright (c) 2026 ponpokoo

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE."""

    const val APACHE_2_NOTICE = """Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    https://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License."""

    const val UNOFFICIAL_DISCLAIMER_JA =
        "ChampCalc は非公式のファンメイド計算ツールです。株式会社ポケモン、任天堂株式会社、株式会社クリーチャーズ、株式会社ゲームフリークとは一切関係ありません。作中に登場する名称・データ・画像等の権利はそれぞれの権利者に帰属します。"

    val bundledLibraries: List<LicenseCreditItem> = listOf(
        LicenseCreditItem(
            name = "ONNX Runtime Android",
            licenseName = "MIT License",
            copyrightOrSource = "Copyright (c) Microsoft Corporation",
            descriptionJa = "端末内での音声認識に使用しています。",
            licenseText = """MIT License

Copyright (c) Microsoft Corporation

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE."""
        ),
        LicenseCreditItem(
            name = "Japanese HuBERT phoneme CTC v4（追加ダウンロード）",
            licenseName = "Apache License 2.0",
            copyrightOrSource = "Project Beatrice / rinna Co., Ltd.",
            descriptionJa = "日本語音声認識用に ONNX に変換し、INT8 量子化しています。",
            licenseText = APACHE_2_NOTICE
        ),
        LicenseCreditItem(
            name = "AndroidX / Jetpack Compose / Material 3",
            licenseName = "Apache License 2.0",
            copyrightOrSource = "Copyright The Android Open Source Project",
            descriptionJa = "UI 構築（Compose, Material 3, Navigation, Activity, Lifecycle, Core KTX, SplashScreen, Graphics Shapes）に使用しています。",
            licenseText = APACHE_2_NOTICE
        ),
        LicenseCreditItem(
            name = "AndroidX Room & DataStore",
            licenseName = "Apache License 2.0",
            copyrightOrSource = "Copyright The Android Open Source Project",
            descriptionJa = "パーティデータ・計算履歴・アプリ設定のローカル保存に使用しています。",
            licenseText = APACHE_2_NOTICE
        ),
        LicenseCreditItem(
            name = "Kotlin / kotlinx.coroutines / kotlinx.serialization",
            licenseName = "Apache License 2.0",
            copyrightOrSource = "Copyright JetBrains s.r.o. and Kotlin contributors",
            descriptionJa = "アプリケーション実装、非同期処理、同梱 JSON データの読み込みに使用しています。",
            licenseText = APACHE_2_NOTICE
        )
    )

    val bundledAssets: List<LicenseCreditItem> = listOf(
        LicenseCreditItem(
            name = "VOICEVOX:四国めたん",
            licenseName = "VOICEVOX 音源利用規約",
            copyrightOrSource = "https://zunko.jp/con_ongen_kiyaku.html",
            descriptionJa = "音声入力時の計算結果と操作案内に使用しています。"
        ),
        LicenseCreditItem(
            name = "Material Icons",
            licenseName = "Apache License 2.0",
            copyrightOrSource = "Copyright Google LLC",
            descriptionJa = "アプリ内の各種 UI アイコン（ベクタードローアブル）に使用しています。",
            licenseText = APACHE_2_NOTICE
        ),
        LicenseCreditItem(
            name = "Pokémon Showdown Sprites",
            licenseName = "Community Sprite Repository",
            copyrightOrSource = "https://play.pokemonshowdown.com/sprites/",
            descriptionJa = "オフライン表示用のポケモンスプライト画像の取得元として利用しています。"
        ),
        LicenseCreditItem(
            name = "PokeAPI / sprites",
            licenseName = "Community Sprite Repository",
            copyrightOrSource = "https://github.com/PokeAPI/sprites",
            descriptionJa = "オフライン表示用のポケモン・どうぐスプライト画像の取得元として利用しています。"
        ),
        LicenseCreditItem(
            name = "PokéSprite (msikma/pokesprite)",
            licenseName = "MIT License (コード・メタデータ)",
            copyrightOrSource = "https://github.com/msikma/pokesprite",
            descriptionJa = "オフライン表示用のどうぐアイコンの取得元として利用しています。スプライト画像の権利は原権利者に帰属します。"
        )
    )
}
