package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import dev.felnull.mekanismtweaks.module.mixin.mekasuit.OreClusterParts;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import moremekasuitmodules.client.OreVisualScanClientCache.OreCluster;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Ore Visual's clusters as MoreMekaSuitModules makes them, kept from scan to scan, for scans of hundreds of thousands of ores. */
public final class OreVisualClusters {

    private static final int REGION_BITS = 6;

    private final List<OreCluster> clusters;
    private final Long2ObjectMap<OreCluster> byPosition = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectMap<Region> regions = new Long2ObjectOpenHashMap<>();
    private final Set<BlockPos> gone = new HashSet<>();
    private OreVisualScan scanned = new OreVisualScan(); // As the server has it.
    private int changes;

    public OreVisualClusters(List<OreCluster> clusters) {
        this.clusters = clusters;
    }

    public Iterable<Region> regions() {
        return regions.values();
    }

    /** Takes in what changed since the last scan. What was gone here and the server has yet is shown again if it is back. */
    public void scan(OreVisualScan.Message message, Scan scan, Predicate<OreEntry> isGone) {
        List<OreEntry> added = new ArrayList<>();
        Set<BlockPos> removed = new HashSet<>();
        if (message.whole) {
            for (OreVisualScan.Section section : scanned.sections()) for (OreEntry ore : section.ores()) removed.add(ore.getPos());
            scanned = new OreVisualScan();
        }
        for (OreVisualScan.Section section : message.changed) {
            OreVisualScan.Section before = scanned.section(section.key());
            if (before != null) for (OreEntry ore : before.ores()) removed.add(ore.getPos());
            scanned.set(section);
            for (OreEntry ore : section.ores()) {
                removed.remove(ore.getPos());
                OreCluster known = byPosition.get(ore.getPos().toLong());
                if (known == null || !((OreClusterParts) known).callMatches(ore)) added.add(ore);
            }
        }
        for (Iterator<BlockPos> positions = gone.iterator(); positions.hasNext(); ) {
            OreEntry ore = scanned.at(positions.next());
            if (ore != null && isGone.test(ore)) continue;
            positions.remove();
            if (ore != null && !byPosition.containsKey(ore.getPos().toLong())) added.add(ore);
        }
        change(removed, added, scan);
    }

    /** Takes the positions out, as the client sees them gone. */
    public void remove(Set<BlockPos> removed) {
        gone.addAll(removed);
        change(removed, Collections.emptyList(), null);
    }

    /** All those shown. */
    public List<OreEntry> entries() {
        List<OreEntry> entries = new ArrayList<>(byPosition.size());
        for (OreVisualScan.Section section : scanned.sections()) for (OreEntry ore : section.ores()) if (!gone.contains(ore.getPos())) entries.add(ore);
        return entries;
    }

    /** Makes only the clusters the positions are in or beside anew, as they may have come apart or together. */
    private void change(Set<BlockPos> removed, List<OreEntry> added, Scan scan) {
        Set<OreCluster> changed = new HashSet<>();
        for (BlockPos pos : removed) {
            OreCluster known = byPosition.get(pos.toLong());
            if (known != null) changed.add(known);
        }
        Set<BlockPos> remade = new HashSet<>(removed);
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (OreEntry ore : added) {
            remade.add(ore.getPos());
            OreCluster known = byPosition.get(ore.getPos().toLong());
            if (known != null) changed.add(known);
            for (EnumFacing side : EnumFacing.VALUES) {
                OreCluster cluster = byPosition.get(neighbor.setPos(ore.getPos()).move(side).toLong());
                if (cluster != null && ((OreClusterParts) cluster).callMatches(ore)) changed.add(cluster);
            }
        }
        if (changed.isEmpty() && added.isEmpty()) return;
        changes++;

        List<OreEntry> left = new ArrayList<>(added);
        for (OreCluster cluster : changed)
            for (BlockPos pos : cluster.positions)
                if (!remade.contains(pos)) left.add(new OreEntry(pos, ((OreClusterParts) cluster).getOreName(), cluster.displayName, cluster.color));
        replace(changed, left, scan);
    }

    public void clear() {
        clusters.clear();
        byPosition.clear();
        for (Region region : regions.values()) region.release();
        regions.clear();
        scanned = new OreVisualScan();
        gone.clear();
        changes++;
    }

    public int changes() {
        return changes;
    }

    private void replace(Set<OreCluster> changed, List<OreEntry> entries, Scan scan) {
        if (!changed.isEmpty()) clusters.removeIf(changed::contains);
        for (OreCluster cluster : changed) {
            Region region = region(cluster);
            region.clusters.remove(cluster);
            region.changed = true;
        }
        add(entries, scan);
        for (OreCluster cluster : changed) for (BlockPos pos : cluster.positions) byPosition.remove(pos.toLong(), cluster);
    }

