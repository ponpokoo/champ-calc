package com.pokechamp.calc.ui.calc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pokechamp.calc.data.local.CalcHistoryRepository
import com.pokechamp.calc.data.local.CalcHistorySnapshotCodec
import com.pokechamp.calc.data.local.LocalPartyRepository
import com.pokechamp.calc.data.local.PartyWithSlots
import com.pokechamp.calc.data.local.UserPreferencesRepository
import com.pokechamp.calc.data.local.entity.SavedCalcResultEntity
import com.pokechamp.calc.data.local.entity.SavedPokemonEntity
import com.pokechamp.calc.data.master.MasterDataRepository
import com.pokechamp.calc.data.master.MasterDataSnapshot
import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.DamageCalculator
import com.pokechamp.calc.domain.engine.MegaItemSync
import com.pokechamp.calc.domain.engine.SingleFixedEventCalculator
import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.engine.TimelineSimulator
import com.pokechamp.calc.domain.engine.ParsedVoiceCommand
import com.pokechamp.calc.domain.engine.hasStatusAbilityBoost
import com.pokechamp.calc.domain.engine.variableHitCounts
import com.pokechamp.calc.domain.model.AbilityData
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattlePowerConditions
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.ItemData
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.NatureModifier
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import com.pokechamp.calc.ui.party.PartySlotUiItem
import com.pokechamp.calc.ui.party.PartyUiItem
import com.pokechamp.calc.ui.party.SavedPokemonUiItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class CalcViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val masterDataRepository: MasterDataRepository,
    private val calcHistoryRepository: CalcHistoryRepository,
    private val localPartyRepository: LocalPartyRepository
) : ViewModel(), CalcScreenCallbacks {

    private val _uiState = MutableStateFlow(CalcUiState(isLoading = true))
    val uiState: StateFlow<CalcUiState> = _uiState.asStateFlow()

    private val catalogFlow = MutableStateFlow<MasterDataSnapshot?>(null)
    private var initialBattleFormat = BattleFormat.SINGLES

    init {
        viewModelScope.launch {
            val prefs = runCatching { userPreferencesRepository.preferences.first() }.getOrNull()
            val catalog = withContext(Dispatchers.Default) { masterDataRepository.load() }
            catalogFlow.value = catalog
            initializeWithCatalog(
                catalog = catalog,
                initialFormat = if (prefs?.battleFormat == "DOUBLES") BattleFormat.DOUBLES else BattleFormat.SINGLES,
                recentIds = prefs?.recentPokemonIds.orEmpty()
            )
        }

        // Observe saved My Parties & My Pokemon so "パーティから呼ぶ" inside Attack/Defense cards is always live
        viewModelScope.launch {
            combine(
                localPartyRepository.observePartiesWithSlots(),
                localPartyRepository.observeSavedPokemon(),
                catalogFlow
            ) { parties, entities, catalog ->
                if (catalog == null) return@combine Pair(emptyList<PartyUiItem>(), emptyList<SavedPokemonUiItem>())

                fun SavedPokemonEntity.toUi(): SavedPokemonUiItem {
                    val itemObj = itemId?.let { catalog.itemById[it] }
                    val slotMoves = listOf(
                        move1Id?.takeIf { it.isNotBlank() },
                        move2Id?.takeIf { it.isNotBlank() },
                        move3Id?.takeIf { it.isNotBlank() },
                        move4Id?.takeIf { it.isNotBlank() }
                    )
                    return SavedPokemonUiItem(
                        id = id,
                        nickname = nickname,
                        speciesId = speciesId,
                        species = catalog.pokemonById[speciesId],
                        isMegaDefault = isMegaDefault,
                        nature = Nature.fromNameOrNeutral(natureName),
                        spread = StatSpread(
                            hp = spHp.coerceIn(0, StatSpread.MAX_PER_STAT),
                            atk = spAtk.coerceIn(0, StatSpread.MAX_PER_STAT),
                            def = spDef.coerceIn(0, StatSpread.MAX_PER_STAT),
                            spa = spSpa.coerceIn(0, StatSpread.MAX_PER_STAT),
                            spd = spSpd.coerceIn(0, StatSpread.MAX_PER_STAT),
                            spe = spSpe.coerceIn(0, StatSpread.MAX_PER_STAT)
                        ),
                        abilityId = abilityId,
                        abilityNameJa = abilityId?.let { catalog.abilityById[it]?.nameJa },
                        itemId = itemId,
                        itemNameJa = itemObj?.nameJa,
                        itemCategory = itemObj?.category,
                        moveIds = moveIds,
                        moves = moveIds.mapNotNull { catalog.moveById[it] },
                        moveSlotIds = slotMoves
                    )
                }

                val savedItems = entities.map { it.toUi() }
                val partyItems = parties.map { pws: PartyWithSlots ->
                    val isDoubles = pws.party.format.equals("DOUBLES", ignoreCase = true)
                    PartyUiItem(
                        id = pws.party.id,
                        name = pws.party.name,
                        formatTag = if (isDoubles) "ダブル" else "シングル",
                        format = if (isDoubles) BattleFormat.DOUBLES else BattleFormat.SINGLES,
                        slots = pws.fixedSixSlots().mapIndexed { idx, mon ->
                            PartySlotUiItem(slotIndex = idx, pokemon = mon?.toUi())
                        }
                    )
                }
                partyItems to savedItems
            }.collect { (partyItems, savedItems) ->
                _uiState.update { it.copy(parties = partyItems, savedPokemonList = savedItems) }
            }
        }
    }

    private fun createBattleSide(
        species: PokemonSpecies,
        allSpecies: List<PokemonSpecies>,
        asAttacker: Boolean,
        format: BattleFormat = _uiState.value.field.format
    ): BattleSide = createDefaultBattleSide(
        species = species,
        allSpecies = allSpecies,
        asAttacker = asAttacker,
        format = format
    )

    private fun initializeWithCatalog(
        catalog: MasterDataSnapshot,
        initialFormat: BattleFormat,
        recentIds: List<String>
    ) {
        val speciesList = catalog.pokemonList.filter { it.legalInCurrentReg }.ifEmpty { catalog.pokemonList }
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
                allSpecies = speciesList,
                allMoves = movesList,
                allAbilities = catalog.abilitiesList,
                allItems = catalog.itemsList,
                recentPokemonIds = recentIds
            )
            recalculate(withDefaultBattleInputs(baseState, defaultAttackerSpecies, defaultDefenderSpecies))
        }
    }

    private fun withDefaultBattleInputs(
        state: CalcUiState,
        attackerSpecies: PokemonSpecies,
        defenderSpecies: PokemonSpecies
    ): CalcUiState {
        val quickMoves = resolveQuickMoves(attackerSpecies, state.allMoves, initialBattleFormat)
        val defenderQuickMoves = resolveQuickMoves(defenderSpecies, state.allMoves, initialBattleFormat)
        val defaultMove = quickMoves.firstOrNull()
            ?: state.allMoves.firstOrNull { it.id in attackerSpecies.signatureMoveIds }
            ?: state.allMoves.firstOrNull { it.id == "earthquake" }
            ?: state.allMoves.first()
        return state.copy(
            attacker = createBattleSide(attackerSpecies, state.allSpecies, asAttacker = true, format = initialBattleFormat),
            defender = createBattleSide(defenderSpecies, state.allSpecies, asAttacker = false, format = initialBattleFormat),
            selectedMove = defaultMove,
            attackerQuickMoves = quickMoves,
            defenderMove = defenderQuickMoves.firstOrNull() ?: defaultMove,
            defenderQuickMoves = defenderQuickMoves,
            field = FieldState(format = initialBattleFormat),
            defenderHpInput = DefenderHpInput(percent = 100),
            showBothDefenseStats = false
        )
    }

    fun loadFromSavedPokemon(item: SavedPokemonUiItem, asAttacker: Boolean) {
        val current = _uiState.value
        val species = item.species
            ?: current.allSpecies.firstOrNull { it.id == item.speciesId }
            ?: return

        val resolvedAbility = item.abilityId
        val side = BattleSide(
            species = species,
            nature = item.nature,
            spread = item.spread,
            abilityId = resolvedAbility,
            abilityActive = resolvedAbility != null,
            itemId = item.itemId,
            itemActive = item.itemId != null,
            gimmick = if (species.isMega) {
                GimmickState.MegaEvolved(species.id, item.itemId.orEmpty())
            } else {
                GimmickState.None
            }
        )

        if (asAttacker) {
            val loadedMoves = item.moves.ifEmpty { resolveQuickMoves(species, current.allMoves) }
            val firstAttackMove = loadedMoves.firstOrNull { it.category != MoveCategory.STATUS }
                ?: loadedMoves.firstOrNull()
                ?: current.selectedMove
            updateAndRecalc {
                it.copy(
                    attacker = side,
                    attackerQuickMoves = loadedMoves,
                    selectedMove = firstAttackMove ?: it.selectedMove,
                    partyPickerTargetSide = PartyLoadTargetSide.NONE
                )
            }
        } else {
            val loadedMoves = item.moves.ifEmpty { resolveQuickMoves(species, current.allMoves) }
            val firstAttackMove = loadedMoves.firstOrNull { it.category != MoveCategory.STATUS }
                ?: loadedMoves.firstOrNull()
                ?: current.defenderMove
            updateAndRecalc {
                it.copy(
                    defender = side,
                    defenderQuickMoves = loadedMoves,
                    defenderMove = firstAttackMove ?: it.defenderMove,
                    partyPickerTargetSide = PartyLoadTargetSide.NONE
                )
            }
        }
    }

    fun loadFromHistory(entity: SavedCalcResultEntity): Boolean {
        val current = _uiState.value
        val catalog = catalogFlow.value
        val speciesById = catalog?.pokemonById ?: current.allSpecies.associateBy { it.id }
        val movesById = catalog?.moveById ?: current.allMoves.associateBy { it.id }

        val snapshot = CalcHistorySnapshotCodec.decodeOrNull(entity.calcSnapshotJson)
        val restored = snapshot?.let {
            CalcHistorySnapshotCodec.restore(
                snapshot = it,
                speciesById = speciesById,
                movesById = movesById
            )
        }

        if (restored != null) {
            val atkQuick = buildQuickMovesWithSelected(
                species = restored.attacker.species,
                selectedMove = restored.move,
                allMoves = current.allMoves
            )
            val defQuick = resolveQuickMoves(restored.defender.species, current.allMoves)
            val defMove = defQuick.firstOrNull { it.category != MoveCategory.STATUS }
                ?: defQuick.firstOrNull()
            val restoredSteps = when {
                restored.timelineSteps.isNotEmpty() -> restored.timelineSteps
                restored.singleFixedEvents.isNotEmpty() -> {
                    val ordered = FixedEventType.entries.filter { it in restored.singleFixedEvents }
                    val pre = ordered.filter(SingleFixedEventCalculator::isPreAttackEvent).map { type ->
                        TimelineStep.FixedEvent(
                            id = UUID.randomUUID().toString(),
                            enabled = true,
                            labelJa = type.labelJa,
                            eventType = type
                        )
                    }
                    val post = ordered.filterNot(SingleFixedEventCalculator::isPreAttackEvent).map { type ->
                        TimelineStep.FixedEvent(
                            id = UUID.randomUUID().toString(),
                            enabled = true,
                            labelJa = type.labelJa,
                            eventType = type
                        )
                    }
                    val live = buildLiveStep(restored.attacker, restored.defender, restored.move, restored.field, enabled = true)
                    pre + live + post
                }
                else -> emptyList()
            }
            updateAndRecalc(restoreConditions = true) {
                it.copy(
                    attacker = restored.attacker,
                    defender = restored.defender,
                    selectedMove = restored.move,
                    attackerQuickMoves = atkQuick,
                    defenderQuickMoves = defQuick,
                    defenderMove = defMove ?: it.defenderMove,
                    field = restored.field,
                    defenderHpInput = restored.defenderHpInput,
                    timelineSteps = restoredSteps,
                    isDetailDialogOpen = false,
                    isTimelineSheetOpen = restored.isTimeline,
                    isVoiceInputSheetOpen = false,
                    activePicker = CalcPickerTarget.NONE,
                    partyPickerTargetSide = PartyLoadTargetSide.NONE,
                    typeEditorTarget = TypeEditorTarget.NONE
                )
            }
            return true
        }

        // Fallback if snapshot JSON is absent
        val atkSpecies = speciesById[entity.attackerSpeciesId] ?: return false
        val defSpecies = speciesById[entity.defenderSpeciesId] ?: return false
        val move = movesById[entity.moveId] ?: return false
        val format = BattleFormat.entries.firstOrNull { it.name == entity.battleFormat }
            ?: BattleFormat.SINGLES
        val atkDefaultAbility = atkSpecies.defaultAbilityId(format)
        val atkSide = BattleSide(
            species = atkSpecies,
            abilityId = atkDefaultAbility,
            abilityActive = atkDefaultAbility != null,
            gimmick = if (entity.attackerIsMega && atkSpecies.isMega) {
                GimmickState.MegaEvolved(atkSpecies.id, "")
            } else {
                GimmickState.None
            }
        )
        val defDefaultAbility = defSpecies.defaultAbilityId(format)
        val defSide = BattleSide(
            species = defSpecies,
            abilityId = defDefaultAbility,
            abilityActive = defDefaultAbility != null,
            gimmick = if (entity.defenderIsMega && defSpecies.isMega) {
                GimmickState.MegaEvolved(defSpecies.id, "")
            } else {
                GimmickState.None
            }
        )
        val atkQuick = buildQuickMovesWithSelected(atkSpecies, move, current.allMoves)
        val defQuick = resolveQuickMoves(defSpecies, current.allMoves)
        val defMove = defQuick.firstOrNull { it.category != MoveCategory.STATUS }
            ?: defQuick.firstOrNull()
        updateAndRecalc {
            it.copy(
                attacker = atkSide,
                defender = defSide,
                selectedMove = move,
                attackerQuickMoves = atkQuick,
                defenderQuickMoves = defQuick,
                defenderMove = defMove ?: it.defenderMove,
                field = FieldState(format = format),
                defenderHpInput = DefenderHpInput(percent = entity.defenderStartHpPercent.coerceIn(1, 100)),
                timelineSteps = emptyList(),
                isDetailDialogOpen = false,
                isTimelineSheetOpen = false,
                isVoiceInputSheetOpen = false,
                activePicker = CalcPickerTarget.NONE,
                partyPickerTargetSide = PartyLoadTargetSide.NONE,
                typeEditorTarget = TypeEditorTarget.NONE
            )
        }
        return true
    }

    private fun buildQuickMovesWithSelected(
        species: PokemonSpecies,
        selectedMove: MoveData,
        allMoves: List<MoveData>
    ): List<MoveData> {
        val base = resolveQuickMoves(species, allMoves)
        return if (base.any { it.id == selectedMove.id }) {
            base
        } else {
            (listOf(selectedMove) + base).distinctBy { it.id }.take(4)
        }
    }

    override fun onOpenPicker(target: CalcPickerTarget) {
        _uiState.update { it.copy(activePicker = target) }
    }

    override fun onDismissPicker() {
        _uiState.update { it.copy(activePicker = CalcPickerTarget.NONE) }
    }

    override fun onOpenPartyPicker(asAttacker: Boolean) {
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
        _uiState.update { it.copy(isDetailDialogOpen = true) }
    }

    override fun onDismissDetailDialog() {
        _uiState.update { it.copy(isDetailDialogOpen = false) }
    }

    override fun onOpenVoiceInputSheet() {
        _uiState.update { it.copy(isVoiceInputSheetOpen = true) }
    }

    override fun onDismissVoiceInputSheet() {
        _uiState.update { it.copy(isVoiceInputSheetOpen = false) }
    }

    override fun onApplyVoiceCommand(parsed: ParsedVoiceCommand): String {
        parsed.attackerSpecies?.let { recordRecentPokemon(it.id) }
        parsed.defenderSpecies?.let { recordRecentPokemon(it.id) }
        parsed.move?.let { move ->
            viewModelScope.launch {
                runCatching { userPreferencesRepository.recordRecentMove(move.id) }
            }
        }

        updateAndRecalc { cur ->
            var nextRecentIds = cur.recentPokemonIds
            var nextAttacker = cur.attacker
            var nextAttackerQuickMoves = cur.attackerQuickMoves
            var nextMove = cur.selectedMove

            parsed.attackerSpecies?.let { species ->
                val quickMoves = resolveQuickMoves(species, cur.allMoves)
                nextAttacker = createBattleSide(species, cur.allSpecies, asAttacker = true, format = cur.field.format)
                nextAttackerQuickMoves = quickMoves
                if (parsed.move == null) {
                    nextMove = quickMoves.firstOrNull() ?: nextMove
                }
                nextRecentIds = (listOf(species.id) + nextRecentIds.filterNot { it == species.id }).take(8)
            }

            nextMove = parsed.move ?: nextMove

            val baseAttacker = nextAttacker
            if (baseAttacker != null && parsed.attackerActualStats.isNotEmpty()) {
                var atk: BattleSide = baseAttacker
                parsed.attackerActualStats.forEach { (stat, targetActualStat) ->
                    val currentSign = atk.nature.modifierFor(stat).toSign()
                    val (nextSp, nextSign) = StatCalculator.resolveSpAndNatureForTargetActualStat(
                        species = atk.species,
                        targetActualStat = targetActualStat,
                        currentNatureSign = currentSign,
                        stat = stat
                    )
                    val nextNature = if (stat == StatType.HP || nextSign == currentSign) {
                        atk.nature
                    } else {
                        resolveNatureForStatSign(
                            currentNature = atk.nature,
                            stat = stat,
                            sign = nextSign,
                            moveCategory = nextMove?.category
                        )
                    }
                    atk = atk.copy(
                        spread = atk.spread.withStat(stat, nextSp),
                        nature = nextNature
                    )
                }
                nextAttacker = atk
            }

            var nextDefender = cur.defender
            var nextDefenderQuickMoves = cur.defenderQuickMoves
            var nextDefenderMove = cur.defenderMove

            parsed.defenderSpecies?.let { species ->
                val defQuickMoves = resolveQuickMoves(species, cur.allMoves)
                nextDefender = createBattleSide(species, cur.allSpecies, asAttacker = false, format = cur.field.format)
                nextDefenderQuickMoves = defQuickMoves
                nextDefenderMove = defQuickMoves.firstOrNull() ?: nextDefenderMove
                nextRecentIds = (listOf(species.id) + nextRecentIds.filterNot { it == species.id }).take(8)
            }

            val baseDefender = nextDefender
            if (baseDefender != null && parsed.defenderActualStats.isNotEmpty()) {
                var def: BattleSide = baseDefender
                parsed.defenderActualStats.forEach { (stat, targetActualStat) ->
                    val currentSign = def.nature.modifierFor(stat).toSign()
                    val (nextSp, nextSign) = StatCalculator.resolveSpAndNatureForTargetActualStat(
                        species = def.species,
                        targetActualStat = targetActualStat,
                        currentNatureSign = currentSign,
                        stat = stat
                    )
                    val nextNature = if (stat == StatType.HP || nextSign == currentSign) {
                        def.nature
                    } else {
                        resolveNatureForStatSign(
                            currentNature = def.nature,
                            stat = stat,
                            sign = nextSign,
                            moveCategory = nextMove?.category
                        )
                    }
                    def = def.copy(
                        spread = def.spread.withStat(stat, nextSp),
                        nature = nextNature
                    )
                }
                nextDefender = def
            }

            val nextDefenderHpInput = parsed.defenderHpPercent?.let { pct ->
                DefenderHpInput(percent = pct.coerceIn(1, 100))
            } ?: cur.defenderHpInput

            cur.copy(
                attacker = nextAttacker,
                attackerQuickMoves = nextAttackerQuickMoves,
                selectedMove = nextMove,
                defender = nextDefender,
                defenderQuickMoves = nextDefenderQuickMoves,
                defenderMove = nextDefenderMove,
                defenderHpInput = nextDefenderHpInput,
                recentPokemonIds = nextRecentIds,
                isVoiceInputSheetOpen = false
            )
        }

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

    override fun onSetAttackerCustomTypes(customTypes: List<PokemonType>?) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val normalized = customTypes?.distinct()?.take(2)?.takeIf { it != atk.species.types }
            cur.copy(attacker = atk.copy(customTypes = normalized))
        }
    }

    override fun onSetDefenderCustomTypes(customTypes: List<PokemonType>?) {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            val normalized = customTypes?.distinct()?.take(2)?.takeIf { it != def.species.types }
            cur.copy(defender = def.copy(customTypes = normalized))
        }
    }

    override fun onToggleShowBothDefenseStats() {
        _uiState.update { it.copy(showBothDefenseStats = !it.showBothDefenseStats) }
    }

    override fun onSelectAttackerSpecies(species: PokemonSpecies) {
        recordRecentPokemon(species.id)
        updateAndRecalc { cur ->
            val quickMoves = resolveQuickMoves(species, cur.allMoves)
            val nextMove = quickMoves.firstOrNull() ?: cur.selectedMove
            val newAttacker = createBattleSide(species, cur.allSpecies, asAttacker = true, format = cur.field.format)
            cur.copy(
                attacker = newAttacker,
                attackerQuickMoves = quickMoves,
                selectedMove = nextMove ?: cur.selectedMove,
                recentPokemonIds = (listOf(species.id) + cur.recentPokemonIds.filterNot { it == species.id }).take(8)
            )
        }
    }

    override fun onSelectDefenderSpecies(species: PokemonSpecies) {
        recordRecentPokemon(species.id)
        updateAndRecalc { cur ->
            val defQuickMoves = resolveQuickMoves(species, cur.allMoves)
            val defMove = defQuickMoves.firstOrNull() ?: cur.defenderMove
            val newDefender = createBattleSide(species, cur.allSpecies, asAttacker = false, format = cur.field.format)
            cur.copy(
                defender = newDefender,
                defenderQuickMoves = defQuickMoves,
                defenderMove = defMove ?: cur.defenderMove,
                recentPokemonIds = (listOf(species.id) + cur.recentPokemonIds.filterNot { it == species.id }).take(8)
            )
        }
    }

    override fun onSelectMove(move: MoveData) {
        viewModelScope.launch {
            runCatching { userPreferencesRepository.recordRecentMove(move.id) }
        }
        updateAndRecalc { cur ->
            val attacker = cur.attacker
            val defender = cur.defender
            val steps = cur.timelineSteps.toMutableList()
            val lastAttackIndex = steps.indexOfLast { it is TimelineStep.AttackSnapshot }
            if (attacker != null && defender != null && move.id != cur.selectedMove?.id &&
                lastAttackIndex >= 0 && steps.none { it.id == LIVE_CURRENT_STEP_ID }
            ) {
                steps.add(lastAttackIndex + 1, buildLiveStep(attacker, defender, move, cur.field, enabled = true))
            }
            cur.copy(
                selectedMove = move,
                timelineSteps = steps
            )
        }
    }

    override fun onSelectAttackerAbility(ability: AbilityData?) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            cur.copy(
                attacker = atk.copy(
                    abilityId = ability?.id,
                    abilityActive = ability != null,
                    isAbilityBoosted = false,
                    statusAbilityOverride = null
                )
            )
        }
    }

    override fun onSelectDefenderAbility(ability: AbilityData?) {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            cur.copy(
                defender = def.copy(
                    abilityId = ability?.id,
                    abilityActive = ability != null,
                    isAbilityBoosted = false,
                    statusAbilityOverride = null
                )
            )
        }
    }

    override fun onToggleAttackerAbilityBoosted() {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val updated = when (atk.abilityId) {
                BattleIds.SLOW_START -> atk.copy(abilityActive = !atk.abilityActive)
                BattleIds.GUTS, BattleIds.TOXIC_BOOST -> atk.copy(
                    abilityActive = true,
                    statusAbilityOverride = !atk.hasStatusAbilityBoost()
                )
                else -> atk.copy(isAbilityBoosted = !atk.isAbilityBoosted)
            }
            cur.copy(attacker = updated)
        }
    }

    override fun onToggleDefenderAbilityBoosted() {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            val updated = if (def.abilityId == BattleIds.SLOW_START) {
                def.copy(abilityActive = !def.abilityActive)
            } else {
                def.copy(isAbilityBoosted = !def.isAbilityBoosted)
            }
            cur.copy(defender = updated)
        }
    }

    override fun onSelectAttackerItem(item: ItemData?) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val (nextAtk, speciesChanged) = MegaItemSync.applyItemSelection(
                side = atk,
                selectedItem = item,
                allSpecies = cur.allSpecies
            )
            cur.copy(
                attacker = nextAtk,
                attackerQuickMoves = if (speciesChanged) {
                    resolveQuickMoves(nextAtk.species, cur.allMoves, cur.field.format)
                } else {
                    cur.attackerQuickMoves
                }
            )
        }
    }

    override fun onSelectDefenderItem(item: ItemData?) {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            val (nextDef, speciesChanged) = MegaItemSync.applyItemSelection(
                side = def,
                selectedItem = item,
                allSpecies = cur.allSpecies
            )
            cur.copy(
                defender = nextDef,
                defenderQuickMoves = if (speciesChanged) {
                    resolveQuickMoves(nextDef.species, cur.allMoves, cur.field.format)
                } else {
                    cur.defenderQuickMoves
                }
            )
        }
    }

    override fun onToggleAttackerMega(megaFormId: String?) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val nextAtk = switchMegaSide(atk, megaFormId, cur.allSpecies, cur.field.format)
            cur.copy(
                attacker = nextAtk,
                attackerQuickMoves = resolveQuickMoves(nextAtk.species, cur.allMoves, cur.field.format)
            )
        }
    }

    override fun onToggleDefenderMega(megaFormId: String?) {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            val nextDef = switchMegaSide(def, megaFormId, cur.allSpecies, cur.field.format)
            cur.copy(
                defender = nextDef,
                defenderQuickMoves = resolveQuickMoves(nextDef.species, cur.allMoves, cur.field.format)
            )
        }
    }

    override fun onToggleBattleForm(asAttacker: Boolean) {
        updateAndRecalc(restoreConditions = true) { cur ->
            val side = (if (asAttacker) cur.attacker else cur.defender) ?: return@updateAndRecalc cur
            val targetForm = BattleForm.fromSpecies(side.species)?.other ?: return@updateAndRecalc cur
            val species = cur.allSpecies.firstOrNull { it.id == targetForm.speciesId } ?: return@updateAndRecalc cur
            val updated = side.copy(species = species)
            if (asAttacker) cur.copy(attacker = updated) else cur.copy(defender = updated)
        }
    }

    override fun onAttackerSpChange(stat: StatType, sp: Int) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            cur.copy(attacker = atk.copy(spread = atk.spread.withStat(stat, sp)))
        }
    }

    override fun onDefenderSpChange(stat: StatType, sp: Int) {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            cur.copy(defender = def.copy(spread = def.spread.withStat(stat, sp)))
        }
    }

    override fun onSetAttackerActualStat(stat: StatType, targetActualStat: Int) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val currentSign = atk.nature.modifierFor(stat).toSign()
            val (nextSp, nextSign) = StatCalculator.resolveSpAndNatureForTargetActualStat(
                species = atk.species,
                targetActualStat = targetActualStat,
                currentNatureSign = currentSign,
                stat = stat
            )
            val nextNature = if (stat == StatType.HP || nextSign == currentSign) {
                atk.nature
            } else {
                resolveNatureForStatSign(
                    currentNature = atk.nature,
                    stat = stat,
                    sign = nextSign,
                    moveCategory = cur.selectedMove?.category
                )
            }
            cur.copy(
                attacker = atk.copy(
                    spread = atk.spread.withStat(stat, nextSp),
                    nature = nextNature
                )
            )
        }
    }

    override fun onSetDefenderActualStat(stat: StatType, targetActualStat: Int) {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            val currentSign = def.nature.modifierFor(stat).toSign()
            val (nextSp, nextSign) = StatCalculator.resolveSpAndNatureForTargetActualStat(
                species = def.species,
                targetActualStat = targetActualStat,
                currentNatureSign = currentSign,
                stat = stat
            )
            val nextNature = if (stat == StatType.HP || nextSign == currentSign) {
                def.nature
            } else {
                resolveNatureForStatSign(
                    currentNature = def.nature,
                    stat = stat,
                    sign = nextSign,
                    moveCategory = cur.selectedMove?.category
                )
            }
            cur.copy(
                defender = def.copy(
                    spread = def.spread.withStat(stat, nextSp),
                    nature = nextNature
                )
            )
        }
    }

    override fun onStepAttackerActualStat(stat: StatType, delta: Int) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val nextSp = StatCalculator.stepSpForActualStatDelta(
                species = atk.species,
                currentSp = atk.spread[stat],
                nature = atk.nature,
                stat = stat,
                delta = delta
            )
            cur.copy(attacker = atk.copy(spread = atk.spread.withStat(stat, nextSp)))
        }
    }

    override fun onStepDefenderActualStat(stat: StatType, delta: Int) {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            val nextSp = StatCalculator.stepSpForActualStatDelta(
                species = def.species,
                currentSp = def.spread[stat],
                nature = def.nature,
                stat = stat,
                delta = delta
            )
            cur.copy(defender = def.copy(spread = def.spread.withStat(stat, nextSp)))
        }
    }

    override fun onAttackerNatureSignChange(stat: StatType, sign: Int) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            cur.copy(
                attacker = atk.copy(
                    nature = resolveNatureForStatSign(
                        currentNature = atk.nature,
                        stat = stat,
                        sign = sign,
                        moveCategory = cur.selectedMove?.category
                    )
                )
            )
        }
    }

    override fun onDefenderNatureSignChange(stat: StatType, sign: Int) {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            cur.copy(
                defender = def.copy(
                    nature = resolveNatureForStatSign(
                        currentNature = def.nature,
                        stat = stat,
                        sign = sign,
                        moveCategory = cur.selectedMove?.category
                    )
                )
            )
        }
    }

    override fun onAttackerStageChange(stat: StatType, stage: Int) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            cur.copy(attacker = atk.copy(stages = atk.stages.withStage(stat, stage)))
        }
    }

    override fun onDefenderStageChange(stat: StatType, stage: Int) {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            cur.copy(defender = def.copy(stages = def.stages.withStage(stat, stage)))
        }
    }

    override fun onToggleAttackerBurn() {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val next = if (atk.status == StatusCondition.BURN) StatusCondition.NONE else StatusCondition.BURN
            cur.copy(attacker = atk.copy(status = next))
        }
    }

    override fun onSetAttackerStatus(status: StatusCondition) {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val override = when (atk.abilityId) {
                BattleIds.GUTS, BattleIds.TOXIC_BOOST -> atk.hasStatusAbilityBoost()
                else -> atk.statusAbilityOverride
            }
            cur.copy(attacker = atk.copy(status = status, statusAbilityOverride = override))
        }
    }

    override fun onToggleMoveTargetStatus() {
        updateAndRecalc { cur ->
            val conditions = cur.field.powerConditions
            val updated = when (cur.selectedMove?.specialRule) {
                MoveSpecialRule.TARGET_STATUS_DOUBLE -> conditions.copy(
                    targetHasStatusForMove = !conditions.targetHasStatusForMove
                )
                MoveSpecialRule.TARGET_POISON_DOUBLE -> conditions.copy(
                    targetIsPoisonedForMove = !conditions.targetIsPoisonedForMove
                )
                else -> return@updateAndRecalc cur
            }
            cur.copy(field = cur.field.copy(powerConditions = updated))
        }
    }

    override fun onSetMoveConditionValue(value: Int) {
        updateAndRecalc { cur ->
            val conditions = cur.field.powerConditions
            val updated = when (cur.selectedMove?.specialRule) {
                MoveSpecialRule.HP_SCALING_USER, MoveSpecialRule.LOW_HP_SCALING_USER -> {
                    val atk = cur.attacker ?: return@updateAndRecalc cur
                    conditions.copy(attackerCurrentHp = value.coerceIn(1, StatCalculator.calculateAll(atk).hp))
                }
                MoveSpecialRule.RAGE_FIST -> conditions.copy(hitsTakenSinceEntry = value.coerceIn(0, 6))
                MoveSpecialRule.LAST_RESPECTS -> conditions.copy(alliedFaintCount = value.coerceIn(0, 100))
                MoveSpecialRule.STORED_POWER -> conditions.copy(storedPowerBasePower = value.coerceIn(20, 860))
                else -> return@updateAndRecalc cur
            }
            cur.copy(field = cur.field.copy(powerConditions = updated))
        }
    }

    override fun onSetSupremeOverlordCount(count: Int) {
        updateAndRecalc { cur ->
            if (cur.attacker?.abilityId != BattleIds.SUPREME_OVERLORD) return@updateAndRecalc cur
            val conditions = cur.field.powerConditions.copy(alliedFaintCountOnEntry = count.coerceIn(0, 5))
            cur.copy(field = cur.field.copy(powerConditions = conditions))
        }
    }

    override fun onSetAttackerSpeedOverride(speed: Int?) {
        updateAndRecalc { cur ->
            val clamped = speed?.coerceIn(1, 10000)
            val conditions = cur.field.powerConditions.copy(attackerSpeedOverride = clamped)
            cur.copy(field = cur.field.copy(powerConditions = conditions))
        }
    }

    override fun onSetDefenderSpeedOverride(speed: Int?) {
        updateAndRecalc { cur ->
            val clamped = speed?.coerceIn(1, 10000)
            val conditions = cur.field.powerConditions.copy(defenderSpeedOverride = clamped)
            cur.copy(field = cur.field.copy(powerConditions = conditions))
        }
    }

    override fun onToggleCriticalHit() {
        updateAndRecalc { cur -> cur.copy(field = cur.field.copy(isCriticalHit = !cur.field.isCriticalHit)) }
    }

    override fun onToggleHelpingHand() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    attackerSide = cur.field.attackerSide.copy(helpingHand = !cur.field.attackerSide.helpingHand)
                )
            )
        }
    }

    override fun onToggleSingleTargetOverride() {
        updateAndRecalc { cur ->
            cur.copy(field = cur.field.copy(isSingleTargetOverride = !cur.field.isSingleTargetOverride))
        }
    }

    override fun onSetManualHitCount(count: Int?) {
        updateAndRecalc { cur -> cur.copy(field = cur.field.copy(manualHitCount = count)) }
    }

    override fun onToggleProtectActive() {
        updateAndRecalc { cur -> cur.copy(field = cur.field.copy(isProtectActive = !cur.field.isProtectActive)) }
    }

    override fun onDefenderHpPercentChange(percent: Int) {
        val clamped = percent.coerceIn(1, 100)
        updateAndRecalc { cur ->
            cur.copy(defenderHpInput = cur.defenderHpInput.copy(percent = clamped))
        }
    }

    fun onDefaultBattleFormatChanged(format: BattleFormat) {
        initialBattleFormat = format
        updateAndRecalc { cur ->
            cur.copy(field = cur.field.copy(format = format))
        }
    }

    override fun onSelectBattleFormat(format: BattleFormat) {
        updateAndRecalc { cur ->
            cur.copy(field = cur.field.copy(format = format))
        }
    }

    override fun onSelectWeather(weather: Weather) {
        updateAndRecalc { cur ->
            val next = if (cur.field.weather == weather) Weather.NONE else weather
            cur.copy(field = cur.field.copy(weather = next))
        }
    }

    override fun onSelectTerrain(terrain: Terrain) {
        updateAndRecalc { cur ->
            val next = if (cur.field.terrain == terrain) Terrain.NONE else terrain
            cur.copy(field = cur.field.copy(terrain = next))
        }
    }

    override fun onToggleGravity() {
        updateAndRecalc { cur ->
            cur.copy(field = cur.field.copy(gravity = !cur.field.gravity))
        }
    }

    override fun onToggleAttackerGrounded() {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val next = if (atk.isGroundedOverride == true) null else true
            cur.copy(attacker = atk.copy(isGroundedOverride = next))
        }
    }

    override fun onToggleDefenderGrounded() {
        updateAndRecalc { cur ->
            val def = cur.defender ?: return@updateAndRecalc cur
            val next = if (def.isGroundedOverride == true) null else true
            cur.copy(defender = def.copy(isGroundedOverride = next))
        }
    }

    override fun onToggleReflect() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    defenderSide = cur.field.defenderSide.copy(reflect = !cur.field.defenderSide.reflect)
                )
            )
        }
    }

    override fun onToggleLightScreen() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    defenderSide = cur.field.defenderSide.copy(lightScreen = !cur.field.defenderSide.lightScreen)
                )
            )
        }
    }

    override fun onToggleAuroraVeil() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    defenderSide = cur.field.defenderSide.copy(auroraVeil = !cur.field.defenderSide.auroraVeil)
                )
            )
        }
    }

    override fun onToggleFriendGuard() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    defenderSide = cur.field.defenderSide.copy(friendGuard = !cur.field.defenderSide.friendGuard)
                )
            )
        }
    }

    override fun onToggleBattery() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    attackerSide = cur.field.attackerSide.copy(battery = !cur.field.attackerSide.battery)
                )
            )
        }
    }

    override fun onTogglePowerSpot() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    attackerSide = cur.field.attackerSide.copy(powerSpot = !cur.field.attackerSide.powerSpot)
                )
            )
        }
    }

    override fun onToggleSteelySpirit() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    attackerSide = cur.field.attackerSide.copy(steelySpirit = !cur.field.attackerSide.steelySpirit)
                )
            )
        }
    }

    override fun onTogglePlusMinus() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    attackerSide = cur.field.attackerSide.copy(plusMinus = !cur.field.attackerSide.plusMinus)
                )
            )
        }
    }

    override fun onToggleFlowerGift() {
        updateAndRecalc { cur ->
            cur.copy(
                field = cur.field.copy(
                    attackerSide = cur.field.attackerSide.copy(flowerGift = !cur.field.attackerSide.flowerGift)
                )
            )
        }
    }

    override fun onSwapSides() {
        updateAndRecalc { cur ->
            val atk = cur.attacker ?: return@updateAndRecalc cur
            val def = cur.defender ?: return@updateAndRecalc cur
            val nextAttackerQuickMoves = cur.defenderQuickMoves.ifEmpty {
                resolveQuickMoves(def.species, cur.allMoves)
            }
            val nextSelectedMove = cur.defenderMove
                ?: nextAttackerQuickMoves.firstOrNull()
                ?: cur.selectedMove
            val nextDefenderQuickMoves = cur.attackerQuickMoves.ifEmpty {
                resolveQuickMoves(atk.species, cur.allMoves)
            }
            val nextDefenderMove = cur.selectedMove
                ?: nextDefenderQuickMoves.firstOrNull()
            cur.copy(
                attacker = def,
                defender = atk,
                attackerQuickMoves = nextAttackerQuickMoves,
                selectedMove = nextSelectedMove,
                defenderQuickMoves = nextDefenderQuickMoves,
                defenderMove = nextDefenderMove,
                field = cur.field.copy(powerConditions = BattlePowerConditions())
            )
        }
    }

    override fun onResetBattleInputs() {
        _uiState.update { current ->
            val attacker = current.attacker ?: return@update current
            val defender = current.defender ?: return@update current
            recalculate(withDefaultBattleInputs(current, attacker.species, defender.species))
        }
    }

    override fun onAddCurrentToQueue(): Boolean {
        val previous = _uiState.getAndUpdate { cur ->
            val atk = cur.attacker ?: return@getAndUpdate cur
            val def = cur.defender
            val mv = cur.selectedMove ?: return@getAndUpdate cur
            if (cur.timelineSteps.hasReachedManualAttackLimit()) return@getAndUpdate cur

            val snapshot = TimelineStep.AttackSnapshot(
                id = UUID.randomUUID().toString(),
                enabled = true,
                labelJa = "${atk.species.nameJa} の ${mv.nameJa}",
                attacker = atk,
                move = mv,
                field = cur.field,
                hitCountOverride = cur.field.manualHitCount,
                defenderItemId = def?.itemId,
                defenderItemActive = def?.itemActive ?: false,
                useDefenderItemSnapshot = def != null
            )
            val list = cur.timelineSteps.toMutableList()
            val liveIndex = list.indexOfFirst { it.id == LIVE_CURRENT_STEP_ID }
            if (liveIndex >= 0) {
                list[liveIndex] = snapshot
            } else {
                val lastAttackIndex = list.indexOfLast { it is TimelineStep.AttackSnapshot }
                val insertionIndex = if (lastAttackIndex >= 0) lastAttackIndex + 1 else list.size
                list.add(insertionIndex, snapshot)
            }
            recalculate(cur.copy(timelineSteps = list))
        }
        return previous.attacker != null && previous.selectedMove != null &&
            !previous.timelineSteps.hasReachedManualAttackLimit()
    }

    override fun onToggleFixedEventInQueue(type: FixedEventType, singleToggleOnly: Boolean) {
        updateAndRecalc { cur ->
            val nextSteps = if (singleToggleOnly || type.isSingleInstanceEvent()) {
                val hasEnabled = cur.timelineSteps.any {
                    it is TimelineStep.FixedEvent && it.eventType == type && it.enabled
                }
                val hasDisabled = cur.timelineSteps.any {
                    it is TimelineStep.FixedEvent && it.eventType == type && !it.enabled
                }
                when {
                    hasEnabled -> {
                        cur.timelineSteps.filterNot { it is TimelineStep.FixedEvent && it.eventType == type }
                    }
                    hasDisabled -> {
                        cur.timelineSteps.map { step ->
                            if (step is TimelineStep.FixedEvent && step.eventType == type) {
                                step.copy(enabled = true)
                            } else {
                                step
                            }
                        }
                    }
                    else -> {
                        val event = TimelineStep.FixedEvent(
                            id = UUID.randomUUID().toString(),
                            enabled = true,
                            labelJa = type.labelJa,
                            eventType = type
                        )
                        if (SingleFixedEventCalculator.isPreAttackEvent(type)) {
                            listOf(event) + cur.timelineSteps
                        } else {
                            cur.timelineSteps + event
                        }
                    }
                }
            } else {
                val count = cur.timelineSteps.count { step ->
                    step is TimelineStep.FixedEvent && step.eventType == type
                }
                if (count >= MAX_REPEATED_FIXED_EVENTS_PER_TYPE) return@updateAndRecalc cur

                // Repeatable per-turn / multi-trigger event: append 1 instance per tap
                val event = TimelineStep.FixedEvent(
                    id = UUID.randomUUID().toString(),
                    enabled = true,
                    labelJa = type.labelJa,
                    eventType = type
                )
                if (SingleFixedEventCalculator.isPreAttackEvent(type)) {
                    listOf(event) + cur.timelineSteps
                } else {
                    cur.timelineSteps + event
                }
            }
            val attacker = cur.attacker
            val defender = cur.defender
            val move = cur.selectedMove
            val stepsWithCurrentAttack = if (cur.timelineSteps.isEmpty() && nextSteps.isNotEmpty() &&
                attacker != null && defender != null && move != null
            ) {
                val live = buildLiveStep(attacker, defender, move, cur.field, enabled = true)
                if (SingleFixedEventCalculator.isPreAttackEvent(type)) nextSteps + live else listOf(live) + nextSteps
            } else {
                nextSteps
            }
            cur.copy(timelineSteps = stepsWithCurrentAttack)
        }
    }

    override fun onOpenTimelineSheet() {
        _uiState.update { it.copy(isTimelineSheetOpen = true) }
    }

    override fun onDismissTimelineSheet() {
        _uiState.update { it.copy(isTimelineSheetOpen = false) }
    }

    override fun onMoveTimelineStep(fromIndex: Int, toIndex: Int) {
        updateAndRecalc { cur ->
            val list = cur.timelineSteps.toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices) return@updateAndRecalc cur
            val moved = list.removeAt(fromIndex)
            list.add(toIndex, moved)
            cur.copy(timelineSteps = list)
        }
    }

    override fun onToggleTimelineStep(stepId: String, enabled: Boolean) {
        updateAndRecalc { cur ->
            val updated = cur.timelineSteps.map { step ->
                if (step.id != stepId) step
                else when (step) {
                    is TimelineStep.AttackSnapshot -> step.copy(enabled = enabled)
                    is TimelineStep.FixedEvent -> step.copy(enabled = enabled)
                }
            }
            cur.copy(timelineSteps = updated)
        }
    }

    override fun onRemoveTimelineStep(stepId: String) {
        updateAndRecalc { cur ->
            cur.copy(timelineSteps = cur.timelineSteps.filterNot { it.id == stepId })
        }
    }

    override fun onClearTimeline() {
        updateAndRecalc { cur ->
            cur.copy(timelineSteps = emptyList(), timelineResult = null)
        }
    }

    override fun onSaveCurrentResult() {
        val cur = _uiState.value
        val atk = cur.attacker ?: return
        val def = cur.defender ?: return
        val mv = cur.selectedMove ?: return
        val res = cur.damageResult ?: return
        val enabledFixedSteps = cur.timelineSteps.filter { step ->
            step.id == LIVE_CURRENT_STEP_ID ||
                (step is TimelineStep.FixedEvent && step.enabled && !SingleFixedEventCalculator.isRecoveryForDefender(step, def))
        }
        val hasFixedEvents = enabledFixedSteps.any { it is TimelineStep.FixedEvent }
        val enabledFixedTypes = enabledFixedSteps
            .filterIsInstance<TimelineStep.FixedEvent>()
            .map { it.eventType }
            .toSet()
        val entity = CalcShareFormatter.buildSingleSavedEntity(
            attacker = atk,
            defender = def,
            move = mv,
            field = cur.field,
            defenderHpInput = cur.defenderHpInput,
            result = res,
            allAbilities = cur.allAbilities,
            allItems = cur.allItems,
            singleFixedEvents = enabledFixedTypes,
            singleFixedSummary = cur.singleFixedSummary,
            fixedEventTimelineSteps = if (hasFixedEvents) enabledFixedSteps else emptyList()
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
        val def = cur.defender ?: return
        val mv = cur.selectedMove ?: return
        val tlResult = cur.timelineResult ?: return
        if (cur.timelineSteps.isEmpty()) return
        val entity = CalcShareFormatter.buildTimelineSavedEntity(
            fallbackAttacker = atk,
            defender = def,
            fallbackMove = mv,
            field = cur.field,
            defenderHpInput = cur.defenderHpInput,
            steps = cur.timelineSteps,
            result = tlResult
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
            allItems = cur.allItems,
            singleFixedSummary = cur.singleFixedSummary
        )
    }

    override fun buildTimelineShareText(): String? {
        val cur = _uiState.value
        val def = cur.defender ?: return null
        val tlResult = cur.timelineResult ?: return null
        if (cur.timelineSteps.isEmpty()) return null
        return CalcShareFormatter.buildTimelineShareText(
            defender = def,
            steps = cur.timelineSteps,
            defenderHpPercent = cur.defenderHpInput.percent,
            result = tlResult
        )
    }

    private fun updateAndRecalc(
        restoreConditions: Boolean = false,
        transform: (CalcUiState) -> CalcUiState
    ) {
        _uiState.update { cur ->
            val next = transform(cur)
            if (restoreConditions) return@update recalculate(next)
            val moveChanged = next.selectedMove?.id != cur.selectedMove?.id
            val attackerChanged = next.attacker?.species?.id != cur.attacker?.species?.id
            val defenderChanged = next.defender?.species?.id != cur.defender?.species?.id
            val abilityChanged = next.attacker?.abilityId != cur.attacker?.abilityId
            val leftFacade = cur.selectedMove?.specialRule == MoveSpecialRule.FACADE &&
                next.selectedMove?.specialRule != MoveSpecialRule.FACADE
            val baseAttacker = if (abilityChanged) next.attacker?.copy(statusAbilityOverride = null) else next.attacker
            val attacker = if (leftFacade &&
                baseAttacker?.status in listOf(StatusCondition.POISON, StatusCondition.BADLY_POISONED)
            ) {
                baseAttacker?.copy(status = StatusCondition.NONE)
            } else {
                baseAttacker
            }
            val conditions = next.field.powerConditions
            val entryFaints = if (attackerChanged || abilityChanged) {
                0
            } else {
                conditions.alliedFaintCountOnEntry
            }
            val updated = if (attackerChanged || moveChanged) {
                BattlePowerConditions(alliedFaintCountOnEntry = entryFaints)
            } else {
                conditions.copy(
                    alliedFaintCountOnEntry = entryFaints,
                    defenderSpeedOverride = if (defenderChanged) null else conditions.defenderSpeedOverride
                )
            }
            val field = next.field.copy(
                manualHitCount = if (moveChanged) null else next.field.manualHitCount,
                powerConditions = updated
            )
            recalculate(next.copy(attacker = attacker, field = field))
        }
    }

    private fun buildLiveStep(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        enabled: Boolean
    ): TimelineStep.AttackSnapshot = TimelineStep.AttackSnapshot(
        id = LIVE_CURRENT_STEP_ID,
        enabled = enabled,
        labelJa = "${attacker.species.nameJa} の ${move.nameJa}",
        attacker = attacker,
        move = move,
        field = field,
        hitCountOverride = field.manualHitCount,
        defenderItemId = defender.itemId,
        defenderItemActive = defender.itemActive,
        useDefenderItemSnapshot = true
    )

    private fun recalculate(state: CalcUiState): CalcUiState {
        val atk = state.attacker ?: return state
        val def = state.defender ?: return state
        val mv = state.selectedMove ?: return state
        val requestedHits = state.field.manualHitCount
        val field = if (mv.hitRule == MoveHitRule.VARIABLE_2_TO_5 &&
            requestedHits != null && requestedHits !in variableHitCounts(atk)
        ) {
            state.field.copy(manualHitCount = null)
        } else {
            state.field
        }

        val (normalResult, critResult) = DamageCalculator.calculateWithCrit(
            attacker = atk,
            defender = def,
            move = mv,
            field = field,
            defenderHpInput = state.defenderHpInput
        )
        val syncedSteps = state.timelineSteps
            .takeUnless { it.singleOrNull()?.id == LIVE_CURRENT_STEP_ID }
            .orEmpty()
            .map { step ->
                if (step.id == LIVE_CURRENT_STEP_ID) {
                    buildLiveStep(atk, def, mv, field, enabled = step.enabled)
                } else {
                    step
                }
            }
        val singleFixedSummary = SingleFixedEventCalculator.calculateFromTimeline(
            attacker = atk,
            defender = def,
            move = mv,
            field = field,
            defenderHpInput = state.defenderHpInput,
            baseResult = normalResult,
            timelineSteps = syncedSteps,
            liveStepId = LIVE_CURRENT_STEP_ID
        )
        val timelineResult = if (syncedSteps.isEmpty()) null else TimelineSimulator.simulate(
            defender = def,
            steps = syncedSteps,
            defenderHpInput = state.defenderHpInput,
            fixedEventField = field
        )
        return state.copy(
            field = field,
            timelineSteps = syncedSteps,
            damageResult = normalResult,
            critDamageResult = critResult,
            singleFixedSummary = singleFixedSummary,
            timelineResult = timelineResult
        )
    }

    private fun switchMegaSide(
        side: BattleSide,
        megaFormId: String?,
        allSpecies: List<PokemonSpecies>,
        format: BattleFormat = BattleFormat.SINGLES
    ): BattleSide {
        if (megaFormId == null) {
            if (!side.species.isMega) return side
            val baseSpecies = allSpecies.firstOrNull { it.id == side.species.baseSpeciesId } ?: return side
            val nextAbility = baseSpecies.defaultAbilityId(format)
            val heldItemId = MegaItemSync.resolveConcreteMegaStoneId(side.species, side.itemId, allSpecies)
            return side.copy(
                species = baseSpecies,
                abilityId = nextAbility,
                abilityActive = nextAbility != null,
                itemId = heldItemId,
                itemActive = side.itemActive && heldItemId != null,
                gimmick = GimmickState.None,
                customTypes = null
            )
        }
        val link = MegaItemSync.megaFormsFor(side.species, allSpecies)
            .firstOrNull { it.megaPokemonId == megaFormId } ?: return side
        val megaSpecies = allSpecies.firstOrNull { it.id == megaFormId } ?: return side
        val nextAbility = megaSpecies.defaultAbilityId(format)
        val nextItem = link.requiredItemId.takeIf { it.isNotBlank() } ?: side.itemId
        return side.copy(
            species = megaSpecies,
            abilityId = nextAbility,
            abilityActive = nextAbility != null,
            itemId = nextItem,
            itemActive = nextItem != null,
            gimmick = GimmickState.MegaEvolved(
                megaPokemonId = megaSpecies.id,
                megaStoneItemId = nextItem.orEmpty()
            ),
            customTypes = null
        )
    }

    private fun resolveQuickMoves(
        species: PokemonSpecies,
        allMoves: List<MoveData>,
        format: BattleFormat = _uiState.value.field.format
    ): List<MoveData> {
        val learnedIds = species.learnableMoveIdSet
        if (learnedIds.isEmpty()) {
            return allMoves.filter { it.type in species.types && it.category != MoveCategory.STATUS }
                .sortedByDescending { it.basePower }
                .take(4)
        }

        val byId = allMoves.associateBy { it.id }
        val rankedIds = species.moveUsageFor(format).entries.sortedByDescending { it.value }.map { it.key }
        val candidates = (rankedIds + species.signatureMoveIds + species.learnableMoveIds)
            .asSequence()
            .filter { it in learnedIds }
            .distinct()
            .mapNotNull(byId::get)
            .toList()
        val damaging = candidates.filter { it.category != MoveCategory.STATUS }
        return damaging.ifEmpty { candidates }.take(4)
    }

    private fun resolveNatureForStatSign(
        currentNature: Nature,
        stat: StatType,
        sign: Int,
        moveCategory: MoveCategory?
    ): Nature {
        if (stat == StatType.HP) return currentNature
        return when {
            sign == 0 -> {
                if (currentNature.boosted != stat && currentNature.lowered != stat) {
                    currentNature
                } else {
                    Nature.SERIOUS
                }
            }
            sign > 0 -> {
                if (currentNature.boosted == stat) return currentNature
                val preservedLowered = currentNature.lowered?.takeIf { it != stat }
                if (preservedLowered != null) {
                    Nature.entries.firstOrNull { it.boosted == stat && it.lowered == preservedLowered }
                        ?: Nature.forBoostedStat(stat)
                } else if (stat == StatType.SPE) {
                    if (moveCategory == MoveCategory.PHYSICAL) Nature.JOLLY else Nature.TIMID
                } else {
                    Nature.forBoostedStat(stat)
                }
            }
            else -> {
                if (currentNature.lowered == stat) return currentNature
                val preservedBoosted = currentNature.boosted?.takeIf { it != stat }
                if (preservedBoosted != null) {
                    Nature.entries.firstOrNull { it.boosted == preservedBoosted && it.lowered == stat }
                        ?: defaultLoweredNature(stat, moveCategory)
                } else {
                    defaultLoweredNature(stat, moveCategory)
                }
            }
        }
    }

    private fun defaultLoweredNature(stat: StatType, moveCategory: MoveCategory?): Nature = when (stat) {
        StatType.ATK -> Nature.BOLD
        StatType.DEF -> Nature.LONELY
        StatType.SPA -> Nature.ADAMANT
        StatType.SPD -> Nature.NAUGHTY
        StatType.SPE -> if (moveCategory == MoveCategory.SPECIAL) Nature.QUIET else Nature.BRAVE
        StatType.HP -> Nature.SERIOUS
    }

    private fun NatureModifier.toSign(): Int = when (this) {
        NatureModifier.UP -> 1
        NatureModifier.NEUTRAL -> 0
        NatureModifier.DOWN -> -1
    }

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

internal fun createDefaultBattleSide(
    species: PokemonSpecies,
    allSpecies: List<PokemonSpecies>,
    asAttacker: Boolean,
    format: BattleFormat = BattleFormat.SINGLES
): BattleSide {
    val abilityId = species.defaultAbilityId(format)
    val itemId = MegaItemSync.requiredMegaStoneIdFor(species, allSpecies)
    val initialSpread = if (asAttacker) {
        StatSpread(atk = StatSpread.MAX_PER_STAT, spa = StatSpread.MAX_PER_STAT)
    } else {
        StatSpread()
    }
    return BattleSide(
        species = species,
        spread = initialSpread,
        abilityId = abilityId,
        abilityActive = abilityId != null,
        itemId = itemId,
        itemActive = itemId != null,
        gimmick = if (species.isMega) {
            GimmickState.MegaEvolved(species.id, itemId.orEmpty())
        } else {
            GimmickState.None
        }
    )
}
