package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;

/** An Industrial Turbine's blades from the bottom, two on a rotor. Each catches, of the steam the ones under it leave, the part of the floor it sweeps. */
public class TurbineBlades {

    // Of iron as Mekanism draws the four arms, in kg by the third power of the length.
    private static final double INERTIA = 123;

    private final float[] lengths; // 0 where a rotor has none.
    private final float floor;
    private final double[] spins;
    private int supported = -1;
    private double efficiency;

    public TurbineBlades(float[] lengths, float floor) {
        this.lengths = lengths;
        this.floor = floor;
        spins = new double[lengths.length];
    }

    /** As Mekanism draws it, by its number from 0 at the bottom. */
    public static float length(int number, double times) {
        return (float) ((0.5 + number / 8.0) * times);
    }

    public float[] getLengths() {
        return lengths;
    }

    public float getFloor() {
        return floor;
    }

    /** Of the steam, by the blades the coils support. */
    public double getEfficiency(int supported) {
        sweep(supported);
        return efficiency;
    }

    /** In radians per second, by the energy of the steam in a tick, which is what a blade spins with for its part. */
    public double getSpeed(int number, int supported, double energy) {
        sweep(supported);
        return number < spins.length ? spins[number] * Math.sqrt(energy) : 0;
    }

    private void sweep(int supported) {
        if (this.supported == supported) return;
        this.supported = supported;

        double steam = 1;
        int count = 0;
        for (int number = 0; number < lengths.length; number++) {
            float length = lengths[number];
            if (length == 0) continue;
            double caught = steam * Math.min(1, Math.PI * (length * length - 0.0625) / floor);
            spins[number] = Math.sqrt(2 * caught / (INERTIA * (1 + number / 32.0) * length * length * length));
            if (count++ < supported) steam -= caught;
            else spins[number] *= 2; // Free of a load.
        }
        efficiency = 1 - steam;
    }

    /** Whether they count for the turbine, and not Mekanism's. */
    public static boolean isSwept(Object structure) {
        return MekanismTweaks.unlimitIndustrialTurbine && structure instanceof Structure;
    }

    public interface Structure {

        /** Null with Mekanism's blades, each of which catches 1/28. */
        TurbineBlades nin$getBlades();

        void nin$setBlades(TurbineBlades blades);

        /** How many blades its coils do. */
        int nin$getSupported();

        default double nin$getEnergyPerSteam(double original, double all) {
            return nin$getBlades() == null ? Math.min(all, original) : all * nin$getBlades().getEfficiency(nin$getSupported());
        }

    }

    public interface Rotor {

        void nin$spin(double lower, double upper);

    }

    public interface Model {

        void nin$setLength(double times);

    }

}