    /** Adds the clusters of the entries, in the order of their first entries. One grown or cut from known ones stays as they were shown. */
    private void add(List<OreEntry> entries, Scan scan) {
        Long2ObjectMap<OreEntry> remaining = new Long2ObjectOpenHashMap<>(entries.size());
        for (OreEntry entry : entries) remaining.put(entry.getPos().toLong(), entry);

        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (OreEntry seed : entries) {
            if (remaining.remove(seed.getPos().toLong()) == null) continue;
            OreCluster cluster = OreClusterParts.create(seed);
            OreClusterParts parts = (OreClusterParts) cluster;
            Scan first = scan;
            queue.add(seed.getPos());
            while (!queue.isEmpty()) {
                BlockPos pos = queue.remove();
                OreCluster known = byPosition.put(pos.toLong(), cluster);
                if (known != null && parts.callMatches(new OreEntry(pos, ((OreClusterParts) known).getOreName(), known.displayName, known.color))) {
                    Scan shown = ((Shown) known).nin$scan();
                    if (first == null || shown.time < first.time) first = shown;
                }
                for (EnumFacing side : EnumFacing.VALUES) {
                    long key = neighbor.setPos(pos).move(side).toLong();
                    OreEntry entry = remaining.get(key);
                    if (entry == null || !parts.callMatches(entry)) continue;
                    remaining.remove(key);
                    parts.callAdd(entry);
                    queue.add(entry.getPos());
                }
            }
            parts.callFinish();
            ((Shown) cluster).nin$scan(first);
            clusters.add(cluster);
            Region region = region(cluster);
            region.clusters.add(cluster);
            region.changed = true;
        }
    }

    private Region region(OreCluster cluster) {
        BlockPos pos = new BlockPos(cluster.center);
        int x = pos.getX() >> REGION_BITS, y = pos.getY() >> REGION_BITS, z = pos.getZ() >> REGION_BITS;
        return regions.computeIfAbsent(new BlockPos(x, y, z).toLong(), key -> new Region(new BlockPos(x << REGION_BITS, y << REGION_BITS, z << REGION_BITS)));
    }

    /** The scan that found a cluster, whose wave shows it. */
    public static final class Scan {

        public final long time;
        public final BlockPos center;

        public Scan(long time, BlockPos center) {
            this.time = time;
            this.center = center;
        }

    }

    /** The clusters of a part of the world, which are sent to the GPU together. */
    public static final class Region {

        public final BlockPos origin;
        public final Set<OreCluster> clusters = new LinkedHashSet<>();
        public boolean changed;
        OreVisualOverlay.Buffers buffers;

        private Region(BlockPos origin) {
            this.origin = origin;
        }

        void release() {
            if (buffers != null) buffers.delete();
            buffers = null;
            changed = true;
        }

    }

    /** The edges around a cluster's flat faces, which stay the same from frame to frame. */
    public static final class Outline {

        private static final int X = 0, Y = 1, Z = 2;

        private final int minX, minY, minZ;
        private final long[] edges; // Each a block long: x << 32 | z << 12 | y << 2 | axis, from the least corner.

        public Outline(Set<BlockPos> positions) {
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            for (BlockPos pos : positions) {
                minX = Math.min(minX, pos.getX());
                minY = Math.min(minY, pos.getY());
                minZ = Math.min(minZ, pos.getZ());
            }
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;

            LongOpenHashSet[] faces = {new LongOpenHashSet(), new LongOpenHashSet(), new LongOpenHashSet()}; // By the axis they face, as an edge between two flat faces is not drawn.
            BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
            for (BlockPos pos : positions) {
                for (EnumFacing side : EnumFacing.VALUES) {
                    if (positions.contains(neighbor.setPos(pos).move(side))) continue;
                    boolean far = side.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE;
                    int x = pos.getX() - minX, y = pos.getY() - minY, z = pos.getZ() - minZ;
                    switch (side.getAxis()) {
                        case X:
                            square(faces[X], far ? x + 1 : x, y, z, Y, Z);
                            break;
                        case Y:
                            square(faces[Y], x, far ? y + 1 : y, z, X, Z);
                            break;
                        default:
                            square(faces[Z], x, y, far ? z + 1 : z, X, Y);
                    }
                }
            }
            LongOpenHashSet all = faces[X];
            all.addAll(faces[Y]);
            all.addAll(faces[Z]);
            edges = all.toLongArray();
        }

        private static void square(LongOpenHashSet edges, int x, int y, int z, int a, int b) {
            toggle(edges, edge(x, y, z, a));
            toggle(edges, edge(x, y, z, b));
            toggle(edges, edge(b == X ? x + 1 : x, b == Y ? y + 1 : y, b == Z ? z + 1 : z, a));
            toggle(edges, edge(a == X ? x + 1 : x, a == Y ? y + 1 : y, a == Z ? z + 1 : z, b));
        }

        private static void toggle(LongOpenHashSet edges, long edge) {
            if (!edges.add(edge)) edges.remove(edge);
        }

        private static long edge(int x, int y, int z, int axis) {
            return (long) x << 32 | (long) z << 12 | y << 2 | axis;
        }

        public void forEach(Line lines) {
            for (long edge : edges) {
                int x = minX + (int) (edge >> 32), y = minY + (int) (edge >> 2 & 0x3FF), z = minZ + (int) (edge >> 12 & 0xFFFFF), axis = (int) (edge & 3);
                lines.draw(x, y, z, axis == X ? x + 1 : x, axis == Y ? y + 1 : y, axis == Z ? z + 1 : z);
            }
        }

        public interface Line {

            void draw(int x1, int y1, int z1, int x2, int y2, int z2);

        }

    }

    /** What is kept with a cluster to show it. */
    public interface Shown {

        Outline nin$outline();

        Scan nin$scan();

        void nin$scan(Scan scan);

    }

}
