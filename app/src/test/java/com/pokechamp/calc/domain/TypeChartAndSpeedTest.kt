package com.pokechamp.calc.domain

import com.pokechamp.calc.domain.engine.BattleIds
import com.pokechamp.calc.domain.engine.SpeedCalculator
import com.pokechamp.calc.domain.engine.TypeChart
import com.pokechamp.calc.domain.model.BaseStats
import com.pokechamp.calc.domain.model.BattleSide
import com.pokechamp.calc.domain.model.FieldState
import com.pokechamp.calc.domain.model.MoveCategory
import com.pokechamp.calc.domain.model.MoveData
import com.pokechamp.calc.domain.model.Nature
import com.pokechamp.calc.domain.model.PokemonSpecies
import com.pokechamp.calc.domain.model.PokemonType
import com.pokechamp.calc.domain.model.SideConditions
import com.pokechamp.calc.domain.model.StatSpread
import com.pokechamp.calc.domain.model.StatStages
import com.pokechamp.calc.domain.model.StatType
import com.pokechamp.calc.domain.model.StatusCondition
import com.pokechamp.calc.domain.model.Terrain
import com.pokechamp.calc.domain.model.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TypeChartAndSpeedTest {

    private fun dummySpecies(
        id: String,
        types: List<PokemonType>,
        spe: Int = 100,
        abilities: List<String> = emptyList()
    ) = PokemonSpecies(
        id = id,
        dexNumber = 1,
        baseSpeciesId = id,
        nameJa = id,
        nameEn = id,
        types = types,
        baseStats = BaseStats(100, 100, 100, 100, 100, spe),
        weightKg = 50.0,
        abilityIds = abilities
    )

    private fun dummyMove(id: String, type: PokemonType) = MoveData(
        id = id,
        nameJa = id,
        nameEn = id,
        type = type,
        category = MoveCategory.PHYSICAL,
        basePower = 80
    )

    @Test
    fun typeChart_verifiesClassicSingleAndDualMatchups() {
        // 4x super effective: Ground vs Fire/Steel (Heatran), Ice vs Dragon/Ground (Garchomp)
        assertEquals(16, TypeChart.effectivenessQuarter(PokemonType.GROUND, listOf(PokemonType.FIRE, PokemonType.STEEL)))
        assertEquals(16, TypeChart.effectivenessQuarter(PokemonType.ICE, listOf(PokemonType.DRAGON, PokemonType.GROUND)))
        // 0.25x: Grass vs Fire/Steel
        assertEquals(1, TypeChart.effectivenessQuarter(PokemonType.GRASS, listOf(PokemonType.FIRE, PokemonType.STEEL)))
        // 0x: Dragon vs Fairy, Fighting vs Ghost, Electric vs Ground, Ghost vs Normal
        assertEquals(0, TypeChart.effectivenessQuarter(PokemonType.DRAGON, listOf(PokemonType.FAIRY)))
        assertEquals(0, TypeChart.effectivenessQuarter(PokemonType.FIGHTING, listOf(PokemonType.GHOST)))
        assertEquals(0, TypeChart.effectivenessQuarter(PokemonType.ELECTRIC, listOf(PokemonType.GROUND)))
        assertEquals(0, TypeChart.effectivenessQuarter(PokemonType.GHOST, listOf(PokemonType.NORMAL)))
        // Neutral 1x = 4
        assertEquals(4, TypeChart.effectivenessQuarter(PokemonType.WATER, listOf(PokemonType.ELECTRIC)))
        // Freeze-Dry vs Water/Ground = 4x (16)
        assertEquals(
            16,
            TypeChart.effectivenessQuarter(
                PokemonType.ICE,
                listOf(PokemonType.WATER, PokemonType.GROUND),
                isFreezeDry = true
            )
        )
    }

    @Test
    fun abilityAndItemImmunities_andMoldBreakerBypass() {
        val attacker = BattleSide(dummySpecies("atk", listOf(PokemonType.GROUND)))
        val moldBreakerAtk = attacker.copy(abilityId = BattleIds.MOLD_BREAKER)
        val eq = dummyMove("earthquake", PokemonType.GROUND)
        val field = FieldState()

        // Levitate & Champions Eel Climb (うなぎのぼり) grant Ground immunity
        val latios = BattleSide(dummySpecies("latios", listOf(PokemonType.DRAGON, PokemonType.PSYCHIC)), abilityId = BattleIds.LEVITATE)
        val megaEelektross = BattleSide(dummySpecies("eelektross_mega", listOf(PokemonType.ELECTRIC)), abilityId = BattleIds.EEL_CLIMB)
        assertEquals(0, TypeChart.battleEffectivenessQuarter(PokemonType.GROUND, eq, attacker, latios, field, moldBreaker = false))
        assertEquals(0, TypeChart.battleEffectivenessQuarter(PokemonType.GROUND, eq, attacker, megaEelektross, field, moldBreaker = false))
        assertFalse(TypeChart.isGrounded(megaEelektross, field))

        // Mold Breaker bypasses Levitate / Eel Ascension
        assertEquals(4, TypeChart.battleEffectivenessQuarter(PokemonType.GROUND, eq, moldBreakerAtk, latios, field, moldBreaker = true))
        assertEquals(8, TypeChart.battleEffectivenessQuarter(PokemonType.GROUND, eq, moldBreakerAtk, megaEelektross, field, moldBreaker = true))

        // Gravity grounds Levitate & Flying
        val gravityField = field.copy(gravity = true)
        assertTrue(TypeChart.isGrounded(latios, gravityField))
        assertEquals(4, TypeChart.battleEffectivenessQuarter(PokemonType.GROUND, eq, attacker, latios, gravityField, moldBreaker = false))

        // Flash Fire, Earth Eater, Dry Skin, Volt/Water Absorb
        val heatran = BattleSide(dummySpecies("heatran", listOf(PokemonType.FIRE, PokemonType.STEEL)), abilityId = BattleIds.FLASH_FIRE)
        assertEquals(0, TypeChart.battleEffectivenessQuarter(PokemonType.FIRE, dummyMove("flamethrower", PokemonType.FIRE), attacker, heatran, field, false))

        val orthworm = BattleSide(dummySpecies("orthworm", listOf(PokemonType.STEEL)), abilityId = BattleIds.EARTH_EATER)
        assertEquals(0, TypeChart.battleEffectivenessQuarter(PokemonType.GROUND, eq, attacker, orthworm, field, false))

        // Scrappy / Mind's Eye hits Ghost with Fighting/Normal
        val scrappyAtk = attacker.copy(abilityId = BattleIds.SCRAPPY)
        val mindsEyeAtk = attacker.copy(abilityId = BattleIds.MINDS_EYE)
        val ghostDef = BattleSide(dummySpecies("gengar", listOf(PokemonType.GHOST, PokemonType.POISON)))
        val closeCombat = dummyMove("close_combat", PokemonType.FIGHTING)
        assertEquals(0, TypeChart.battleEffectivenessQuarter(PokemonType.FIGHTING, closeCombat, attacker, ghostDef, field, false))
        assertEquals(2, TypeChart.battleEffectivenessQuarter(PokemonType.FIGHTING, closeCombat, scrappyAtk, ghostDef, field, false)) // 1x Ghost * 0.5x Poison = 0.5x (2)
        assertEquals(2, TypeChart.battleEffectivenessQuarter(PokemonType.FIGHTING, closeCombat, mindsEyeAtk, ghostDef, field, false))
    }

    @Test
    fun speedCalculator_handlesModifiersAndParalysisExactly() {
        // Base 100, SP 32, Timid (+): raw = 152 * 11 / 10 = 167
        val base = BattleSide(
            species = dummySpecies("fast", listOf(PokemonType.ELECTRIC), spe = 100),
            nature = Nature.TIMID,
            spread = StatSpread(spe = 32)
        )
        val field = FieldState()
        assertEquals(167, SpeedCalculator.calculateEffectiveSpeed(base, field, SideConditions()))

        // +1 stage: 167 * 3 / 2 = 250
        val plus1 = base.copy(stages = StatStages(spe = 1))
        assertEquals(250, SpeedCalculator.calculateEffectiveSpeed(plus1, field, SideConditions()))

        // Choice Scarf: pokeRound(167, 6144) = 250
        val scarf = base.copy(itemId = BattleIds.CHOICE_SCARF)
        assertEquals(250, SpeedCalculator.calculateEffectiveSpeed(scarf, field, SideConditions()))

        // Tailwind (2x): 167 * 2 = 334
        assertEquals(334, SpeedCalculator.calculateEffectiveSpeed(base, field, SideConditions(tailwind = true)))

        // Paralysis halves with floor: 167 / 2 = 83
        val para = base.copy(status = StatusCondition.PARALYSIS)
        assertEquals(83, SpeedCalculator.calculateEffectiveSpeed(para, field, SideConditions()))

        // Quick Feet ignores paralysis penalty and grants 1.5x: pokeRound(167, 6144) = 250
        val quickFeet = para.copy(abilityId = BattleIds.QUICK_FEET)
        assertEquals(250, SpeedCalculator.calculateEffectiveSpeed(quickFeet, field, SideConditions()))

        // Iron Ball halves speed: pokeRound(167, 2048) = 83
        val ironBall = base.copy(itemId = BattleIds.IRON_BALL)
        assertEquals(83, SpeedCalculator.calculateEffectiveSpeed(ironBall, field, SideConditions()))

        // Weather & Terrain speed abilities
        assertEquals(334, SpeedCalculator.calculateEffectiveSpeed(base.copy(abilityId = BattleIds.SWIFT_SWIM), field.copy(weather = Weather.RAIN), SideConditions()))
        assertEquals(334, SpeedCalculator.calculateEffectiveSpeed(base.copy(abilityId = BattleIds.CHLOROPHYLL), field.copy(weather = Weather.SUN), SideConditions()))
        assertEquals(334, SpeedCalculator.calculateEffectiveSpeed(base.copy(abilityId = BattleIds.SAND_RUSH), field.copy(weather = Weather.SANDSTORM), SideConditions()))
        assertEquals(334, SpeedCalculator.calculateEffectiveSpeed(base.copy(abilityId = BattleIds.SLUSH_RUSH), field.copy(weather = Weather.SNOW), SideConditions()))
        assertEquals(334, SpeedCalculator.calculateEffectiveSpeed(base.copy(abilityId = BattleIds.SURGE_SURFER), field.copy(terrain = Terrain.ELECTRIC), SideConditions()))

        // Protosynthesis / Quark Drive +1.5x when SPE is highest stat
        val proto = base.copy(abilityId = BattleIds.PROTOSYNTHESIS, boostHighestStat = StatType.SPE)
        assertEquals(250, SpeedCalculator.calculateEffectiveSpeed(proto, field.copy(weather = Weather.SUN), SideConditions()))
        val quark = base.copy(abilityId = BattleIds.QUARK_DRIVE, boostHighestStat = StatType.SPE)
        assertEquals(250, SpeedCalculator.calculateEffectiveSpeed(quark, field.copy(terrain = Terrain.ELECTRIC), SideConditions()))

        // Unburden when item consumed (itemId = null)
        val unburden = base.copy(abilityId = BattleIds.UNBURDEN, itemId = null)
        assertEquals(334, SpeedCalculator.calculateEffectiveSpeed(unburden, field, SideConditions()))
    }

    @Test
    fun gyroBallAndElectroBallPowerFormulas_matchExactThresholds() {
        // Gyro Ball: min(150, floor(25 * defSpe / atkSpe) + 1)
        assertEquals(150, SpeedCalculator.calculateGyroBallPower(attackerSpeed = 30, defenderSpeed = 200))
        assertEquals(51, SpeedCalculator.calculateGyroBallPower(attackerSpeed = 100, defenderSpeed = 200))
        assertEquals(26, SpeedCalculator.calculateGyroBallPower(attackerSpeed = 100, defenderSpeed = 100))
        assertEquals(1, SpeedCalculator.calculateGyroBallPower(attackerSpeed = 0, defenderSpeed = 100))

        // Electro Ball thresholds: <1 -> 40, [1,2) -> 60, [2,3) -> 80, [3,4) -> 120, >=4 -> 150
        assertEquals(40, SpeedCalculator.calculateElectroBallPower(99, 100))
        assertEquals(60, SpeedCalculator.calculateElectroBallPower(100, 100))
        assertEquals(60, SpeedCalculator.calculateElectroBallPower(199, 100))
        assertEquals(80, SpeedCalculator.calculateElectroBallPower(200, 100))
        assertEquals(80, SpeedCalculator.calculateElectroBallPower(299, 100))
        assertEquals(120, SpeedCalculator.calculateElectroBallPower(300, 100))
        assertEquals(120, SpeedCalculator.calculateElectroBallPower(399, 100))
        assertEquals(150, SpeedCalculator.calculateElectroBallPower(400, 100))
    }
}
