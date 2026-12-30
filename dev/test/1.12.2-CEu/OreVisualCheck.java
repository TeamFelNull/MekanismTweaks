// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import dev.felnull.mekanismtweaks.module.OreMiningWaves;
import dev.felnull.mekanismtweaks.module.OreVisualClusters;
import dev.felnull.mekanismtweaks.module.OreVisualOverlay;
import moremekasuitmodules.client.OreVisualEnhancementClientEvents;
import moremekasuitmodules.client.OreVisualScanClientCache;
import moremekasuitmodules.client.OreVisualScanClientCache.OreCluster;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.OreVisualScanServerCache.ScanResult;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.OreVisualScanTracker;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.ModuleAutomaticOreMiningUnit;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Ore Visual's clusters, outlines and veins are MoreMekaSuitModules' own, kept from scan to scan, in a time that suits a scan of 250000 ores. */
public class OreVisualCheck extends Machines {

    private static final String[] ORES = {"oreCoal", "oreIron", "oreGold"};

    private static int jump(Map<BlockPos, OreEntry> mined, int x, int y, int z, String ore) {
        return OreMiningWaves.jump(BlockPos.ORIGIN, mined, new OreEntry(new BlockPos(x, y, z), ore, ore.equals("oreGold") ? "Gold Ore" : "Iron Ore", 0));
    }

