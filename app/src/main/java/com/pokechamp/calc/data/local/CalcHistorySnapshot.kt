package com.pokechamp.calc.data.local

import com.pokechamp.calc.domain.engine.StatCalculator
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattlePowerConditions
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderDamageCondition
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.HpBoundaryMode
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.RuinAbilitiesState
import com.pokechamp.calc.domain.model.SideConditions
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatStages
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.Weather
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BattleSideSnapshot(
    val speciesId: String,
    val natureName: String = Nature.SERIOUS.name,
    val spHp: Int = 0,
    val spAtk: Int = 0,
    val spDef: Int = 0,
    val spSpa: Int = 0,
    val spSpd: Int = 0,
    val spSpe: Int = 0,
    val stageAtk: Int = 0,
    val stageDef: Int = 0,
    val stageSpa: Int = 0,
    val stageSpd: Int = 0,
    val stageSpe: Int = 0,
    val abilityId: String? = null,
    val abilityActive: Boolean = true,
    val itemId: String? = null,
    val itemActive: Boolean = true,
    val statusName: String = StatusCondition.NONE.name,
    val gimmickKind: String = GIMMICK_NONE,
    val megaPokemonId: String? = null,
    val megaStoneItemId: String? = null,
    val teraTypeName: String? = null,
    val teraIsStellar: Boolean = false,
    val currentHpPercent: Int = 100,
    val isGroundedOverride: Boolean? = null,
    val boostHighestStatName: String? = null,
    val isAbilityBoosted: Boolean = false,
    val customTypeNames: List<String>? = null,
    val statusAbilityOverride: Boolean? = null
) {
    companion object {
        const val GIMMICK_NONE = "NONE"
        const val GIMMICK_MEGA = "MEGA"
        const val GIMMICK_TERA = "TERA"
    }
}

@Serializable
data class SideConditionsSnapshot(
    val reflect: Boolean = false,
    val lightScreen: Boolean = false,
    val auroraVeil: Boolean = false,
    val tailwind: Boolean = false,
    val friendGuard: Boolean = false,
    val helpingHand: Boolean = false,
    val battery: Boolean = false,
    val powerSpot: Boolean = false,
    val steelySpirit: Boolean = false,
    val plusMinus: Boolean = false,
    val flowerGift: Boolean = false,
    val stealthRock: Boolean = false,
    val spikesLayers: Int = 0
)

@Serializable
data class RuinAbilitiesSnapshot(
    val tabletsOfRuin: Boolean = false,
    val swordOfRuin: Boolean = false,
    val vesselOfRuin: Boolean = false,
    val beadsOfRuin: Boolean = false
)

