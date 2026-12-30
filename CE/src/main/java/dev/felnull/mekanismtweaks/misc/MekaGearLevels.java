package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import mekanism.mekasuit.common.config.MekaSuitConfig;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

public final class MekaGearLevels {

    public static int magneticStage(String value) {
        switch (value) {
            case "low": return 1;
            case "med": return 2;
            case "high": return 3;
            case "ultra": return 4;
            default: return stage(value);
        }
    }

    /** The stages past the named ones, as stage5 on. */
    public static int stage(String value) {
        return value.startsWith("stage") ? Integer.parseInt(value.substring(5)) : 0;
    }

    public static String[] withStages(int first, int last, String... original) {
        if (last < first) return original;
        String[] stages = Arrays.copyOf(original, original.length + last - first + 1);
        for (int stage = first; stage <= last; stage++) stages[original.length + stage - first] = "stage" + stage;
        return stages;
    }

    public static final class Blasting<K, V> extends LinkedHashMap<K, V> {

        public final int radius, width, height;
        private K origin;

        public Blasting(int radius, int width, int height) {
            this.radius = radius;
            this.width = width;
            this.height = height;
        }

        public static int edge(double offset, double trim) {
            return trim > 0 && offset <= trim ? -1 : trim > 0 && offset >= 1 - trim ? 1 : 0;
        }

        /** A block at (a, b) on the area's face from the origin. */
        public void put(K key, V value, int a, int b) {
            put(key, value);
            if (a == 0 && b == 0) origin = key;
        }

        public Blasting<K, V> only(Predicate<? super K> taken) {
            Blasting<K, V> blocks = new Blasting<>(radius, width, height);
            forEach((key, value) -> {
                if (taken.test(key)) blocks.put(key, value);
            });
            return blocks;
        }

        /** The origin alone, or all the blocks when the area lacks the origin. */
        public Map<K, V> origin() {
            return origin == null ? this : Collections.singletonMap(origin, get(origin));
        }

    }

    public static final class VeinTargets<K> extends LinkedHashMap<K, Object> {

        private final MiningPower.VeinBudget budget;
        private boolean harvested;

        public VeinTargets(int range, Blasting<?, ?> blasting) {
            int width = blasting == null ? 1 : blasting.width, height = blasting == null ? 1 : blasting.height;
            budget = new MiningPower.VeinBudget(MekaSuitConfig.toolVeinMiningMaxBlocks, range, width, height);
        }

        public int extraBlocks(int groups, int roots) {
            return budget.extraBlocks(groups, roots);
        }

        public long nextCost(double base, int distance) {
            return (long) Math.ceil(budget.nextEnergy(base, (double) distance * distance));
        }

        public void recordHarvested(boolean vein) {
            harvested = true;
            if (vein) budget.recordMined();
        }

        public Harvest.Result harvest(K position, Object target, long cost, long available, long reserved, Runnable harvest) {
            if (cost > available - reserved) return Harvest.Result.STOP;
            if (cost <= 0) return Harvest.Result.SKIP;
            harvested = false;
            put(position, target);
            try {
                harvest.run();
                return harvested ? Harvest.Result.MINED : Harvest.Result.SKIP;
            } finally {
                clear();
            }
        }

    }

}
