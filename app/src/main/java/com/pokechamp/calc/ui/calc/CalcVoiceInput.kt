package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.engine.VoiceCommandParser
import com.pokechamp.calc.domain.engine.VoiceSide
import com.pokechamp.calc.domain.engine.VoiceSwitch
import com.pokechamp.calc.domain.model.*

data class VoiceCalculation(val command: ParsedVoiceCommand, val result: DamageResult)

internal enum class VoiceFieldNeeded(val label: String) {
    ATTACKER("攻撃側"), MOVE("技"), DEFENDER("相手")
}

internal fun CalcUiState.missingVoiceFields(input: ParsedVoiceCommand): List<VoiceFieldNeeded> = buildList {
    if (input.attackerSpecies == null && (!isVoiceFollowUp || attacker == null)) add(VoiceFieldNeeded.ATTACKER)
    if (input.move == null && (!isVoiceFollowUp || selectedMove == null)) add(VoiceFieldNeeded.MOVE)
    if (input.defenderSpecies == null && (!isVoiceFollowUp || defender == null)) add(VoiceFieldNeeded.DEFENDER)
}

internal fun CalcUiState.parseVoice(
    text: String,
    defending: Boolean = liveVoiceInput?.endsOnDefense == true,
    target: VoiceTarget? = null
): ParsedVoiceCommand {
    val parser = requireNotNull(catalog).voiceParser
    if (target == VoiceTarget.FIELD) return parser.parseField(text)
    val move = selectedMove.takeIf { isVoiceFollowUp }
    // A pause between "H32" and "20" must not change the inferred B/D allocation.
    val previous = liveVoiceInput
    if (defending && previous != null && previous.defense.sp.keys == setOf(StatType.HP)) {
        val stat = when (move?.category) {
            MoveCategory.PHYSICAL -> StatType.DEF
            MoveCategory.SPECIAL -> StatType.SPD
            else -> null
        }
        val amount = VoiceCommandParser.standaloneSp(text)
        if (stat != null && amount != null && stat !in previous.defenderActualStats) {
            return ParsedVoiceCommand(text, defense = VoiceSide(sp = mapOf(stat to amount)), endsOnDefense = true)
        }
    }
    val command = parser.parse(text, move)
    if (!defending || command.attackerSpecies != null && command.defenderSpecies != null) return command
    return parser.parse(text, move, startOnDefense = true)
}

// Reparse the full utterance so e.g. an omitted B/D after H32 can use the new move.
internal fun CalcUiState.completeVoice(
    draft: ParsedVoiceCommand,
    answer: String,
    target: VoiceFieldNeeded
): ParsedVoiceCommand {
    val part = parseVoice(answer)
    if (part.attackerSpecies != null && part.defenderSpecies != null && part.move != null) return part
    // Don't force a side change just because a species or move is still missing.
    if (part.attackerSpecies == null && part.defenderSpecies == null && part.move == null) {
        if ((part.isEmpty && !part.sideSpecified) || part.warnings.isNotEmpty()) return draft
        val appended = parseVoice("${draft.rawText} $answer")
        return if (appended.warnings.size <= draft.warnings.size) appended else draft
    }
    val text = when (target) {
        VoiceFieldNeeded.ATTACKER -> "攻撃側 $answer ${draft.rawText}"
        VoiceFieldNeeded.MOVE, VoiceFieldNeeded.DEFENDER -> "${draft.rawText} $answer"
    }
    val combined = parseVoice(text)
    // Repeating a partial command must not duplicate already filled fields.
    return if (missingVoiceFields(combined).size < missingVoiceFields(draft).size) combined else draft
}

internal enum class VoiceTarget(val label: String) { ATTACK("攻撃"), DEFENSE("防御"), FIELD("場") }

// Only a new "まとめて" session needs a fresh parser context. The last calculation
// remains committed in the ViewModel until a complete command replaces it.
internal fun CalcUiState.voiceDraftFor(target: VoiceTarget?): CalcUiState =
    if (target == null && isVoiceFollowUp) copy(isVoiceFollowUp = false, liveVoiceInput = null) else this

