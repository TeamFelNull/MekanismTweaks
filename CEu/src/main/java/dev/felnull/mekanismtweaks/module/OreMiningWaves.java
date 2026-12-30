package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.Lightning;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.OreVisualScanServerCache.ScanResult;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.AutomaticOreMiningTracker.MineState;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;

/** The waves of Automatic Ore Mining a player has out, one a scan and each as if the only one, for scans that come before the last wave is done. */
public final class OreMiningWaves {

    private static int neighborRange = -1;
    private static BlockPos[] neighborOffsets;

    private final List<Wave> waves = new ArrayList<>();
    private final Map<BlockPos, OreEntry> mined = new LinkedHashMap<>();
    private long lastScan;
    private Wave ticking;

    public void tick(EntityPlayerMP player, ScanResult latest, Consumer<ScanResult> tickWave) {
        if (latest.getSequence() > lastScan) {
            lastScan = latest.getSequence();
            waves.add(new Wave(latest, this));
        }
        bring(player, () -> {
            try {
                for (Wave wave : waves) {
                    ((OreVisualScan.Lookup) wave.scan).nin$follow((OreVisualScan.Lookup) latest);
                    ticking = wave;
                    tickWave.accept(wave.scan);
                }
            } finally {
                ticking = null;
            }
        });
        waves.removeIf(wave -> wave.state.hasCompleted(wave.scan.getSequence()));
        strike(player);
    }

    /** That of the wave ticking, which all the module does then goes to, or null. */
    public MineState ticking() {
        return ticking == null ? null : ticking.state;
    }

    /** Gives what the waves mined so far. The last scan's starts over if the module goes on. */
    public void cancel(EntityPlayerMP player) {
        bring(player, () -> {
            for (Wave wave : waves) {
                wave.state.complete(player, wave.scan.getSequence());
                if (wave.scan.getSequence() == lastScan) lastScan--;
            }
        });
        waves.clear();
    }

    /** All the waves leave, and what the blocks themselves do, appears at the player merged. */
    private static void bring(EntityPlayerMP player, Runnable action) {
        AtomicDisassemblerDrops drops = AtomicDisassemblerDrops.at(player);
        try {
            drops.gather(() -> {
                action.run();
                return true;
            });
        } finally {
            drops.flush();
        }
    }

    public void clear() {
        waves.clear();
    }

    public void mined(BlockPos pos, OreEntry ore) {
        ticking.mined.put(pos, ore);
        if (ore != null) mined.put(pos, ore);
    }

    /** How many a wave mined so far, as the vein all it mines counts as. */
    public int count() {
        return ticking.mined.size();
    }

    /** The jump to an ore from the nearest of its vein the wave mined, or from the player to the first of the vein. */
    public int jump(EntityPlayerMP player, OreEntry ore) {
        return jump(new BlockPos(player), ticking.mined, ore);
    }

    public static int jump(BlockPos player, Map<BlockPos, OreEntry> mined, OreEntry ore) {
        int nearest = Integer.MAX_VALUE;
        for (BlockPos beside : neighbors(ore.getPos())) {
            if (isSameOre(ore, mined.get(beside))) nearest = Math.min(nearest, distance(beside, ore.getPos()));
            if (nearest == 1) return 1;
        }
        return Math.max(1, Math.min(nearest, distance(player, ore.getPos())));
    }

    private static boolean isSameOre(OreEntry ore, OreEntry other) {
        return other != null && other.getOreName().equals(ore.getOreName()) && other.getDisplayName().equals(ore.getDisplayName());
    }

    private static int distance(BlockPos from, BlockPos to) {
        return MiningPower.chebyshevDistance(to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ());
    }

    /** Those that form a vein with it as for the tool's own veins, the nearest first. */
    public static Iterable<BlockPos> neighbors(BlockPos pos) {
        int range = GabaAna.neighborRange();
        if (range != neighborRange) {
            int reach = Math.max(1, range);
            neighborOffsets = StreamSupport.stream(BlockPos.getAllInBox(-reach, -reach, -reach, reach, reach, reach).spliterator(), false)
                    .filter(offset -> range > 0 ? !offset.equals(BlockPos.ORIGIN) : offset.distanceSq(BlockPos.ORIGIN) == 1)
                    .sorted(Comparator.comparingDouble(offset -> offset.distanceSq(BlockPos.ORIGIN))).toArray(BlockPos[]::new);
            neighborRange = range;
        }
        BlockPos[] offsets = neighborOffsets;
        return () -> new Iterator<BlockPos>() {

            private int next;

            @Override
            public boolean hasNext() {
                return next < offsets.length;
            }

            @Override
            public BlockPos next() {
                return pos.add(offsets[next++]);
            }

        };
    }

    /** From the player to the nearest ore of each vein mined and on from ore to ore, and on those alone. */
    private void strike(EntityPlayerMP player) {
        if (mined.isEmpty()) return;
        Lightning lightning = new Lightning();
        ArrayDeque<OreEntry> queue = new ArrayDeque<>();
        while (!mined.isEmpty()) {
            OreEntry first = mined.remove(mined.keySet().iterator().next());
            lightning.addFrom(player, Lightning.center(first.getPos()), first.getColor());
            queue.add(first);
            boolean alone = true;
            while (!queue.isEmpty()) {
                OreEntry ore = queue.remove();
                BlockPos pos = ore.getPos();
                for (BlockPos beside : neighbors(pos)) {
                    OreEntry next = mined.get(beside);
                    if (!isSameOre(ore, next)) continue;
                    mined.remove(beside);
                    lightning.link(pos, next.getPos(), next.getColor());
                    queue.add(next);
                    alone = false;
                }
                if (alone) lightning.link(pos, pos, ore.getColor());
                alone = false;
            }
        }
        lightning.send(player);
    }

    private static final class Wave {

        private final ScanResult scan;
        private final MineState state = new MineState();
        private final Map<BlockPos, OreEntry> mined = new HashMap<>();

        private Wave(ScanResult scan, OreMiningWaves waves) {
            this.scan = scan;
            ((Holder) state).nin$waves(waves);
        }

    }

    /** A player's, kept with what MoreMekaSuitModules keeps, and with each wave's own. */
    public interface Holder {

        OreMiningWaves nin$waves();

        void nin$waves(OreMiningWaves waves);

    }

    /** How many times as much each scan mines, for delays below 0. */
    public interface Scanner {

        int nin$miningPerScan();

    }

}
