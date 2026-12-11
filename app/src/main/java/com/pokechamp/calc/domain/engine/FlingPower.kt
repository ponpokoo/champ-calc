package com.pokechamp.calc.domain.engine

import com.pokechamp.calc.domain.model.BattleSide

internal object FlingPower {
    fun forAttacker(attacker: BattleSide): Int {
        val item = attacker.itemId ?: return 0
        if (!attacker.itemActive || (attacker.abilityActive && attacker.abilityId == "klutz")) return 0

        return when (item) {
            "iron_ball" -> 130
            "hard_stone" -> 100
            "assault_vest", "quick_claw", "weakness_policy", BattleIds.MEGA_STONE_INCOMPATIBLE -> 80
            "dragon_fang", "poison_barb" -> 70
            "damp_rock", "heat_rock", "leek", "rocky_helmet", "terrain_extender", "utility_umbrella" -> 60
            "sharp_beak" -> 50
            "eviolite", "icy_rock" -> 40
            "adrenaline_orb", "binding_band", "black_belt", "black_glasses", "black_sludge",
            "charcoal", "clear_amulet", "covert_cloak", "eject_button", "fairy_feather", "flame_orb",
            "kings_rock", "life_orb", "light_ball", "light_clay", "loaded_dice", "magnet",
            "metal_coat", "metronome", "miracle_seed", "mirror_herb", "mystic_water", "never_melt_ice",
            "scope_lens", "shell_bell", "spell_tag", "toxic_orb", "twisted_spoon" -> 30
            "air_balloon", "big_root", "bright_powder", "choice_band", "choice_scarf", "choice_specs",
            "electric_seed", "expert_belt", "focus_band", "focus_sash", "grassy_seed", "leftovers",
            "mental_herb", "misty_seed", "muscle_band", "psychic_seed", "red_card", "shed_shell",
            "silk_scarf", "silver_powder", "smooth_rock", "soft_sand", "white_herb", "wide_lens",
            "wise_glasses", "zoom_lens", BattleIds.GENERIC_TYPE_RESIST_BERRY -> 10
            else -> when {
                item.endsWith("_berry") -> 10
                BattleIds.isMegaStone(item) && item != BattleIds.MEGA_STONE_COMPATIBLE &&
                    !attacker.species.isMega && attacker.species.megaForms.none { it.requiredItemId == item } -> 80
                else -> 0
            }
        }
    }
}
