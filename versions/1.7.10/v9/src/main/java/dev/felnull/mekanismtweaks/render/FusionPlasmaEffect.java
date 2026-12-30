package dev.felnull.mekanismtweaks.render;

import dev.felnull.mekanismtweaks.MekanismTweaks;

/**
 * The fusion reactor plasma's pulsing and turning, which Mekanism 1.7.10 runs at ticks × scaledTemp (its temperature / 1e8).
 */
public final class FusionPlasmaEffect {

    /** Ticks for the pulsing, to multiply by each part's own speed. */
    public static float pulse(float ticks, long scaledTemp) {
        return ticks * temperature(scaledTemp) * MekanismTweaks.plasmaPulse;
    }

    /** Ticks for the turning, to multiply by each part's own speed. */
    public static float turn(float ticks, long scaledTemp) {
        return ticks * temperature(scaledTemp) * MekanismTweaks.plasmaRotation;
    }

    private static float temperature(long scaledTemp) {
        return 1 + MekanismTweaks.plasmaTemperatureDependence * (scaledTemp - 1);
    }

}
