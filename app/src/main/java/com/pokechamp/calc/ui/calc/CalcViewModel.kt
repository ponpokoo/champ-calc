package com.pokechamp.calc.ui.calc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pokechamp.calc.data.local.CalcHistoryRepository
import com.pokechamp.calc.data.local.LocalPartyRepository
import com.pokechamp.calc.data.local.UserPreferencesRepository
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.domain.engine.DamageCalculator
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderDamageCondition
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.SideConditions
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.party.SavedPokemonUiItem
import com.pokechamp.calc.ui.party.observePartyUiItems
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CalcViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val masterDataRepository: MasterDataRepository,
    private val calcHistoryRepository: CalcHistoryRepository,
    private val localPartyRepository: LocalPartyRepository
) : ViewModel(), CalcScreenCallbacks {

    private val _uiState = MutableStateFlow(CalcUiState(isLoading = true))
    val uiState: StateFlow<CalcUiState> = _uiState.asStateFlow()

    private var initialBattleFormat = BattleFormat.SINGLES

    init {
        viewModelScope.launch {
            val prefs = runCatching { userPreferencesRepository.preferences.first() }.getOrNull()
            val catalog = withContext(Dispatchers.Default) { masterDataRepository.load() }
            initializeWithCatalog(
                catalog = catalog,
                initialFormat = if (prefs?.battleFormat == "DOUBLES") BattleFormat.DOUBLES else BattleFormat.SINGLES,
                recentIds = prefs?.recentPokemonIds.orEmpty()
            )

            localPartyRepository.observePartyUiItems(flowOf(catalog)).collect { (partyItems, savedItems) ->
                _uiState.update { it.copy(parties = partyItems, savedPokemonList = savedItems) }
            }
        }
    }

    private fun initializeWithCatalog(
        catalog: MasterDataSnapshot,
        initialFormat: BattleFormat,
        recentIds: List<String>
    ) {
        val speciesList = catalog.pickerPokemonList
        val movesList = catalog.movesList
        val defaultAttackerSpecies = speciesList.firstOrNull { it.id == "garchomp" }
            ?: speciesList.firstOrNull()
        val defaultDefenderSpecies = speciesList.firstOrNull { it.id == "primarina" }
            ?: speciesList.getOrNull(1)
            ?: defaultAttackerSpecies

        if (defaultAttackerSpecies == null || defaultDefenderSpecies == null || movesList.isEmpty()) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }

        initialBattleFormat = initialFormat
        _uiState.update { current ->
            val baseState = current.copy(
                isLoading = false,
                catalog = catalog,
                recentPokemonIds = recentIds
            )
            val defaults = withDefaultBattleInputs(baseState, defaultAttackerSpecies, defaultDefenderSpecies, initialFormat)
            recalculate(defaults)
        }
    }

    fun loadFromSavedPokemon(item: SavedPokemonUiItem, asAttacker: Boolean) {
        if (!asAttacker && _uiState.value.queueEdit != null) return
        updateAndRecalc { it.withSavedPokemon(item, asAttacker) }
    }

    fun loadFromHistory(entity: SavedCalcResultEntity): Boolean {
        _uiState.update { it.restoreHistory(entity) ?: return false }
        return true
    }

    override fun onOpenPicker(target: CalcPickerTarget) {
        _uiState.update { if (it.queueEdit != null && target == CalcPickerTarget.DEFENDER_POKEMON) it else it.copy(activePicker = target) }
    }

    override fun onDismissPicker() {
        _uiState.update { it.copy(activePicker = CalcPickerTarget.NONE) }
    }

    override fun onOpenPartyPicker(asAttacker: Boolean) {
        if (!asAttacker && _uiState.value.queueEdit != null) return
        _uiState.update {
            it.copy(
                partyPickerTargetSide = if (asAttacker) PartyLoadTargetSide.ATTACKER else PartyLoadTargetSide.DEFENDER
            )
        }
    }

    override fun onDismissPartyPicker() {
        _uiState.update { it.copy(partyPickerTargetSide = PartyLoadTargetSide.NONE) }
    }

    override fun onSelectFromPartyPicker(item: SavedPokemonUiItem) {
        val target = _uiState.value.partyPickerTargetSide
        if (target == PartyLoadTargetSide.NONE) return
        loadFromSavedPokemon(item, asAttacker = target == PartyLoadTargetSide.ATTACKER)
    }

    override fun onOpenDetailDialog() {
        _uiState.update { if (it.damageResult != null) recalculate(it.copy(isDetailDialogOpen = true)) else it }
    }

    override fun onDismissDetailDialog() {
        _uiState.update { it.copy(isDetailDialogOpen = false, critDamageResult = null) }
    }

    private var voiceEditStart: CalcUiState? = null
    private var previousVoiceEdit: CalcUiState? = null

    override fun onBeginVoiceEdit() {
        voiceEditStart = _uiState.value
    }

    override fun onUndoVoiceEdit() {
        if (_uiState.value.queueEdit != null) return
        val before = previousVoiceEdit ?: return
        previousVoiceEdit = null
        _uiState.update { current ->
            recalculate(current.restoreVoiceInputs(before)).copy(
                liveVoiceInput = before.liveVoiceInput, isVoiceFollowUp = before.isVoiceFollowUp
            )
        }
        val restored = _uiState.value
        voiceEditStart = restored
        voiceUndo = if (restored.liveVoiceInput == null) null else voiceUndo?.let { it.first to restored }
    }

    override fun onOpenVoiceInputSheet(followUp: Boolean) {
        if (_uiState.value.queueEdit != null) return
        _uiState.update { it.copy(isVoiceInputSheetOpen = true, isVoiceFollowUp = followUp, liveVoiceInput = null) }
        previousVoiceEdit = null
        onBeginVoiceEdit()
    }

    override fun onDismissVoiceInputSheet() {
        voiceEditStart = null
        previousVoiceEdit = null
        _uiState.update { it.copy(isVoiceInputSheetOpen = false, isVoiceFollowUp = false, liveVoiceInput = null) }
    }

    private var voiceUndo: Pair<CalcUiState, CalcUiState>? = null

    override fun onUndoVoiceCommand() {
        if (_uiState.value.queueEdit != null) return
        val (before, after) = voiceUndo ?: return
        voiceUndo = null
        _uiState.update { current ->
            if (current.restoreVoiceInputs(after) == current) recalculate(current.restoreVoiceInputs(before))
            else current
        }
    }

    override fun onApplyVoiceCommand(parsed: ParsedVoiceCommand, keepListening: Boolean): String {
        if (_uiState.value.queueEdit != null || parsed.isEmpty || _uiState.value.missingVoiceFields(parsed).isNotEmpty()) return ""
        parsed.attackerSpecies?.let { recordRecentPokemon(it.id) }
        parsed.defenderSpecies?.let { recordRecentPokemon(it.id) }
        parsed.move?.let { move ->
            viewModelScope.launch {
                runCatching { userPreferencesRepository.recordRecentMove(move.id) }
            }
        }

        val before = _uiState.value
        val after = _uiState.updateAndGet { current ->
            val calculated = recalculateAfterEdit(current, current.previewVoice(parsed).state)
            calculated.copy(
                isVoiceInputSheetOpen = keepListening,
                isVoiceFollowUp = keepListening,
                liveVoiceInput = parsed.takeIf { keepListening }
            )
        }
        previousVoiceEdit = voiceEditStart
        // One undo restores all confirmed segments of this microphone session.
        val original = if (before.liveVoiceInput != null) voiceUndo?.first ?: before else before
        voiceUndo = original to after
        return parsed.toSummaryJa()
    }

    override fun onOpenTypeEditor(asAttacker: Boolean) {
        _uiState.update {
            it.copy(
                typeEditorTarget = if (asAttacker) TypeEditorTarget.ATTACKER else TypeEditorTarget.DEFENDER
            )
        }
    }

    override fun onDismissTypeEditor() {
        _uiState.update { it.copy(typeEditorTarget = TypeEditorTarget.NONE) }
    }

    override fun onSetAttackerCustomTypes(customTypes: List<PokemonType>?) =
        updateAttacker { it.withCustomTypes(customTypes) }

    override fun onSetDefenderCustomTypes(customTypes: List<PokemonType>?) =
        updateDefender { it.withCustomTypes(customTypes) }

    override fun onToggleShowBothDefenseStats() {
        _uiState.update { it.copy(showBothDefenseStats = !it.showBothDefenseStats) }
    }

    override fun onSelectAttackerSpecies(species: PokemonSpecies) {
        recordRecentPokemon(species.id)
        updateAndRecalc { it.withSpecies(species, asAttacker = true) }
    }

    override fun onSelectDefenderSpecies(species: PokemonSpecies) {
        if (_uiState.value.queueEdit != null) return
        recordRecentPokemon(species.id)
        updateAndRecalc { it.withSpecies(species, asAttacker = false) }
    }

    override fun onSelectMove(move: MoveData) {
        if (!move.isDamageCalculable) return
        viewModelScope.launch {
            runCatching { userPreferencesRepository.recordRecentMove(move.id) }
        }
        updateAndRecalc { it.copy(selectedMove = move) }
    }

    override fun onSelectAttackerAbility(ability: AbilityData?) =
        updateAttacker { it.withAbility(ability) }

    override fun onSelectDefenderAbility(ability: AbilityData?) =
        updateDefender { it.withAbility(ability) }

    override fun onToggleAttackerAbilityBoosted() = updateAttacker { it.toggleAbilityBoost(asAttacker = true) }

    override fun onToggleDefenderAbilityBoosted() = updateDefender { it.toggleAbilityBoost(asAttacker = false) }

    override fun onSelectAttackerItem(item: ItemData?) =
        updateAndRecalc { it.withItem(item, asAttacker = true) }

    override fun onSelectDefenderItem(item: ItemData?) =
        updateAndRecalc { it.withItem(item, asAttacker = false) }

    override fun onToggleAttackerMega(megaFormId: String?) =
        updateAndRecalc { it.withMegaForm(megaFormId, asAttacker = true) }

    override fun onToggleDefenderMega(megaFormId: String?) =
        updateAndRecalc { it.withMegaForm(megaFormId, asAttacker = false) }

    override fun onToggleBattleForm(asAttacker: Boolean) {
        _uiState.update { recalculate(it.toggleBattleForm(asAttacker)) }
    }

    override fun onAttackerSpChange(stat: StatType, sp: Int) =
        updateAttacker { it.copy(spread = it.spread.withStat(stat, sp)) }

    override fun onDefenderSpChange(stat: StatType, sp: Int) =
        updateDefender { it.copy(spread = it.spread.withStat(stat, sp)) }

    override fun onSetAttackerActualStat(stat: StatType, targetActualStat: Int) =
        updateAttacker { it.withActualStat(stat, targetActualStat, selectedMove?.category) }

    override fun onSetDefenderActualStat(stat: StatType, targetActualStat: Int) =
        updateDefender { it.withActualStat(stat, targetActualStat, selectedMove?.category) }

    override fun onStepAttackerActualStat(stat: StatType, delta: Int) =
        updateAttacker { it.stepActualStat(stat, delta) }

    override fun onStepDefenderActualStat(stat: StatType, delta: Int) =
        updateDefender { it.stepActualStat(stat, delta) }

    override fun onAttackerNatureSignChange(stat: StatType, sign: Int) =
        updateAttacker { it.copy(nature = resolveNatureForStatSign(it.nature, stat, sign, selectedMove?.category)) }

    override fun onDefenderNatureSignChange(stat: StatType, sign: Int) =
        updateDefender { it.copy(nature = resolveNatureForStatSign(it.nature, stat, sign, selectedMove?.category)) }

    override fun onAttackerStageChange(stat: StatType, stage: Int) =
        updateAttacker { it.copy(stages = it.stages.withStage(stat, stage)) }

    override fun onDefenderStageChange(stat: StatType, stage: Int) =
        updateDefender { it.copy(stages = it.stages.withStage(stat, stage)) }

    override fun onToggleAttackerBurn() = updateAttacker {
        it.copy(status = if (it.status == StatusCondition.BURN) StatusCondition.NONE else StatusCondition.BURN)
    }

    override fun onSetAttackerStatus(status: StatusCondition) = updateAttacker { it.withAttackerStatus(status) }

    override fun onToggleMoveTargetStatus() =
        updateAndRecalc { it.toggleMoveTargetStatus() }

    override fun onToggleManualDoublePower() =
        updateAndRecalc { it.toggleManualDoublePower() }

    override fun onToggleDefenderDamageCondition(condition: DefenderDamageCondition) =
        updateAndRecalc { it.toggleDefenderDamageCondition(condition) }

    override fun onSetMoveConditionValue(value: Int) =
        updateAndRecalc { it.withMoveConditionValue(value) }

    override fun onSetSupremeOverlordCount(count: Int) =
        updateAndRecalc { it.withSupremeOverlordCount(count) }

    override fun onSetAttackerSpeedOverride(speed: Int?) = updateField {
        copy(powerConditions = powerConditions.copy(attackerSpeedOverride = speed?.coerceIn(1, 10000)))
    }

    override fun onSetDefenderSpeedOverride(speed: Int?) = updateField {
        copy(powerConditions = powerConditions.copy(defenderSpeedOverride = speed?.coerceIn(1, 10000)))
    }

    override fun onToggleCriticalHit() = updateField { copy(isCriticalHit = !isCriticalHit) }

    override fun onToggleHelpingHand() = updateAttackerConditions { copy(helpingHand = !helpingHand) }

    override fun onToggleSingleTargetOverride() = updateField { copy(isSingleTargetOverride = !isSingleTargetOverride) }

    override fun onSelectShellSideArmCategory(category: MoveCategory?) =
        updateField { copy(shellSideArmCategory = category) }

    override fun onSetManualHitCount(count: Int?) = updateField { copy(manualHitCount = count) }

    override fun onToggleProtectActive() = updateField { copy(isProtectActive = !isProtectActive) }

    override fun onDefenderHpPercentChange(percent: Int) = updateAndRecalc {
        it.copy(defenderHpInput = it.defenderHpInput.copy(percent = percent.coerceIn(1, 100)))
    }

    fun onDefaultBattleFormatChanged(format: BattleFormat) {
        initialBattleFormat = format
        onSelectBattleFormat(format)
    }

    override fun onSelectBattleFormat(format: BattleFormat) = updateField { copy(format = format) }

    override fun onSelectWeather(weather: Weather) = updateField {
        copy(weather = if (this.weather == weather) Weather.NONE else weather)
    }

    override fun onSelectTerrain(terrain: Terrain) = updateField {
        copy(terrain = if (this.terrain == terrain) Terrain.NONE else terrain)
    }

    override fun onToggleGravity() = updateField { copy(gravity = !gravity) }

    override fun onToggleAttackerGrounded() = updateAttacker {
        it.copy(isGroundedOverride = if (it.isGroundedOverride == true) null else true)
    }

    override fun onToggleDefenderGrounded() = updateDefender {
        it.copy(isGroundedOverride = if (it.isGroundedOverride == true) null else true)
    }

    override fun onToggleReflect() = updateDefenderConditions { copy(reflect = !reflect) }

    override fun onToggleLightScreen() = updateDefenderConditions { copy(lightScreen = !lightScreen) }

    override fun onToggleAuroraVeil() = updateDefenderConditions { copy(auroraVeil = !auroraVeil) }

    override fun onToggleFriendGuard() = updateDefenderConditions { copy(friendGuard = !friendGuard) }

    override fun onToggleBattery() = updateAttackerConditions { copy(battery = !battery) }

    override fun onTogglePowerSpot() = updateAttackerConditions { copy(powerSpot = !powerSpot) }

    override fun onToggleSteelySpirit() = updateAttackerConditions { copy(steelySpirit = !steelySpirit) }

    override fun onTogglePlusMinus() = updateAttackerConditions { copy(plusMinus = !plusMinus) }

    override fun onToggleFlowerGift() = updateAttackerConditions { copy(flowerGift = !flowerGift) }

    override fun onSwapSides() {
        if (_uiState.value.queueEdit == null) updateAndRecalc { it.swapSides() }
    }

    override fun onResetBattleInputs() {
        _uiState.update { current ->
            val attacker = current.attacker ?: return@update current
            val defender = current.defender ?: return@update current
            recalculate(withDefaultBattleInputs(current, attacker.species, defender.species, initialBattleFormat))
        }
    }

    override fun onAddCurrentToQueue(): Boolean = addCurrentAttack(overwrite = false)

    override fun onConfirmQueueOverwrite(): Boolean = addCurrentAttack(overwrite = true)

    override fun onDismissQueueOverwrite() {
        _uiState.update { it.copy(isQueueOverwriteDialogOpen = false) }
    }

    private fun addCurrentAttack(overwrite: Boolean): Boolean {
        // Use the committed row ID so a retry of the atomic update cannot report a rejected addition.
        val id = UUID.randomUUID().toString()
        val updated = _uiState.updateAndGet { it.addCurrentAttack(id, overwrite) }
        return updated.timelineSteps.lastOrNull()?.id == id
    }

    override fun onToggleSingleFixedEvent(type: FixedEventType) =
        updateAndRecalc { it.toggleSingleFixedEvent(type) }

    override fun onToggleFixedEventInQueue(type: FixedEventType) =
        _uiState.update { it.toggleQueueFixedEvent(type) }

    override fun onEditQueueHp(maxHp: Int, startHp: Int) =
        _uiState.update { it.editQueueHp(maxHp, startHp) }

    internal fun startEdit(id: String) = _uiState.updateAndGet { it.startQueueEdit(id) }.queueEdit != null

    internal fun finishEdit(save: Boolean) = _uiState.updateAndGet {
        if (save) it.commitQueueEdit() else it.cancelQueueEdit()
    }.queueEdit == null

    internal fun duplicate(id: String) = _uiState.update { it.duplicateAttack(id) }

    internal fun adjust(asAttacker: Boolean, before: BattleSide, next: BattleSide) =
        _uiState.update { it.adjustQueue(asAttacker, before, next) }

    internal fun applyBuild(asAttacker: Boolean, side: BattleSide) =
        _uiState.update { it.applyQueueBuild(asAttacker, side) }

    override fun onMoveTimelineStep(fromIndex: Int, toIndex: Int) =
        _uiState.update { it.moveQueueStep(fromIndex, toIndex) }

    override fun onToggleTimelineStep(stepId: String, enabled: Boolean) =
        _uiState.update { it.setQueueStepEnabled(stepId, enabled) }

    override fun onRemoveTimelineStep(stepId: String) =
        _uiState.update { it.removeQueueStep(stepId) }

    override fun onClearTimeline() {
        _uiState.update { it.cancelQueueEdit().copy(timelineStart = null, timelineSteps = emptyList(), timelineResult = null) }
    }

    override fun onSaveCurrentResult() {
        val cur = _uiState.value
        val atk = cur.attacker ?: return
        val def = cur.defender ?: return
        val mv = cur.selectedMove ?: return
        val res = cur.damageResult ?: return
        val enabledFixedSteps = DamageCalculator.fixedDamageSteps(cur.singleFixedSteps, def)
        val enabledFixedTypes = enabledFixedSteps.map { it.eventType }.toSet()
        val entity = CalcHistoryEntryBuilder.buildSingleSavedEntity(
            attacker = atk,
            defender = def,
            move = mv,
            field = cur.field,
            defenderHpInput = cur.defenderHpInput,
            result = res,
            allAbilities = cur.allAbilities,
            allItems = cur.allItems,
            singleFixedEvents = enabledFixedTypes,
            fixedEventTimelineSteps = enabledFixedSteps
        )
        viewModelScope.launch {
            calcHistoryRepository.saveResult(entity)
            _uiState.update { it.copy(recentlySaved = true) }
            delay(1800L)
            _uiState.update { it.copy(recentlySaved = false) }
        }
    }

    override fun onSaveTimelineResult() {
        val cur = _uiState.value
        val atk = cur.attacker ?: return
        val start = cur.timelineStart ?: return
        val mv = cur.selectedMove ?: return
        val tlResult = cur.timelineResult ?: return
        if (cur.timelineSteps.isEmpty()) return
        val entity = CalcHistoryEntryBuilder.buildTimelineSavedEntity(
            fallbackAttacker = atk,
            defender = start.defender,
            fallbackMove = mv,
            field = start.field,
            defenderHpInput = start.hpInput,
            steps = cur.timelineSteps,
            result = tlResult,
            start = start
        )
        viewModelScope.launch {
            calcHistoryRepository.saveResult(entity)
        }
    }

    override fun buildCurrentShareText(): String? {
        val cur = _uiState.value
        val atk = cur.attacker ?: return null
        val def = cur.defender ?: return null
        val mv = cur.selectedMove ?: return null
        val res = cur.damageResult ?: return null
        return CalcShareFormatter.buildSingleShareText(
            attacker = atk,
            defender = def,
            move = mv,
            field = cur.field,
            defenderHpPercent = cur.defenderHpInput.percent,
            result = res,
            allAbilities = cur.allAbilities,
            allItems = cur.allItems
        )
    }

    override fun buildTimelineShareText(): String? {
        val cur = _uiState.value
        val start = cur.timelineStart ?: return null
        val tlResult = cur.timelineResult ?: return null
        if (cur.timelineSteps.isEmpty()) return null
        return CalcShareFormatter.buildTimelineShareText(
            defender = start.defender,
            steps = cur.timelineSteps,
            defenderHpPercent = tlResult.startHpRange.percent,
            result = tlResult
        )
    }

    private fun updateAndRecalc(transform: (CalcUiState) -> CalcUiState) {
        _uiState.update { current ->
            var next = transform(current)
            if (current.queueEdit != null) {
                if (next.hasDifferentQueueTarget) return@update current
                val atk = next.attacker
                if (atk != null && current.attacker?.species?.queueIdentityKey != atk.species.queueIdentityKey) {
                    next = next.copy(attacker = atk.withBuild(current.firstAttacker(atk.species.queueIdentityKey)))
                }
                for ((before, after) in listOf(current.attacker to next.attacker, current.defender to next.defender)) {
                    if (before != null && after != null && !after.spread.isValid &&
                        after.spread != before.spread && after.spread.total >= before.spread.total
                    ) return@update current
                }
            }
            recalculateAfterEdit(current, next)
        }
    }

    private fun updateAttacker(transform: CalcUiState.(BattleSide) -> BattleSide) =
        updateAndRecalc { state ->
            val attacker = state.attacker ?: return@updateAndRecalc state
            state.copy(attacker = state.transform(attacker))
        }

    private fun updateDefender(transform: CalcUiState.(BattleSide) -> BattleSide) =
        updateAndRecalc { state ->
            val defender = state.defender ?: return@updateAndRecalc state
            state.copy(defender = state.transform(defender))
        }

    private fun updateField(transform: FieldState.() -> FieldState) =
        updateAndRecalc { it.copy(field = it.field.transform()) }

    private fun updateAttackerConditions(transform: SideConditions.() -> SideConditions) =
        updateField { copy(attackerSide = attackerSide.transform()) }

    private fun updateDefenderConditions(transform: SideConditions.() -> SideConditions) =
        updateField { copy(defenderSide = defenderSide.transform()) }

    private fun recordRecentPokemon(speciesId: String) {
        viewModelScope.launch {
            runCatching { userPreferencesRepository.recordRecentPokemon(speciesId) }
        }
    }

    class Factory(
        private val userPreferencesRepository: UserPreferencesRepository,
        private val masterDataRepository: MasterDataRepository,
        private val calcHistoryRepository: CalcHistoryRepository,
        private val localPartyRepository: LocalPartyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CalcViewModel(
                userPreferencesRepository = userPreferencesRepository,
                masterDataRepository = masterDataRepository,
                calcHistoryRepository = calcHistoryRepository,
                localPartyRepository = localPartyRepository
            ) as T
        }
    }
}