    public static void main(String[] args) throws Exception {
        setUp();
        Field instance = Minecraft.class.getDeclaredField("instance");
        unsafe.putObject(unsafe.staticFieldBase(instance), unsafe.staticFieldOffset(instance), unsafe.allocateInstance(Minecraft.class));
        Random random = new Random(5);
        for (int spread : new int[]{6, 12, 30}) {
            List<OreEntry> entries = ores(random, spread, 700);
            OreVisualScan scanned = Scans.of(entries);
            OreVisualOverlay.receive(Scans.sent(BlockPos.ORIGIN, scanned, null));
            check("The clusters in " + spread + " blocks are the same", sameClusters());
            check("Their outlines are the same", OreVisualScanClientCache.getClusters().stream().allMatch(cluster -> lines(cluster).equals(outline(cluster.positions))));

            Set<BlockPos> removed = new HashSet<>();
            for (int i = 0; i < 200; i++) removed.add(entries.get(random.nextInt(entries.size())).getPos());
            int half = 0;
            for (BlockPos pos : removed) if (half++ % 2 == 0) OreVisualScanClientCache.remove(pos);
            OreVisualScanClientCache.getClusters();
            half = 0;
            List<BlockPos> rest = new ArrayList<>();
            for (BlockPos pos : removed) if (half++ % 2 == 1) rest.add(pos);
            OreVisualScanClientCache.removeAll(rest);
            check("Removing " + removed.size() + " leaves the others, clustered as anew", sameClusters() && OreVisualOverlay.clusters.entries().size() == entries.size() - removed.size());

            Map<Set<BlockPos>, OreCluster> before = new HashMap<>();
            for (OreCluster cluster : OreVisualScanClientCache.getClusters()) before.put(cluster.positions, cluster);
            Map<BlockPos, OreVisualClusters.Scan> shown = new HashMap<>();
            for (OreCluster cluster : before.values()) for (BlockPos pos : cluster.positions) shown.put(pos, ((OreVisualClusters.Shown) cluster).nin$scan());
            List<OreEntry> next = new ArrayList<>(OreVisualOverlay.clusters.entries());
            for (int i = 0; i < 50; i++) next.remove(random.nextInt(next.size()));
            for (OreEntry entry : ores(random, spread, 100)) if (next.stream().noneMatch(known -> known.getPos().equals(entry.getPos()))) next.add(entry);
            Thread.sleep(2);
            OreVisualOverlay.receive(Scans.sent(BlockPos.ORIGIN, Scans.of(next), scanned));
            check("The next scan's clusters are the same", OreVisualOverlay.clusters.entries().size() == next.size() && sameClusters());
            check("Those that did not change are kept", OreVisualScanClientCache.getClusters().stream().allMatch(cluster -> !before.containsKey(cluster.positions)
                    || before.get(cluster.positions).displayName.equals(cluster.displayName) == (before.get(cluster.positions) == cluster)));
            check("Only new ones appear with the scan", OreVisualScanClientCache.getClusters().stream().allMatch(cluster -> {
                long first = ((OreVisualClusters.Shown) cluster).nin$scan().time;
                return cluster.positions.stream().noneMatch(shown::containsKey) || cluster.positions.stream().anyMatch(pos -> shown.containsKey(pos) && shown.get(pos).time == first)
                        || cluster.positions.stream().filter(shown::containsKey).allMatch(pos -> before.values().stream().anyMatch(old -> old.positions.contains(pos) && !old.displayName.equals(cluster.displayName)));
            }));
            Set<OreCluster> inRegions = new HashSet<>();
            for (OreVisualClusters.Region region : OreVisualOverlay.clusters.regions()) inRegions.addAll(region.clusters);
            check("The regions hold them all", inRegions.equals(new HashSet<>(OreVisualScanClientCache.getClusters())));
        }

        List<OreEntry> entries = ores(random, 9, 900);
        Constructor<ScanResult> constructor = ScanResult.class.getDeclaredConstructor(long.class, int.class, long.class, BlockPos.class, int.class, List.class);
        constructor.setAccessible(true);
        ScanResult scan = constructor.newInstance(1L, 0, 0L, BlockPos.ORIGIN, 64, new ArrayList<>());
        ((OreVisualScan.Lookup) scan).nin$scan(Scans.of(entries));
        Method remove = ScanResult.class.getDeclaredMethod("remove", BlockPos.class);
        remove.setAccessible(true);
        Method find = Arrays.stream(ModuleAutomaticOreMiningUnit.class.getDeclaredMethods()).filter(method -> method.getName().equals("findScannedOreVeinCandidates")).findFirst().get();
        find.setAccessible(true);
        World world = (World) unsafe.allocateInstance(TestWorld.class);
        unsafe.putBoolean(world, unsafe.objectFieldOffset(World.class.getField("isRemote")), true); // Sends no lightning.
        boolean same = true;
        for (int i = 0; i < 40; i++) {
            OreEntry mined = entries.remove(random.nextInt(entries.size())), seed = entries.get(random.nextInt(entries.size()));
            remove.invoke(scan, mined.getPos());
            Map<BlockPos, Object> candidates = new LinkedHashMap<>();
            find.invoke(new ModuleAutomaticOreMiningUnit(), world, seed, 50, scan, candidates);
            same &= new ArrayList<>(candidates.keySet()).equals(vein(entries, seed, 50));
            if (i % 10 == 9) same &= new HashSet<>(((OreVisualScan.Lookup) scan).nin$between(BlockPos.ORIGIN, -1, 64)).equals(entries.stream().filter(entry -> entry.getPos().distanceSq(BlockPos.ORIGIN) > 1).collect(Collectors.toSet()));
        }
        check("Automatic Ore Mining finds the same veins as blocks are mined", same);

        checkShorterDelay();
        BlockPos middle = new BlockPos(3, 50, -5);
        List<OreEntry> between = Scans.of(entries).between(middle, 4, 40);
        List<OreEntry> expected = entries.stream().filter(entry -> entry.getPos().distanceSq(middle) > 16 && entry.getPos().distanceSq(middle) <= 1600).collect(Collectors.toList());
        check("A wave lists its " + expected.size() + " ores the nearest first", !expected.isEmpty() && between.size() == expected.size() && new HashSet<>(between).equals(new HashSet<>(expected))
                && IntStream.range(1, between.size()).allMatch(i -> between.get(i - 1).getPos().distanceSq(middle) <= between.get(i).getPos().distanceSq(middle)));
        checkUnsentChunk();
        GabaAna.setNeighborRange(2);
        Map<BlockPos, OreEntry> wave = new HashMap<>();
        for (BlockPos pos : new BlockPos[]{new BlockPos(100, 20, 0), new BlockPos(101, 21, 1)}) wave.put(pos, new OreEntry(pos, "oreGold", "Gold Ore", 0));
        check("The first ore of a vein is a jump from the player", jump(new HashMap<>(), 100, 20, 0, "oreGold") == 100 && jump(wave, 90, 20, 3, "oreGold") == 90 && jump(wave, 104, 21, 1, "oreGold") == 104);
        check("The others are one from the nearest of their vein", jump(wave, 102, 22, 0, "oreGold") == 1 && jump(wave, 103, 21, 1, "oreGold") == 2);
        check("Another ore beside starts a vein of its own", jump(wave, 102, 22, 0, "oreIron") == 102);
        check("The player may be nearer, but no jump is below 1", jump(wave, 3, 0, 0, "oreGold") == 3 && jump(wave, 0, 0, 0, "oreGold") == 1);
        MekanismTweaks.veinSizePerRange = 16;
        check("Mining 256 a scan takes 80 J, up to 821 J for the last", Math.abs(MiningPower.veinEnergy(10, 256, 1, 1) - 80) < 1e-9 && Math.round(MiningPower.veinEnergy(10, 256, 256, 1)) == 821);

        entries = ores(random, 256, 250000);
        entries.sort(java.util.Comparator.comparingDouble(entry -> entry.getPos().distanceSq(BlockPos.ORIGIN)));
        for (int run = 0; run < 2; run++) {
            long started = System.nanoTime();
            OreVisualScan scanned = Scans.of(entries);
            OreVisualOverlay.receive(Scans.sent(BlockPos.ORIGIN, scanned, null));
            long updated = System.nanoTime();
            for (int i = 0; i < 256; i++) OreVisualScanClientCache.remove(entries.get(i).getPos());
            int clusters = OreVisualScanClientCache.getClusters().size();
            long cleared = System.nanoTime();
            for (OreCluster cluster : OreVisualScanClientCache.getClusters()) ((OreVisualClusters.Shown) cluster).nin$outline();
            long outlined = System.nanoTime();
            int[] count = new int[1];
            for (OreCluster cluster : OreVisualScanClientCache.getClusters()) ((OreVisualClusters.Shown) cluster).nin$outline().forEach((a, b, c, d, e, f) -> count[0]++);
            long drawn = System.nanoTime();
            scan = constructor.newInstance(1L, 0, 0L, BlockPos.ORIGIN, 256, new ArrayList<>());
            ((OreVisualScan.Lookup) scan).nin$scan(scanned);
            for (int i = 0; i < 256; i++) {
                find.invoke(new ModuleAutomaticOreMiningUnit(), world, entries.get(i), 256, scan, new LinkedHashMap<>());
                remove.invoke(scan, entries.get(i).getPos());
            }
            long mined = System.nanoTime();
            System.out.printf("%d ores, %d clusters, %d edges: update %.0f ms, removing 256 %.1f ms, outlines %.0f ms, reading them %.0f ms, looking 256 veins up %.0f ms%n",
                    entries.size(), clusters, count[0], (updated - started) / 1e6, (cleared - updated) / 1e6, (outlined - cleared) / 1e6, (drawn - outlined) / 1e6, (mined - drawn) / 1e6);
            started = System.nanoTime();
            OreVisualScan next = Scans.of(entries.subList(256, entries.size()));
            long made = System.nanoTime();
            OreVisualOverlay.receive(Scans.sent(BlockPos.ORIGIN, next, scanned));
            started = made;
            System.out.printf("  the next scan %.0f ms%n", (System.nanoTime() - started) / 1e6);
            started = System.nanoTime();
            clusters(entries);
            System.out.printf("  one clustering as before %.0f ms%n", (System.nanoTime() - started) / 1e6);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static final class TimedWorld extends TestWorld {

        private long time;

        @Override
        public long getTotalWorldTime() {
            return time;
        }

    }

    /** The client has an empty chunk in place of one the server has not sent. */
    private static void checkUnsentChunk() throws Exception {
        Minecraft minecraft = Minecraft.getMinecraft();
        WorldClient before = minecraft.world;
        minecraft.world = (UnsentWorld) unsafe.allocateInstance(UnsentWorld.class);
        try {
            check("Ores in a chunk not sent are not gone", !OreVisualEnhancementClientEvents.isRemovedClientSide(new OreEntry(BlockPos.ORIGIN, "oreIron", "Iron Ore", 0)));
            ((UnsentWorld) minecraft.world).sent = true;
            check("Those the client sees as air are", OreVisualEnhancementClientEvents.isRemovedClientSide(new OreEntry(BlockPos.ORIGIN, "oreIron", "Iron Ore", 0)));
        } finally {
            minecraft.world = before;
        }
    }

    private static final class UnsentWorld extends WorldClient {

        private boolean sent;

        private UnsentWorld() {
            super(null, null, 0, null, null);
        }

        @Override
        protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
            return allowEmpty || sent;
        }

        @Override
        public IBlockState getBlockState(BlockPos pos) {
            return Blocks.AIR.getDefaultState();
        }

    }

    /** A delay of a second chosen in the middle of one of a minute. */
    private static void checkShorterDelay() throws Exception {
        TimedWorld world = (TimedWorld) unsafe.allocateInstance(TimedWorld.class);
        unsafe.putObject(world, unsafe.objectFieldOffset(World.class.getDeclaredField("provider")), new WorldProviderSurface());
        EntityPlayerMP player = (EntityPlayerMP) unsafe.allocateInstance(EntityPlayerMP.class);
        unsafe.putObject(player, unsafe.objectFieldOffset(Entity.class.getDeclaredField("entityUniqueID")), UUID.randomUUID());
        player.world = world;
        List<Integer> scans = new ArrayList<>();
        for (int tick = 0; tick < 700; tick++) {
            world.time = tick;
            if (OreVisualScanTracker.shouldScan(player, tick < 300 ? 1200 : tick < 330 ? 20 : 1200)) scans.add(tick);
        }
        check("A shorter delay chosen at 300 scans again at 320, and a longer one leaves the next: " + scans, scans.equals(Arrays.asList(200, 320, 340)));
    }

    private static List<OreEntry> ores(Random random, int spread, int count) {
        Map<BlockPos, OreEntry> ores = new LinkedHashMap<>();
        while (ores.size() < count) {
            String ore = ORES[random.nextInt(ORES.length)];
            BlockPos pos = new BlockPos(random.nextInt(spread * 2) - spread, random.nextInt(Math.min(100, spread * 2)), random.nextInt(spread * 2) - spread);
            for (int i = random.nextInt(8); i >= 0 && ores.size() < count; i--) {
                if (pos.getY() >= 0) ores.putIfAbsent(pos, new OreEntry(pos, ore, ore, ore.hashCode()));
                pos = pos.offset(EnumFacing.VALUES[random.nextInt(6)]);
            }
        }
        return new ArrayList<>(ores.values());
    }

    private static boolean sameClusters() {
        List<OreCluster> clusters = OreVisualScanClientCache.getClusters();
        Collection<Set<BlockPos>> expected = clusters(OreVisualOverlay.clusters.entries());
        return clusters.size() == expected.size() && clusters.stream().map(cluster -> cluster.positions).collect(Collectors.toSet()).equals(new HashSet<>(expected));
    }

    /** As OreVisualScanClientCache.rebuildClusters, from the first entry left. */
    private static Collection<Set<BlockPos>> clusters(List<OreEntry> entries) {
        Map<BlockPos, OreEntry> remaining = new LinkedHashMap<>();
        for (OreEntry entry : entries) remaining.put(entry.getPos(), entry);
        List<Set<BlockPos>> clusters = new ArrayList<>();
        while (!remaining.isEmpty()) {
            OreEntry seed = remaining.values().iterator().next();
            remaining.remove(seed.getPos());
            Set<BlockPos> cluster = new HashSet<>();
            cluster.add(seed.getPos());
            ArrayDeque<BlockPos> queue = new ArrayDeque<>(cluster);
            while (!queue.isEmpty()) {
                BlockPos pos = queue.removeFirst();
                for (BlockPos neighbor : Arrays.asList(pos.north(), pos.south(), pos.east(), pos.west(), pos.up(), pos.down())) {
                    OreEntry entry = remaining.get(neighbor);
                    if (entry == null || !entry.getOreName().equals(seed.getOreName())) continue;
                    remaining.remove(neighbor);
                    cluster.add(neighbor);
                    queue.add(neighbor);
                }
            }
            clusters.add(cluster);
        }
        return clusters;
    }

    /** As OreVisualEnhancementRenderer.drawClusterOutline: an edge between two faces the same way is left out. */
    private static Set<String> outline(Set<BlockPos> positions) {
        Set<String> edges = new HashSet<>();
        for (BlockPos pos : positions)
            for (EnumFacing side : EnumFacing.VALUES) {
                if (positions.contains(pos.offset(side))) continue;
                int axis = side.getAxis().ordinal(), far = side.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? 1 : 0, a = (axis + 1) % 3, b = (axis + 2) % 3;
                for (int[] corners : new int[][]{{0, 0, 1, 0}, {1, 0, 1, 1}, {0, 1, 1, 1}, {0, 0, 0, 1}}) {
                    int[] from = {pos.getX(), pos.getY(), pos.getZ()}, to = from.clone();
                    from[axis] += far;
                    to[axis] += far;
                    from[a] += corners[0];
                    from[b] += corners[1];
                    to[a] += corners[2];
                    to[b] += corners[3];
                    String edge = axis + Arrays.toString(from) + Arrays.toString(to);
                    if (!edges.add(edge)) edges.remove(edge);
                }
            }
        Set<String> lines = new TreeSet<>();
        for (String edge : edges) lines.add(edge.substring(1));
        return lines;
    }

    private static Set<String> lines(OreCluster cluster) {
        Set<String> lines = new TreeSet<>();
        ((OreVisualClusters.Shown) cluster).nin$outline().forEach((x1, y1, z1, x2, y2, z2) -> lines.add(Arrays.toString(new int[]{x1, y1, z1}) + Arrays.toString(new int[]{x2, y2, z2})));
        return lines;
    }

    /** Within 2 blocks, the default neighbor range, the nearest first and those as near in the order of BlockPos.getAllInBox. */
    private static List<BlockPos> around(BlockPos pos) {
        List<BlockPos> around = new ArrayList<>();
        for (int distance = 1; distance <= 12; distance++)
            for (int z = -2; z <= 2; z++) for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) if (x * x + y * y + z * z == distance) around.add(pos.add(x, y, z));
        return around;
    }

    private static List<BlockPos> vein(List<OreEntry> entries, OreEntry seed, int limit) {
        Map<BlockPos, OreEntry> remaining = new HashMap<>();
        for (OreEntry entry : entries) if (entry.getOreName().equals(seed.getOreName())) remaining.put(entry.getPos(), entry);
        Set<BlockPos> queued = new LinkedHashSet<>();
        queued.add(seed.getPos());
        List<BlockPos> frontier = new ArrayList<>(queued), vein = new ArrayList<>();
        for (int i = 0; i < frontier.size() && vein.size() < limit; i++) {
            BlockPos pos = frontier.get(i);
            vein.add(pos);
            for (BlockPos next : around(pos)) if (remaining.containsKey(next) && queued.add(next)) frontier.add(next);
        }
        return vein;
    }

}
