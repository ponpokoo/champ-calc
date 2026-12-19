package com.pokechamp.calc.ui.components

import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.ui.calc.CalcUiState
import com.pokechamp.calc.ui.calc.VoiceFieldNeeded
import com.pokechamp.calc.ui.calc.VoiceTarget
import com.pokechamp.calc.ui.calc.missingVoiceFields
import com.pokechamp.calc.ui.calc.quickMovesFor

internal enum class VoiceEngine(val label: String) {
    SYSTEM("通常"), DEVICE("端末内"), WHISPER("Whisper Tiny"), HUBERT("HuBERT");
    val bundled get() = this == WHISPER || this == HUBERT
}

internal data class VoiceOptions(val engine: VoiceEngine = VoiceEngine.SYSTEM, val hints: Boolean = true)

internal data class VoiceRequest(val engine: VoiceEngine, val hints: List<String>) {
    val onDevice get() = engine == VoiceEngine.DEVICE
}

private val fieldHints = listOf("雨", "晴れ", "砂嵐", "雪", "天候なし", "エレキフィールド",
    "グラスフィールド", "サイコフィールド", "ミストフィールド", "フィールドなし", "ステロ",
    "ステルスロック", "リフレクター", "光の壁", "オーロラベール", "急所", "ステロなし")
private val itemHints = listOf("鉢巻", "こだわりハチマキ", "こだわりメガネ", "いのちのたま",
    "とつげきチョッキ", "しんかのきせき", "持ち物なし")

internal fun CalcUiState.recognitionHints(target: VoiceTarget?, draft: ParsedVoiceCommand?): List<String> {
    if (target == VoiceTarget.FIELD) return fieldHints
    val data = catalog ?: return emptyList()
    val attacker = draft?.attackerSpecies ?: this.attacker?.species?.takeIf { isVoiceFollowUp }
    val onlyMove = draft != null && missingVoiceFields(draft) == listOf(VoiceFieldNeeded.MOVE)
    val hints = linkedSetOf<String>()
    if (attacker != null && target != VoiceTarget.DEFENSE) {
        hints += quickMovesFor(attacker).map { it.nameJa }
        if (onlyMove) {
            hints += attacker.learnableMoveIds.mapNotNull { data.getMove(it)?.takeIf { move -> move.isDamageCalculable }?.nameJa }
            if (hints.isNotEmpty()) return hints.take(128)
        }
    }
    // Prioritize the full Mega names, including X/Y/Z. Never infer a form from a hint.
    val species = data.pickerPokemonList.sortedBy { it.metaRankSingle ?: Int.MAX_VALUE }
    hints += species.filter { it.isMega }.map { it.nameJa }
    hints += listOf("レジエレキ", "ブリジュラス", "ウォッシュロトム", "カバルドン")
    if (target != VoiceTarget.DEFENSE) {
        hints += listOf("じしん", "アイアンヘッド", "れいとうパンチ", "コメットパンチ",
            "ハイパーボイス", "りゅうせいぐん", "だいもんじ", "ハイドロポンプ", "10まんボルト")
    }
    hints += itemHints
    hints += Nature.entries.map { it.labelJa }
    hints += if (target == VoiceTarget.DEFENSE) listOf("HP", "防御", "特防", "残りHP")
        else listOf("攻撃", "特攻", "相手", "防御", "HP")
    if (target == null) hints += fieldHints
    hints += species.map { it.nameJa }
    return hints.take(256)
}

// One recovery per microphone session, even if the service repeats the same callback.
internal class EarlySpeechRetry {
    private var used = false
    fun reset() { used = false }
    fun allow(sinceSpeechMs: Long?, receivedText: Boolean, ending: Boolean): Boolean {
        if (used || ending || receivedText || sinceSpeechMs == null || sinceSpeechMs !in 0L..350L) return false
        used = true
        return true
    }
}