@Serializable
data class BattlePowerConditionsSnapshot(
    val targetHasStatusForMove: Boolean = false,
    val targetIsPoisonedForMove: Boolean = false,
    val attackerCurrentHp: Int? = null,
    val previousMoveFailed: Boolean = false,
    val attackerDamagedByTargetThisTurn: Boolean = false,
    val targetDamagedThisTurn: Boolean = false,
    val targetAlreadyMoved: Boolean = false,
    val attackerStatsLoweredThisTurn: Boolean = false,
    val isChainedRound: Boolean = false,
    val hitsTakenSinceEntry: Int = 0,
    val alliedFaintCount: Int = 0,
    val alliedFaintCountOnEntry: Int = 0,
    val attackerSpeedOverride: Int? = null,
    val defenderSpeedOverride: Int? = null,
    val storedPowerBasePower: Int? = null,
    val stockpileCount: Int = 0,
    val fickleBeamDoubled: Boolean = false,
    val defenderDamageCondition: DefenderDamageCondition? = null
) {
    fun toDomain() = BattlePowerConditions(
        targetHasStatusForMove = targetHasStatusForMove,
        targetIsPoisonedForMove = targetIsPoisonedForMove,
        attackerCurrentHp = attackerCurrentHp?.takeIf { it > 0 },
        previousMoveFailed = previousMoveFailed,
        attackerDamagedByTargetThisTurn = attackerDamagedByTargetThisTurn,
        targetDamagedThisTurn = targetDamagedThisTurn,
        targetAlreadyMoved = targetAlreadyMoved,
        attackerStatsLoweredThisTurn = attackerStatsLoweredThisTurn,
        isChainedRound = isChainedRound,
        hitsTakenSinceEntry = hitsTakenSinceEntry.coerceAtLeast(0),
        alliedFaintCount = alliedFaintCount.coerceAtLeast(0),
        alliedFaintCountOnEntry = alliedFaintCountOnEntry.coerceAtLeast(0),
        attackerSpeedOverride = attackerSpeedOverride?.takeIf { it in 1..10000 },
        defenderSpeedOverride = defenderSpeedOverride?.takeIf { it in 1..10000 },
        storedPowerBasePower = storedPowerBasePower?.takeIf { it in 20..860 },
        stockpileCount = stockpileCount.coerceIn(0, 3),
        fickleBeamDoubled = fickleBeamDoubled,
        defenderDamageCondition = defenderDamageCondition
    )

    companion object {
        fun fromDomain(s: BattlePowerConditions) = BattlePowerConditionsSnapshot(
            targetHasStatusForMove = s.targetHasStatusForMove,
            targetIsPoisonedForMove = s.targetIsPoisonedForMove,
            attackerCurrentHp = s.attackerCurrentHp,
            previousMoveFailed = s.previousMoveFailed,
            attackerDamagedByTargetThisTurn = s.attackerDamagedByTargetThisTurn,
            targetDamagedThisTurn = s.targetDamagedThisTurn,
            targetAlreadyMoved = s.targetAlreadyMoved,
            attackerStatsLoweredThisTurn = s.attackerStatsLoweredThisTurn,
            isChainedRound = s.isChainedRound,
            hitsTakenSinceEntry = s.hitsTakenSinceEntry,
            alliedFaintCount = s.alliedFaintCount,
            alliedFaintCountOnEntry = s.alliedFaintCountOnEntry,
            attackerSpeedOverride = s.attackerSpeedOverride,
            defenderSpeedOverride = s.defenderSpeedOverride,
            storedPowerBasePower = s.storedPowerBasePower,
            stockpileCount = s.stockpileCount,
            fickleBeamDoubled = s.fickleBeamDoubled,
            defenderDamageCondition = s.defenderDamageCondition
        )
    }
}

@Serializable
data class FieldStateSnapshot(
    val formatName: String = BattleFormat.SINGLES.name,
    val weatherName: String = Weather.NONE.name,
    val terrainName: String = Terrain.NONE.name,
    val attackerSide: SideConditionsSnapshot = SideConditionsSnapshot(),
    val defenderSide: SideConditionsSnapshot = SideConditionsSnapshot(),
    val ruinAbilities: RuinAbilitiesSnapshot = RuinAbilitiesSnapshot(),
    val fairyAura: Boolean = false,
    val darkAura: Boolean = false,
    val auraBreak: Boolean = false,
    val gravity: Boolean = false,
    val isCriticalHit: Boolean = false,
    val isSingleTargetOverride: Boolean = false,
    val isProtectActive: Boolean = false,
    val isChargeActive: Boolean = false,
    val metronomeCount: Int = 0,
    val manualHitCount: Int? = null,
    val powerConditions: BattlePowerConditionsSnapshot = BattlePowerConditionsSnapshot(),
    val shellSideArmCategory: MoveCategory? = null
)

@Serializable
data class TimelineStepSnapshot(
    val kind: String,
    val id: String,
    val enabled: Boolean = true,
    val labelJa: String = "",
    val attacker: BattleSideSnapshot? = null,
    val moveId: String? = null,
    val field: FieldStateSnapshot? = null,
    val hitCountOverride: Int? = null,
    val defenderItemId: String? = null,
    val defenderItemActive: Boolean = false,
    val useDefenderItemSnapshot: Boolean = false,
    val eventTypeName: String? = null,
    val customValue: Int = 0,
    val isRecoveryOverride: Boolean? = null,
    val defender: BattleSideSnapshot? = null
) {
    companion object {
        const val KIND_ATTACK = "ATTACK"
        const val KIND_FIXED = "FIXED"
    }
}

