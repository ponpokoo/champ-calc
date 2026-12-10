package com.pokechamp.calc.domain

import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.BenchmarkScanner
import com.pokechamp.calc.domain.engine.DamageCalculator
import com.pokechamp.calc.domain.engine.TimelineSimulator
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.DurabilityLinePreset
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.FixedEventType
import com.pokechamp.calc.domain.model.HpBoundaryMode
import com.pokechamp.calc.domain.model.KoVerdict
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveFlags
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatStages
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.TimelineStart
import com.pokechamp.calc.domain.model.TimelineStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineAndBenchmarkTest {

    private val garchomp = PokemonSpecies(
        id = "garchomp", dexNumber = 445, baseSpeciesId = "garchomp",
        nameJa = "ガブリアス", nameEn = "Garchomp",
        types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
        baseStats = BaseStats(108, 130, 95, 80, 85, 102),
        weightKg = 95.0, abilityIds = listOf("rough_skin")
    )

    private val dragonite = PokemonSpecies(
        id = "dragonite", dexNumber = 149, baseSpeciesId = "dragonite",
        nameJa = "カイリュー", nameEn = "Dragonite",
        types = listOf(PokemonType.DRAGON, PokemonType.FLYING),
        baseStats = BaseStats(91, 134, 95, 100, 100, 80),
        weightKg = 210.0, abilityIds = listOf(BattleIds.MULTISCALE)
    )

    private val heatran = PokemonSpecies(
        id = "heatran", dexNumber = 485, baseSpeciesId = "heatran",
        nameJa = "ヒードラン", nameEn = "Heatran",
        types = listOf(PokemonType.FIRE, PokemonType.STEEL),
        baseStats = BaseStats(91, 90, 106, 130, 106, 77),
        weightKg = 430.0, abilityIds = listOf(BattleIds.FLASH_FIRE)
    )

    private val mimikyu = PokemonSpecies(
        id = "mimikyu", dexNumber = 778, baseSpeciesId = "mimikyu",
        nameJa = "ミミッキュ", nameEn = "Mimikyu",
        types = listOf(PokemonType.GHOST, PokemonType.FAIRY),
        baseStats = BaseStats(55, 90, 80, 50, 105, 96),
        weightKg = 0.7, abilityIds = listOf(BattleIds.DISGUISE)
    )

    private val porygon2 = PokemonSpecies(
        id = "porygon2", dexNumber = 233, baseSpeciesId = "porygon2",
        nameJa = "ポリゴン2", nameEn = "Porygon2",
        types = listOf(PokemonType.NORMAL),
        baseStats = BaseStats(85, 80, 90, 105, 95, 60),
        weightKg = 32.5, abilityIds = listOf("trace"),
        canUseEviolite = true
    )

    private val dragonClaw = MoveData(
        id = "dragon_claw", nameJa = "ドラゴンクロー", nameEn = "Dragon Claw",
        type = PokemonType.DRAGON, category = MoveCategory.PHYSICAL, basePower = 80,
        flags = MoveFlags(isContact = true)
    )

    private val icicleSpear = MoveData(
        id = "icicle_spear", nameJa = "つららばり", nameEn = "Icicle Spear",
        type = PokemonType.ICE, category = MoveCategory.PHYSICAL, basePower = 25,
        hitRule = MoveHitRule.VARIABLE_2_TO_5
    )

    private val iceBeam = MoveData(
        id = "ice_beam", nameJa = "れいとうビーム", nameEn = "Ice Beam",
        type = PokemonType.ICE, category = MoveCategory.SPECIAL, basePower = 90
    )

    private val quickAttack = MoveData(
        id = "quick_attack", nameJa = "でんこうせっか", nameEn = "Quick Attack",
        type = PokemonType.NORMAL, category = MoveCategory.PHYSICAL, basePower = 40,
        flags = MoveFlags(isContact = true)
    )

    @Test
    fun exactTwoAttackConvolution_matchesBruteForce256Combinations() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32)) // HP = 192
        val dmgRes = DamageCalculator.calculate(atk, def, dragonClaw)

        // Brute-force 16 x 16 = 256 combinations
        var bruteKo = 0
        for (r1 in dmgRes.rolls) {
            for (r2 in dmgRes.rolls) {
                if (r1 + r2 >= dmgRes.defenderMaxHp) bruteKo++
            }
        }
        val expectedProb = bruteKo / 256.0

        val steps = listOf(
            TimelineStep.AttackSnapshot("a1", true, "ドラゴンクロー1", atk, dragonClaw, FieldState()),
            TimelineStep.AttackSnapshot("a2", true, "ドラゴンクロー2", atk, dragonClaw, FieldState())
        )
        val sim = TimelineSimulator.simulate(def, steps)
        assertEquals(expectedProb, sim.finalKoProbability, 1e-12)
    }

    @Test
    fun multiscaleBreaksOnHit1_andReactivatesAfterHealingToFull() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val dnite = BattleSide(dragonite, Nature.BOLD, StatSpread(hp = 32, def = 32), abilityId = BattleIds.MULTISCALE)

        val dmg = DamageCalculator.calculate(atk, dnite, dragonClaw)
        // Multiscale active at 100% HP vs broken below 100% HP
        assertTrue(dmg.rollsAtFullHp[15] < dmg.rollsBelowFullHp[0])

        // Hit 1 -> Recover (heals back to 100% if damage <= half) -> Hit 2
        // Use Quick Attack (light hit) -> Recover -> Dragon Claw:
        // Without Recover, Dragon Claw hits below full HP (no Multiscale).
        // With Recover, Dragon Claw hits at full HP (Multiscale reactivated!).
        val withoutHeal = TimelineSimulator.simulate(
            defender = dnite,
            steps = listOf(
                TimelineStep.AttackSnapshot("qa", true, "せっか", atk, quickAttack, FieldState()),
                TimelineStep.AttackSnapshot("dc", true, "ドラクロ", atk, dragonClaw, FieldState())
            )
        )
        val withHeal = TimelineSimulator.simulate(
            defender = dnite,
            steps = listOf(
                TimelineStep.AttackSnapshot("qa", true, "せっか", atk, quickAttack, FieldState()),
                TimelineStep.FixedEvent("rec", true, "はねやすめ", FixedEventType.RECOVER_HALF),
                TimelineStep.AttackSnapshot("dc", true, "ドラクロ", atk, dragonClaw, FieldState())
            )
        )
        // With heal back to full HP, Multiscale reactivates so remaining HP is much higher
        assertTrue(withHeal.remainingHpMin > withoutHeal.remainingHpMax)
    }

    @Test
    fun multiHitBreaksFocusSash_whileSingleHitLeaves1Hp() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32), itemId = BattleIds.CHOICE_BAND)
        val sashDnite = BattleSide(
            dragonite, Nature.SERIOUS, StatSpread.ZERO,
            abilityId = "inner_focus", itemId = BattleIds.FOCUS_SASH
        )

        // Single huge hit (Ice Beam from Specs Heatran -> 4x) leaves 1 HP via Focus Sash
        val specsHeatran = BattleSide(heatran, Nature.MODEST, StatSpread(spa = 32), itemId = BattleIds.CHOICE_SPECS)
        val singleSim = TimelineSimulator.simulate(
            defender = sashDnite,
            steps = listOf(TimelineStep.AttackSnapshot("ib", true, "れいビ", specsHeatran, iceBeam, FieldState()))
        )
        assertEquals(0.0, singleSim.finalKoProbability, 1e-12)
        assertEquals(1, singleSim.remainingHpMin)
        assertEquals(1, singleSim.remainingHpMax)
        assertEquals(1.0, singleSim.sashTriggerProbability, 1e-12)

        // Multi-hit Icicle Spear (2-5 hits, 4x effective) breaks Focus Sash on hit 1 and KOs on hit 2!
        val multiSim = TimelineSimulator.simulate(
            defender = sashDnite,
            steps = listOf(TimelineStep.AttackSnapshot("is", true, "つららばり", atk, icicleSpear, FieldState()))
        )
        assertEquals(1.0, multiSim.finalKoProbability, 1e-12)
        assertEquals(KoVerdict.GUARANTEED_KO, multiSim.finalKoVerdict)
    }

    @Test
    fun sitrusBerryTriggersMidSequence_andStepOrderMatters() {
        // Defender with Sitrus Berry: HP = 200 (Base 93 + SP 32 + 75 = 200)
        val bulkSpecies = PokemonSpecies(
            id = "bulk", dexNumber = 999, baseSpeciesId = "bulk",
            nameJa = "耐久テスト", nameEn = "Bulk",
            types = listOf(PokemonType.NORMAL),
            baseStats = BaseStats(93, 80, 100, 80, 100, 80),
            weightKg = 50.0, abilityIds = emptyList()
        )
        val defender = BattleSide(bulkSpecies, Nature.SERIOUS, StatSpread(hp = 32), itemId = BattleIds.SITRUS_BERRY) // maxHp=200, Sitrus <=100 heals +50

        // Custom fixed damage 90 (does NOT trigger Sitrus: 200->110) + fixed damage 110 (KOs from 110 -> 0, Sitrus NEVER triggers!)
        // vs Custom fixed damage 110 (triggers Sitrus: 200->90->140) + fixed damage 90 (140->50, SURVIVES!)
        val d90 = TimelineStep.FixedEvent("d90", true, "90ダメ", FixedEventType.CUSTOM_FLAT, customValue = 90)
        val d110 = TimelineStep.FixedEvent("d110", true, "110ダメ", FixedEventType.CUSTOM_FLAT, customValue = 110)

        val order90Then110 = TimelineSimulator.simulate(defender, listOf(d90, d110))
        val order110Then90 = TimelineSimulator.simulate(defender, listOf(d110, d90))

        // Order matters! 90 then 110 = guaranteed KO (0% Sitrus), 110 then 90 = guaranteed survive at 50 HP (100% Sitrus)!
        assertEquals(1.0, order90Then110.finalKoProbability, 1e-12)
        assertEquals(0.0, order90Then110.sitrusTriggerProbability, 1e-12)

        assertEquals(0.0, order110Then90.finalKoProbability, 1e-12)
        assertEquals(1.0, order110Then90.sitrusTriggerProbability, 1e-12)
        assertEquals(50, order110Then90.remainingHpMin)
        assertEquals(50, order110Then90.remainingHpMax)
    }

    @Test
    fun disguiseAbsorbsFirstHitWith1EighthDamage_andMoldBreakerBypasses() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(mimikyu, Nature.SERIOUS, StatSpread(hp = 32)) // HP = 55+32+75 = 162, 1/8 = 20
        val heavyHit = MoveData(
            id = "iron_head", nameJa = "アイアンヘッド", nameEn = "Iron Head",
            type = PokemonType.STEEL, category = MoveCategory.PHYSICAL, basePower = 80,
            flags = MoveFlags(isContact = true)
        )

        val sim = TimelineSimulator.simulate(
            defender = def,
            steps = listOf(TimelineStep.AttackSnapshot("h1", true, "アイヘ", atk, heavyHit, FieldState()))
        )
        assertEquals(0.0, sim.finalKoProbability, 1e-12)
        assertEquals(162 - 20, sim.remainingHpMin)
        assertEquals(1.0, sim.stepOutcomes[0].disguiseBrokenProbability, 1e-12)

        // Mold Breaker bypasses Disguise completely!
        val mbSim = TimelineSimulator.simulate(
            defender = def,
            steps = listOf(
                TimelineStep.AttackSnapshot("h1", true, "アイヘ", atk.copy(abilityId = BattleIds.MOLD_BREAKER), heavyHit, FieldState())
            )
        )
        assertTrue(mbSim.remainingHpMax < 162 - 20)
        assertEquals(0.0, mbSim.stepOutcomes[0].disguiseBrokenProbability, 1e-12)
    }

    @Test
    fun championsSaltCureAndFixedEvents_useExactFractions() {
        val p2 = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32)) // HP = 192
        val tran = BattleSide(heatran, Nature.SERIOUS, StatSpread(hp = 32)) // HP = 198, Fire/Steel
        val dnite = BattleSide(dragonite, Nature.SERIOUS, StatSpread(hp = 32)) // HP = 198, Dragon/Flying

        // Champions Salt Cure: 1/16 normal (192/16 = 12), 1/8 Water/Steel (198/8 = 24)
        val saltEvent = TimelineStep.FixedEvent("sc", true, eventType = FixedEventType.SALT_CURE)
        assertEquals(12, TimelineSimulator.fixedEventAmount(saltEvent, p2, 192))
        assertEquals(24, TimelineSimulator.fixedEventAmount(saltEvent, tran, 198))

        // Stealth Rock: 1x on Normal (192/8 = 24), 2x on Flying (198/4 = 49)
        val srEvent = TimelineStep.FixedEvent("sr", true, eventType = FixedEventType.STEALTH_ROCK)
        assertEquals(24, TimelineSimulator.fixedEventAmount(srEvent, p2, 192))
        assertEquals(49, TimelineSimulator.fixedEventAmount(srEvent, dnite, 198))

        // Heavy-Duty Boots negates Stealth Rock
        assertEquals(0, TimelineSimulator.fixedEventAmount(srEvent, dnite.copy(itemId = BattleIds.HEAVY_DUTY_BOOTS), 198))

        // Spikes: grounded takes damage, Flying does not
        val spk3 = TimelineStep.FixedEvent("s3", true, eventType = FixedEventType.SPIKES_3)
        assertEquals(48, TimelineSimulator.fixedEventAmount(spk3, p2, 192)) // 192/4 = 48
        assertEquals(0, TimelineSimulator.fixedEventAmount(spk3, dnite, 198))

        // Sandstorm: Steel is immune, Normal takes 1/16 (12)
        val sand = TimelineStep.FixedEvent("sand", true, eventType = FixedEventType.SANDSTORM)
        assertEquals(12, TimelineSimulator.fixedEventAmount(sand, p2, 192))
        assertEquals(0, TimelineSimulator.fixedEventAmount(sand, tran, 198))

        // Rocky Helmet (1/6 = 32), Life Orb recoil (1/10 = 19), Leftovers (1/16 = 12)
        assertEquals(32, TimelineSimulator.fixedEventAmount(TimelineStep.FixedEvent("rh", true, eventType = FixedEventType.ROCKY_HELMET), p2, 192))
        assertEquals(19, TimelineSimulator.fixedEventAmount(TimelineStep.FixedEvent("lo", true, eventType = FixedEventType.LIFE_ORB_RECOIL), p2, 192))
        assertEquals(12, TimelineSimulator.fixedEventAmount(TimelineStep.FixedEvent("left", true, eventType = FixedEventType.LEFTOVERS), p2, 192))
    }

    @Test
    fun timelineBoundaryModes_andDisabledStepSkipping() {
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32)) // HP = 192
        // 50% of 192 -> HP range [96, 97]
        val d96 = TimelineStep.FixedEvent("d96", true, eventType = FixedEventType.CUSTOM_FLAT, customValue = 96)
        val disabledExtra = TimelineStep.FixedEvent("d10", false, eventType = FixedEventType.CUSTOM_FLAT, customValue = 10)

        val conservative = TimelineSimulator.simulate(def, listOf(d96, disabledExtra), DefenderHpInput(50, HpBoundaryMode.CONSERVATIVE_MAX))
        val optimistic = TimelineSimulator.simulate(def, listOf(d96, disabledExtra), DefenderHpInput(50, HpBoundaryMode.OPTIMISTIC_MIN))
        val uniform = TimelineSimulator.simulate(def, listOf(d96, disabledExtra), DefenderHpInput(50, HpBoundaryMode.UNIFORM_BUCKET))

        assertTrue(conservative.hasHpBoundaryDivergence)
        assertEquals(0.0, conservative.finalKoProbability, 1e-12) // HP 97 - 96 = 1
        assertEquals(1.0, optimistic.finalKoProbability, 1e-12)   // HP 96 - 96 = 0
        assertEquals(0.5, uniform.finalKoProbability, 1e-12)      // 50/50 bucket
        assertEquals(2, conservative.totalStepCount)
        assertEquals(1, conservative.enabledStepCount)
    }

    @Test
    fun timelineAttackUsesTheSameRollsAcrossHpBoundaries() {
        val atk = BattleSide(garchomp)
        val def = BattleSide(porygon2, spread = StatSpread(hp = 32)) // 50% is HP 96–97.
        val damage = TimelineStep.FixedEvent("d46", eventType = FixedEventType.CUSTOM_FLAT, customValue = 46)
        val fixedLevelMove = quickAttack.copy(specialRule = MoveSpecialRule.FIXED_LEVEL)
        val attack = TimelineStep.AttackSnapshot(
            id = "attack",
            labelJa = fixedLevelMove.nameJa,
            attacker = atk,
            move = fixedLevelMove,
            field = FieldState()
        )
        val disabled = attack.copy(id = "disabled", enabled = false, move = dragonClaw)

        val result = TimelineSimulator.simulate(
            defender = def,
            steps = listOf(damage, disabled, attack, disabled.copy(id = "disabled_last")),
            defenderHpInput = DefenderHpInput(50, HpBoundaryMode.UNIFORM_BUCKET)
        )

        assertEquals(listOf(0.0, 0.0, 0.5, 0.5), result.stepOutcomes.map { it.koProbability })
        assertEquals(0.0, result.conservativeKoProbability, 1e-12)
        assertEquals(1.0, result.optimisticKoProbability, 1e-12)
        assertEquals(0.5, result.finalKoProbability, 1e-12)
        assertEquals(0, result.remainingHpMin)
        assertEquals(1, result.remainingHpMax)
    }

    @Test
    fun benchmarkScanner_computesThreeDurabilityLinesAccuratelyAndFast() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread.ZERO)

        val physScan = BenchmarkScanner.scan(atk, def, dragonClaw)
        assertEquals(StatType.DEF, physScan.defenseStatType)
        assertEquals(3, physScan.lines.size)
        assertEquals(DurabilityLinePreset.UNINVESTED, physScan.lines[0].preset)
        assertEquals(DurabilityLinePreset.HP_MAX, physScan.lines[1].preset)
        assertEquals(DurabilityLinePreset.DEFENSE_MAX, physScan.lines[2].preset)
        assertEquals(Nature.BOLD, physScan.lines[2].defenderNature)
        assertEquals(StatSpread(hp = 32, def = 32), physScan.lines[2].defenderSpread)
        assertTrue(physScan.lines[0].maxPercent > physScan.lines[1].maxPercent)
        assertTrue(physScan.lines[1].maxPercent > physScan.lines[2].maxPercent)

        // Special move uses SPD + CALM
        val specScan = BenchmarkScanner.scan(BattleSide(heatran, Nature.MODEST, StatSpread(spa = 32)), def, iceBeam)
        assertEquals(StatType.SPD, specScan.defenseStatType)
        assertEquals(Nature.CALM, specScan.lines[2].defenderNature)
        assertEquals(StatSpread(hp = 32, spd = 32), specScan.lines[2].defenderSpread)

        // Psyshock targets DEF even though it is SPECIAL
        val psyshock = MoveData(
            id = "psyshock", nameJa = "サイコショック", nameEn = "Psyshock",
            type = PokemonType.PSYCHIC, category = MoveCategory.SPECIAL, basePower = 80,
            specialRule = MoveSpecialRule.PSYSHOCK
        )
        assertEquals(StatType.DEF, BenchmarkScanner.defenseStatForMove(psyshock))

        // Performance check: warm up with the measured workload and ensure average scan time stays
        // well within a frame even on slow shared CI runners.
        val doublesField = FieldState(format = BattleFormat.DOUBLES)
        repeat(100) { BenchmarkScanner.scan(atk, def, dragonClaw, doublesField) }
        val startNs = System.nanoTime()
        val iterations = 100
        repeat(iterations) {
            BenchmarkScanner.scan(atk, def, dragonClaw, doublesField)
        }
        val avgMs = (System.nanoTime() - startNs) / 1_000_000.0 / iterations
        assertTrue("Expected BenchmarkScanner.scan < 10.0ms, got ${avgMs}ms", avgMs < 10.0)
    }

    @Test
    fun customTypesAndTypeless_applyCorrectlyInTimelineFixedEventsAndBenchmarkScan() {
        // Dragonite HP = 198 (normally Dragon/Flying: SR 1/4 = 49, Salt Cure 1/16 = 12, Sandstorm 1/16 = 12)
        val baseDnite = BattleSide(dragonite, Nature.SERIOUS, StatSpread(hp = 32))
        val waterDnite = baseDnite.copy(customTypes = listOf(PokemonType.WATER))
        val typelessDnite = baseDnite.copy(customTypes = emptyList())

        val sr = TimelineStep.FixedEvent("sr", true, eventType = FixedEventType.STEALTH_ROCK)
        val salt = TimelineStep.FixedEvent("sc", true, eventType = FixedEventType.SALT_CURE)
        val sand = TimelineStep.FixedEvent("sand", true, eventType = FixedEventType.SANDSTORM)
        val spikes1 = TimelineStep.FixedEvent("sp1", true, eventType = FixedEventType.SPIKES_1)

        // Water customType: SR neutral 1/8 (24), Salt Cure Water 1/8 (24), Spikes grounded 1/8 (24)
        assertEquals(24, TimelineSimulator.fixedEventAmount(sr, waterDnite, 198))
        assertEquals(24, TimelineSimulator.fixedEventAmount(salt, waterDnite, 198))
        assertEquals(24, TimelineSimulator.fixedEventAmount(spikes1, waterDnite, 198))

        // Typeless (emptyList): SR neutral 1/8 (24), Salt Cure normal 1/16 (12), Sandstorm 1/16 (12), grounded Spikes 1/8 (24)
        assertEquals(24, TimelineSimulator.fixedEventAmount(sr, typelessDnite, 198))
        assertEquals(12, TimelineSimulator.fixedEventAmount(salt, typelessDnite, 198))
        assertEquals(12, TimelineSimulator.fixedEventAmount(sand, typelessDnite, 198))
        assertEquals(24, TimelineSimulator.fixedEventAmount(spikes1, typelessDnite, 198))

        // BenchmarkScanner preserves customTypes (typeless Dragonite takes 1x instead of 4x from Ice Beam!)
        val atk = BattleSide(heatran, Nature.MODEST, StatSpread(spa = 32))
        val normalScan = BenchmarkScanner.scan(atk, baseDnite, iceBeam)
        val typelessScan = BenchmarkScanner.scan(atk, typelessDnite, iceBeam)
        assertTrue(typelessScan.lines[0].maxDamage < normalScan.lines[0].minDamage)
    }

    @Test
    fun fractionFixedDamageEvents_computeFloorFractionWithMinimumOne() {
        val defender = BattleSide(dragonite, Nature.SERIOUS, StatSpread(hp = 32)) // HP 198
        assertEquals(12, TimelineSimulator.fixedEventAmount(TimelineStep.FixedEvent("f16", true, eventType = FixedEventType.FRACTION_1_16), defender, 198))
        assertEquals(24, TimelineSimulator.fixedEventAmount(TimelineStep.FixedEvent("f8", true, eventType = FixedEventType.FRACTION_1_8), defender, 198))
        assertEquals(33, TimelineSimulator.fixedEventAmount(TimelineStep.FixedEvent("f6", true, eventType = FixedEventType.FRACTION_1_6), defender, 198))
        assertEquals(49, TimelineSimulator.fixedEventAmount(TimelineStep.FixedEvent("f4", true, eventType = FixedEventType.FRACTION_1_4), defender, 198))
        assertEquals(1, TimelineSimulator.fixedEventAmount(TimelineStep.FixedEvent("f16_min", true, eventType = FixedEventType.FRACTION_1_16), defender, 1))
    }

    @Test
    fun manualSitrusOverridesAutoSitrus_andDisablingOrRemovingRestoresAuto() {
        val bulkSpecies = PokemonSpecies(
            id = "bulk", dexNumber = 999, baseSpeciesId = "bulk",
            nameJa = "耐久テスト", nameEn = "Bulk",
            types = listOf(PokemonType.NORMAL),
            baseStats = BaseStats(93, 80, 100, 80, 100, 80),
            weightKg = 50.0, abilityIds = emptyList()
        )
        // maxHp = 200, Sitrus heals +50 (1/4)
        val sitrusDef = BattleSide(bulkSpecies, Nature.SERIOUS, StatSpread(hp = 32), itemId = BattleIds.SITRUS_BERRY)
        val noItemDef = BattleSide(bulkSpecies, Nature.SERIOUS, StatSpread(hp = 32), itemId = null)

        val d110 = TimelineStep.FixedEvent("d110", true, eventType = FixedEventType.CUSTOM_FLAT, customValue = 110)
        val d50 = TimelineStep.FixedEvent("d50", true, eventType = FixedEventType.CUSTOM_FLAT, customValue = 50)
        val d90 = TimelineStep.FixedEvent("d90", true, eventType = FixedEventType.CUSTOM_FLAT, customValue = 90)
        val manualSitrus = TimelineStep.FixedEvent("sitrus", true, eventType = FixedEventType.SITRUS_BERRY)

        // Manual Sitrus stops auto Sitrus at d110 (200 -> 90, NOT 140), then d90 KOs (0), manual Sitrus does NOT revive from 0!
        val koBeforeManual = TimelineSimulator.simulate(sitrusDef, listOf(d110, d90, manualSitrus))
        assertEquals(1.0, koBeforeManual.finalKoProbability, 1e-12)
        assertEquals(0, koBeforeManual.remainingHpMax)

        // Disabling manual Sitrus restores auto Sitrus at d110 (200 -> 90 -> 140 -> 50)
        val disabledManual = TimelineSimulator.simulate(sitrusDef, listOf(d110, d90, manualSitrus.copy(enabled = false)))
        assertEquals(0.0, disabledManual.finalKoProbability, 1e-12)
        assertEquals(50, disabledManual.remainingHpMin)
        assertEquals(1.0, disabledManual.sitrusTriggerProbability, 1e-12)

        // Manual Sitrus heals even above 50% HP, capped at maxHp, and even when defender holds no item
        val healAboveHalf = TimelineSimulator.simulate(noItemDef, listOf(d50, manualSitrus))
        assertEquals(200, healAboveHalf.remainingHpMin)
        assertEquals(200, healAboveHalf.remainingHpMax)
    }

    @Test
    fun queueStartsWithAnUnconsumedBerryAndKeepsManualRecoveryIndependent() {
        val defender = BattleSide(porygon2, itemId = BattleIds.SITRUS_BERRY)
        val start = TimelineStart(defender, FieldState(), maxHp = 100, hpInput = DefenderHpInput(50))
        val damage = TimelineStep.FixedEvent("damage", eventType = FixedEventType.CUSTOM_FLAT, customValue = 10)
        val manual = TimelineStep.FixedEvent("manual", eventType = FixedEventType.SITRUS_BERRY)

        val result = TimelineSimulator.simulateQueue(start, listOf(damage, manual, damage.copy(id = "second", customValue = 45)))
        assertEquals(listOf(65, 90, 45), result.stepOutcomes.map { it.remainingHpMin })
        assertEquals(listOf(1.0, 0.0, 0.0), result.stepOutcomes.map { it.recoveryBerryTriggerProbability })

        val manualFirst = TimelineSimulator.simulateQueue(start, listOf(manual, damage.copy(customValue = 30)))
        assertEquals(listOf(75, 70), manualFirst.stepOutcomes.map { it.remainingHpMin })
        assertEquals(BattleIds.SITRUS_BERRY, manualFirst.stepOutcomes.last().recoveryBerryItemId)
        assertEquals(1.0, manualFirst.stepOutcomes.last().recoveryBerryTriggerProbability, 1e-12)
    }

    @Test
    fun queueUsesStoredDefenderForEachAttackAndBranchesOnRemainingHp() {
        val attacker = BattleSide(garchomp)
        val defender = BattleSide(porygon2)
        val loweredDefender = defender.copy(stages = StatStages(spd = -1))
        val field = FieldState()
        val scaling = iceBeam.copy(specialRule = MoveSpecialRule.HP_SCALING_TARGET)
        val hp = 170
        val maxHp = 240
        val start = TimelineStart(defender, field, maxHp, DefenderHpInput(), exactHp = hp)
        val first = TimelineStep.AttackSnapshot("first", labelJa = quickAttack.nameJa,
            attacker = attacker, move = quickAttack, field = field, defender = defender)
        val second = first.copy(id = "second", move = scaling, defender = loweredDefender)
        val firstRolls = DamageCalculator.computeRolls(attacker, defender, quickAttack, field, hp).rollsBelowFullHp
        val expected = firstRolls.flatMap { damage ->
            val remaining = hp - damage
            DamageCalculator.computeRolls(
                attacker, loweredDefender, scaling, field, remaining,
                referenceDefenderMaxHp = maxHp
            ).rollsBelowFullHp.map { maxOf(0, remaining - it) }
        }

        val result = TimelineSimulator.simulateQueue(start, listOf(first, second))
        assertEquals(maxHp, result.defenderMaxHp)
        assertEquals(hp, result.startHpRange.maxHp)
        assertEquals(expected.min(), result.remainingHpMin)
        assertEquals(expected.max(), result.remainingHpMax)
        assertEquals(expected.count { it == 0 } / 256.0, result.finalKoProbability, 1e-12)
    }

    @Test
    fun queueHpScalingMatchesEquivalentFixedPowerWithSurvivalEffects() {
        val field = FieldState()
        val attacker = BattleSide(garchomp, spread = StatSpread(spa = 32))
        val parentalBondAttacker = attacker.copy(abilityId = BattleIds.PARENTAL_BOND)
        val scaling = iceBeam.copy(basePower = 120, specialRule = MoveSpecialRule.HP_SCALING_TARGET)
        val maxHp = 160
        val cases = listOf(
            BattleSide(mimikyu, itemId = BattleIds.SITRUS_BERRY) to 72,
            BattleSide(dragonite, itemId = "yache_berry") to maxHp,
            BattleSide(dragonite, abilityId = null, itemId = BattleIds.FOCUS_SASH) to maxHp
        )

        for ((defender, hp) in cases) {
            val start = TimelineStart(defender, field, maxHp, DefenderHpInput(), exactHp = hp)
            val fixedPower = scaling.copy(
                basePower = scaling.basePower * hp / maxHp,
                specialRule = MoveSpecialRule.NONE
            )
            for (side in listOf(attacker, parentalBondAttacker)) {
                val attack = TimelineStep.AttackSnapshot("attack", labelJa = scaling.nameJa,
                    attacker = side, move = scaling, field = field)
                val expected = TimelineSimulator.simulateQueue(start, listOf(attack.copy(move = fixedPower)))
                val actual = TimelineSimulator.simulateQueue(start, listOf(attack))
                assertEquals(expected, actual)
            }
        }
    }

    @Test
    fun queueReportsOranOnlyOnTheRowWhereItTriggers() {
        val defender = BattleSide(porygon2, itemId = BattleIds.ORAN_BERRY)
        val start = TimelineStart(defender, FieldState(), 100, DefenderHpInput(50))
        val hit = TimelineStep.FixedEvent("damage", eventType = FixedEventType.CUSTOM_FLAT, customValue = 5)
        val result = TimelineSimulator.simulateQueue(start, listOf(hit, hit.copy(id = "second", customValue = 10)))

        assertEquals(listOf(55, 45), result.stepOutcomes.map { it.remainingHpMin })
        assertEquals(BattleIds.ORAN_BERRY, result.stepOutcomes.first().recoveryBerryItemId)
        assertEquals(listOf(1.0, 0.0), result.stepOutcomes.map { it.recoveryBerryTriggerProbability })
        assertEquals(0.0, result.sitrusTriggerProbability, 1e-12)
    }

    @Test
    fun oranBerryAutoTriggersAtHalfHpOrBelow_onceWithPlusTenAndDoesNotReportSitrusProb() {
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32), itemId = BattleIds.ORAN_BERRY) // maxHp = 192, <=96 triggers +10
        val d100 = TimelineStep.FixedEvent("d100", true, eventType = FixedEventType.CUSTOM_FLAT, customValue = 100)
        val d10 = TimelineStep.FixedEvent("d10", true, eventType = FixedEventType.CUSTOM_FLAT, customValue = 10)

        // 192 - 100 = 92 (<=96) -> +10 = 102; then -10 = 92 (<=96) does NOT trigger a second time
        val sim = TimelineSimulator.simulate(def, listOf(d100, d10))
        assertEquals(92, sim.remainingHpMin)
        assertEquals(92, sim.remainingHpMax)
        assertEquals(0.0, sim.sitrusTriggerProbability, 1e-12)

        // Fatal blow (200 dmg) does NOT revive with Oran Berry
        val d200 = TimelineStep.FixedEvent("d200", true, eventType = FixedEventType.CUSTOM_FLAT, customValue = 200)
        val fatalSim = TimelineSimulator.simulate(def, listOf(d200))
        assertEquals(1.0, fatalSim.finalKoProbability, 1e-12)
        assertEquals(0, fatalSim.remainingHpMax)
    }

    @Test
    fun defenderItemSnapshotPerStep_doesNotLeakPreviousBerryOrBalloon() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32), itemId = null) // current defender has NO item
        val iceBeam = MoveData(
            id = "ice_beam", nameJa = "れいとうビーム", nameEn = "Ice Beam",
            type = PokemonType.ICE, category = MoveCategory.SPECIAL, basePower = 90
        )
        val garchompDef = BattleSide(garchomp, Nature.SERIOUS, StatSpread(hp = 32), itemId = null)

        // Step 1 snapshot holds generic resist berry (halves 4x Ice Beam), Step 2 snapshot holds no item (full 4x Ice Beam)
        val step1WithBerry = TimelineStep.AttackSnapshot(
            id = "a1", enabled = true, labelJa = "れいビ(半減)", attacker = BattleSide(porygon2, Nature.MODEST, StatSpread(spa = 32)),
            move = iceBeam, field = FieldState(),
            defenderItemId = BattleIds.GENERIC_TYPE_RESIST_BERRY, defenderItemActive = true, useDefenderItemSnapshot = true
        )
        val step2NoBerry = TimelineStep.AttackSnapshot(
            id = "a2", enabled = true, labelJa = "れいビ(なし)", attacker = BattleSide(porygon2, Nature.MODEST, StatSpread(spa = 32)),
            move = iceBeam, field = FieldState(),
            defenderItemId = null, defenderItemActive = false, useDefenderItemSnapshot = true
        )

        val sim = TimelineSimulator.simulate(garchompDef, listOf(step1WithBerry, step2NoBerry))
        val afterStep1Min = sim.stepOutcomes[0].remainingHpMin
        val afterStep2Max = sim.stepOutcomes[1].remainingHpMax
        // Step 1 halved (~140 dmg -> ~75 HP left), Step 2 unhalved (~280+ dmg -> 0 HP!)
        assertTrue(afterStep1Min > 0)
        assertEquals(0, afterStep2Max)

        // Air Balloon snapshot on Ground-weak Heatran: Step 1 immune, Step 2 (no item) hits 4x
        val eq = MoveData(id = "earthquake", nameJa = "じしん", nameEn = "Earthquake", type = PokemonType.GROUND, category = MoveCategory.PHYSICAL, basePower = 100)
        val tranDef = BattleSide(heatran, Nature.SERIOUS, StatSpread(hp = 32), itemId = null)
        val s1Balloon = TimelineStep.AttackSnapshot(
            id = "eq1", enabled = true, labelJa = "じしん(風船)", attacker = atk, move = eq, field = FieldState(),
            defenderItemId = BattleIds.AIR_BALLOON, defenderItemActive = true, useDefenderItemSnapshot = true
        )
        val s2Popped = TimelineStep.AttackSnapshot(
            id = "eq2", enabled = true, labelJa = "じしん(割れ)", attacker = atk, move = eq, field = FieldState(),
            defenderItemId = null, defenderItemActive = false, useDefenderItemSnapshot = true
        )
        val balloonSim = TimelineSimulator.simulate(tranDef, listOf(s1Balloon, s2Popped))
        assertEquals(198, balloonSim.stepOutcomes[0].remainingHpMin)
        assertEquals(1.0, balloonSim.finalKoProbability, 1e-12)
        assertEquals(192, StatCalculator_helper_unused_check(def))
    }

    private fun StatCalculator_helper_unused_check(def: BattleSide): Int =
        com.pokechamp.calc.domain.engine.StatCalculator.calculateAll(def).hp

    @Test
    fun resistBerryWithinSingleMove_halvesOnlyFirstRealHitAndRespectsDisguise() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val ghostFairyBerry = PokemonSpecies(
            id = "mimikyu_test", dexNumber = 778, baseSpeciesId = "mimikyu_test",
            nameJa = "ミミッキュ", nameEn = "Mimikyu",
            types = listOf(PokemonType.GHOST, PokemonType.FAIRY),
            baseStats = BaseStats(90, 90, 80, 50, 105, 96),
            weightKg = 0.7, abilityIds = listOf(BattleIds.DISGUISE)
        )
        val multiSteel = MoveData(
            id = "double_iron_bash", nameJa = "ダブルパンツァー", nameEn = "Double Iron Bash",
            type = PokemonType.STEEL, category = MoveCategory.PHYSICAL, basePower = 60,
            hitRule = MoveHitRule.FIXED_MULTI, fixedHitCount = 2
        )
        val defNoDisguise = BattleSide(
            ghostFairyBerry, Nature.SERIOUS, StatSpread(hp = 32),
            abilityId = BattleIds.DISGUISE, abilityActive = false,
            itemId = "babiri_berry", itemActive = true
        )
        val defWithDisguise = defNoDisguise.copy(abilityActive = true)

        // Without Disguise: Hit 1 is halved by Babiri Berry, Hit 2 is full damage
        val expectedMulti = DamageCalculator.calculate(atk, defNoDisguise, multiSteel)
        val simNoDisguise = TimelineSimulator.simulate(
            defNoDisguise,
            listOf(TimelineStep.AttackSnapshot("dib", true, "ダブパン", atk, multiSteel, FieldState()))
        )
        assertEquals(expectedMulti.defenderMaxHp - expectedMulti.minDamage, simNoDisguise.remainingHpMax)
        assertEquals(expectedMulti.defenderMaxHp - expectedMulti.maxDamage, simNoDisguise.remainingHpMin)

        // With Disguise: Hit 1 breaks Disguise (1/8 HP) WITHOUT consuming Babiri Berry; Hit 2 consumes Babiri Berry (halved)
        val singleSteel60 = multiSteel.copy(hitRule = MoveHitRule.SINGLE, fixedHitCount = null)
        val singleHalvedRolls = DamageCalculator.calculate(atk, defNoDisguise, singleSteel60).rolls
        val disguiseSim = TimelineSimulator.simulate(
            defWithDisguise,
            listOf(TimelineStep.AttackSnapshot("dib_d", true, "ダブパン", atk, multiSteel, FieldState()))
        )
        val disguiseDmg = expectedMulti.defenderMaxHp / 8
        assertEquals(expectedMulti.defenderMaxHp - disguiseDmg - singleHalvedRolls.first(), disguiseSim.remainingHpMax)
        assertEquals(expectedMulti.defenderMaxHp - disguiseDmg - singleHalvedRolls.last(), disguiseSim.remainingHpMin)
    }
}
