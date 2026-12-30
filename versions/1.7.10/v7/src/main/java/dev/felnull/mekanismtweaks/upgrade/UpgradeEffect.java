package dev.felnull.mekanismtweaks.upgrade;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.Mekanism;

import java.text.DecimalFormat;

/** Mekanism 7 has only Speed and Energy Upgrades, which its machines count themselves (IUpgradeManagement). */
public class UpgradeEffect {

    /**
     * An UpgradesInstalled fraction.
     * Extend the simple effects of upgrades.
     */
    public static double fraction(int upgrades) {
        return upgrades / 8D;
    }

    /**
     * Required ticks per operation.
     * Extends the speed effect of Speed Upgrades. When performing multiple operations per tick, excess progress is represented as negative required ticks (-20 per extra operation).
     * Interpolation smooths speed scaling while minimizing significant performance regressions when updating to v1.2.
     *
     * @see <a href="https://www.desmos.com/calculator/fk7mk2t9hq?lang=ja">speed upgrade effect (Desmos)</a>
     */
    public static int speed(int speed, int def) {
        double speedFraction = fraction(speed);
        double ticks = def * effect(-speedFraction);
        if (ticks > 2) return (int) Math.floor(ticks);

        double excess = Math.pow(2, Math.max(inverseEffect(def / 2.) + 1 - speedFraction, 0)) / ticks - 1;
        return (int) -Math.ceil(20 * excess);
    }

    /**
     * Energy to consume.
     * Extend the energy-saving effect of EnergyUpgrade.
     * The energy-saving effect of excess EnergyUpgrades decays based on the SpeedUpgradesInstalled.
     */
    public static double energy(int speed, int energy, double def) {
        return def * effect(2 * fraction(speed) - decayedFraction(speed, energy));
    }

    /**
     * Energy buffer amount.
     * If necessary, the energy-buffer increment of excess EnergyUpgrades decays based on the SpeedUpgradesInstalled.
     */
    public static double energyBuffer(int speed, int energy, double def) {
        return def * effect(MekanismTweaks.avoidExcessiveEnergyBuffer ? decayedFraction(speed, energy) : fraction(energy));
    }

    /**
     * Gas to consume.
     * EnergyUpgrades save gas too in Mekanism 7, decaying as their energy-saving effect does.
     */
    public static double gas(int speed, int energy, int def) {
        return def * effect(fraction(speed) - decayedFraction(speed, energy));
    }

    /**
     * Decayed EnergyUpgradesInstalled fraction.
     *
     * @see <a href="https://www.desmos.com/calculator/bc5e1bd598?lang=ja">decaying effect (Desmos)</a>
     */
    public static double decayedFraction(int speed, int energy) {
        int n = Math.max(speed, MekanismTweaks.freeEnergy); // non-decay limit
        double s = MekanismTweaks.sustEnergy;

        double sustainRate = s == 0 ? 0 : 1 / Math.max(1, Math.pow(speed, Math.log(1 / s) / Math.log(2)) - 1);
        return (energy <= n ? energy : n + (energy - n) * sustainRate) / 8;
    }

    /** Convert the UpgradesInstalled fraction into an effect value. */
    public static double effect(double fraction) {
        return Math.pow(Mekanism.maxUpgradeMultiplier, fraction);
    }

    /** Convert an effect multiplier back into an UpgradesInstalled fraction. */
    public static double inverseEffect(double effect) {
        return Math.log(effect) / Math.log(Mekanism.maxUpgradeMultiplier);
    }

    public static String percentage(String info, double fraction) {
        return info.replaceFirst("(?<=: ).*x$", new DecimalFormat("0.0%").format(Math.min(1, fraction)));
    }

}
