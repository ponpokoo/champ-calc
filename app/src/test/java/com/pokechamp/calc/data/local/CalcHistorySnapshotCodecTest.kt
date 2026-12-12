package com.pokechamp.calc.data.local

import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattlePowerConditions
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderDamageCondition
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.FormType
import com.pokechamp.calc.domain.model.GimmickState
import com.pokechamp.calc.domain.model.HpBoundaryMode
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveTarget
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
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.TimelineStep
import com.pokechamp.calc.domain.model.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcHistorySnapshotCodecTest {

    private val garchomp = PokemonSpecies(
        id = "garchomp",
        dexNumber = 445,
        baseSpeciesId = "garchomp",
        nameJa = "ガブリアス",
        nameEn = "Garchomp",
        types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
        baseStats = BaseStats(108, 130, 95, 80, 85, 102),
        weightKg = 95.0,
        abilityIds = listOf("rough_skin", "sand_veil")
    )

    private val megaHeatran = PokemonSpecies(
        id = "heatran_mega",
        dexNumber = 485,
        baseSpeciesId = "heatran",
        formType = FormType.MEGA,
        nameJa = "メガヒードラン",
        nameEn = "Mega Heatran",
        types = listOf(PokemonType.FIRE, PokemonType.STEEL),
        baseStats = BaseStats(91, 100, 126, 150, 126, 87),
        weightKg = 430.0,
        abilityIds = listOf("flash_fire")
    )

    private val earthquake = MoveData(
        id = "earthquake",
        nameJa = "じしん",
        nameEn = "Earthquake",
        type = PokemonType.GROUND,
        category = MoveCategory.PHYSICAL,
        basePower = 100,
        target = MoveTarget.ALL_ADJACENT
    )

    private val speciesMap = mapOf(
        garchomp.id to garchomp,
        megaHeatran.id to megaHeatran
    )
    private val movesMap = mapOf(earthquake.id to earthquake)

    @Test
    fun singleSnapshot_roundTripRestoresAllBattleState() {
        val attacker = BattleSide(
            species = garchomp,
            nature = Nature.ADAMANT,
            spread = StatSpread(hp = 4, atk = 32, spe = 30),
            stages = StatStages(atk = 2, spe = -1),
            abilityId = "rough_skin",
            abilityActive = true,
            itemId = "life_orb",
            itemActive = true,
            status = StatusCondition.BURN,
            gimmick = GimmickState.None,
            currentHpPercent = 75,
            isGroundedOverride = true,
            boostHighestStat = StatType.ATK,
            isAbilityBoosted = true,
            customTypes = listOf(PokemonType.GROUND),
            statusAbilityOverride = false
        )
        val defender = BattleSide(
            species = megaHeatran,
            nature = Nature.BOLD,
            spread = StatSpread(hp = 32, def = 20, spd = 14),
            stages = StatStages(def = 1),
            abilityId = "flash_fire",
            abilityActive = false,
            itemId = "heatranite",
            itemActive = true,
            gimmick = GimmickState.MegaEvolved("heatran_mega", "heatranite")
        )
        val field = FieldState(
            format = BattleFormat.DOUBLES,
            weather = Weather.SANDSTORM,
            terrain = Terrain.GRASSY,
            attackerSide = SideConditions(helpingHand = true, tailwind = true),
            defenderSide = SideConditions(reflect = true, friendGuard = true, spikesLayers = 2),
            ruinAbilities = RuinAbilitiesState(swordOfRuin = true),
            gravity = true,
            isCriticalHit = true,
            isSingleTargetOverride = true,
            metronomeCount = 3,
            manualHitCount = 2,
            powerConditions = BattlePowerConditions(
                targetHasStatusForMove = true,
                attackerCurrentHp = 23,
                previousMoveFailed = true,
                hitsTakenSinceEntry = 3,
                alliedFaintCount = 4,
                alliedFaintCountOnEntry = 2,
                defenderDamageCondition = DefenderDamageCondition.UNDERGROUND
            )
        )
        val hpInput = DefenderHpInput(percent = 80, boundaryMode = HpBoundaryMode.OPTIMISTIC_MIN)
        val fixedEvents = setOf(FixedEventType.STEALTH_ROCK, FixedEventType.SITRUS_BERRY)

        val encoded = CalcHistorySnapshotCodec.encode(
            CalcHistorySnapshotCodec.fromSingle(
                attacker = attacker,
                defender = defender,
                move = earthquake,
                field = field,
                defenderHpInput = hpInput,
                singleFixedEvents = fixedEvents
            )
        )
        val decoded = CalcHistorySnapshotCodec.decodeOrNull(encoded)
        assertNotNull(decoded)

        val restored = CalcHistorySnapshotCodec.restore(decoded!!, speciesMap, movesMap)
        assertNotNull(restored)
        assertFalse(restored!!.isTimeline)
        assertEquals(attacker, restored.attacker)
        assertEquals(defender, restored.defender)
        assertEquals(earthquake, restored.move)
        assertEquals(field, restored.field)
        assertEquals(hpInput, restored.defenderHpInput)
        assertEquals(fixedEvents, restored.singleFixedEvents)
        assertTrue(restored.timelineSteps.isEmpty())
    }

    @Test
    fun editedQueueHpAndAttackDefenderRoundTrip() {
        val attacker = BattleSide(garchomp)
        val defender = BattleSide(megaHeatran, itemId = "sitrus_berry")
        val field = FieldState()
        val start = TimelineStart(defender, field, 198, DefenderHpInput(50), exactHp = 113)
        val rowDefender = defender.copy(stages = StatStages(def = -1), itemId = null)
        val rowField = field.copy(powerConditions = BattlePowerConditions(
            defenderDamageCondition = DefenderDamageCondition.UNDERGROUND
        ))
        val step = TimelineStep.AttackSnapshot(
            "attack", labelJa = earthquake.nameJa, attacker = attacker, move = earthquake,
            field = rowField, defender = rowDefender
        )

        val saved = CalcHistorySnapshotCodec.fromTimeline(
            attacker, defender, earthquake, field, start.hpInput, listOf(step), start
        )
        val decoded = CalcHistorySnapshotCodec.decodeOrNull(CalcHistorySnapshotCodec.encode(saved))!!
        val restored = CalcHistorySnapshotCodec.restore(decoded, speciesMap, movesMap)!!

        assertEquals(defender, restored.defender)
        assertEquals(198, restored.queueMaxHp)
        assertEquals(113, restored.queueExactHp)
        val restoredRow = restored.timelineSteps.single() as TimelineStep.AttackSnapshot
        assertEquals(rowDefender, restoredRow.defender)
        assertEquals(rowField, restoredRow.field)
    }

    @Test
    fun legacyQueueHpIsCappedByTheDefenderSpecies() {
        val attacker = BattleSide(garchomp)
        val defender = BattleSide(megaHeatran)
        val field = FieldState()
        val start = TimelineStart(defender, field, 999, DefenderHpInput(), exactHp = 999)
        val steps = listOf(TimelineStep.FixedEvent("burn", eventType = FixedEventType.BURN))
        val saved = CalcHistorySnapshotCodec.fromTimeline(
            attacker, defender, earthquake, field, start.hpInput, steps, start
        )

        val restored = CalcHistorySnapshotCodec.restore(saved, speciesMap, movesMap)!!
        assertEquals(198, restored.queueMaxHp)
        assertEquals(198, restored.queueExactHp)

        val fixedHpSpecies = speciesMap + (megaHeatran.id to megaHeatran.copy(fixedMaxHp = 1))
        val restoredFixedHp = CalcHistorySnapshotCodec.restore(saved, fixedHpSpecies, movesMap)!!
        assertEquals(1, restoredFixedHp.queueMaxHp)
        assertEquals(1, restoredFixedHp.queueExactHp)
    }

    @Test
    fun timelineSnapshot_roundTripRestoresAttackAndFixedSteps() {
        val attacker = BattleSide(species = garchomp, nature = Nature.JOLLY, spread = StatSpread(atk = 32))
        val defender = BattleSide(species = megaHeatran, spread = StatSpread(hp = 32))
        val field = FieldState(
            format = BattleFormat.DOUBLES,
            attackerSide = SideConditions(
                powerSpot = true,
                battery = true,
                steelySpirit = true,
                plusMinus = true,
                flowerGift = true
            )
        )
        val steps = listOf(
            TimelineStep.FixedEvent(
                id = "step_sr",
                enabled = true,
                labelJa = "ステルスロック",
                eventType = FixedEventType.STEALTH_ROCK
            ),
            TimelineStep.AttackSnapshot(
                id = "step_eq",
                enabled = true,
                labelJa = "ガブリアス の じしん",
                attacker = attacker,
                move = earthquake,
                field = field,
                hitCountOverride = null,
                defenderItemId = "shuca_berry",
                defenderItemActive = true,
                useDefenderItemSnapshot = true
            ),
            TimelineStep.FixedEvent(
                id = "step_custom",
                enabled = false,
                labelJa = "カスタム固定",
                eventType = FixedEventType.CUSTOM_FLAT,
                customValue = 25,
                isRecoveryOverride = true
            )
        )

        val encoded = CalcHistorySnapshotCodec.encode(
            CalcHistorySnapshotCodec.fromTimeline(
                attacker = attacker,
                defender = defender,
                move = earthquake,
                field = field,
                defenderHpInput = DefenderHpInput(percent = 100),
                steps = steps
            )
        )
        val decoded = CalcHistorySnapshotCodec.decodeOrNull(encoded)
        assertNotNull(decoded)

        val restored = CalcHistorySnapshotCodec.restore(decoded!!, speciesMap, movesMap)
        assertNotNull(restored)
        assertTrue(restored!!.isTimeline)
        assertEquals(field, restored.field)
        assertEquals(steps, restored.timelineSteps)

        // Legacy JSON without new SideConditions / defenderItemSnapshot fields still decodes cleanly
        val legacyJson = """
            {"version":1,"attacker":{"speciesId":"garchomp"},"defender":{"speciesId":"heatran_mega"},"moveId":"earthquake","field":{"formatName":"SINGLES","attackerSide":{"powerSpot":true},"defenderSide":{}},"timelineSteps":[{"kind":"ATTACK","id":"legacy","attacker":{"speciesId":"garchomp"},"moveId":"earthquake","field":{"formatName":"SINGLES","attackerSide":{},"defenderSide":{}}}],"isTimeline":true}
        """.trimIndent()
        val legacyRestored = CalcHistorySnapshotCodec.restore(
            checkNotNull(CalcHistorySnapshotCodec.decodeOrNull(legacyJson)),
            speciesMap,
            movesMap
        )
        assertNotNull(legacyRestored)
        assertTrue(legacyRestored!!.field.attackerSide.powerSpot)
        assertFalse(legacyRestored.field.attackerSide.steelySpirit)
        val legacyStep = legacyRestored.timelineSteps.single() as TimelineStep.AttackSnapshot
        assertFalse(legacyStep.useDefenderItemSnapshot)
        assertNull(legacyStep.defenderItemId)
    }

    @Test
    fun invalidJsonOrMissingSpecies_returnsNullSafely() {
        assertNull(CalcHistorySnapshotCodec.decodeOrNull(null))
        assertNull(CalcHistorySnapshotCodec.decodeOrNull("{broken"))

        val snapshot = CalcHistorySnapshotCodec.fromSingle(
            attacker = BattleSide(species = garchomp),
            defender = BattleSide(species = megaHeatran),
            move = earthquake,
            field = FieldState(),
            defenderHpInput = DefenderHpInput()
        )
        assertNull(CalcHistorySnapshotCodec.restore(snapshot, emptyMap(), movesMap))
    }
}