internal fun ParsedVoiceCommand.acceptedBy(target: VoiceTarget?): Boolean {
    val hasAttack = attackerSpecies != null || attackerActualStats.isNotEmpty() || attack != VoiceSide() || move != null
    val hasDefense = defenderSpecies != null || defenderActualStats.isNotEmpty() || defense != VoiceSide() || defenderHpPercent != null
    val hasField = field.weather != null || field.terrain != null || field.switches.keys.any { it != VoiceSwitch.CRIT }
    return when (target) {
        null -> true
        VoiceTarget.ATTACK -> !hasDefense && !hasField
        VoiceTarget.DEFENSE -> !hasAttack && field.labels.isEmpty()
        VoiceTarget.FIELD -> !hasAttack && !hasDefense
    }
}

internal fun CalcUiState.voicePreviewResult(command: ParsedVoiceCommand): CalcUiState? {
    if (missingVoiceFields(command).isNotEmpty() || command.isEmpty) return null
    val preview = previewVoice(command)
    if (preview.warnings.isNotEmpty()) return null
    return recalculateAfterEdit(this, preview.state)
}

// Segment callbacks can arrive back-to-back before Compose observes the last calculation.
internal class VoiceSegments(initial: CalcUiState) {
    var state = initial
        private set

    fun resolve(
        prefix: String, answers: List<String>, manualSide: Boolean?, target: VoiceTarget? = null,
        includesDraft: Set<Int> = emptySet()
    ): VoiceDecision {
        val defending = manualSide ?: state.liveVoiceInput?.endsOnDefense ?: false
        val lead = prefix.ifBlank {
            if (!state.isVoiceFollowUp && defending) "防御側" else ""
        }
        val commands = answers.mapIndexed { index, answer ->
            val line = if (index in includesDraft) answer else "$lead $answer".trim()
            state.parseVoice(line, defending && state.isVoiceFollowUp, target)
        }
        val decision = state.chooseVoiceCommand(commands, target)
        if (decision.autoApply) {
            val command = requireNotNull(decision.best)
            state = state.previewVoice(command).state.copy(
                isVoiceInputSheetOpen = true, isVoiceFollowUp = true, liveVoiceInput = command
            )
        }
        return decision
    }
}

internal data class VoiceDecision(
    val best: ParsedVoiceCommand?,
    val alternatives: List<String>,
    val ambiguous: Boolean,
    val autoApply: Boolean,
    val sourceIndex: Int = -1
)

private data class RankedVoiceCommand(val command: ParsedVoiceCommand, val score: Int, val clear: Boolean)

internal fun CalcUiState.chooseVoiceCommand(commands: List<ParsedVoiceCommand>, target: VoiceTarget? = null): VoiceDecision {
    val ranked = commands.filterNot { it.isEmpty }.map { command ->
        val warnings = previewVoice(command).warnings
        val missing = missingVoiceFields(command)
        val score = command.matchScore - warnings.size - 10 * missing.size
        RankedVoiceCommand(command, score, missing.isEmpty() && warnings.isEmpty() && command.acceptedBy(target))
    }.sortedWith(compareByDescending<RankedVoiceCommand> { it.clear }.thenByDescending { it.score })
        .distinctBy { it.command.toSummaryJa() }
    val top = ranked.firstOrNull() ?: return VoiceDecision(null, emptyList(), false, false)
    val ambiguous = ranked.drop(1).any { it.clear == top.clear && it.score == top.score }
    return VoiceDecision(top.command, ranked.drop(1).map { it.command.rawText }, ambiguous,
        top.clear && !ambiguous, commands.indexOfFirst { it === top.command })
}

internal data class VoicePreview(val state: CalcUiState, val warnings: List<String>)

