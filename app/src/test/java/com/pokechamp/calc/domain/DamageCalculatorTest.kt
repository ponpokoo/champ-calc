package com.pokechamp.calc.domain

import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.BenchmarkScanner
import com.pokechamp.calc.domain.engine.DamageCalculator
import com.pokechamp.calc.domain.engine.Math4096
import com.pokechamp.calc.domain.engine.TimelineSimulator
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleFormat
import com.pokechamp.calc.domain.model.BattlePowerConditions
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.DefenderHpInput
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.MoveFlags
import com.pokechamp.calc.domain.model.MoveHitRule
import com.pokechamp.calc.domain.model.MoveSpecialRule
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
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DamageCalculatorTest {

    @Test
    fun traceIsOptionalAndCriticalPrimaryProvidesNonCritComparison() {
        val attacker = BattleSide(garchomp)
        val defender = BattleSide(porygon2)
        val field = FieldState(isCriticalHit = true)
        val hp = DefenderHpInput(61)
        val (detailed, comparison) = DamageCalculator.calculateWithCrit(attacker, defender, earthquake, field, hp)
        val immediate = DamageCalculator.calculate(attacker, defender, earthquake, field, hp, collectTrace = false)

        assertTrue(detailed.traceLines.isNotEmpty())
        assertTrue(detailed.isCritApplied)
        assertFalse(comparison.isCritApplied)
        assertTrue(detailed.minDamage > comparison.minDamage)
        assertEquals(detailed.copy(traceLines = emptyList()), immediate)
    }

    @Test
    fun alwaysCritMove_returnsCritPrimaryAndNonCritComparison() {
        val flowerTrick = MoveData(
            id = "flower_trick",
            nameJa = "トリックフラワー",
            nameEn = "Flower Trick",
            type = PokemonType.GRASS,
            category = MoveCategory.PHYSICAL,
            basePower = 70,
            specialRule = MoveSpecialRule.ALWAYS_CRIT
        )
        val attacker = BattleSide(garchomp)
        val defender = BattleSide(porygon2)
        val (primary, comparison) = DamageCalculator.calculateWithCrit(attacker, defender, flowerTrick)

        assertTrue(primary.isCritApplied)
        assertFalse(comparison.isCritApplied)
        assertEquals(MoveSpecialRule.ALWAYS_CRIT, comparison.move.specialRule)
        assertTrue(primary.minDamage > comparison.maxDamage)

        val armoredDefender = defender.copy(abilityId = BattleIds.BATTLE_ARMOR)
        val (armPrimary, armComparison) = DamageCalculator.calculateWithCrit(attacker, armoredDefender, flowerTrick)
        assertFalse(armPrimary.isCritApplied)
        assertTrue(armPrimary === armComparison)
    }

    private val garchomp = PokemonSpecies(
        id = "garchomp", dexNumber = 445, baseSpeciesId = "garchomp",
        nameJa = "ガブリアス", nameEn = "Garchomp",
        types = listOf(PokemonType.DRAGON, PokemonType.GROUND),
        baseStats = BaseStats(108, 130, 95, 80, 85, 102),
        weightKg = 95.0, abilityIds = listOf("rough_skin")
    )

    private val megaLucarioZ = PokemonSpecies(
        id = "lucario_mega_z", dexNumber = 448, baseSpeciesId = "lucario",
        nameJa = "メガルカリオZ", nameEn = "Mega Lucario Z",
        types = listOf(PokemonType.FIGHTING, PokemonType.STEEL),
        baseStats = BaseStats(70, 100, 70, 164, 70, 151),
        weightKg = 57.5, abilityIds = listOf(BattleIds.AURA_GUARD)
    )

    private val megaExcadrill = PokemonSpecies(
        id = "excadrill_mega", dexNumber = 530, baseSpeciesId = "excadrill",
        nameJa = "メガドリュウズ", nameEn = "Mega Excadrill",
        types = listOf(PokemonType.GROUND, PokemonType.STEEL),
        baseStats = BaseStats(110, 165, 100, 65, 65, 103),
        weightKg = 40.4, abilityIds = listOf(BattleIds.PIERCING_DRILL)
    )

    private val megaHeatran = PokemonSpecies(
        id = "heatran_mega", dexNumber = 485, baseSpeciesId = "heatran",
        nameJa = "メガヒードラン", nameEn = "Mega Heatran",
        types = listOf(PokemonType.FIRE, PokemonType.STEEL),
        baseStats = BaseStats(91, 120, 106, 175, 141, 67),
        weightKg = 570.0, abilityIds = listOf("water_compaction")
    )

    private val porygon2 = PokemonSpecies(
        id = "porygon2", dexNumber = 233, baseSpeciesId = "porygon2",
        nameJa = "ポリゴン2", nameEn = "Porygon2",
        types = listOf(PokemonType.NORMAL),
        baseStats = BaseStats(85, 80, 90, 105, 95, 60),
        weightKg = 32.5, abilityIds = listOf("trace"),
        canUseEviolite = true
    )

    private val dragonite = PokemonSpecies(
        id = "dragonite", dexNumber = 149, baseSpeciesId = "dragonite",
        nameJa = "カイリュー", nameEn = "Dragonite",
        types = listOf(PokemonType.DRAGON, PokemonType.FLYING),
        baseStats = BaseStats(91, 134, 95, 100, 100, 80),
        weightKg = 210.0, abilityIds = listOf(BattleIds.MULTISCALE)
    )

    private val earthquake = MoveData(
        id = "earthquake", nameJa = "じしん", nameEn = "Earthquake",
        type = PokemonType.GROUND, category = MoveCategory.PHYSICAL, basePower = 100,
        target = MoveTarget.ALL_ADJACENT, specialRule = MoveSpecialRule.GROUND_HALF_IN_GF
    )

    private val closeCombat = MoveData(
        id = "close_combat", nameJa = "インファイト", nameEn = "Close Combat",
        type = PokemonType.FIGHTING, category = MoveCategory.PHYSICAL, basePower = 120,
        flags = MoveFlags(isContact = true)
    )

    private val ironHead = MoveData(
        id = "iron_head", nameJa = "アイアンヘッド", nameEn = "Iron Head",
        type = PokemonType.STEEL, category = MoveCategory.PHYSICAL, basePower = 80,
        flags = MoveFlags(isContact = true, hasSecondaryEffect = true)
    )

    @Test
    fun math4096_distinguishesChainModHalfUpFromPokeRoundHalfDown() {
        // Remainder == 2048 (exact 0.5):
        // pokeRound(1, 2048): (1 * 2048 + 2047) >> 12 = 4095 >> 12 = 0 (rounds DOWN!)
        assertEquals(0, Math4096.pokeRound(1, 2048))
        // pokeRound(1, 2049): (1 * 2049 + 2047) >> 12 = 4096 >> 12 = 1 (rounds UP!)
        assertEquals(1, Math4096.pokeRound(1, 2049))
        // pokeRound(5, 6144): 5 * 1.5 = 7.5 -> exact 0.5 rounds DOWN to 7!
        assertEquals(7, Math4096.pokeRound(5, 6144))

        // chainMod(1, 2048): (1 * 2048 + 2048) >> 12 = 4096 >> 12 = 1 (rounds UP!)
        assertEquals(1, Math4096.chainMod(1, 2048))
        // chainMod(5324, 2048) = (5324 * 2048 + 2048) >> 12 = 2662
        assertEquals(2662, Math4096.chainMod(5324, 2048))
    }

    @Test
    fun handVerifiedExact16Rolls_garchompEarthquakeVsPorygon2() {
        // Attacker: Garchomp A32 Adamant -> raw = 130+32+20 = 182 -> 182*11/10 = 200
        // Defender: Porygon2 H32 B32 Bold -> HP = 85+32+75 = 192, B = (90+32+20)*11/10 = 156
        // Move: Earthquake (BP 100, Ground, STAB 1.5x = 6144, 1x vs Normal)
        // Step 4: baseDamage = (((22 * 100 * 200) / 156) / 50) + 2
        //   22*100*200 = 440000; 440000 / 156 = 2820; 2820 / 50 = 56; 56 + 2 = 58
        // Step 9-10 for r = 85: (58 * 85) / 100 = 49; pokeRound(49, 6144) = (49*6144+2047)>>12 = 73 (49*1.5=73.5 -> 73!)
        // Step 9-10 for r = 100: (58 * 100) / 100 = 58; pokeRound(58, 6144) = 87
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(porygon2, Nature.BOLD, StatSpread(hp = 32, def = 32))
        val result = DamageCalculator.calculate(atk, def, earthquake)

        assertEquals(192, result.defenderMaxHp)
        assertEquals(73, result.rolls[0])
        assertEquals(87, result.rolls[15])
        assertEquals(73, result.minDamage)
        assertEquals(87, result.maxDamage)
        assertEquals(3, result.hitsToKoMin)
        assertEquals(3, result.hitsToKoMax)
    }

    @Test
    fun doublesModifiers_spreadScreensHelpingHandFriendGuardRuin() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32))

        val singlesRes = DamageCalculator.calculate(atk, def, earthquake, FieldState(format = BattleFormat.SINGLES))
        val doublesSpreadRes = DamageCalculator.calculate(atk, def, earthquake, FieldState(format = BattleFormat.DOUBLES))
        val doublesSingleOverrideRes = DamageCalculator.calculate(
            atk, def, earthquake,
            FieldState(format = BattleFormat.DOUBLES, isSingleTargetOverride = true)
        )

        // Spread reduces damage to ~0.75x; single-target override restores full 1.0x
        assertTrue(doublesSpreadRes.isSpreadApplied)
        assertTrue(doublesSpreadRes.maxDamage < singlesRes.maxDamage)
        assertFalse(doublesSingleOverrideRes.isSpreadApplied)
        assertEquals(singlesRes.maxDamage, doublesSingleOverrideRes.maxDamage)

        // Reflect: Singles (2048 = 0.5x) reduces MORE than Doubles (2732 = 2/3x)
        val singlesReflect = DamageCalculator.calculate(
            atk, def, ironHead,
            FieldState(format = BattleFormat.SINGLES, defenderSide = SideConditions(reflect = true))
        )
        val doublesReflect = DamageCalculator.calculate(
            atk, def, ironHead,
            FieldState(format = BattleFormat.DOUBLES, defenderSide = SideConditions(reflect = true))
        )
        assertTrue(singlesReflect.maxDamage < doublesReflect.maxDamage)

        // Helping Hand (1.5x) boosts; Friend Guard (0.75x) reduces; Tablets of Ruin (0.75x A) reduces
        val hh = DamageCalculator.calculate(
            atk, def, ironHead,
            FieldState(format = BattleFormat.DOUBLES, attackerSide = SideConditions(helpingHand = true))
        )
        val fg = DamageCalculator.calculate(
            atk, def, ironHead,
            FieldState(format = BattleFormat.DOUBLES, defenderSide = SideConditions(friendGuard = true))
        )
        val ruin = DamageCalculator.calculate(
            atk, def, ironHead,
            FieldState(format = BattleFormat.DOUBLES, ruinAbilities = RuinAbilitiesState(tabletsOfRuin = true))
        )
        val baseline = DamageCalculator.calculate(atk, def, ironHead, FieldState(format = BattleFormat.DOUBLES))
        assertTrue(hh.maxDamage > baseline.maxDamage)
        assertTrue(fg.maxDamage < baseline.maxDamage)
        assertTrue(ruin.maxDamage < baseline.maxDamage)
    }

    @Test
    fun championsNewAbilities_auraGuardAndPiercingDrill() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val lucarioZ = BattleSide(megaLucarioZ, Nature.SERIOUS, StatSpread(hp = 32))
        val lucarioNoAbility = lucarioZ.copy(abilityActive = false)

        // はどうのぼうご (Aura Guard) halves contact move (Close Combat), does NOT halve non-contact (Earthquake)
        val ccWithAuraGuard = DamageCalculator.calculate(atk, lucarioZ, closeCombat)
        val ccWithoutAuraGuard = DamageCalculator.calculate(atk, lucarioNoAbility, closeCombat)
        assertTrue(ccWithAuraGuard.maxDamage <= (ccWithoutAuraGuard.maxDamage / 2) + 1)

        val eqWithAuraGuard = DamageCalculator.calculate(atk, lucarioZ, earthquake)
        val eqWithoutAuraGuard = DamageCalculator.calculate(atk, lucarioNoAbility, earthquake)
        assertEquals(eqWithoutAuraGuard.maxDamage, eqWithAuraGuard.maxDamage)

        // Mold Breaker bypasses Aura Guard
        val mbCc = DamageCalculator.calculate(atk.copy(abilityId = BattleIds.MOLD_BREAKER), lucarioZ, closeCombat)
        assertEquals(ccWithoutAuraGuard.maxDamage, mbCc.maxDamage)

        // かんつうドリル (Piercing Drill) deals 0.25x contact damage through Protect; normal attacker deals 0
        val excadrill = BattleSide(megaExcadrill, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32))
        val protectField = FieldState(isProtectActive = true)

        val normalBlocked = DamageCalculator.calculate(atk, def, ironHead, protectField)
        assertEquals(0, normalBlocked.maxDamage)

        val drillFull = DamageCalculator.calculate(excadrill, def, ironHead, FieldState(isProtectActive = false))
        val drillProtect = DamageCalculator.calculate(excadrill, def, ironHead, protectField)
        assertTrue(drillProtect.maxDamage > 0)
        assertTrue(drillProtect.maxDamage <= (drillFull.maxDamage / 4) + 1)
    }

    @Test
    fun moveStatSourcesUseMatchingValuesAndStagesForAllSixteenRolls() {
        val species = porygon2.copy(baseStats = BaseStats(100, 100, 100, 100, 100, 100))
        val attacker = BattleSide(
            species, spread = StatSpread(atk = 1, def = 12, spa = 21),
            stages = StatStages(atk = -1, def = 1, spa = 2)
        )
        val defender = BattleSide(
            species, spread = StatSpread(atk = 32, def = 5, spd = 22),
            stages = StatStages(atk = 3, def = 1, spd = -1)
        )
        val physical = MoveData(
            id = "test", nameJa = "テスト", nameEn = "Test", type = PokemonType.DARK,
            category = MoveCategory.PHYSICAL, basePower = 80
        )
        val special = physical.copy(category = MoveCategory.SPECIAL)

        // Equal base stats let an ordinary physical move reproduce each expected SP and stage pair.
        fun checkRolls(move: MoveData, attackSp: Int, attackStage: Int, defenseStat: StatType) {
            val reference = DamageCalculator.calculate(
                attacker.copy(spread = StatSpread(atk = attackSp), stages = StatStages(atk = attackStage)),
                defender.copy(
                    spread = StatSpread(def = defender.spread[defenseStat]),
                    stages = StatStages(def = defender.stages[defenseStat])
                ),
                physical
            )
            val result = DamageCalculator.calculate(attacker, defender, move)
            assertArrayEquals(move.specialRule.name, reference.rolls, result.rolls)
            assertEquals(defenseStat, BenchmarkScanner.defenseStatForMove(move))
        }

        checkRolls(physical, 1, -1, StatType.DEF)
        checkRolls(special, 21, 2, StatType.SPD)
        checkRolls(physical.copy(specialRule = MoveSpecialRule.BODY_PRESS), 12, 1, StatType.DEF)
        checkRolls(special.copy(specialRule = MoveSpecialRule.PSYSHOCK), 21, 2, StatType.DEF)
        checkRolls(physical.copy(specialRule = MoveSpecialRule.FOUL_PLAY), 32, 3, StatType.DEF)
    }

    @Test
    fun specialMoves_foulPlayBodyPressPsyshockWeightSpeedKnockOffRuination() {
        // 1. Foul Play: uses defender's Atk & Atk stage, NOT attacker's Atk, but uses attacker's Choice Band
        val foulPlay = MoveData(
            id = "foul_play", nameJa = "イカサマ", nameEn = "Foul Play",
            type = PokemonType.DARK, category = MoveCategory.PHYSICAL, basePower = 95,
            specialRule = MoveSpecialRule.FOUL_PLAY, flags = MoveFlags(isContact = true)
        )
        val weakAtk = BattleSide(porygon2, Nature.MODEST, StatSpread(atk = 0))
        val strongAtk = BattleSide(porygon2, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val fp1 = DamageCalculator.calculate(weakAtk, def, foulPlay)
        val fp2 = DamageCalculator.calculate(strongAtk, def, foulPlay)
        assertEquals(fp1.maxDamage, fp2.maxDamage)
        val fpDefBoosted = DamageCalculator.calculate(weakAtk, def.copy(stages = StatStages(atk = 2)), foulPlay)
        assertTrue(fpDefBoosted.maxDamage > fp1.maxDamage)
        val fpBanded = DamageCalculator.calculate(weakAtk.copy(itemId = BattleIds.CHOICE_BAND), def, foulPlay)
        assertTrue(fpBanded.maxDamage > fp1.maxDamage)

        // 2. Body Press: uses attacker's Def & Def stage; Choice Band does NOT apply; Burn DOES apply
        val bodyPress = MoveData(
            id = "body_press", nameJa = "ボディプレス", nameEn = "Body Press",
            type = PokemonType.FIGHTING, category = MoveCategory.PHYSICAL, basePower = 80,
            specialRule = MoveSpecialRule.BODY_PRESS, flags = MoveFlags(isContact = true)
        )
        val bpAtk = BattleSide(porygon2, Nature.BOLD, StatSpread(def = 32))
        val bpBase = DamageCalculator.calculate(bpAtk, def, bodyPress)
        val bpBanded = DamageCalculator.calculate(bpAtk.copy(itemId = BattleIds.CHOICE_BAND), def, bodyPress)
        val bpBurned = DamageCalculator.calculate(bpAtk.copy(status = StatusCondition.BURN), def, bodyPress)
        assertEquals(bpBase.maxDamage, bpBanded.maxDamage)
        assertTrue(bpBurned.maxDamage < bpBase.maxDamage)

        // 3. Psyshock: targets defender's Def (so Reflect reduces, Assault Vest does NOT)
        val psyshock = MoveData(
            id = "psyshock", nameJa = "サイコショック", nameEn = "Psyshock",
            type = PokemonType.PSYCHIC, category = MoveCategory.SPECIAL, basePower = 80,
            specialRule = MoveSpecialRule.PSYSHOCK
        )
        val spaAtk = BattleSide(megaHeatran, Nature.MODEST, StatSpread(spa = 32))
        val psyBase = DamageCalculator.calculate(spaAtk, def, psyshock)
        val psyAV = DamageCalculator.calculate(spaAtk, def.copy(itemId = BattleIds.ASSAULT_VEST), psyshock)
        val psyReflect = DamageCalculator.calculate(spaAtk, def, psyshock, FieldState(defenderSide = SideConditions(reflect = true)))
        assertEquals(psyBase.maxDamage, psyAV.maxDamage)
        assertTrue(psyReflect.maxDamage < psyBase.maxDamage)

        // 4. Weight moves: Low Kick vs Mega Heatran (570kg -> 120 BP) vs Porygon2 (32.5kg -> 60 BP)
        val lowKick = MoveData(
            id = "low_kick", nameJa = "けたぐり", nameEn = "Low Kick",
            type = PokemonType.FIGHTING, category = MoveCategory.PHYSICAL, basePower = 0,
            specialRule = MoveSpecialRule.WEIGHT_TARGET, flags = MoveFlags(isContact = true)
        )
        assertEquals(120, DamageCalculator.calculate(bpAtk, BattleSide(megaHeatran), lowKick).finalMovePower)
        assertEquals(60, DamageCalculator.calculate(bpAtk, BattleSide(porygon2), lowKick).finalMovePower)

        // Heavy Slam: Mega Heatran (570kg) vs Porygon2 (32.5kg) -> ratio > 5 -> 120 BP
        val heavySlam = MoveData(
            id = "heavy_slam", nameJa = "ヘビーボンバー", nameEn = "Heavy Slam",
            type = PokemonType.STEEL, category = MoveCategory.PHYSICAL, basePower = 0,
            specialRule = MoveSpecialRule.WEIGHT_RATIO, flags = MoveFlags(isContact = true)
        )
        assertEquals(120, DamageCalculator.calculate(BattleSide(megaHeatran), BattleSide(porygon2), heavySlam).finalMovePower)

        // 5. Gyro Ball & Electro Ball populate speedDetail and respect direct Speed overrides
        val gyroBall = MoveData(
            id = "gyro_ball", nameJa = "ジャイロボール", nameEn = "Gyro Ball",
            type = PokemonType.STEEL, category = MoveCategory.PHYSICAL, basePower = 0,
            specialRule = MoveSpecialRule.GYRO_BALL, flags = MoveFlags(isContact = true)
        )
        val gyroRes = DamageCalculator.calculate(
            BattleSide(porygon2, Nature.BRAVE, StatSpread.ZERO),
            BattleSide(megaLucarioZ, Nature.TIMID, StatSpread(spe = 32)),
            gyroBall
        )
        assertNotNull(gyroRes.speedDetail)
        assertTrue(gyroRes.finalMovePower >= 60)

        val gyroOverrideRes = DamageCalculator.calculate(
            BattleSide(porygon2),
            BattleSide(megaLucarioZ),
            gyroBall,
            FieldState(
                powerConditions = BattlePowerConditions(
                    attackerSpeedOverride = 50,
                    defenderSpeedOverride = 200
                )
            )
        )
        assertEquals(101, gyroOverrideRes.finalMovePower)
        assertEquals(50, gyroOverrideRes.speedDetail?.attackerEffectiveSpeed)
        assertEquals(200, gyroOverrideRes.speedDetail?.defenderEffectiveSpeed)

        val electroBall = MoveData(
            id = "electro_ball", nameJa = "エレキボール", nameEn = "Electro Ball",
            type = PokemonType.ELECTRIC, category = MoveCategory.SPECIAL, basePower = 0,
            specialRule = MoveSpecialRule.ELECTRO_BALL
        )
        val electroOverrideRes = DamageCalculator.calculate(
            BattleSide(megaLucarioZ),
            BattleSide(porygon2),
            electroBall,
            FieldState(
                powerConditions = BattlePowerConditions(
                    attackerSpeedOverride = 200,
                    defenderSpeedOverride = 60
                )
            )
        )
        assertEquals(120, electroOverrideRes.finalMovePower)
        assertEquals(200, electroOverrideRes.speedDetail?.attackerEffectiveSpeed)
        assertEquals(60, electroOverrideRes.speedDetail?.defenderEffectiveSpeed)

        // 6. Knock Off: 1.5x vs Life Orb, NO 1.5x vs Mega Stone (heatranite)
        val knockOff = MoveData(
            id = "knock_off", nameJa = "はたきおとす", nameEn = "Knock Off",
            type = PokemonType.DARK, category = MoveCategory.PHYSICAL, basePower = 65,
            specialRule = MoveSpecialRule.KNOCK_OFF, flags = MoveFlags(isContact = true)
        )
        val koNoItem = DamageCalculator.calculate(BattleSide(garchomp), BattleSide(megaHeatran, itemId = null), knockOff)
        val koMegaStone = DamageCalculator.calculate(BattleSide(garchomp), BattleSide(megaHeatran, itemId = "heatranite"), knockOff)
        val koLifeOrb = DamageCalculator.calculate(BattleSide(garchomp), BattleSide(megaHeatran, itemId = BattleIds.LIFE_ORB), knockOff)
        assertEquals(65, koNoItem.finalMovePower)
        assertEquals(65, koMegaStone.finalMovePower)
        assertEquals(97, koLifeOrb.finalMovePower) // pokeRound(65, 6144) = 97

        // 7. Ruination is outside damage calculation.
        val ruination = MoveData(
            id = "ruination", nameJa = "カタストロフィ", nameEn = "Ruination",
            type = PokemonType.DARK, category = MoveCategory.SPECIAL, basePower = 0,
            specialRule = MoveSpecialRule.HP_HALVING
        )
        val dnite = BattleSide(dragonite, Nature.SERIOUS, StatSpread(hp = 32)) // HP = 91+32+75 = 198
        val ruinRes = DamageCalculator.calculate(
            BattleSide(garchomp), dnite, ruination,
            FieldState(defenderSide = SideConditions(lightScreen = true))
        )
        assertEquals("計算対象外", ruinRes.koSummaryJa)
        assertEquals(0, ruinRes.minDamage)
        assertEquals(0, ruinRes.maxDamage)

        // 8. Stored Power / Power Trip use direct power input and ignore attacker stat stages
        val storedPower = MoveData(
            id = "stored_power", nameJa = "アシストパワー", nameEn = "Stored Power",
            type = PokemonType.PSYCHIC, category = MoveCategory.SPECIAL, basePower = 20,
            specialRule = MoveSpecialRule.STORED_POWER
        )
        val boostedAttacker = BattleSide(
            garchomp,
            stages = StatStages(atk = 2, def = 2, spa = 2, spd = 2, spe = 2)
        )
        val storedDefault = DamageCalculator.calculate(boostedAttacker, BattleSide(porygon2), storedPower)
        assertEquals(20, storedDefault.finalMovePower)
        val storedManual = DamageCalculator.calculate(
            boostedAttacker,
            BattleSide(porygon2),
            storedPower,
            FieldState(powerConditions = BattlePowerConditions(storedPowerBasePower = 140))
        )
        assertEquals(140, storedManual.finalMovePower)
    }

    @Test
    fun evioliteLifeOrbResistBerryAndHpBoundaryDivergence() {
        // Eviolite reduces damage on Porygon2
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val p2 = BattleSide(porygon2, Nature.BOLD, StatSpread(hp = 32, def = 32))
        val noEvio = DamageCalculator.calculate(atk, p2, earthquake)
        val withEvio = DamageCalculator.calculate(atk, p2.copy(itemId = BattleIds.EVIOLITE), earthquake)
        assertTrue(withEvio.maxDamage < noEvio.maxDamage)

        // Life Orb boosts (~1.3x = 5324); Shuca Berry halves super-effective Ground vs Heatran
        val loEq = DamageCalculator.calculate(atk.copy(itemId = BattleIds.LIFE_ORB), p2, earthquake)
        assertTrue(loEq.maxDamage > noEvio.maxDamage)

        val heatran = BattleSide(megaHeatran, Nature.SERIOUS, StatSpread(hp = 32))
        val noBerry = DamageCalculator.calculate(atk, heatran, earthquake)
        val shuca = DamageCalculator.calculate(atk, heatran.copy(itemId = "shuca_berry"), earthquake)
        assertTrue(shuca.maxDamage <= (noBerry.maxDamage / 2) + 1)

        // Boundary divergence test:
        // Garchomp EQ vs Porygon2 deals 73..87 damage (maxHp = 192).
        // At 45% of 192: ceil(45*192/100)=87, ceil(46*192/100)-1=88 -> HP range [87, 88].
        // Wait: 87 is max roll (1/16 KO at HP=87), 88 is 0/16 KO -> DIVERGENCE!
        val divRes = DamageCalculator.calculate(
            atk, p2, earthquake,
            defenderHpInput = DefenderHpInput(percent = 45)
        )
        assertEquals(87, divRes.defenderStartHpRange.minHp)
        assertEquals(88, divRes.defenderStartHpRange.maxHp)
        assertTrue(divRes.hasHpBoundaryDivergence)
        assertEquals(0.0, divRes.singleTurnKoProbability, 1e-12)
        assertEquals(1.0 / 16.0, divRes.singleTurnKoProbabilityOptimistic, 1e-12)
    }

    @Test
    fun technicianAndSkillLinkMultiHit() {
        val bulletSeed = MoveData(
            id = "bullet_seed", nameJa = "タネマシンガン", nameEn = "Bullet Seed",
            type = PokemonType.GRASS, category = MoveCategory.PHYSICAL, basePower = 25,
            hitRule = MoveHitRule.VARIABLE_2_TO_5
        )
        val techAtk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32), abilityId = BattleIds.TECHNICIAN)
        val skillLinkAtk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32), abilityId = BattleIds.SKILL_LINK)
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32))

        val techRes = DamageCalculator.calculate(techAtk, def, bulletSeed)
        // Technician boosts 25 -> pokeRound(25, 6144) = 37
        assertEquals(37, techRes.finalMovePower)
        // Variable 2..5 hits -> minDamage = 2 * rolls[0], maxDamage = 5 * rolls[15]
        assertEquals(techRes.rolls[0] * 2, techRes.minDamage)
        assertEquals(techRes.rolls[15] * 5, techRes.maxDamage)
        val variableRolls = requireNotNull(techRes.multiHitRolls)
        assertEquals(2..5, variableRolls.hitCounts)
        assertEquals(1..5, variableRolls.groups.single().hitNumbers)
        assertEquals(techRes.rolls.toList(), variableRolls.groups.single().rolls)

        val slRes = DamageCalculator.calculate(skillLinkAtk, def, bulletSeed)
        assertEquals(25, slRes.finalMovePower)
        // Skill Link always 5 hits -> minDamage = 5 * rolls[0]
        assertEquals(slRes.rolls[0] * 5, slRes.minDamage)
        assertEquals(slRes.rolls[15] * 5, slRes.maxDamage)
    }

    @Test
    fun variableHitCountHonorsLoadedDiceAndSkillLink() {
        val move = MoveData(
            id = "bullet_seed", nameJa = "タネマシンガン", nameEn = "Bullet Seed",
            type = PokemonType.GRASS, category = MoveCategory.PHYSICAL, basePower = 25,
            hitRule = MoveHitRule.VARIABLE_2_TO_5
        )
        val diceAttacker = BattleSide(
            garchomp, Nature.ADAMANT, StatSpread(atk = 32),
            abilityId = BattleIds.SKILL_LINK, abilityActive = false, itemId = BattleIds.LOADED_DICE
        )
        val defender = BattleSide(porygon2, spread = StatSpread(hp = 32))
        val hpInput = DefenderHpInput(percent = 47)
        val four = DamageCalculator.calculate(diceAttacker, defender, move, FieldState(manualHitCount = 4), hpInput)
        val five = DamageCalculator.calculate(diceAttacker, defender, move, FieldState(manualHitCount = 5), hpInput)
        val dice = DamageCalculator.calculate(diceAttacker, defender, move, FieldState(manualHitCount = 2), hpInput)

        assertTrue(four.singleTurnKoProbability < five.singleTurnKoProbability)
        assertEquals(four.minDamage, dice.minDamage)
        assertEquals(five.maxDamage, dice.maxDamage)
        assertEquals((four.singleTurnKoProbability + five.singleTurnKoProbability) / 2, dice.singleTurnKoProbability, 1e-12)

        val skillLinkAttacker = diceAttacker.copy(abilityActive = true)
        val skillLink = DamageCalculator.calculate(skillLinkAttacker, defender, move, FieldState(manualHitCount = 4), hpInput)
        assertEquals(five.minDamage, skillLink.minDamage)
        assertEquals(five.maxDamage, skillLink.maxDamage)
        assertEquals(five.singleTurnKoProbability, skillLink.singleTurnKoProbability, 1e-12)

        val queued = TimelineStep.AttackSnapshot(
            id = "saved", labelJa = move.nameJa, attacker = diceAttacker, move = move, field = FieldState(),
            hitCountOverride = 2
        )
        assertEquals(
            dice.singleTurnKoProbability,
            TimelineSimulator.simulate(defender, listOf(queued), hpInput).finalKoProbability,
            1e-12
        )

        val disabledDice = diceAttacker.copy(itemActive = false)
        val two = DamageCalculator.calculate(disabledDice, defender, move, FieldState(manualHitCount = 2), hpInput)
        assertEquals(two.rolls.first() * 2, two.minDamage)
        assertEquals(two.rolls.last() * 2, two.maxDamage)
    }

    @Test
    fun tripleAxelBreakdownShowsOnlyTheSelectedHits() {
        val move = MoveData(
            id = "triple_axel", nameJa = "トリプルアクセル", nameEn = "Triple Axel",
            type = PokemonType.ICE, category = MoveCategory.PHYSICAL, basePower = 20,
            hitRule = MoveHitRule.TRIPLE_AXEL_SCALING
        )
        val attacker = BattleSide(garchomp)
        val defender = BattleSide(porygon2)
        val full = DamageCalculator.calculate(attacker, defender, move)
        val groups = requireNotNull(full.multiHitRolls).groups
        assertEquals(listOf(20, 40, 60), groups.map { it.basePower })
        assertEquals(listOf(1..1, 2..2, 3..3), groups.map { it.hitNumbers })
        for ((index, group) in groups.withIndex()) {
            val single = move.copy(hitRule = MoveHitRule.SINGLE, basePower = (index + 1) * 20)
            assertEquals(DamageCalculator.calculate(attacker, defender, single).rolls.toList(), group.rolls)
        }

        val twoHits = DamageCalculator.calculate(attacker, defender, move, FieldState(manualHitCount = 2))
        assertEquals(groups.take(2), requireNotNull(twoHits.multiHitRolls).groups)
        assertEquals(groups.take(2).sumOf { it.rolls.first() }, twoHits.minDamage)
        assertEquals(groups.take(2).sumOf { it.rolls.last() }, twoHits.maxDamage)
    }

    @Test
    fun multiHitBreakdownDistinguishesFullHpAndParentalBondRolls() {
        val attacker = BattleSide(garchomp)
        val defender = BattleSide(dragonite)
        val fixedMove = ironHead.copy(hitRule = MoveHitRule.FIXED_MULTI, fixedHitCount = 3)
        val fixed = DamageCalculator.calculate(attacker, defender, fixedMove)
        val fixedGroups = requireNotNull(fixed.multiHitRolls).groups
        assertEquals(listOf(1..1, 2..3), fixedGroups.map { it.hitNumbers })
        assertEquals(fixed.rollsAtFullHp.toList(), fixedGroups[0].rolls)
        assertEquals(fixed.rollsBelowFullHp.toList(), fixedGroups[1].rolls)
        assertEquals(fixed.rollsAtFullHp.first() + 2 * fixed.rollsBelowFullHp.first(), fixed.minDamage)

        val single = DamageCalculator.calculate(attacker, defender, ironHead)
        assertEquals(null, single.multiHitRolls)
        val parent = attacker.copy(abilityId = BattleIds.PARENTAL_BOND)
        val bonded = DamageCalculator.calculate(parent, BattleSide(porygon2), ironHead)
        val bondedGroups = requireNotNull(bonded.multiHitRolls).groups
        assertEquals(listOf(100, 25), bondedGroups.map { it.damageMultiplierPercent })
        assertTrue(bondedGroups[1].rolls.last() < bondedGroups[0].rolls.first())
        assertEquals(bondedGroups.sumOf { it.rolls.last() }, bonded.maxDamage)
    }

    @Test
    fun parentalBondUsesMultiscaleAndResistBerryOnlyOnFirstHitInPreviewAndQueue() {
        val attacker = BattleSide(
            garchomp, spread = StatSpread(spa = 24), stages = StatStages(spa = 2),
            abilityId = BattleIds.PARENTAL_BOND
        )
        val defender = BattleSide(garchomp, abilityId = BattleIds.MULTISCALE, itemId = "yache_berry")
        val move = MoveData(
            id = "ice_beam", nameJa = "れいとうビーム", nameEn = "Ice Beam",
            type = PokemonType.ICE, category = MoveCategory.SPECIAL, basePower = 90
        )
        val field = FieldState()
        val preview = DamageCalculator.calculate(attacker, defender, move, field)
        val groups = requireNotNull(preview.multiHitRolls).groups
        assertEquals((80..95).toList(), groups[0].rolls)
        assertEquals(listOf(80, 80, 80, 84, 84, 84, 84, 88, 88, 88, 88, 92, 92, 92, 92, 96), groups[1].rolls)

        val start = TimelineStart(defender, field, maxHp = 183, hpInput = DefenderHpInput())
        val attack = TimelineStep.AttackSnapshot(
            id = "bond", labelJa = move.nameJa, attacker = attacker, move = move, field = field, defender = defender
        )
        val queue = TimelineSimulator.simulateQueue(start, listOf(attack))
        // 33 of the 16 × 16 roll pairs reach 183 HP.
        assertEquals(33.0 / 256, preview.singleTurnKoProbability, 0.0)
        assertEquals(preview.singleTurnKoProbability, queue.finalKoProbability, 0.0)
    }

    @Test
    fun calculateWithCrit_ignoresReflectAndUnfavorableStages_andProducesTraceLines() {
        val atk = BattleSide(
            species = garchomp,
            nature = Nature.ADAMANT,
            spread = StatSpread(atk = 32),
            stages = StatStages(atk = -2)
        )
        val def = BattleSide(
            species = porygon2,
            nature = Nature.BOLD,
            spread = StatSpread(hp = 32, def = 32),
            stages = StatStages(def = 2)
        )
        val field = FieldState(
            format = BattleFormat.SINGLES,
            defenderSide = SideConditions(reflect = true)
        )

        val (normal, crit) = DamageCalculator.calculateWithCrit(atk, def, earthquake, field)

        assertFalse(normal.isCritApplied)
        assertTrue(crit.isCritApplied)
        // Crit ignores Reflect (0.5x), Atk -2 (0.5x), Def +2 (2.0x), AND applies 1.5x crit boost
        assertTrue("Expected crit damage (${crit.minDamage}) >> normal (${normal.maxDamage})", crit.minDamage > normal.maxDamage * 3)

        // Verify traceLines populated with expected Japanese sections and details
        assertTrue(normal.traceLines.isNotEmpty())
        assertTrue(crit.traceLines.isNotEmpty())
        assertTrue(normal.traceLines.any { it.isSectionHeader && it.tagJa == "攻撃" })
        assertTrue(normal.traceLines.any { it.isSectionHeader && it.tagJa == "防御" })
        assertTrue(normal.traceLines.any { it.isSectionHeader && it.tagJa == "技の威力" })
        assertTrue(normal.traceLines.any { it.isSectionHeader && it.tagJa == "ダメージ" })
        assertTrue(normal.traceLines.any { it.isSectionHeader && it.tagJa == "ダメージ結果" })
        assertTrue(normal.traceLines.any { it.detailJa.contains("16乱数") })
        assertTrue(crit.traceLines.any { it.detailJa.contains("急所で不利ランク無視") })
        assertTrue(crit.traceLines.any { it.detailJa.contains("急所で有利ランク無視") })
        assertTrue(crit.traceLines.any { it.detailJa.contains("急所補正") })

        // Battle Armor prevents crit even in calculateWithCrit
        val armoredDef = def.copy(abilityId = BattleIds.BATTLE_ARMOR)
        val (armNormal, armCrit) = DamageCalculator.calculateWithCrit(atk, armoredDef, earthquake, field)
        assertFalse(armCrit.isCritApplied)
        assertEquals(armNormal.maxDamage, armCrit.maxDamage)
    }

    @Test
    fun customTypes_supportsTypeChangeAndTypelessForStabAndEffectiveness() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(megaHeatran, Nature.SERIOUS, StatSpread(hp = 32))

        // Normal Garchomp EQ vs Fire/Steel Mega Heatran: STAB (1.5x) + 4x Super Effective
        val normalRes = DamageCalculator.calculate(atk, def, earthquake)
        assertEquals(16, normalRes.typeEffectivenessQuarter)

        // Change defender to pure WATER: EQ becomes 1x neutral (4)
        val waterDef = def.copy(customTypes = listOf(PokemonType.WATER))
        val vsWaterRes = DamageCalculator.calculate(atk, waterDef, earthquake)
        assertEquals(4, vsWaterRes.typeEffectivenessQuarter)
        assertTrue(vsWaterRes.maxDamage < normalRes.minDamage)

        // Change defender to FLYING: EQ becomes 0x immune
        val flyingDef = def.copy(customTypes = listOf(PokemonType.FLYING))
        val vsFlyingRes = DamageCalculator.calculate(atk, flyingDef, earthquake)
        assertEquals(0, vsFlyingRes.typeEffectivenessQuarter)
        assertEquals(0, vsFlyingRes.maxDamage)

        // Change defender to typeless (emptyList): 1x neutral (4)
        val typelessDef = def.copy(customTypes = emptyList())
        val vsTypelessDef = DamageCalculator.calculate(atk, typelessDef, earthquake)
        assertEquals(4, vsTypelessDef.typeEffectivenessQuarter)
        assertEquals(vsWaterRes.maxDamage, vsTypelessDef.maxDamage)

        // Change attacker to typeless (emptyList): loses Ground STAB (1.5x -> 1.0x)
        val typelessAtk = atk.copy(customTypes = emptyList())
        val noStabRes = DamageCalculator.calculate(typelessAtk, typelessDef, earthquake)
        assertTrue(noStabRes.maxDamage < vsTypelessDef.minDamage)

        // Change attacker to WATER using a Water move -> gains STAB!
        val scald = MoveData(
            id = "scald", nameJa = "ねっとう", nameEn = "Scald",
            type = PokemonType.WATER, category = MoveCategory.SPECIAL, basePower = 80
        )
        val nonStabWater = DamageCalculator.calculate(atk, typelessDef, scald)
        val stabWater = DamageCalculator.calculate(atk.copy(customTypes = listOf(PokemonType.WATER)), typelessDef, scald)
        assertTrue(stabWater.minDamage > nonStabWater.maxDamage)
    }

    @Test
    fun environmentImpacts_reportsAppliedAndUnaffectedWeatherAndTerrain() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32))
        val field = FieldState(
            weather = Weather.RAIN,
            terrain = Terrain.GRASSY
        )

        val eqResult = DamageCalculator.calculate(atk, def, earthquake, field)
        assertEquals(2, eqResult.environmentImpacts.size)
        val rainImpact = eqResult.environmentImpacts.first { it.nameJa == "あめ" }
        val grassyImpact = eqResult.environmentImpacts.first { it.nameJa == "グラスフィールド" }
        assertFalse(rainImpact.isApplied)
        assertEquals(null, rainImpact.effectSummaryJa)
        assertTrue(grassyImpact.isApplied)
        assertTrue(grassyImpact.effectSummaryJa!!.contains("0.5×"))
    }

    @Test
    fun championsAdditionalAbilitiesAndMoves_dragonizeMegaSolFireManeToxicBoostAcrobaticsHardPress() {
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32)) // HP = 192

        // 1. Dragonize (ドラゴンスキン): Normal move -> Dragon + 1.2x power
        val bodySlam = MoveData(
            id = "body_slam", nameJa = "のしかかり", nameEn = "Body Slam",
            type = PokemonType.NORMAL, category = MoveCategory.PHYSICAL, basePower = 85,
            flags = MoveFlags(isContact = true, hasSecondaryEffect = true)
        )
        val feraligatrMega = PokemonSpecies(
            id = "feraligatr_mega", dexNumber = 160, baseSpeciesId = "feraligatr",
            nameJa = "メガオーダイル", nameEn = "Mega Feraligatr",
            types = listOf(PokemonType.WATER, PokemonType.DRAGON),
            baseStats = BaseStats(85, 160, 125, 89, 93, 78),
            weightKg = 108.8, abilityIds = listOf(BattleIds.DRAGONIZE)
        )
        val dragRes = DamageCalculator.calculate(
            BattleSide(feraligatrMega, Nature.ADAMANT, StatSpread(atk = 32), abilityId = BattleIds.DRAGONIZE),
            def,
            bodySlam
        )
        assertEquals(PokemonType.DRAGON, dragRes.effectiveMoveType)
        assertEquals(102, dragRes.finalMovePower) // pokeRound(85, 4915) = 102

        // 2. Mega Sol (メガソーラー): Weather Ball becomes 100 BP Fire & gets 1.5x sun boost even in clear weather
        val weatherBall = MoveData(
            id = "weather_ball", nameJa = "ウェザーボール", nameEn = "Weather Ball",
            type = PokemonType.NORMAL, category = MoveCategory.SPECIAL, basePower = 50,
            specialRule = MoveSpecialRule.WEATHER_BALL
        )
        val meganiumMega = PokemonSpecies(
            id = "meganium_mega", dexNumber = 154, baseSpeciesId = "meganium",
            nameJa = "メガメガニウム", nameEn = "Mega Meganium",
            types = listOf(PokemonType.GRASS, PokemonType.FAIRY),
            baseStats = BaseStats(80, 92, 115, 143, 115, 80),
            weightKg = 201.0, abilityIds = listOf(BattleIds.MEGA_SOL)
        )
        val megaSolRes = DamageCalculator.calculate(
            BattleSide(meganiumMega, Nature.MODEST, StatSpread(spa = 32), abilityId = BattleIds.MEGA_SOL),
            def,
            weatherBall,
            FieldState(weather = Weather.NONE)
        )
        assertEquals(PokemonType.FIRE, megaSolRes.effectiveMoveType)
        assertEquals(100, megaSolRes.finalMovePower)

        // 3. Fire Mane (ほのおのたてがみ): 1.5x offensive stat on Fire moves
        val flamethrower = MoveData(
            id = "flamethrower", nameJa = "かえんほうしゃ", nameEn = "Flamethrower",
            type = PokemonType.FIRE, category = MoveCategory.SPECIAL, basePower = 90
        )
        val baseFireAtk = BattleSide(megaHeatran, Nature.MODEST, StatSpread(spa = 32), abilityActive = false)
        val fireManeAtk = baseFireAtk.copy(abilityId = BattleIds.FIRE_MANE, abilityActive = true)
        assertTrue(
            DamageCalculator.calculate(fireManeAtk, def, flamethrower).minDamage >
                DamageCalculator.calculate(baseFireAtk, def, flamethrower).maxDamage
        )

        // 4. Toxic Boost (どくぼうそう): 2.0x physical power in Champions when poisoned
        val slash = MoveData(
            id = "slash", nameJa = "きりさく", nameEn = "Slash",
            type = PokemonType.NORMAL, category = MoveCategory.PHYSICAL, basePower = 80
        )
        val toxAtk = BattleSide(
            garchomp, Nature.ADAMANT, StatSpread(atk = 32),
            abilityId = BattleIds.TOXIC_BOOST, status = StatusCondition.POISON
        )
        assertEquals(160, DamageCalculator.calculate(toxAtk, def, slash).finalMovePower)

        // 5. Acrobatics & Hard Press
        val acrobatics = MoveData(
            id = "acrobatics", nameJa = "アクロバット", nameEn = "Acrobatics",
            type = PokemonType.FLYING, category = MoveCategory.PHYSICAL, basePower = 55,
            specialRule = MoveSpecialRule.ACROBATICS
        )
        assertEquals(110, DamageCalculator.calculate(BattleSide(garchomp, itemId = null), def, acrobatics).finalMovePower)
        assertEquals(55, DamageCalculator.calculate(BattleSide(garchomp, itemId = BattleIds.SITRUS_BERRY), def, acrobatics).finalMovePower)

        val hardPress = MoveData(
            id = "hard_press", nameJa = "ハードプレス", nameEn = "Hard Press",
            type = PokemonType.STEEL, category = MoveCategory.PHYSICAL, basePower = 100,
            specialRule = MoveSpecialRule.HP_SCALING_TARGET
        )
        assertEquals(100, DamageCalculator.calculate(BattleSide(garchomp), def, hardPress, defenderHpInput = DefenderHpInput(100)).finalMovePower)
        assertEquals(50, DamageCalculator.calculate(BattleSide(garchomp), def, hardPress, defenderHpInput = DefenderHpInput(50)).finalMovePower)
    }

    @Test
    fun consolidatedGenericItems_applyTypeBoostResistBerryAndMegaStoneKnockOff() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32))

        // 1. Generic 1.2x type boost item boosts Earthquake
        val baseEq = DamageCalculator.calculate(atk, def, earthquake)
        val boostedEq = DamageCalculator.calculate(
            atk.copy(itemId = BattleIds.GENERIC_TYPE_BOOST_ITEM),
            def,
            earthquake
        )
        assertTrue("Expected boosted (${boostedEq.minDamage}) > base (${baseEq.maxDamage})", boostedEq.minDamage > baseEq.maxDamage)

        // 2. Generic type-resist berry halves super-effective move (Ice Beam vs Garchomp) and not neutral Ground move
        val iceAtk = BattleSide(porygon2, Nature.MODEST, StatSpread(spa = 32))
        val iceBeam = MoveData(
            id = "ice_beam", nameJa = "れいとうビーム", nameEn = "Ice Beam",
            type = PokemonType.ICE, category = MoveCategory.SPECIAL, basePower = 90
        )
        val garchompDef = BattleSide(garchomp, Nature.SERIOUS, StatSpread(hp = 32))
        val rawIce = DamageCalculator.calculate(iceAtk, garchompDef, iceBeam)
        val berryIce = DamageCalculator.calculate(
            iceAtk,
            garchompDef.copy(itemId = BattleIds.GENERIC_TYPE_RESIST_BERRY),
            iceBeam
        )
        assertTrue("Expected resist berry to halve super-effective damage", berryIce.maxDamage < rawIce.minDamage)

        val neutralEq = DamageCalculator.calculate(
            atk,
            def.copy(itemId = BattleIds.GENERIC_TYPE_RESIST_BERRY),
            earthquake
        )
        assertEquals(baseEq.maxDamage, neutralEq.maxDamage)

        // 3. Compatible Mega Stone blocks Knock Off 1.5x; Incompatible Mega Stone allows Knock Off 1.5x
        val knockOff = MoveData(
            id = "knock_off", nameJa = "はたきおとす", nameEn = "Knock Off",
            type = PokemonType.DARK, category = MoveCategory.PHYSICAL, basePower = 65,
            specialRule = MoveSpecialRule.KNOCK_OFF
        )
        val compatKnock = DamageCalculator.calculate(
            atk,
            def.copy(itemId = BattleIds.MEGA_STONE_COMPATIBLE),
            knockOff
        )
        val incompatKnock = DamageCalculator.calculate(
            atk,
            def.copy(itemId = BattleIds.MEGA_STONE_INCOMPATIBLE),
            knockOff
        )
        assertTrue(
            "Expected incompatible Mega Stone Knock Off (${incompatKnock.minDamage}) > compatible (${compatKnock.maxDamage})",
            incompatKnock.minDamage > compatKnock.maxDamage
        )
    }

    @Test
    fun gravityBoostsGravAppleAndGroundedOverrideEnablesGroundHits() {
        val gravApple = MoveData(
            id = "grav_apple", nameJa = "Ｇのちから", nameEn = "Grav Apple",
            type = PokemonType.GRASS, category = MoveCategory.PHYSICAL, basePower = 80
        )
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32))

        // 1. Grav Apple 1.5x power boost under Gravity (80 -> 120)
        val normalGrav = DamageCalculator.calculate(atk, def, gravApple, FieldState(gravity = false))
        val activeGrav = DamageCalculator.calculate(atk, def, gravApple, FieldState(gravity = true))
        assertEquals(80, normalGrav.finalMovePower)
        assertEquals(120, activeGrav.finalMovePower)
        assertTrue(activeGrav.minDamage > normalGrav.maxDamage)

        // 2. Grounded override allows Ground moves to hit Flying-type defender for 1.0x
        val flyingMon = PokemonSpecies(
            id = "zapdos_test", dexNumber = 145, baseSpeciesId = "zapdos_test",
            nameJa = "サンダー", nameEn = "Zapdos",
            types = listOf(PokemonType.ELECTRIC, PokemonType.FLYING),
            baseStats = BaseStats(90, 90, 85, 125, 90, 100),
            weightKg = 52.6,
            abilityIds = emptyList()
        )
        val flyingDef = BattleSide(flyingMon, Nature.SERIOUS, StatSpread(hp = 32))
        val immuneEq = DamageCalculator.calculate(atk, flyingDef, earthquake)
        assertEquals(0, immuneEq.typeEffectivenessQuarter)
        assertEquals(0, immuneEq.maxDamage)

        val groundedEq = DamageCalculator.calculate(
            atk,
            flyingDef.copy(isGroundedOverride = true),
            earthquake
        )
        // Electric/Flying with Flying grounded -> Ground hits Electric for 2.0x (quarter = 8)
        assertEquals(8, groundedEq.typeEffectivenessQuarter)
        assertTrue(groundedEq.minDamage > 0)

        // Gravity also grounds Flying-type defender
        val gravityEq = DamageCalculator.calculate(atk, flyingDef, earthquake, FieldState(gravity = true))
        assertEquals(8, gravityEq.typeEffectivenessQuarter)
        assertEquals(groundedEq.maxDamage, gravityEq.maxDamage)
    }

    @Test
    fun allyDoublesAbilities_applyOnlyInDoublesWithExactConditionsAndStackWithOwnAbility() {
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32))
        val atkPhys = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val atkSpec = BattleSide(megaHeatran, Nature.MODEST, StatSpread(spa = 32))
        val flashCannon = MoveData(
            id = "flash_cannon", nameJa = "ラスターカノン", nameEn = "Flash Cannon",
            type = PokemonType.STEEL, category = MoveCategory.SPECIAL, basePower = 80
        )

        // 1. Power Spot & Battery do not apply in Singles, apply in Doubles (Battery only on Special)
        val singlesBase = DamageCalculator.calculate(
            atkSpec, def, flashCannon,
            FieldState(format = BattleFormat.SINGLES, attackerSide = SideConditions(powerSpot = true, battery = true))
        )
        val singlesNoAlly = DamageCalculator.calculate(atkSpec, def, flashCannon, FieldState(format = BattleFormat.SINGLES))
        assertEquals(singlesNoAlly.maxDamage, singlesBase.maxDamage)

        val doublesPowerSpot = DamageCalculator.calculate(
            atkPhys, def, earthquake,
            FieldState(format = BattleFormat.DOUBLES, attackerSide = SideConditions(powerSpot = true, battery = true))
        )
        val doublesPowerSpotOnly = DamageCalculator.calculate(
            atkPhys, def, earthquake,
            FieldState(format = BattleFormat.DOUBLES, attackerSide = SideConditions(powerSpot = true))
        )
        // Battery does NOT affect Physical move Earthquake
        assertEquals(doublesPowerSpotOnly.maxDamage, doublesPowerSpot.maxDamage)
        assertTrue(doublesPowerSpotOnly.finalMovePower > 100)

        // 2. Steely Spirit ally boosts only Steel moves and stacks with attacker's own Steely Spirit
        val ownSteelyAtk = BattleSide(megaHeatran, Nature.MODEST, StatSpread(spa = 32), abilityId = BattleIds.STEELY_SPIRIT)
        val steelOwnOnly = DamageCalculator.calculate(ownSteelyAtk, def, flashCannon, FieldState(format = BattleFormat.DOUBLES))
        val steelOwnPlusAlly = DamageCalculator.calculate(
            ownSteelyAtk, def, flashCannon,
            FieldState(format = BattleFormat.DOUBLES, attackerSide = SideConditions(steelySpirit = true))
        )
        assertTrue(steelOwnPlusAlly.minDamage > steelOwnOnly.maxDamage)
        // Non-steel move is unaffected by Steely Spirit ally
        val eqNoSteely = DamageCalculator.calculate(atkPhys, def, earthquake, FieldState(format = BattleFormat.DOUBLES))
        val eqWithSteely = DamageCalculator.calculate(
            atkPhys, def, earthquake,
            FieldState(format = BattleFormat.DOUBLES, attackerSide = SideConditions(steelySpirit = true))
        )
        assertEquals(eqNoSteely.maxDamage, eqWithSteely.maxDamage)

        // 3. Plus/Minus ally requires attacker to have Plus or Minus and affects Special moves only
        val nonPlusAtk = DamageCalculator.calculate(
            atkSpec, def, flashCannon,
            FieldState(format = BattleFormat.DOUBLES, attackerSide = SideConditions(plusMinus = true))
        )
        assertEquals(
            DamageCalculator.calculate(atkSpec, def, flashCannon, FieldState(format = BattleFormat.DOUBLES)).maxDamage,
            nonPlusAtk.maxDamage
        )
        val plusAtk = atkSpec.copy(abilityId = BattleIds.PLUS, abilityActive = true)
        val plusBase = DamageCalculator.calculate(plusAtk, def, flashCannon, FieldState(format = BattleFormat.DOUBLES))
        val plusBoosted = DamageCalculator.calculate(
            plusAtk, def, flashCannon,
            FieldState(format = BattleFormat.DOUBLES, attackerSide = SideConditions(plusMinus = true))
        )
        assertTrue(plusBoosted.minDamage > plusBase.maxDamage)

        // 4. Flower Gift ally requires Sun + Physical (non-Body Press) and stacks with own Flower Gift
        val sunDoubles = FieldState(format = BattleFormat.DOUBLES, weather = Weather.SUN)
        val noSunFlower = DamageCalculator.calculate(
            atkPhys, def, earthquake,
            FieldState(format = BattleFormat.DOUBLES, weather = Weather.NONE, attackerSide = SideConditions(flowerGift = true))
        )
        assertEquals(DamageCalculator.calculate(atkPhys, def, earthquake, FieldState(format = BattleFormat.DOUBLES)).maxDamage, noSunFlower.maxDamage)

        val ownFlowerAtk = atkPhys.copy(abilityId = BattleIds.FLOWER_GIFT, abilityActive = true)
        val sunOwnFlower = DamageCalculator.calculate(ownFlowerAtk, def, earthquake, sunDoubles)
        val sunBothFlower = DamageCalculator.calculate(
            ownFlowerAtk, def, earthquake,
            sunDoubles.copy(attackerSide = SideConditions(flowerGift = true))
        )
        assertTrue(sunBothFlower.minDamage > sunOwnFlower.maxDamage)
    }

    @Test
    fun normalGemAppliesToWholeMove_andResistBerryHalvesOnlyFirstHitInMultiHit() {
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32), itemId = BattleIds.NORMAL_GEM)
        val def = BattleSide(porygon2, Nature.SERIOUS, StatSpread(hp = 32))
        val tailSlap = MoveData(
            id = "tail_slap", nameJa = "スイープビンタ", nameEn = "Tail Slap",
            type = PokemonType.NORMAL, category = MoveCategory.PHYSICAL, basePower = 25,
            hitRule = MoveHitRule.FIXED_MULTI, fixedHitCount = 3
        )
        val gemRes = DamageCalculator.calculate(atk, def, tailSlap)
        // Normal Gem boosts power (25 * 1.3 -> 33) for ALL hits of the single move usage
        assertEquals(33, gemRes.finalMovePower)
        assertEquals(gemRes.rolls.first() * 3, gemRes.minDamage)

        // Resist Berry (Chilan Berry) on Normal move halves ONLY hit 1, hits 2 and 3 take unhalved damage
        val chilanDef = def.copy(itemId = "chilan_berry", itemActive = true)
        val noGemAtk = atk.copy(itemId = null, itemActive = false)
        val unhalvedSingle = DamageCalculator.calculate(noGemAtk, def, tailSlap.copy(hitRule = MoveHitRule.SINGLE, fixedHitCount = null))
        val chilanMulti = DamageCalculator.calculate(noGemAtk, chilanDef, tailSlap)
        val groups = requireNotNull(chilanMulti.multiHitRolls).groups
        assertEquals(2, groups.size)
        assertEquals(1..1, groups[0].hitNumbers)
        assertEquals(2..3, groups[1].hitNumbers)
        assertEquals(unhalvedSingle.rolls.toList(), groups[1].rolls)
        assertEquals(groups[0].rolls.first() + 2 * unhalvedSingle.rolls.first(), chilanMulti.minDamage)
    }

    @Test
    fun oranBerryExtendsTwoHitKoSummary() {
        val bulkSpecies = PokemonSpecies(
            id = "oran_test", dexNumber = 998, baseSpeciesId = "oran_test",
            nameJa = "オレンテスト", nameEn = "OranTest",
            types = listOf(PokemonType.NORMAL),
            baseStats = BaseStats(25, 80, 100, 80, 100, 80),
            weightKg = 50.0, abilityIds = emptyList()
        )
        // maxHp = 100 (25 + 75). Fixed-level 50 dmg:
        // Without Oran: 100 -> 50 -> 0 (2HKO)
        // With Oran:    100 -> 50 (<=50 -> +10 = 60) -> 10 (survives 2 hits -> 3HKO)
        val atk = BattleSide(garchomp, Nature.ADAMANT, StatSpread(atk = 32))
        val defNoBerry = BattleSide(bulkSpecies, Nature.SERIOUS, StatSpread.ZERO, itemId = null)
        val defOran = defNoBerry.copy(itemId = BattleIds.ORAN_BERRY)
        val fixed50 = MoveData(
            id = "seismic_toss", nameJa = "ちきゅうなげ", nameEn = "Seismic Toss",
            type = PokemonType.FIGHTING, category = MoveCategory.PHYSICAL, basePower = 0,
            specialRule = MoveSpecialRule.FIXED_LEVEL
        )
        val resNoBerry = DamageCalculator.calculate(atk, defNoBerry, fixed50)
        val resOran = DamageCalculator.calculate(atk, defOran, fixed50)
        assertEquals(2, resNoBerry.hitsToKoMin)
        assertEquals(2, resNoBerry.hitsToKoMax)
        assertTrue("Expected Oran Berry to extend KO from 2HKO, got ${resOran.koSummaryJa}", resOran.hitsToKoMin >= 3)
    }
}
