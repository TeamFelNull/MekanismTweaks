package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

public final class MiningPower {

    private static final double VEIN_COUNT_SCALE = 8;

    public static double energy(double efficiency, double rate) {
        return efficiency * rate;
    }

    public static int chebyshevDistance(int dx, int dy, int dz) {
        return Math.max(Math.abs(dy), Math.max(Math.abs(dx), Math.abs(dz)));
    }

    public static boolean withinVeinRange(int dx, int dy, int dz, int range) {
        return Math.abs(dx) <= range && Math.abs(dz) <= range
                && (MekanismTweaks.atomicDisassemblerUnifiedVeinCalc || Math.abs(dy) <= range);
    }

    public static int veinLimit(int count, int range, int width, int height, int groups) {
        double perGroup = MekanismTweaks.veinSizePerRange == 0 ? count : (double) range * MekanismTweaks.veinSizePerRange;
        double blasting = MekanismTweaks.veinSizePerBlasting == 0 ? 1 : MekanismTweaks.veinSizePerBlasting * Math.sqrt((double) width * height);
        return (int) (perGroup * blasting * groups);
    }

    public static int veinNeighbors(int blastRadius) {
        return (int) Math.min(GabaAna.MAX_NEIGHBOR_RANGE, GabaAna.neighborRange() + (long) blastRadius * MekanismTweaks.neighborRangePerBlasting);
    }

    public static double veinEnergy(double rate, int limit, int count, double jumpSquared) {
        return rate * veinSizeEnergyMultiplier(limit, limit) * veinMultiplier(count) * jumpSquared;
    }

    private static double veinSizeEnergyMultiplier(int limit, int baseCount) {
        int sizePerRange = MekanismTweaks.veinSizePerRange;
        return limit / (sizePerRange == 0 ? (double) Math.max(1, baseCount) : 2D * sizePerRange);
    }

    public static double veinMultiplier(int count) {
        double root = Math.cbrt(1 + (count - 1) / VEIN_COUNT_SCALE);
        return root * root;
    }

    public static double distanceVeinMultiplier(int distance, boolean veinTarget) {
        return veinTarget ? 0.5 * distance * Math.sqrt(distance) : (double) distance * distance;
    }

    public static final class VeinBudget {
        private final int count, range, width, height;
        private int mined;
        private double sizeEnergyMultiplier;

        public VeinBudget(int count, int range, int width, int height) {
            this.count = count;
            this.range = range;
            this.width = width;
            this.height = height;
        }

        public int extraBlocks(int groups, int roots) {
            int limit = veinLimit(count, range, width, height, groups);
            sizeEnergyMultiplier = veinSizeEnergyMultiplier(limit, count);
            return limit - roots;
        }

        public double nextEnergy(double rate, double jumpSquared) {
            return energyForMultiplier(rate, GabaAna.Harvest.veinCountOrDistanceMultiplier(mined + 1) * jumpSquared);
        }

        public double energyForMultiplier(double rate, double multiplier) {
            return rate * sizeEnergyMultiplier * multiplier;
        }

        public void recordMined() {
            mined++;
        }
    }

    public static double available(double efficiency, double rate, double stored) {
        return availableForCost(efficiency, energy(efficiency, rate), stored);
    }

    public static double availableForCost(double efficiency, double required, double stored) {
        if (required <= 0 || stored >= required) return efficiency;
        return 1 + (efficiency - 1) * Math.max(0, stored) / required;
    }

    public static double breakCost(double configuredCost, double rate, double stored, float strength) {
        double outputCost = configuredCost;
        if (rate > 0 && stored < configuredCost) {
            outputCost = rate * availableForCost(configuredCost / rate, configuredCost, stored);
        }
        return strength > 1 ? outputCost / Math.min(strength, 2) : outputCost;
    }

    public static double extraBurstCost(double paid, int mined, int limit, double remainingEnergy) {
        if (paid <= 0 || mined <= 0 || mined >= limit) return 0;
        double multiplier = (double) limit / mined;
        return Math.min(remainingEnergy, paid * Math.max(0, multiplier - 1));
    }

    static final class BurstCharge {

        private Object tool;
        private DoubleSupplier energy;
        private DoubleConsumer setEnergy;
        private int limit, activations;
        private double paid;
        private boolean measuring;

        boolean measure(Object tool, int limit, DoubleSupplier energy, DoubleConsumer setEnergy, BooleanSupplier harvest) {
            if (measuring) return harvest.getAsBoolean();
            if (this.tool != tool) finish();
            double before = energy.getAsDouble();
            measuring = true;
            try {
                if (!harvest.getAsBoolean()) return false;
                this.tool = tool;
                this.limit = limit;
                this.energy = energy;
                this.setEnergy = setEnergy;
                paid += Math.max(0, before - energy.getAsDouble());
                activations++;
                return true;
            } finally {
                measuring = false;
            }
        }

        void finish() {
            if (energy != null && paid > 0) {
                double stored = energy.getAsDouble();
                double extra = extraBurstCost(paid, activations, limit, stored);
                if (extra > 0) setEnergy.accept(stored - extra);
            }
            tool = null;
            energy = null;
            setEnergy = null;
            activations = 0;
            paid = 0;
        }

    }

}
