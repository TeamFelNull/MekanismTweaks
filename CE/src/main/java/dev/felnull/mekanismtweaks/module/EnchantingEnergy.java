package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.LevelExperience;

/** What the modules that work as enchantments take. */
public final class EnchantingEnergy {

    /** The part of an enchantment's energy freezing or crossing a block takes. */
    public static final double GROUND_USE = 0.04;

    /** The joules each time an enchantment of the weight works at the level: as many as mending with the experience to enchant it at the table, times its rarity's cost at the anvil, for each of the level's units. */
    public static double perUse(int weight, int level, int enchantability) {
        return MekanismTweaks.enchantingModuleXPEnergyCalc ? level * anvilCost(weight) * MekanismTweaks.energyPerXp * LevelExperience.to(enchantability) : 0;
    }

    /** As ContainerRepair. */
    private static int anvilCost(int weight) {
        return weight >= 10 ? 1 : weight >= 5 ? 2 : weight >= 2 ? 4 : 8;
    }

}
