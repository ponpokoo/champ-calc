package com.pokechamp.calc.ui.components

import android.content.Context
import android.content.Intent

internal fun sharePlainText(context: Context, text: String, chooserTitle: String = "ChampCalc - 計算結果を共有") {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}
