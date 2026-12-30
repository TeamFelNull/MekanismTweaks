package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;

/**
 * Mekanism's energy storage, with SanitizeEnergyStorage: its capacities are round in joules, of which an RF is 2.5, and 1.25 times them are round in RF.
 */
public class EnergyStorage {

    /** A capacity or a rate; a creative one's unbounded capacity stays the largest value. */
    public static double sanitize(double energy) {
        return MekanismTweaks.sanitizeEnergyStorage ? Math.min(Double.MAX_VALUE, energy * 1.25) : energy;
    }

}