@Serializable
data class CalcHistorySnapshot(
    val version: Int = 1,
    val attacker: BattleSideSnapshot,
    val defender: BattleSideSnapshot,
    val moveId: String,
    val field: FieldStateSnapshot = FieldStateSnapshot(),
    val defenderHpPercent: Int = 100,
    val defenderHpBoundaryModeName: String = HpBoundaryMode.CONSERVATIVE_MAX.name,
    val singleFixedEventNames: List<String> = emptyList(),
    val timelineSteps: List<TimelineStepSnapshot> = emptyList(),
    val isTimeline: Boolean = false,
    val queueMaxHp: Int? = null,
    val queueExactHp: Int? = null
)

data class RestoredCalcSnapshot(
    val attacker: BattleSide,
    val defender: BattleSide,
    val move: MoveData,
    val field: FieldState,
    val defenderHpInput: DefenderHpInput,
    val singleFixedEvents: Set<FixedEventType>,
    val timelineSteps: List<TimelineStep>,
    val isTimeline: Boolean,
    val queueMaxHp: Int? = null,
    val queueExactHp: Int? = null
)

object CalcHistorySnapshotCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(snapshot: CalcHistorySnapshot): String = json.encodeToString(snapshot)

    fun decodeOrNull(raw: String?): CalcHistorySnapshot? {
        if (raw.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<CalcHistorySnapshot>(raw) }.getOrNull()
    }

    fun fromSingle(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        defenderHpInput: DefenderHpInput,
        singleFixedEvents: Set<FixedEventType> = emptySet(),
        timelineSteps: List<TimelineStep> = emptyList()
    ): CalcHistorySnapshot = CalcHistorySnapshot(
        attacker = toSideSnapshot(attacker),
        defender = toSideSnapshot(defender),
        moveId = move.id,
        field = toFieldSnapshot(field),
        defenderHpPercent = defenderHpInput.percent,
        defenderHpBoundaryModeName = defenderHpInput.boundaryMode.name,
        singleFixedEventNames = singleFixedEvents.map { it.name },
        timelineSteps = timelineSteps.map(::toTimelineStepSnapshot),
        isTimeline = false
    )

    fun fromTimeline(
        attacker: BattleSide,
        defender: BattleSide,
        move: MoveData,
        field: FieldState,
        defenderHpInput: DefenderHpInput,
        steps: List<TimelineStep>,
        start: TimelineStart? = null
    ): CalcHistorySnapshot = CalcHistorySnapshot(
        attacker = toSideSnapshot(attacker),
        defender = toSideSnapshot(defender),
        moveId = move.id,
        field = toFieldSnapshot(field),
        defenderHpPercent = defenderHpInput.percent,
        defenderHpBoundaryModeName = defenderHpInput.boundaryMode.name,
        singleFixedEventNames = emptyList(),
        timelineSteps = steps.map(::toTimelineStepSnapshot),
        isTimeline = true,
        queueMaxHp = start?.maxHp,
        queueExactHp = start?.exactHp
    )

    fun restore(
        snapshot: CalcHistorySnapshot,
        speciesById: Map<String, PokemonSpecies>,
        movesById: Map<String, MoveData>
    ): RestoredCalcSnapshot? {
        val attacker = toBattleSide(snapshot.attacker, speciesById) ?: return null
        val defender = toBattleSide(snapshot.defender, speciesById) ?: return null
        val move = movesById[snapshot.moveId] ?: return null
        val field = toFieldState(snapshot.field)
        val boundaryMode = HpBoundaryMode.entries.firstOrNull {
            it.name == snapshot.defenderHpBoundaryModeName
        } ?: HpBoundaryMode.CONSERVATIVE_MAX
        val defenderHpInput = DefenderHpInput(
            percent = snapshot.defenderHpPercent.coerceIn(1, 100),
            boundaryMode = boundaryMode
        )
        val singleFixedEvents = snapshot.singleFixedEventNames.mapNotNull { name ->
            FixedEventType.entries.firstOrNull { it.name == name }
        }.toSet()
        val restoredSteps = snapshot.timelineSteps.mapNotNull {
            toTimelineStep(it, speciesById, movesById)
        }
        val queueMaxHp = snapshot.queueMaxHp?.takeIf { it > 0 }
            ?.coerceAtMost(StatCalculator.maxPossibleHp(defender.species))
        val queueExactHp = snapshot.queueExactHp?.let { hp ->
            hp.coerceIn(0, queueMaxHp ?: StatCalculator.calculateAll(defender).hp)
        }
        return RestoredCalcSnapshot(
            attacker = attacker,
            defender = defender,
            move = move,
            field = field,
            defenderHpInput = defenderHpInput,
            singleFixedEvents = singleFixedEvents,
            timelineSteps = restoredSteps,
            isTimeline = snapshot.isTimeline && restoredSteps.isNotEmpty(),
            queueMaxHp = queueMaxHp,
            queueExactHp = queueExactHp
        )
    }

    private fun toSideSnapshot(side: BattleSide): BattleSideSnapshot {
        val gimmickKind: String
        var megaPokemonId: String? = null
        var megaStoneItemId: String? = null
        var teraTypeName: String? = null
        var teraIsStellar = false

        when (val g = side.gimmick) {
            GimmickState.None -> gimmickKind = BattleSideSnapshot.GIMMICK_NONE
            is GimmickState.MegaEvolved -> {
                gimmickKind = BattleSideSnapshot.GIMMICK_MEGA
                megaPokemonId = g.megaPokemonId
                megaStoneItemId = g.megaStoneItemId
            }
            is GimmickState.Terastallized -> {
                gimmickKind = BattleSideSnapshot.GIMMICK_TERA
                teraTypeName = g.teraType.name
                teraIsStellar = g.isStellar
            }
        }

        return BattleSideSnapshot(
            speciesId = side.species.id,
            natureName = side.nature.name,
            spHp = side.spread.hp,
            spAtk = side.spread.atk,
            spDef = side.spread.def,
            spSpa = side.spread.spa,
            spSpd = side.spread.spd,
            spSpe = side.spread.spe,
            stageAtk = side.stages.atk,
            stageDef = side.stages.def,
            stageSpa = side.stages.spa,
            stageSpd = side.stages.spd,
            stageSpe = side.stages.spe,
            abilityId = side.abilityId,
            abilityActive = side.abilityActive,
            itemId = side.itemId,
            itemActive = side.itemActive,
            statusName = side.status.name,
            gimmickKind = gimmickKind,
            megaPokemonId = megaPokemonId,
            megaStoneItemId = megaStoneItemId,
            teraTypeName = teraTypeName,
            teraIsStellar = teraIsStellar,
            currentHpPercent = side.currentHpPercent,
            isGroundedOverride = side.isGroundedOverride,
            boostHighestStatName = side.boostHighestStat?.name,
            isAbilityBoosted = side.isAbilityBoosted,
            customTypeNames = side.customTypes?.map { it.name },
            statusAbilityOverride = side.statusAbilityOverride
        )
    }

    private fun toBattleSide(
        snapshot: BattleSideSnapshot,
        speciesById: Map<String, PokemonSpecies>
    ): BattleSide? {
        val species = speciesById[snapshot.speciesId] ?: return null
        val gimmick = when (snapshot.gimmickKind) {
            BattleSideSnapshot.GIMMICK_MEGA -> GimmickState.MegaEvolved(
                megaPokemonId = snapshot.megaPokemonId ?: species.id,
                megaStoneItemId = snapshot.megaStoneItemId.orEmpty()
            )
            BattleSideSnapshot.GIMMICK_TERA -> {
                val teraType = PokemonType.entries.firstOrNull { it.name == snapshot.teraTypeName }
                if (teraType != null) {
                    GimmickState.Terastallized(teraType = teraType, isStellar = snapshot.teraIsStellar)
                } else {
                    GimmickState.None
                }
            }
            else -> GimmickState.None
        }
        val customTypes = snapshot.customTypeNames?.mapNotNull { name ->
            PokemonType.entries.firstOrNull { it.name == name }
        }?.take(2)
        return BattleSide(
            species = species,
            nature = Nature.fromNameOrNeutral(snapshot.natureName),
            spread = StatSpread(
                hp = snapshot.spHp.coerceIn(0, StatSpread.MAX_PER_STAT),
                atk = snapshot.spAtk.coerceIn(0, StatSpread.MAX_PER_STAT),
                def = snapshot.spDef.coerceIn(0, StatSpread.MAX_PER_STAT),
                spa = snapshot.spSpa.coerceIn(0, StatSpread.MAX_PER_STAT),
                spd = snapshot.spSpd.coerceIn(0, StatSpread.MAX_PER_STAT),
                spe = snapshot.spSpe.coerceIn(0, StatSpread.MAX_PER_STAT)
            ),
            stages = StatStages(
                atk = snapshot.stageAtk.coerceIn(StatStages.MIN_STAGE, StatStages.MAX_STAGE),
                def = snapshot.stageDef.coerceIn(StatStages.MIN_STAGE, StatStages.MAX_STAGE),
                spa = snapshot.stageSpa.coerceIn(StatStages.MIN_STAGE, StatStages.MAX_STAGE),
                spd = snapshot.stageSpd.coerceIn(StatStages.MIN_STAGE, StatStages.MAX_STAGE),
                spe = snapshot.stageSpe.coerceIn(StatStages.MIN_STAGE, StatStages.MAX_STAGE)
            ),
            abilityId = snapshot.abilityId,
            abilityActive = snapshot.abilityActive,
            itemId = snapshot.itemId,
            itemActive = snapshot.itemActive,
            status = StatusCondition.entries.firstOrNull { it.name == snapshot.statusName }
                ?: StatusCondition.NONE,
            gimmick = gimmick,
            currentHpPercent = snapshot.currentHpPercent.coerceIn(1, 100),
            isGroundedOverride = snapshot.isGroundedOverride,
            boostHighestStat = StatType.entries.firstOrNull { it.name == snapshot.boostHighestStatName },
            isAbilityBoosted = snapshot.isAbilityBoosted,
            customTypes = customTypes,
            statusAbilityOverride = snapshot.statusAbilityOverride
        )
    }

    private fun toSideConditionsSnapshot(sc: SideConditions): SideConditionsSnapshot =
        SideConditionsSnapshot(
            reflect = sc.reflect,
            lightScreen = sc.lightScreen,
            auroraVeil = sc.auroraVeil,
            tailwind = sc.tailwind,
            friendGuard = sc.friendGuard,
            helpingHand = sc.helpingHand,
            battery = sc.battery,
            powerSpot = sc.powerSpot,
            steelySpirit = sc.steelySpirit,
            plusMinus = sc.plusMinus,
            flowerGift = sc.flowerGift,
            stealthRock = sc.stealthRock,
            spikesLayers = sc.spikesLayers
        )

    private fun toSideConditions(s: SideConditionsSnapshot): SideConditions =
        SideConditions(
            reflect = s.reflect,
            lightScreen = s.lightScreen,
            auroraVeil = s.auroraVeil,
            tailwind = s.tailwind,
            friendGuard = s.friendGuard,
            helpingHand = s.helpingHand,
            battery = s.battery,
            powerSpot = s.powerSpot,
            steelySpirit = s.steelySpirit,
            plusMinus = s.plusMinus,
            flowerGift = s.flowerGift,
            stealthRock = s.stealthRock,
            spikesLayers = s.spikesLayers.coerceIn(0, 3)
        )

    private fun toFieldSnapshot(field: FieldState): FieldStateSnapshot =
        FieldStateSnapshot(
            formatName = field.format.name,
            weatherName = field.weather.name,
            terrainName = field.terrain.name,
            attackerSide = toSideConditionsSnapshot(field.attackerSide),
            defenderSide = toSideConditionsSnapshot(field.defenderSide),
            ruinAbilities = RuinAbilitiesSnapshot(
                tabletsOfRuin = field.ruinAbilities.tabletsOfRuin,
                swordOfRuin = field.ruinAbilities.swordOfRuin,
                vesselOfRuin = field.ruinAbilities.vesselOfRuin,
                beadsOfRuin = field.ruinAbilities.beadsOfRuin
            ),
            fairyAura = field.fairyAura,
            darkAura = field.darkAura,
            auraBreak = field.auraBreak,
            gravity = field.gravity,
            isCriticalHit = field.isCriticalHit,
            isSingleTargetOverride = field.isSingleTargetOverride,
            isProtectActive = field.isProtectActive,
            isChargeActive = field.isChargeActive,
            metronomeCount = field.metronomeCount,
            manualHitCount = field.manualHitCount,
            powerConditions = BattlePowerConditionsSnapshot.fromDomain(field.powerConditions),
            shellSideArmCategory = field.shellSideArmCategory
        )

    private fun toFieldState(s: FieldStateSnapshot): FieldState =
        FieldState(
            format = BattleFormat.entries.firstOrNull { it.name == s.formatName } ?: BattleFormat.SINGLES,
            weather = Weather.entries.firstOrNull { it.name == s.weatherName } ?: Weather.NONE,
            terrain = Terrain.entries.firstOrNull { it.name == s.terrainName } ?: Terrain.NONE,
            attackerSide = toSideConditions(s.attackerSide),
            defenderSide = toSideConditions(s.defenderSide),
            ruinAbilities = RuinAbilitiesState(
                tabletsOfRuin = s.ruinAbilities.tabletsOfRuin,
                swordOfRuin = s.ruinAbilities.swordOfRuin,
                vesselOfRuin = s.ruinAbilities.vesselOfRuin,
                beadsOfRuin = s.ruinAbilities.beadsOfRuin
            ),
            fairyAura = s.fairyAura,
            darkAura = s.darkAura,
            auraBreak = s.auraBreak,
            gravity = s.gravity,
            isCriticalHit = s.isCriticalHit,
            isSingleTargetOverride = s.isSingleTargetOverride,
            isProtectActive = s.isProtectActive,
            isChargeActive = s.isChargeActive,
            metronomeCount = s.metronomeCount.coerceIn(0, 5),
            manualHitCount = s.manualHitCount,
            powerConditions = s.powerConditions.toDomain(),
            shellSideArmCategory = s.shellSideArmCategory
        )

    private fun toTimelineStepSnapshot(step: TimelineStep): TimelineStepSnapshot = when (step) {
        is TimelineStep.AttackSnapshot -> TimelineStepSnapshot(
            kind = TimelineStepSnapshot.KIND_ATTACK,
            id = step.id,
            enabled = step.enabled,
            labelJa = step.labelJa,
            attacker = toSideSnapshot(step.attacker),
            moveId = step.move.id,
            field = toFieldSnapshot(step.field),
            hitCountOverride = step.hitCountOverride,
            defenderItemId = step.defenderItemId,
            defenderItemActive = step.defenderItemActive,
            useDefenderItemSnapshot = step.useDefenderItemSnapshot,
            defender = step.defender?.let(::toSideSnapshot)
        )
        is TimelineStep.FixedEvent -> TimelineStepSnapshot(
            kind = TimelineStepSnapshot.KIND_FIXED,
            id = step.id,
            enabled = step.enabled,
            labelJa = step.labelJa,
            eventTypeName = step.eventType.name,
            customValue = step.customValue,
            isRecoveryOverride = step.isRecoveryOverride
        )
    }

    private fun toTimelineStep(
        snapshot: TimelineStepSnapshot,
        speciesById: Map<String, PokemonSpecies>,
        movesById: Map<String, MoveData>
    ): TimelineStep? = when (snapshot.kind) {
        TimelineStepSnapshot.KIND_ATTACK -> {
            val atk = snapshot.attacker?.let { toBattleSide(it, speciesById) } ?: return null
            val mv = snapshot.moveId?.let { movesById[it] } ?: return null
            val field = snapshot.field?.let(::toFieldState) ?: FieldState()
            TimelineStep.AttackSnapshot(
                id = snapshot.id,
                enabled = snapshot.enabled,
                labelJa = snapshot.labelJa,
                attacker = atk,
                move = mv,
                field = field,
                hitCountOverride = snapshot.hitCountOverride,
                defenderItemId = snapshot.defenderItemId,
                defenderItemActive = snapshot.defenderItemActive,
                useDefenderItemSnapshot = snapshot.useDefenderItemSnapshot,
                defender = snapshot.defender?.let { toBattleSide(it, speciesById) }
            )
        }
        TimelineStepSnapshot.KIND_FIXED -> {
            val eventType = FixedEventType.entries.firstOrNull { it.name == snapshot.eventTypeName }
                ?: return null
            TimelineStep.FixedEvent(
                id = snapshot.id,
                enabled = snapshot.enabled,
                labelJa = snapshot.labelJa,
                eventType = eventType,
                customValue = snapshot.customValue,
                isRecoveryOverride = snapshot.isRecoveryOverride
            )
        }
        else -> null
    }
}
