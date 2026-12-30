package dev.felnull.mekanismtweaks.misc;

import net.minecraft.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Shares the particle limit among the block variants broken in a vein. */
public final class AtomicDisassemblerParticles {

    public static final int MAX_LIMIT = 16384;
    public static final int DEFAULT_LIMIT = Math.min(4096, MAX_LIMIT);
    private static final int PARTICLES_PER_BLOCK = 64;

    private final Map<Block, int[]> counts = new IdentityHashMap<>();
    private int kinds;
    private long blocks;

    public void add(Block block, int metadata) {
        int[] variants = counts.computeIfAbsent(block, key -> new int[16]);
        if (variants[metadata & 15]++ == 0) kinds++;
        blocks++;
    }

    public void send(int limit, BiConsumer<Integer, Integer> send) {
        int budget = (int) Math.min(limit, Math.round(PARTICLES_PER_BLOCK * Math.cbrt(blocks)));
        if (kinds == 0 || budget <= 0) return;
        boolean even = blocks == kinds || budget <= (long) PARTICLES_PER_BLOCK * kinds;
        long divisor = even ? kinds : blocks - kinds;
        int base = even ? 0 : PARTICLES_PER_BLOCK;
        int remainder = budget - base * kinds;
        int assigned = 0;
        List<Share> shares = new ArrayList<>(kinds);
        for (Map.Entry<Block, int[]> entry : counts.entrySet()) {
            int blockId = Block.getIdFromBlock(entry.getKey());
            int[] variants = entry.getValue();
            for (int meta = 0; meta < variants.length; meta++) {
                int count = variants[meta];
                if (count == 0) continue;
                long amount = even ? budget : (long) remainder * (count - 1);
                int particles = base + (int) (amount / divisor);
                assigned += particles;
                shares.add(new Share(blockId + (meta << 12), count, particles, amount % divisor));
            }
        }
        if (assigned < budget) {
            shares.sort(Comparator.comparingLong((Share share) -> share.fraction).thenComparingInt(share -> share.blocks).reversed());
            for (int i = 0; i < budget - assigned; i++) shares.get(i).particles++;
        }
        for (Share share : shares) if (share.particles > 0) send.accept(share.state, share.particles);
    }

    private static final class Share {

        private final int state, blocks;
        private final long fraction;
        private int particles;

        private Share(int state, int blocks, int particles, long fraction) {
            this.state = state;
            this.blocks = blocks;
            this.particles = particles;
            this.fraction = fraction;
        }

    }

}