internal fun CalcUiState.previewVoice(command: ParsedVoiceCommand): VoicePreview {
    val warnings = command.warnings.toMutableList()
    var next = this
    command.attackerSpecies?.let { next = next.withSpecies(it, asAttacker = true) }
    command.defenderSpecies?.let { next = next.withSpecies(it, asAttacker = false) }
    fun equip(input: VoiceSide, attacking: Boolean) {
        if (input.item == null && !input.removeItem) return
        val before = if (attacking) next.attacker else next.defender
        next = next.withItem(input.item, attacking)
        val after = if (attacking) next.attacker else next.defender
        if (after?.itemId != input.item?.id || before?.species != after?.species) {
            warnings.add("持ち物とフォルムを確認してください（${after?.species?.nameJa}）")
        }
    }
    equip(command.attack, true)
    equip(command.defense, false)
    val move = command.move ?: if (isVoiceFollowUp) selectedMove else next.selectedMove
    if (next.attacker == null || next.defender == null || move?.isDamageCalculable != true) {
        warnings.add("攻撃側・技・防御側を確認してください")
    }

    fun BattleSide.resolve(input: VoiceSide, actual: Map<StatType, Int>): BattleSide {
        var result = copy(
            nature = input.nature ?: nature,
            spread = input.sp.entries.fold(spread) { s, (key, value) -> s.withStat(key, value) },
            stages = input.stages.entries.fold(stages) { s, (key, value) -> s.withStage(key, value) },
            status = when (input.burn) {
                true -> StatusCondition.BURN
                false -> if (status == StatusCondition.BURN) StatusCondition.NONE else status
                null -> status
            }
        )
        if (input.nature == null) {
            actual.forEach { (key, value) -> result = result.withActualStat(key, value, move?.category) }
        }
        // Recheck all requested stats against the final shared nature.
        actual.forEach { (key, value) ->
            val sp = StatCalculator.spForTargetActualStat(species, value, result.nature, key)
            result = result.copy(spread = result.spread.withStat(key, sp))
            val resolved = StatCalculator.calculateStat(species, sp, result.nature, key)
            if (resolved != value) warnings.add("${species.nameJa} ${key.shortLabel}$value → $resolved")
        }
        if ((actual.isNotEmpty() || input.sp.isNotEmpty()) && !result.spread.isValid) {
            warnings.add("${species.nameJa} の合計SPが66を超えています（${result.spread.total}）")
        }
        return result
    }

    val switches = command.field.switches
    val walls = field.defenderSide
    next = next.copy(
        attacker = next.attacker?.resolve(command.attack, command.attackerActualStats),
        defender = next.defender?.resolve(command.defense, command.defenderActualStats),
        selectedMove = move,
        defenderHpInput = defenderHpInput.copy(percent = command.defenderHpPercent
            ?: if (command.defenderSpecies != null) 100 else defenderHpInput.percent),
        field = field.copy(
            weather = command.field.weather ?: field.weather,
            terrain = command.field.terrain ?: field.terrain,
            isCriticalHit = switches[VoiceSwitch.CRIT] ?: field.isCriticalHit,
            defenderSide = walls.copy(
                reflect = switches[VoiceSwitch.REFLECT] ?: walls.reflect,
                lightScreen = switches[VoiceSwitch.LIGHT] ?: walls.lightScreen,
                auroraVeil = switches[VoiceSwitch.VEIL] ?: walls.auroraVeil
            )
        ),
        isVoiceInputSheetOpen = false,
        isVoiceFollowUp = false
    )
    switches[VoiceSwitch.ROCK]?.let { enabled ->
        val type = FixedEventType.STEALTH_ROCK
        val active = singleFixedSteps.any { it is TimelineStep.FixedEvent && it.eventType == type && it.enabled }
        if (active != enabled) next = next.toggleSingleFixedEvent(type)
    }
    return VoicePreview(next, warnings)
}

internal fun CalcUiState.restoreVoiceInputs(old: CalcUiState) = copy(
    attacker = old.attacker, defender = old.defender, selectedMove = old.selectedMove,
    attackerQuickMoves = old.attackerQuickMoves, defenderQuickMoves = old.defenderQuickMoves,
    defenderMove = old.defenderMove, field = old.field, defenderHpInput = old.defenderHpInput,
    singleFixedSteps = old.singleFixedSteps
)
