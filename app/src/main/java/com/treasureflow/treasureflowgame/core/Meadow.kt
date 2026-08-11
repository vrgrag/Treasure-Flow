package com.treasureflow.treasureflowgame.core

import com.treasureflow.treasureflowgame.R

/**
 * The five fruit lands. A land is unlocked by the coins the player has banked
 * across all runs, so nothing has to be bought or spent.
 */
enum class Meadow(
    val title: Int,
    val scene: Int,
    val toll: Int,
    val flowSpeed: Float,
    val blockerOdds: Float,
    val rowGap: Float
) {
    VALLEY(R.string.zone_valley, R.drawable.scene_valley, 0, 9.5f, 0.26f, 9.2f),
    GROVE(R.string.zone_grove, R.drawable.scene_grove, 250, 10.6f, 0.34f, 8.6f),
    ORCHARD(R.string.zone_orchard, R.drawable.scene_orchard, 700, 11.8f, 0.42f, 8.0f),
    CRYSTAL(R.string.zone_crystal, R.drawable.scene_crystal, 1500, 13.0f, 0.48f, 7.4f),
    ROYAL(R.string.zone_royal, R.drawable.scene_royal, 2600, 14.2f, 0.54f, 7.0f);

    val open: Boolean get() = Vault.purse >= toll

    companion object {
        fun at(index: Int): Meadow = entries[index.coerceIn(0, entries.size - 1)]
    }
}
