package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.ClientSettings;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MinecraftUtil;
import mekanism.api.Coord4D;
import mekanism.common.OreDictCache;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;
import java.util.function.ObjIntConsumer;
import java.util.function.ObjDoubleConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

/** GabaAna's settings are each client's own: the client tells the server its own at login and when it changes them, and the server searches a vein by its miner's. */
public class GabaAna {

    public static final int MAX_NEIGHBOR_RANGE = Byte.MAX_VALUE;

    private static final int SECTION_INDEX_DEPTH = 4, SECTION_INDEX_TILE = 1 << SECTION_INDEX_DEPTH;
    private static final Pattern ORE_WORD_BOUNDARY = Pattern.compile("(?=[A-Z])");
    private static final List<int[]> NEIGHBOR_DIRECTIONS = neighborDirections();
    private static final Map<Integer, WeakReference<Neighbors>> neighborCache = new HashMap<>();
    private static final ThreadLocal<EntityPlayer> miner = new ThreadLocal<>(); // Whose vein the Atomic Disassembler is searching.
    private static final ThreadLocal<Harvest> harvesting = new ThreadLocal<>();
    private static final ThreadLocal<VeinProfile> profiling = new ThreadLocal<>();
    private static volatile Neighbors neighbors = cachedNeighbors(2); // The server's, the same for every miner.

    public final boolean disassembler, vein, expansion, depthFirst, gather;
    public final int particleLimit;
    public final boolean selectiveBlasting, selectiveVeinBlasting, blastingZeroHardness; // Meka-Tool's Blasting, kept while GabaAna is disabled.
    public final double blastingTrim;
    private GabaAna withoutGabaAna;

    private GabaAna(boolean disassembler, boolean vein, boolean expansion, boolean depthFirst, boolean gather, int particleLimit,
                    boolean selectiveBlasting, boolean selectiveVeinBlasting, boolean blastingZeroHardness, double blastingTrim) {
        this.disassembler = disassembler;
        this.vein = vein;
        this.expansion = expansion;
        this.depthFirst = depthFirst;
        this.gather = gather;
        this.particleLimit = Math.max(0, Math.min(AtomicDisassemblerParticles.MAX_LIMIT, particleLimit));
        this.selectiveBlasting = selectiveBlasting;
        this.selectiveVeinBlasting = selectiveVeinBlasting;
        this.blastingZeroHardness = blastingZeroHardness;
        this.blastingTrim = Math.max(0, Math.min(0.5, blastingTrim));
    }

    boolean expands(boolean extended) {
        return extended && disassembler && expansion;
    }

    public static void setNeighborRange(int range) {
        neighbors = cachedNeighbors(Math.max(0, Math.min(MAX_NEIGHBOR_RANGE, range)));
    }

    public static int neighborRange() {
        return neighbors.range;
    }

    /** The settings of player as its client told, or this side's own. */
    public static GabaAna of(EntityPlayer player) {
        GabaAna told = ClientSettings.of(player).view(GabaAna.class, GabaAna::from);
        return MekanismTweaks.enableGabaAna ? told : told.withoutGabaAna();
    }

    private static GabaAna from(ClientSettings client) {
        return new GabaAna(client.getBoolean("gabaAnaDisassembler"), client.getBoolean("gabaAnaVein"), client.getBoolean("gabaAnaExpansion"),
                client.getBoolean("gabaAnaDepthFirst"), client.getBoolean("gabaAnaGather"), client.getInt("gabaAnaParticleLimit"),
                client.getBoolean("mekaToolSelectiveBlasting"), client.getBoolean("mekaToolSelectiveVeinBlasting"), client.getBoolean("mekaToolBlastingZeroHardness"),
                client.getDouble("mekaToolBlastingTrim"));
    }

    /** These settings with GabaAna's off, keeping the others, as the search order; the same object each time, as the preview compares it. */
    private GabaAna withoutGabaAna() {
        if (withoutGabaAna == null) withoutGabaAna = new GabaAna(false, false, false, depthFirst, false, 0, selectiveBlasting, selectiveVeinBlasting, blastingZeroHardness, blastingTrim);
        return withoutGabaAna;
    }

    /** Searches a vein as player mines it, for the search to take its settings. */
    public static Set<Coord4D> mining(EntityPlayer player, ItemStack stack, Coord4D start, Supplier<Set<Coord4D>> search) {
        return mining(player, stack, start, search, Set::size);
    }

    public static <T> T mining(EntityPlayer player, ItemStack stack, Coord4D start, Supplier<T> search, ToIntFunction<T> size) {
        EntityPlayer previousMiner = miner.get();
        VeinProfile previousProfile = profiling.get();
        VeinProfile profile = VeinProfile.begin(stack, start, player != null && player.isSneaking());
        if (profile != null) {
            profiling.set(profile);
            AtomicDisassemblerDrops.profile(profile);
        }
        miner.set(player);
        int found = -1;
        String status = "failed";
        try {
            T result = search.get();
            found = size.applyAsInt(result);
            status = "done";
            return result;
        } catch (OutOfMemoryError error) {
            status = "oom";
            throw error;
        } finally {
            if (previousMiner == null) miner.remove();
            else miner.set(previousMiner);
            if (previousProfile == null) profiling.remove();
            else profiling.set(previousProfile);
            if (profile != null) profile.finish(status, found);
        }
    }

    /** The settings of the player whose vein is being searched. */
    public static GabaAna searching() {
        return of(miner.get());
    }

    public static boolean sneaking() {
        EntityPlayer player = searchingPlayer();
        return player != null && player.isSneaking();
    }

    public static EntityPlayer searchingPlayer() {
        return miner.get();
    }

    /** The record of the vein being searched, while veins are recorded. */
    static VeinProfile profile() {
        return profiling.get();
    }

    @FunctionalInterface
    public interface SameBlock {

        boolean matches(Chunk chunk, Coord4D position);

    }

    /** Sneak mining uses the same traversal, with a predicate bound to the origin. */
    public static void followSameBlock(Coord4D start, Set<Coord4D> found, int maxCount, GabaAna settings,
                                       boolean extended, int reach, World world, SameBlock matches) {
        followSameBlock(start, found, maxCount, settings, extended, reach, world, matches, null);
    }

    public static void followSameBlock(Coord4D start, Set<Coord4D> found, int maxCount, GabaAna settings,
                                       boolean extended, int reach, World world, SameBlock matches, SectionFilter sections) {
        followSameBlock(start, found, maxCount, settings, extended, reach, world, null, matches, sections);
    }

    public static void followSameBlock(Coord4D start, Set<Coord4D> found, int maxCount, GabaAna settings,
                                       boolean extended, int reach, World world, ItemStack pick, SameBlock matches, SectionFilter sections) {
        Search<Void> search = new Search<>(start, found, maxCount, settings, extended, reach, world);
        Search.OreNames startingOres = search.unified || pick == null ? Search.OreNames.EMPTY : search.ores(pick);
        Search.Candidate<Void> origin = new Search.Candidate<>(start, startingOres, null, null, null);
        Search.Candidate<Void> match = new Search.Candidate<>(null, startingOres, null, null, null);
        search.follow(origin, (current, position) -> matches.matches(current.inspectionChunk(), position) ? match : Search.Candidate.skip(),
                (from, to, ores) -> true, null, sections);
    }

    @FunctionalInterface
    public interface SectionFilter {

        boolean rejects(Search.Candidate<?> from, Chunk chunk, int layer, Consumer<PaletteRejection> remember);

    }

    public interface PaletteRejection {

        Object storage();

        boolean unchanged();

    }

    /** The player-specific destruction path available while the Finder runs. */
    public static final class Harvest {

        public enum Result { MINED, SKIP, STOP }

        public enum Part {
            DROP_ITEMS, DROP_EVENT, DROP_ENTITY, DROP_SPAWN, DROP_GATHER,
            INTERACTION, BREAK_EVENT, REMOVE, CHUNK_WRITE, LIGHT, SKY_LIGHT, NOTIFY, CLIENT_UPDATE, NEIGHBOR_UPDATE, DROPS, EXPERIENCE, EFFECTS,
            ENERGY, TOOL_START, TOOL_COPY, CAN_HARVEST, TOOL_DESTROY
        }

        private final EntityPlayer player;
        private final Function<Coord4D, Result> breakBlock;
        private Coord4D breaking;
        private int minedCount = 1;
        private double costMultiplier = 1;
        private double jumpSquared = 1;
        private double distanceCost = -1;
        private Search.Window window;
        private VeinProfile sampled;
        private boolean used;

        public Harvest(EntityPlayer player, Function<Coord4D, Result> breakBlock) {
            this.player = player;
            this.breakBlock = breakBlock;
        }

        public <T> T during(Supplier<T> finder) {
            Harvest previous = harvesting.get();
            harvesting.set(this);
            try {
                return finder.get();
            } finally {
                if (previous == null) harvesting.remove();
                else harvesting.set(previous);
            }
        }

        public boolean used() {
            return used;
        }

        public Result breakBlock(Coord4D position) {
            Coord4D previous = breaking;
            double previousMultiplier = costMultiplier;
            VeinProfile previousSample = sampled;
            VeinProfile profile = VeinProfile.ENABLED ? profiling.get() : null;
            long started = profile == null ? 0 : profile.sampleAction();
            sampled = started == 0 ? null : profile;
            breaking = position;
            if (player != null) costMultiplier = veinCost(minedCount);
            try {
                Result result = breakBlock.apply(position);
                if (result == Result.MINED) minedCount++;
                return result;
            } finally {
                if (started != 0) {
                    profile.actionSamples++;
                    profile.actionNanos += System.nanoTime() - started;
                }
                sampled = previousSample;
                breaking = previous;
                costMultiplier = previousMultiplier;
            }
        }

        public static long startPart() {
            Harvest harvest = VeinProfile.ENABLED ? harvesting.get() : null;
            return harvest == null || harvest.sampled == null ? 0 : System.nanoTime();
        }

        public static void finishPart(Part part, long started) {
            if (started == 0) return;
            harvesting.get().sampled.actionParts[part.ordinal()] += System.nanoTime() - started;
        }

        private Result breakBlock(Coord4D position, Search.Window window, int distance, double distanceCost) {
            Search.Window previous = this.window;
            double previousJump = jumpSquared;
            double previousDistanceCost = this.distanceCost;
            this.window = window;
            jumpSquared = (double) distance * distance;
            this.distanceCost = distanceCost;
            try {
                window.watchPalettes();
                return breakBlock(position);
            } finally {
                this.window = previous;
                jumpSquared = previousJump;
                this.distanceCost = previousDistanceCost;
            }
        }

        public static void paletteChanged(Object storage) {
            Harvest harvest = harvesting.get();
            if (harvest != null && harvest.window != null) harvest.window.paletteChanged(storage);
        }

        public static boolean breaking(EntityPlayer player, int x, int y, int z) {
            Harvest harvest = harvesting.get();
            if (harvest == null || harvest.player != player || harvest.breaking == null) return false;
            Coord4D position = harvest.breaking;
            return position.x == x && position.y == y && position.z == z;
        }

        public static boolean breaking(EntityPlayer player) {
            Harvest harvest = harvesting.get();
            return harvest != null && harvest.player == player && harvest.breaking != null;
        }

        public static double costMultiplier(EntityPlayer player, int x, int y, int z) {
            return breaking(player, x, y, z) ? harvesting.get().costMultiplier : 1;
        }

        public static double jumpSquared() {
            Harvest harvest = harvesting.get();
            return harvest == null ? 1 : harvest.jumpSquared;
        }

        public static double veinCountOrDistanceMultiplier(int count) {
            Harvest harvest = harvesting.get();
            return harvest == null || harvest.distanceCost < 0 ? MiningPower.veinMultiplier(count) : harvest.distanceCost;
        }

        private double veinCost(int count) {
            return (distanceCost < 0 ? MiningPower.veinMultiplier(count) : distanceCost) * jumpSquared;
        }

    }

    private static synchronized Neighbors cachedNeighbors(int range) {
        WeakReference<Neighbors> reference = neighborCache.get(range);
        Neighbors neighbors = reference == null ? null : reference.get();
        if (neighbors == null) {
            neighbors = new Neighbors(range);
            neighborCache.put(range, new WeakReference<>(neighbors));
        }
        return neighbors;
    }

    private static final class Neighbors {

        private final int range;
        private final byte[] offsets;
        private final int[] ranks;
        private final byte[] firstColumn = new byte[16], lastColumn = new byte[16];
        private final int[] layerMasks = new int[256];
        private final short[][] nearestSectionOffsets = new short[SECTION_INDEX_DEPTH + 1][];
        private final int step, firstAreaDelta;

        private Neighbors(int range) {
            this.range = range;
            offsets = neighborOffsets(range);
            step = Math.max(1, range);
            int side = 2 * step + 1, plane = side * side;
            ranks = new int[plane * side];
            if (range == 0) Arrays.fill(ranks, -1);
            for (int i = 0; i < offsets.length; i += 3)
                ranks[(offsets[i] + step) * plane + (offsets[i + 1] + step) * side + offsets[i + 2] + step] = i;
            ranks[step * (plane + side + 1)] = -1;
            for (int local = 0; local < 16; local++) {
                firstColumn[local] = (byte) ((local - step) >> 4);
                lastColumn[local] = (byte) ((local + step) >> 4);
            }
            for (int y = 0; y < layerMasks.length; y++) layerMasks[y] = calculateLayerMask(y);

            // Area roots can start before the first chunk touched by the search.
            firstAreaDelta = firstColumn[0] - SECTION_INDEX_TILE + 1;
            int areaDeltas = lastColumn[15] - firstAreaDelta + 1;
            for (int scale = 0; scale < nearestSectionOffsets.length; scale++) {
                short[] nearest = nearestSectionOffsets[scale] = new short[areaDeltas * 16];
                int width = (16 << scale) - 1;
                for (int delta = firstAreaDelta; delta <= lastColumn[15]; delta++) {
                    for (int local = 0; local < 16; local++) {
                        int start = (delta << 4) - local;
                        nearest[((delta - firstAreaDelta) << 4) | local] = (short) (step + Math.max(start, Math.min(start + width, 0)));
                    }
                }
            }
        }

        private int calculateLayerMask(int y) {
            int first = Math.max(0, y - step), last = Math.min(255, y + step);
            return first > last ? 0 : ((1 << ((last >> 4) + 1)) - 1) & (-1 << (first >> 4));
        }

        private int layers(int y) {
            return y >= 0 && y < layerMasks.length ? layerMasks[y] : calculateLayerMask(y);
        }

        private int nearest(int section, int coordinate, int scale) {
            int delta = section - (coordinate >> 4);
            return nearestSectionOffsets[scale][((delta - firstAreaDelta) << 4) | (coordinate & 15)];
        }

    }

    private static List<int[]> neighborDirections() {
        List<int[]> directions = new ArrayList<>(26);
        addNeighborDirections(directions, new int[3], 0);
        return directions;
    }

    private static void addNeighborDirections(List<int[]> directions, int[] signs, int firstDirection) {
        int[] axes = {2, 1, 1, 0, 0, 2};
        int[] order = {-1, 1, -1, -1, 1, 1};
        for (int direction = firstDirection; direction < 6; direction++) {
            int axis = axes[direction];
            if (signs[axis] != 0) continue;
            signs[axis] = order[direction]; // Forward, up, down, left, right, backward when facing north.
            directions.add(new int[]{signs[0], signs[1], signs[2], axisMask(signs[0], signs[1], signs[2])});
            addNeighborDirections(directions, signs, direction + 1);
            signs[axis] = 0;
        }
    }

    /** Rotates the north-facing order and its inverse rank lookup without copying either table. */
    private static final class FacingOrder {

        private final int xAxis, yAxis, zAxis, xSign, ySign, zSign;
        private final int xStride, yStride, zStride, rankBase;

        private FacingOrder(EntityPlayer player, int step) {
            int yaw = player == null ? 2 : (int) Math.floor(player.rotationYaw / 90.0 + 0.5) & 3;
            int vertical = player == null ? 0 : MinecraftUtil.verticalLook(player);
            int forwardX = yaw == 1 ? -1 : yaw == 3 ? 1 : 0;
            int forwardZ = yaw == 0 ? 1 : yaw == 2 ? -1 : 0;
            int rightX = -forwardZ, rightZ = forwardX;
            int upX = -vertical * forwardX, upY = vertical == 0 ? 1 : 0, upZ = -vertical * forwardZ;
            int backX = vertical == 0 ? -forwardX : 0, backY = -vertical, backZ = vertical == 0 ? -forwardZ : 0;
            xAxis = axis(rightX, upX);
            yAxis = axis(0, upY);
            zAxis = axis(rightZ, upZ);
            xSign = rightX + upX + backX;
            ySign = upY + backY;
            zSign = rightZ + upZ + backZ;
            int side = 2 * step + 1, plane = side * side;
            xStride = rightX * plane + upX * side + backX;
            yStride = upY * side + backY;
            zStride = rightZ * plane + upZ * side + backZ;
            rankBase = step * (plane + side + 1 - xStride - yStride - zStride);
        }

        private static int axis(int right, int up) {
            return right != 0 ? 0 : up != 0 ? 1 : 2;
        }

    }

    private static final class BlastingOrder {

        private static final Neighbors order = cachedNeighbors(16);

    }

    private static int axisMask(int x, int y, int z) {
        return (x != 0 ? 1 : 0) | (y != 0 ? 2 : 0) | (z != 0 ? 4 : 0);
    }

    /** Sorts the depth-zero targets by the same distance and facing order as the neighbors. */
    public static <T> Map<BlockPos, T> orderedOrigins(EntityPlayer player, BlockPos origin, Map<BlockPos, T> blocks) {
        if (blocks.size() < 2) return blocks;
        int range = 2;
        for (BlockPos pos : blocks.keySet()) range = Math.max(range,
                Math.max(Math.abs(pos.getX() - origin.getX()), Math.max(Math.abs(pos.getY() - origin.getY()), Math.abs(pos.getZ() - origin.getZ()))));
        List<BlockPos> positions = new ArrayList<>(blocks.keySet());
        Neighbors neighbors = BlastingOrder.order;
        if (range <= neighbors.step) {
            FacingOrder facing = new FacingOrder(player, neighbors.step);
            int center = neighbors.ranks.length / 2;
            positions.sort(Comparator.comparingInt(pos -> neighbors.ranks[center
                    + (pos.getX() - origin.getX()) * facing.xStride + (pos.getY() - origin.getY()) * facing.yStride
                    + (pos.getZ() - origin.getZ()) * facing.zStride]));
        } else {
            positions.sort(Comparator.comparingDouble(origin::distanceSq));
        }
        Map<BlockPos, T> sorted = new LinkedHashMap<>(blocks.size());
        for (BlockPos pos : positions) sorted.put(pos, blocks.get(pos));
        return sorted;
    }

    /** Each axis contributes 4 * (step² / 4) + step % 2, so the sum of the remainders stays below 4. */
    private static byte[] neighborOffsets(int range) {
        int steps = Math.max(1, range), side = 2 * steps + 1;
        int maxDistance = range == 0 ? 1 : 3 * steps * steps;
        byte[] offsets = new byte[3 * (range == 0 ? 6 : side * side * side - 1)];
        List<List<int[]>> pairsByDistance = new ArrayList<>(Collections.nCopies(2 * steps * steps + 1, null));
        for (int z = 0; z <= steps; z++)
            for (int x = 0; x <= steps; x++) {
                int distance = z * z + x * x;
                List<int[]> pairs = pairsByDistance.get(distance);
                if (pairs == null) {
                    pairs = new ArrayList<>();
                    pairsByDistance.set(distance, pairs);
                }
                pairs.add(new int[]{x, z});
            }

        List<List<int[]>> lengthsByAxes = new ArrayList<>(8);
        for (int mask = 0; mask < 8; mask++) lengthsByAxes.add(new ArrayList<>());
        int index = 0;
        for (int p = 0; p <= maxDistance / 4; p++)
            for (int q = p == 0 ? 1 : 0; q < 4; q++) {
                int distance = 4 * p + q;
                if (distance > maxDistance) break;
                for (int y = 0; y <= steps && y * y <= distance; y++) {
                    int remaining = distance - y * y;
                    if (remaining >= pairsByDistance.size()) continue;
                    List<int[]> pairs = pairsByDistance.get(remaining);
                    if (pairs == null) continue;
                    for (int[] pair : pairs) lengthsByAxes.get(axisMask(pair[0], y, pair[1])).add(new int[]{pair[0], y, pair[1]});
                }
                for (int[] direction : NEIGHBOR_DIRECTIONS)
                    for (int[] length : lengthsByAxes.get(direction[3])) {
                        offsets[index++] = (byte) (direction[0] * length[0]);
                        offsets[index++] = (byte) (direction[1] * length[1]);
                        offsets[index++] = (byte) (direction[2] * length[2]);
                    }
                for (List<int[]> lengths : lengthsByAxes) lengths.clear();
            }
        return offsets;
    }

    /** What an ore dictionary name is, if veins go through it: ore, log or block as one of its words (oreIron, denseOreIron, logWood, blockGlowstone); else null. */
    public static String veinKind(String name) {
        String[] words = ORE_WORD_BOUNDARY.split(name);
        for (int i = 0; i < words.length; i++) {
            String word = words[i].toLowerCase(Locale.ROOT);
            for (String kind : new String[]{"ore", "log", "block"})
                if (i == 0 ? word.endsWith(kind) : word.equals(kind)) return kind; // The first may have a lowercase prefix, as denseore of denseoreIron.
        }
        return null;
    }

    public boolean matchesVein(ItemStack pick) {
        for (String name : OreDictCache.getOreDictName(pick)) {
            if (vein ? veinKinds(name.toLowerCase(Locale.ROOT)) != 0 : veinKind(name) != null) return true;
        }
        return false;
    }

    private static int veinKinds(String lower) {
        return (lower.contains("ore") ? 1 : 0) | (lower.contains("log") ? 2 : 0) | (lower.contains("block") ? 4 : 0);
    }

    /** A vein search with caches valid for one world and one vein. */
    public static class Search<T> {

        private final Coord4D probe;
        private final Set<Coord4D> found;
        private int maxCount;
        private final byte[] offsets;
        private final Window window;
        private final Harvest harvest;
        private final VeinProfile profile;
        private final boolean allExact, allPartial, veinPartial, depthFirst;
        private final Map<Item, Map<Integer, OreNames>> itemOres = new IdentityHashMap<>();
        private final Map<OreNames, OreNames> oreGroups = new HashMap<>();
        private final Map<OreNames, Map<OreNames, OreMatch>> oreMatches = new IdentityHashMap<>();
        private final Map<Object, Map<OreNames, BlockType>> blockTypes = new HashMap<>();
        private int typeCount;
        private Predicate<Coord4D> range;
        private final int reach;
        private final boolean unified = MekanismTweaks.atomicDisassemblerUnifiedVeinCalc;
        private ObjIntConsumer<Coord4D> onLink;
        private ObjIntConsumer<Coord4D> onCostDistance;
        private ObjDoubleConsumer<Coord4D> onDistanceCost;
        private MinedVein<Candidate<T>> minedVein;
        private BiConsumer<Coord4D, Coord4D> onEdge;
        private IntBinaryOperator extraBlocks;
        private boolean aimedOnly;
        private boolean veinOresOnly;
        private boolean spreadDepthFirst;
        private Set<Candidate<T>> veinOrigins;
        private Consumer<List<Candidate<T>>> onStarts;
        private Consumer<List<Candidate<T>>> onSeeds;
        private BooleanSupplier remaining;

        public Search(Coord4D start, Set<Coord4D> found, int maxCount, GabaAna settings, boolean extended, int reach, World world) {
            this(start, found, maxCount, settings, extended, reach, world, neighbors);
        }

        public Search(Coord4D start, Set<Coord4D> found, int maxCount, GabaAna settings, boolean extended, int reach, World world, int neighborRange) {
            this(start, found, maxCount, settings, extended, reach, world, cachedNeighbors(neighborRange));
        }

        private Search(Coord4D start, Set<Coord4D> found, int maxCount, GabaAna settings, boolean extended, int reach, World world, Neighbors directions) {
            probe = start.clone();
            this.found = found;
            this.maxCount = maxCount;
            this.reach = reach;
            offsets = directions.offsets;
            profile = profiling.get();
            if (profile != null) profile.searched(extended, reach, directions.range, maxCount + 1, settings.depthFirst);
            window = new Window(reach, directions, world, start.x, start.y, start.z, profile);
            harvest = harvesting.get();
            if (harvest != null) harvest.used = true;
            allPartial = settings.expands(extended);
            allExact = extended && !allPartial;
            veinPartial = settings.vein;
            depthFirst = settings.depthFirst;
        }

        public void limitRange(Predicate<Coord4D> range) {
            this.range = range;
        }

        public int rankOffset(int x, int y, int z) {
            return MiningPower.chebyshevDistance(x, y, z) <= window.step ? window.rank(x, y, z) : Integer.MAX_VALUE;
        }

        public void recordDepth(ObjIntConsumer<Coord4D> onLink) {
            this.onLink = onLink;
        }

        public void recordEdges(BiConsumer<Coord4D, Coord4D> onEdge) {
            this.onEdge = onEdge;
        }

        public void recordCostDistances(ObjIntConsumer<Coord4D> onCostDistance) {
            this.onCostDistance = onCostDistance;
        }

        public void recordDistanceCosts(ObjDoubleConsumer<Coord4D> onDistanceCost) {
            this.onDistanceCost = onDistanceCost;
        }

        public void limitExtraBlocks(IntBinaryOperator extraBlocks) {
            this.extraBlocks = extraBlocks;
        }

        public void prepareOrigins(boolean aimedOnly, boolean veinOresOnly, Consumer<List<Candidate<T>>> onStarts) {
            this.aimedOnly = aimedOnly;
            this.veinOresOnly = veinOresOnly;
            spreadDepthFirst = true;
            this.onStarts = onStarts;
        }

        public void recordSeeds(Consumer<List<Candidate<T>>> onSeeds) {
            this.onSeeds = onSeeds;
        }

        public void limitTime(long nanos) {
            window.deadline = System.nanoTime() + nanos;
        }

        public boolean resume(long nanos) {
            if (remaining == null) return true;
            limitTime(nanos);
            if (!remaining.getAsBoolean()) return false;
            remaining = null;
            return true;
        }

        public boolean hasRemaining() {
            return remaining != null;
        }

        public void follow(Candidate<T> start, BiFunction<Search<T>, Coord4D, Candidate<T>> inspect, Link<T> matches) {
            follow(start, inspect, matches, null);
        }

        public void follow(Candidate<T> start, BiFunction<Search<T>, Coord4D, Candidate<T>> inspect, Link<T> matches, Function<T, ?> classify) {
            follow(start, inspect, matches, classify, null);
        }

        public void follow(Candidate<T> start, BiFunction<Search<T>, Coord4D, Candidate<T>> inspect, Link<T> matches,
                           Function<T, ?> classify, SectionFilter sections) {
            follow(Collections.singletonList(start), inspect, matches, classify, sections);
        }

        public void follow(List<Candidate<T>> starts, BiFunction<Search<T>, Coord4D, Candidate<T>> inspect, Link<T> matches,
                           Function<T, ?> classify, SectionFilter sections) {
            window.sections = sections;
            if (!unified) window.reach = -1;
            if (window.step > 1 && (harvest != null || onCostDistance != null)) minedVein = new MinedVein<>();
            if (aimedOnly) starts = aimedSeries(starts, matches, classify);
            else if (onStarts != null) onStarts.accept(starts);
            if (!aimedOnly && harvest != null && extraBlocks != null && starts.size() > 1) {
                List<Candidate<T>> mined = new ArrayList<>(starts.size());
                mined.add(starts.get(0));
                boolean stopped = false;
                for (int i = 1; i < starts.size(); i++) {
                    Candidate<T> start = starts.get(i);
                    if (!start.isCurrent(start.position)) continue;
                    Harvest.Result result = harvest.breakBlock(start.position, window, 1, -1);
                    if (result == Harvest.Result.STOP) {
                        stopped = true;
                        break;
                    }
                    if (result == Harvest.Result.MINED) mined.add(start);
                }
                starts = mined;
                if (stopped) {
                    groupOrigins(starts, matches, classify);
                    return;
                }
            }
            int extra = extraBlocks == null ? 0 : extraBlocks.applyAsInt(aimedOnly ? 1 : groupOrigins(starts, matches, classify), starts.size());
            boolean spread = spreadDepthFirst && depthFirst && (veinOrigins == null ? starts.size() : veinOrigins.size()) > 1;
            List<Candidate<T>> seeds = onSeeds == null ? null : new ArrayList<>(starts.size());
            Deque<Deque<Frame<T>>> frontiers = new ArrayDeque<>();
            Deque<Frame<T>> pending = new ArrayDeque<>();
            if (!spread) frontiers.add(pending);
            for (Candidate<T> start : starts) {
                if (extraBlocks == null && found.size() > maxCount) break;
                if (harvest != null && extraBlocks == null && !start.position.equals(starts.get(0).position)) {
                    if (!start.isCurrent(start.position)) continue;
                    Harvest.Result result = harvest.breakBlock(start.position, window, 1, -1);
                    if (result == Harvest.Result.STOP) return;
                    if (result == Harvest.Result.SKIP) continue;
                }
                if (found.add(start.position) && (veinOrigins == null || veinOrigins.contains(start))) {
                    if (seeds != null) seeds.add(start);
                    if (spread) {
                        pending = new ArrayDeque<>();
                        frontiers.addLast(pending);
                    }
                    Frame<T> seed = frame(start, start.position);
                    pending.addLast(seed);
                    if (minedVein != null) minedVein.add(seed.x, seed.y, seed.z, start);
                }
            }
            if (frontiers.isEmpty() || !spread && pending.isEmpty()) return;
            if (seeds != null) onSeeds.accept(seeds);
            if (extraBlocks != null) {
                maxCount = (int) Math.min(Integer.MAX_VALUE - 1L, found.size() - 1L + extra);
                if (profile != null) profile.limit(maxCount + 1);
            }
            for (Coord4D position : found) {
                ActiveSection section = window.section(position.x, position.y, position.z);
                if (section != null) section.remove(ActiveSection.slot(position.x, position.y, position.z), profile);
            }
            if (profile != null) profile.peakFrames = spread ? frontiers.size() : pending.size();
            if (!followRemaining(frontiers, spread, inspect, matches, classify))
                remaining = () -> followRemaining(frontiers, spread, inspect, matches, classify);
        }

        private boolean followRemaining(Deque<Deque<Frame<T>>> frontiers, boolean spread, BiFunction<Search<T>, Coord4D, Candidate<T>> inspect,
                                        Link<T> matches, Function<T, ?> classify) {
            int iterations = 0;
            while (!frontiers.isEmpty() && found.size() <= maxCount) {
                if (window.deadline != 0 && (iterations++ & 63) == 0 && window.outOfTime()) return false;
                Deque<Frame<T>> pending = frontiers.getFirst();
                Frame<T> frame = pending.getFirst();
                Candidate<T> from = frame.block;
                int i = frame.next(window, found.size() > 1);
                if (i < 0) {
                    if (window.outOfTime()) return false;
                    window.release(frame);
                    pending.removeFirst();
                    if (pending.isEmpty()) frontiers.removeFirst();
                    continue;
                }
                int x = frame.x + window.offsetX(i), y = frame.y + window.offsetY(i), z = frame.z + window.offsetZ(i);
                long scanStart = 0;
                if (profile != null) {
                    long walked = ++profile.walkedOffsets;
                    if ((walked & 4095) == 0) profile.progress(found.size());
                    scanStart = VeinProfile.sample(walked);
                }
                ActiveSection section = window.selected == null ? window.section(x, y, z) : window.selected;
                int slot = ActiveSection.slot(x, y, z);
                boolean active = section != null && section.active.get(slot) && !section.completed(from.type);
                BlockType target = active && section.types != null ? section.types.blockType(slot) : null;
                boolean rejected = target != null && from.type != null && from.type.rejects(target);
                if (scanStart != 0) {
                    profile.scanSamples++;
                    profile.scanNanos += System.nanoTime() - scanStart;
                }
                if (!active || rejected) {
                    if (profile != null) {
                        if (rejected) profile.rejectedOffsets++;
                        else profile.inactiveOffsets++;
                    }
                    continue;
                }
                probe.x = x;
                probe.y = y;
                probe.z = z;
                Candidate<T> candidate;
                if (target == null) {
                    window.selected = section;
                    long started = profile == null ? 0 : VeinProfile.sample(++profile.inspected);
                    candidate = inspect.apply(this, probe);
                    if (started != 0) {
                        profile.inspectSamples++;
                        profile.inspectNanos += System.nanoTime() - started;
                    }
                } else {
                    candidate = target.sample();
                    if (profile != null) profile.cached++;
                }
                boolean veinTarget = !unified && candidate != Candidate.SKIP && candidate.ores.matchesVein();
                int originDistance = !unified ? MiningPower.chebyshevDistance(x - window.originX, y - window.originY, z - window.originZ) : 0;
                if (candidate == Candidate.SKIP || (unified || !veinTarget) &&
                        (range != null && !range.test(probe) || !unified && reach > 0 && originDistance > reach)) {
                    section.remove(slot, from.type, profile);
                    continue;
                }
                if (links(from, candidate, matches, classify)) {
                    Coord4D position = probe.clone();
                    double distanceCost = unified ? -1 : MiningPower.distanceVeinMultiplier(originDistance, veinTarget);
                    int distance = MiningPower.chebyshevDistance(x - frame.x, y - frame.y, z - frame.z);
                    if (minedVein != null && distance > 1) {
                        long started = profile == null ? 0 : VeinProfile.sample(++profile.distanceCalls);
                        distance = minedVein.closerDistance(x, y, z, distance, source -> source == from || links(source, candidate, matches, classify));
                        if (started != 0) {
                            profile.distanceSamples++;
                            profile.distanceNanos += System.nanoTime() - started;
                        }
                    }
                    if (harvest != null) {
                        long started = profile == null ? 0 : System.nanoTime();
                        boolean current = candidate.current == null && section.chunk != null
                                ? MiningSections.getLoadedChunk(window.world, x >> 4, z >> 4) == section.chunk : candidate.isCurrent(position);
                        Harvest.Result result = current ? harvest.breakBlock(position, window, distance, distanceCost) : Harvest.Result.SKIP;
                        if (profile != null) {
                            profile.harvestNanos += System.nanoTime() - started;
                            profile.harvestAttempts++;
                            if (result == Harvest.Result.MINED) profile.mined++;
                            else if (result == Harvest.Result.SKIP) profile.harvestSkipped++;
                            else profile.energyStopped = true;
                        }
                        if (result == Harvest.Result.STOP) return true;
                        if (result == Harvest.Result.SKIP) {
                            section.remove(slot, from.type, profile);
                            continue;
                        }
                    }
                    found.add(position);
                    if (minedVein != null) minedVein.add(x, y, z, candidate);
                    window.recordLink(frame, i);
                    section.remove(slot, from.type, profile);
                    Frame<T> next = frame(candidate, position);
                    next.depth = frame.depth + 1;
                    if (onLink != null) onLink.accept(position, next.depth);
                    if (onCostDistance != null) onCostDistance.accept(position, distance);
                    if (distanceCost >= 0 && onDistanceCost != null) onDistanceCost.accept(position, distanceCost * distance * distance);
                    if (onEdge != null) onEdge.accept(frame.position, position);
                    if (depthFirst) {
                        pending.addFirst(next);
                        if (spread) frontiers.addLast(frontiers.removeFirst());
                    }
                    else pending.addLast(next);
                    if (profile != null) profile.peakFrames = Math.max(profile.peakFrames, pending.size());
                } else if (target == null && candidate.type != null) section.remember(slot, candidate, from.type, profile);
                else section.complete(from.type, profile);
            }
            return true;
        }

        private Frame<T> frame(Candidate<T> candidate, Coord4D pos) {
            return new Frame<>(candidate, pos, pos.x, pos.y, pos.z);
        }

        private List<Candidate<T>> aimedSeries(List<Candidate<T>> starts, Link<T> matches, Function<T, ?> classify) {
            List<Candidate<T>> connected = new ArrayList<>();
            connected.add(starts.get(0));
            if (onStarts != null) onStarts.accept(connected);
            boolean[] visited = new boolean[starts.size()];
            for (int head = 0; head < connected.size(); head++) {
                Candidate<T> from = connected.get(head);
                for (int i = 1; i < starts.size(); i++) {
                    if (visited[i]) continue;
                    Candidate<T> to = starts.get(i);
                    if (!links(from, to, matches, classify)) continue; // Within the area the same kind chains at any distance, whatever the neighbor range.
                    visited[i] = true;
                    if (harvest != null && !to.isCurrent(to.position)) continue;
                    if (onStarts != null) onStarts.accept(Collections.singletonList(to));
                    if (harvest != null) {
                        Harvest.Result result = harvest.breakBlock(to.position, window, 1, -1);
                        if (result == Harvest.Result.STOP) return connected;
                        if (result == Harvest.Result.SKIP) continue;
                    }
                    connected.add(to);
                    if (onEdge != null) onEdge.accept(from.position, to.position);
                }
            }
            return connected;
        }

        public int groupOrigins(List<Candidate<T>> starts, Link<T> matches, Function<T, ?> classify) {
            if (starts.isEmpty()) return 0;
            Coord4D origin = starts.get(0).position;
            if (!veinOresOnly) return groups(starts, matches, classify, origin);
            List<Candidate<T>> seeds = new ArrayList<>();
            for (Candidate<T> start : starts) {
                if (start.ores.matchesVein()) seeds.add(start);
                else if (onEdge != null && !origin.equals(start.position)) onEdge.accept(origin, start.position);
            }
            veinOrigins = new HashSet<>(seeds);
            return groups(seeds, matches, classify, origin);
        }

        private int groups(List<Candidate<T>> starts, Link<T> matches, Function<T, ?> classify, Coord4D origin) {
            boolean[] visited = new boolean[starts.size()];
            int[] pending = new int[starts.size()];
            int groups = 0;
            for (int i = 0; i < starts.size(); i++) {
                if (visited[i]) continue;
                groups++;
                if (onEdge != null && !origin.equals(starts.get(i).position)) onEdge.accept(origin, starts.get(i).position);
                visited[i] = true;
                pending[0] = i;
                int size = 1;
                for (int head = 0; head < size; head++) {
                    Candidate<T> from = starts.get(pending[head]);
                    for (int next = i + 1; next < starts.size(); next++) {
                        if (visited[next]) continue;
                        Candidate<T> to = starts.get(next);
                        if (!links(from, to, matches, classify) && !links(to, from, matches, classify)) continue;
                        if (onEdge != null) onEdge.accept(from.position, to.position);
                        visited[next] = true;
                        pending[size++] = next;
                    }
                }
            }
            return groups;
        }

        private boolean links(Candidate<T> from, Candidate<T> to, Link<T> matches, Function<T, ?> classify) {
            if (classify == null && matches != null) return compare(from, to, matches);
            BlockType source = type(from, classify), target = type(to, classify);
            if (source == null || target == null) return compare(from, to, matches);
            if (source.rejects(target)) {
                if (profile != null) profile.pairHits++;
                return false;
            }
            if (source.accepts(target)) {
                if (profile != null) profile.pairHits++;
                return true;
            }
            boolean result = compare(from, to, matches);
            source.remember(target, result);
            if (!result) window.comparisonLearned();
            return result;
        }

        private boolean compare(Candidate<T> from, Candidate<T> to, Link<T> matches) {
            long started = profile == null ? 0 : VeinProfile.sample(++profile.comparedPairs);
            OreMatch match = oreMatch(from.ores, to.ores);
            boolean result = match == OreMatch.VEIN
                    || (matches == null ? match == OreMatch.EXTENDED : matches.test(from.detail, to.detail, match == OreMatch.EXTENDED));
            if (started != 0) {
                profile.pairSamples++;
                profile.pairNanos += System.nanoTime() - started;
            }
            return result;
        }

        private BlockType type(Candidate<T> candidate, Function<T, ?> classify) {
            if (candidate.classified) return candidate.type;
            candidate.classified = true;
            long started = profile == null ? 0 : VeinProfile.sample(++profile.typeClassifications);
            Object key = classify == null ? candidate.state : classify.apply(candidate.detail);
            if (key != null) {
                Map<OreNames, BlockType> ores = blockTypes.computeIfAbsent(key, kind -> new IdentityHashMap<>());
                candidate.type = ores.computeIfAbsent(candidate.ores, group -> new BlockType(typeCount++));
                window.comparisonLearned();
            }
            if (profile != null) {
                profile.types = typeCount;
                if (started != 0) {
                    profile.classifySamples++;
                    profile.classifyNanos += System.nanoTime() - started;
                }
            }
            return candidate.type;
        }

        @FunctionalInterface
        public interface Link<T> {

            boolean test(T from, T to, boolean sameOreDict);

        }

        private static final class Frame<T> {

            private final Candidate<T> block;
            private final Coord4D position;
            private final int x, y, z;
            private int nextOffset;
            private int depth;

            private Frame(Candidate<T> block, Coord4D position, int x, int y, int z) {
                this.block = block;
                this.position = position;
                this.x = x;
                this.y = y;
                this.z = z;
            }

            private int next(Window window, boolean chained) {
                window.selected = null;
                if (nextOffset == window.neighbors.offsets.length) return -1;
                if (chained && window.exhausted(this)) return -1;
                // Nearby matches usually descend before a section queue is needed.
                int offset = nextOffset < window.directLimit(this) ? nextOffset : window.next(this, chained);
                if (offset >= 0) nextOffset = offset + 3;
                return offset;
            }

        }

        private static final class BlockType {

            private final int id;
            private BitSet accepted, rejected, completedSections;
            private int directLimit;
            private Candidate<?> sample;

            private BlockType(int id) {
                this.id = id;
            }

            @SuppressWarnings("unchecked")
            private <T> Candidate<T> sample() {
                return (Candidate<T>) sample;
            }

            private boolean accepts(BlockType type) {
                return accepted != null && accepted.get(type.id);
            }

            private boolean rejects(BlockType type) {
                return rejected != null && rejected.get(type.id);
            }

            private void remember(BlockType type, boolean matches) {
                if (matches) {
                    if (accepted == null) accepted = new BitSet();
                    accepted.set(type.id);
                } else {
                    if (rejected == null) rejected = new BitSet();
                    rejected.set(type.id);
                }
            }

            private boolean completed(int section) {
                return completedSections != null && completedSections.get(section);
            }

            private void complete(int section) {
                if (completedSections == null) completedSections = new BitSet();
                completedSections.set(section);
            }

        }

        /** Caches individual positions only within a loaded, occupied section. */
        private static final class ActiveSection {

            private static final int SIZE = 4096;

            private final int id;
            private final BitSet active;
            private final Chunk chunk;
            private int remaining;
            private Section types;
            private PaletteRejection palette;
            private int paletteSource = -1;
            private BitSet otherPaletteSources;
            private int paletteFrame;

            private ActiveSection(int id, BitSet active, Chunk chunk) {
                this.id = id;
                this.active = active;
                this.chunk = chunk;
                remaining = active.cardinality();
            }

            private static int slot(int x, int y, int z) {
                return ((x & 15) << 8) | ((y & 15) << 4) | (z & 15);
            }

            private void remember(int slot, Candidate<?> candidate, BlockType source, VeinProfile profile) {
                if (profile != null) {
                    profile.remembered++;
                    profile.peakRetained = Math.max(profile.peakRetained, ++profile.retained);
                }
                if (candidate.type.sample == null) {
                    candidate.type.sample = candidate;
                    if (profile != null) profile.typeSnapshots++;
                }
                if (types == null) types = new Section();
                types.add(slot, candidate.type);
                complete(source, profile);
            }

            private boolean completed(BlockType source) {
                return source != null && source.completed(id);
            }

            private int candidates(BlockType source) {
                return types == null || source == null || source.rejected == null
                        ? remaining : remaining - types.rejectedCount(source);
            }

            private boolean paletteRejects(int source) {
                return paletteSource == source || otherPaletteSources != null && otherPaletteSources.get(source);
            }

            private void rejectPalette(int source) {
                if (paletteSource < 0) paletteSource = source;
                else {
                    if (otherPaletteSources == null) otherPaletteSources = new BitSet();
                    otherPaletteSources.set(source);
                }
            }

            private boolean complete(BlockType source, VeinProfile profile) {
                if (source == null) return false;
                if (source.completed(id)) return true;
                if (types == null || types.classified != remaining || types.firstAllowed(source) >= 0) return false;
                source.complete(id);
                if (types.rejectedPositions != null) types.rejectedPositions.remove(source);
                if (profile != null) profile.completedSections++;
                return true;
            }

            private boolean hasCandidateInRange(BlockType source, int x, int y, int z, int step, VeinProfile profile) {
                if (x >= -step && x + 15 <= step && y >= -step && y + 15 <= step && z >= -step && z + 15 <= step) return true;
                Section classified = source == null || source.rejected == null ? null : types;
                BitSet rejected = classified == null ? null : classified.rejections(source, profile);
                int firstX = Math.max(0, -step - x), lastX = Math.min(15, step - x);
                int firstY = Math.max(0, -step - y), lastY = Math.min(15, step - y);
                int firstZ = Math.max(0, -step - z), lastZ = Math.min(15, step - z);
                int slot = -1;
                for (int localX = firstX; localX <= lastX; localX++) {
                    for (int localY = firstY; localY <= lastY; localY++) {
                        int row = (localX << 8) | (localY << 4);
                        int first = row + firstZ;
                        if (slot < first) slot = nextCandidate(rejected, first);
                        while (slot >= 0 && slot <= row + lastZ) {
                            if (classified == null || !classified.rejects(source, slot)) return true;
                            if (rejected == null) rejected = classified.createRejections(source, profile);
                            rejected.set(slot);
                            slot = nextCandidate(rejected, slot + 1);
                        }
                        if (slot < 0) return false;
                    }
                }
                return false;
            }

            private int nextCandidate(BitSet rejected, int from) {
                int slot = active.nextSetBit(from);
                if (rejected != null) {
                    while (slot >= 0 && rejected.get(slot)) slot = active.nextSetBit(rejected.nextClearBit(slot));
                }
                return slot;
            }

            private void remove(int slot, VeinProfile profile) {
                remove(slot, null, profile);
            }

            private void remove(int slot, BlockType source, VeinProfile profile) {
                if (!active.get(slot)) return;
                active.clear(slot);
                remaining--;
                if (types != null && types.remove(slot) && profile != null) profile.retained--;
                if (remaining == 0) types = null;
                else complete(source, profile);
            }

        }

        /** Classified candidates in a single 16³ search section. */
        private static final class Section {

            private static final int UNCLASSIFIED = 0, EXCLUDED = -1, BYTE_EXCLUDED = 255, SIZE = 4096;

            private final Map<BlockType, Integer> ids = new IdentityHashMap<>(4);
            private final BitSet present = new BitSet();
            private byte[] byteTypes = new byte[SIZE];
            private short[] shortTypes;
            private BlockType[] palette = new BlockType[8];
            private short[] counts = new short[palette.length];
            private int classified;
            private Map<BlockType, BitSet> rejectedPositions;

            private int type(int index) {
                int slot = index & (SIZE - 1);
                if (shortTypes != null) return shortTypes[slot];
                int id = Byte.toUnsignedInt(byteTypes[slot]);
                return id == BYTE_EXCLUDED ? EXCLUDED : id;
            }

            private void setType(int slot, int id) {
                if (shortTypes == null) byteTypes[slot] = (byte) id;
                else shortTypes[slot] = (short) id;
            }

            private int register(BlockType type) {
                int id = ids.size() + 1;
                if (id == BYTE_EXCLUDED) {
                    shortTypes = new short[SIZE];
                    for (int slot = 0; slot < SIZE; slot++) {
                        int previous = Byte.toUnsignedInt(byteTypes[slot]);
                        shortTypes[slot] = (short) (previous == BYTE_EXCLUDED ? EXCLUDED : previous);
                    }
                    byteTypes = null;
                }
                if (id == palette.length) {
                    int length = Math.min(palette.length * 2, SIZE + 1);
                    palette = Arrays.copyOf(palette, length);
                    counts = Arrays.copyOf(counts, length);
                }
                ids.put(type, id);
                palette[id] = type;
                return id;
            }

            private void add(int index, BlockType type) {
                int slot = index & (SIZE - 1);
                Integer known = ids.get(type);
                int id = known == null ? register(type) : known;
                setType(slot, id);
                if (counts[id]++ == 0) present.set(id);
                classified++;
            }

            private boolean remove(int index) {
                int id = type(index);
                setType(index & (SIZE - 1), EXCLUDED);
                if (id <= UNCLASSIFIED) return false;
                if (--counts[id] == 0) present.clear(id);
                classified--;
                return true;
            }

            private BlockType blockType(int index) {
                int id = type(index);
                return id > UNCLASSIFIED ? palette[id] : null;
            }

            private int firstAllowed(BlockType source) {
                int id = present.nextSetBit(1);
                while (id >= 0 && source.rejects(palette[id])) id = present.nextSetBit(id + 1);
                return id;
            }

            private int rejectedCount(BlockType source) {
                int count = 0;
                for (int id = present.nextSetBit(1); id >= 0; id = present.nextSetBit(id + 1))
                    if (source.rejects(palette[id])) count += counts[id];
                return count;
            }

            private boolean rejects(BlockType source, int slot) {
                BlockType target = blockType(slot);
                return target != null && source.rejects(target);
            }

            private BitSet rejections(BlockType source, VeinProfile profile) {
                BitSet positions = rejectedPositions == null ? null : rejectedPositions.get(source);
                if (positions != null && profile != null) profile.sectionMaskHits++;
                return positions;
            }

            /** Records only definite rejections found during traversal. A slot never changes type while active. */
            private BitSet createRejections(BlockType source, VeinProfile profile) {
                if (rejectedPositions == null) rejectedPositions = new IdentityHashMap<>(2);
                BitSet positions = new BitSet();
                rejectedPositions.put(source, positions);
                if (profile != null) profile.sectionMaskBuilds++;
                return positions;
            }

        }

        /** Looks up the active sections while following the preordered offsets. */
        private static final class Window {

            private long deadline;

            private boolean outOfTime() {
                return deadline != 0 && System.nanoTime() - deadline >= 0;
            }

            private static final Column EMPTY_COLUMN = new Column(0, null);

            private final int step;
            private final int originX, originY, originZ;
            private int reach;
            private final Neighbors neighbors;
            private final FacingOrder facing;
            private final World world;
            private final VeinProfile profile;
            private final Map<Long, Column> columns = new HashMap<>();
            private Map<Object, ActiveSection> observedPalettes;
            private boolean watchPalettes;
            private SectionFilter sections;
            private Frame<?> visiting;
            private ActiveSection selected;
            private Frame<?> firstLinkFrame;
            private int directLimit, untypedDirectLimit;
            private BitSet rankBits;
            private int sectionCount, cachedX, cachedZ, frameGeneration;
            private Column cachedColumn;
            private Spatial spatial;
            private int paletteEpoch, comparisonRevision;
            private boolean recheckQueuedSections;

            private Window(int reach, Neighbors neighbors, World world, int originX, int originY, int originZ, VeinProfile profile) {
                this.neighbors = neighbors;
                step = Math.max(1, neighbors.range);
                facing = new FacingOrder(searchingPlayer(), step);
                this.world = world;
                this.profile = profile;
                this.originX = originX;
                this.originY = originY;
                this.originZ = originZ;
                this.reach = reach;
            }

            private int offsetX(int rank) {
                return neighbors.offsets[rank + facing.xAxis] * facing.xSign;
            }

            private int offsetY(int rank) {
                return neighbors.offsets[rank + facing.yAxis] * facing.ySign;
            }

            private int offsetZ(int rank) {
                return neighbors.offsets[rank + facing.zAxis] * facing.zSign;
            }

            private int rank(int x, int y, int z) {
                return neighbors.ranks[facing.rankBase + x * facing.xStride + y * facing.yStride + z * facing.zStride];
            }

            private Column column(int x, int z) {
                if (cachedColumn != null && x == cachedX && z == cachedZ) return cachedColumn;
                long key = ((long) x << 32) | (z & 0xffffffffL);
                Column column = columns.get(key);
                if (column == null) {
                    boolean useLoadedChunk = world.getChunkProvider() instanceof ChunkProviderServer || world instanceof MekaToolPreview.ClientWorld;
                    Chunk chunk = useLoadedChunk ? MiningSections.getLoadedChunk(world, x, z) : null;
                    int layers = useLoadedChunk ? MiningSections.loadedLayers(world, chunk) : 0xffff;
                    column = layers == 0 ? EMPTY_COLUMN : new Column(layers, chunk);
                    columns.put(key, column);
                    if (profile != null) {
                        profile.columns++;
                        if (layers == 0) profile.emptyColumns++;
                    }
                }
                cachedX = x;
                cachedZ = z;
                return cachedColumn = column;
            }

            private ActiveSection section(int x, int y, int z) {
                if (y < 0 || y >= 256) return null;
                int layer = y >> 4;
                if (world.isRemote) MekaToolPreview.observe(x >> 4, z >> 4, 1 << layer);
                Column column = column(x >> 4, z >> 4);
                if ((column.layers & (1 << layer)) == 0) return null;
                return section(column, x & ~15, layer, z & ~15);
            }

            private ActiveSection section(Column column, int x, int layer, int z) {
                ActiveSection section = column.sections[layer];
                if (section == null) {
                    BitSet positions = reachablePositions(x, z);
                    if (positions == null) {
                        column.layers &= ~(1 << layer);
                        return null;
                    }
                    section = column.sections[layer] = new ActiveSection(sectionCount++, positions, column.chunk);
                    if (profile != null) profile.sections = sectionCount;
                }
                return section.remaining == 0 ? null : section;
            }

            private BitSet reachablePositions(int x, int z) {
                int minX = startOfAxis(originX, x), endX = endOfAxis(originX, x);
                int minZ = startOfAxis(originZ, z), endZ = endOfAxis(originZ, z);
                if (minX >= endX || minZ >= endZ) return null;
                BitSet positions = new BitSet(ActiveSection.SIZE);
                if (minX == 0 && minZ == 0 && endX == 16 && endZ == 16) {
                    positions.set(0, ActiveSection.SIZE);
                    return positions;
                }
                for (int blockX = minX; blockX < endX; blockX++) {
                    for (int blockY = 0; blockY < 16; blockY++) {
                        int row = (blockX << 8) | (blockY << 4);
                        positions.set(row + minZ, row + endZ);
                    }
                }
                return positions;
            }

            private int startOfAxis(int center, int start) {
                return reach <= 0 ? 0 : (int) Math.min(16, Math.max(0, (long) center - start - reach));
            }

            private int endOfAxis(int center, int start) {
                return reach <= 0 ? 16 : (int) Math.max(0, Math.min(16, (long) center - start + reach + 1));
            }

            private static final class Column {

                private int layers;
                private final ActiveSection[] sections;
                private final Chunk chunk;

                private Column(int layers, Chunk chunk) {
                    this.layers = layers;
                    this.chunk = chunk;
                    sections = layers == 0 ? null : new ActiveSection[16];
                }

            }


            /** Local palettes only grow until Minecraft replaces them. */
            private void paletteChanged(Object storage) {
                if (observedPalettes == null) return;
                ActiveSection section = observedPalettes.get(storage);
                if (section == null || section.palette.unchanged()) return;
                observedPalettes.remove(storage);
                paletteEpoch++;
                section.palette = null;
                section.paletteSource = -1;
                if (section.otherPaletteSources != null) section.otherPaletteSources.clear();
                // A paused frame may still be using the old queue or rank bits.
                if (visiting != null && section.paletteFrame == frameGeneration) release(visiting);
            }

            private void watchPalettes() {
                if (watchPalettes || sections == null) return;
                watchPalettes = true;
                for (Column column : columns.values()) {
                    if (column.sections == null) continue;
                    for (int layer = 0; layer < column.sections.length; layer++) {
                        ActiveSection section = column.sections[layer];
                        if (section == null) continue;
                        if (section.palette != null) watchPalette(section);
                        else if (visiting != null && section.paletteFrame == frameGeneration)
                            rejectsPalette(visiting, visiting.block.type, section, layer, true);
                    }
                }
            }

            private void watchPalette(ActiveSection section) {
                if (observedPalettes == null) observedPalettes = new IdentityHashMap<>();
                observedPalettes.put(section.palette.storage(), section);
            }

            private boolean rejectsPalette(Frame<?> frame, BlockType type, ActiveSection section, int layer, boolean remember) {
                if (sections == null) return false;
                int source = type == null ? 0 : type.id + 1;
                if (!section.paletteRejects(source)) {
                    Consumer<PaletteRejection> save = !remember || section.palette != null ? null : rejection -> {
                        section.palette = rejection;
                        if (watchPalettes) watchPalette(section);
                    };
                    if (!sections.rejects(frame.block, section.chunk, layer, save)) return false;
                    if (remember) section.rejectPalette(source);
                }
                section.paletteFrame = frameGeneration;
                if (profile != null) profile.paletteSkips++;
                return true;
            }

            private boolean exhausted(Frame<?> frame) {
                if (spatial == null || !spatial.exhausted(frame)) return false;
                if (profile != null) profile.emptySectionWindows++;
                return true;
            }

            private static final int DIRECT_PREFIX = 256 * 3;

            private int directLimit(Frame<?> frame) {
                BlockType type = frame.block.type;
                if (frame.nextOffset == 0) {
                    firstLinkFrame = frame;
                    directLimit = Math.max(DIRECT_PREFIX, type == null ? untypedDirectLimit : type.directLimit);
                }
                if (firstLinkFrame != frame) return DIRECT_PREFIX;
                if (frame.nextOffset == directLimit) setDirectLimit(type, 0);
                return directLimit;
            }

            private void setDirectLimit(BlockType type, int offset) {
                if (type == null) untypedDirectLimit = offset;
                else type.directLimit = offset;
            }

            private void recordLink(Frame<?> frame, int offset) {
                recheckQueuedSections = false;
                if (firstLinkFrame != frame) return;
                firstLinkFrame = null;
                if (spatial == null) return;
                if (visiting != frame || (offset - spatial.indexStart) / 3 < spatial.projected) {
                    // Bound the learned walk by the work of projecting one full section.
                    setDirectLimit(frame.block.type, Math.min(offset + 3, ActiveSection.SIZE * 3));
                }
            }

            private int next(Frame<?> frame, boolean chained) {
                if (spatial == null) spatial = new Spatial();
                recheckQueuedSections = !chained && sections != null;
                if (profile == null) return spatial.next(frame, chained);
                long started = System.nanoTime(), indexed = profile.indexNanos;
                int offset = spatial.next(frame, chained);
                profile.sectionNanos += System.nanoTime() - started - (profile.indexNanos - indexed);
                return offset;
            }

            private void comparisonLearned() {
                if (recheckQueuedSections) comparisonRevision++;
            }

            private void release(Frame<?> frame) {
                if (visiting != frame) return;
                rankBits.clear();
                spatial.areasByRank.clear();
                visiting = null;
            }

            private final class Spatial {

                private final Map<Long, Area> tiles = new HashMap<>();
                private final PriorityQueue<RankedArea> areasByRank = new PriorityQueue<>((a, b) -> Integer.compare(a.rank, b.rank));
                private int minX, maxX, minZ, maxZ, layers, source;
                private int emptyMinX, emptyMaxX, emptyMinZ, emptyMaxZ, emptyLayers, emptySource = -1, emptyEpoch;
                private boolean viableSection;
                private boolean cacheExclusions;
                private int indexStart, projected;

                private int source(Frame<?> frame) {
                    BlockType type = frame.block.type;
                    return type == null ? 0 : type.id + 1;
                }

                private boolean exhausted(Frame<?> frame) {
                    return emptySource == source(frame) && emptyEpoch == paletteEpoch && (neighbors.layers(frame.y) & ~emptyLayers) == 0
                            && (frame.x - step) >> 4 >= emptyMinX && (frame.x + step) >> 4 <= emptyMaxX
                            && (frame.z - step) >> 4 >= emptyMinZ && (frame.z + step) >> 4 <= emptyMaxZ;
                }

                private int next(Frame<?> frame, boolean chained) {
                    if (visiting != frame || source != source(frame)) {
                        // Keep the previous frame until another frame needs the section queue.
                        if (visiting != null) release(visiting);
                        open(frame, chained);
                    }
                    int offset = frame.nextOffset;
                    int next = rankBits.nextSetBit(offset / 3);
                    while (!areasByRank.isEmpty() && (next < 0 || areasByRank.peek().rank <= next)) {
                        if (outOfTime()) return -1;
                        RankedArea entry = areasByRank.remove();
                        Area region = entry.area;
                        if (entry.layer < 0) expand(frame, region);
                        else {
                            int first = fill(frame, entry);
                            if (first >= 0 && (next < 0 || first < next)) next = first;
                        }
                    }
                    if (next < 0) {
                        if (!viableSection) {
                            emptyMinX = minX;
                            emptyMaxX = maxX;
                            emptyMinZ = minZ;
                            emptyMaxZ = maxZ;
                            emptyLayers = layers;
                            emptySource = source;
                            emptyEpoch = paletteEpoch;
                        }
                        return -1;
                    }
                    int i = next * 3;
                    selected = section(frame.x + offsetX(i), frame.y + offsetY(i), frame.z + offsetZ(i));
                    return i;
                }

                private void open(Frame<?> frame, boolean chained) {
                    visiting = frame;
                    frameGeneration++;
                    indexStart = frame.nextOffset;
                    projected = 0;
                    if (rankBits == null) rankBits = new BitSet();
                    if (profile != null) profile.sectionFrames++;
                    int cx = frame.x >> 4, cz = frame.z >> 4;
                    minX = cx + neighbors.firstColumn[frame.x & 15];
                    maxX = cx + neighbors.lastColumn[frame.x & 15];
                    minZ = cz + neighbors.firstColumn[frame.z & 15];
                    maxZ = cz + neighbors.lastColumn[frame.z & 15];
                    layers = neighbors.layers(frame.y);
                    source = source(frame);
                    viableSection = false;
                    cacheExclusions = chained;
                    for (int x = minX & -SECTION_INDEX_TILE; x <= maxX; x += SECTION_INDEX_TILE) {
                        for (int z = minZ & -SECTION_INDEX_TILE; z <= maxZ; z += SECTION_INDEX_TILE) {
                            long key = ((long) x << 32) | (z & 0xffffffffL);
                            Area region = tiles.get(key);
                            if (region == null) {
                                region = new Area(x, z, SECTION_INDEX_TILE, null);
                                tiles.put(key, region);
                            }
                            queue(frame, region);
                        }
                    }
                }

                private void queue(Frame<?> frame, Area area) {
                    if (area.x > maxX || area.x + area.size <= minX || area.z > maxZ || area.z + area.size <= minZ) return;
                    if ((layers & ~area.blocked(source, paletteEpoch)) == 0) {
                        if (profile != null) profile.skippedAreas++;
                        return;
                    }
                    areasByRank.add(new RankedArea(area, -1, lowerRank(frame, area, -1)));
                }

                private void expand(Frame<?> frame, Area area) {
                    if (area.size != 1) {
                        if (area.children == null) {
                            int half = area.size / 2;
                            area.children = new Area[]{new Area(area.x, area.z, half, area), new Area(area.x, area.z + half, half, area),
                                    new Area(area.x + half, area.z, half, area), new Area(area.x + half, area.z + half, half, area)};
                        }
                        for (Area child : area.children) queue(frame, child);
                        return;
                    }
                    if (world.isRemote) MekaToolPreview.observe(area.x, area.z, layers);
                    if (area.column == null) area.column = column(area.x, area.z);
                    for (int occupied = area.column.layers & layers & ~area.blocked(source, paletteEpoch); occupied != 0; occupied &= occupied - 1) {
                        int layer = Integer.numberOfTrailingZeros(occupied);
                        ActiveSection section = allowedSection(frame, area, layer);
                        if (section != null)
                            areasByRank.add(new RankedArea(area, layer, lowerRank(frame, area, layer), section, comparisonRevision));
                    }
                    refresh(area);
                }

                private int lowerRank(Frame<?> frame, Area area, int layer) {
                    int dx = neighbors.nearest(area.x, frame.x, area.scale);
                    int dy = layer < 0 ? step : neighbors.nearest(layer, frame.y, 0);
                    int dz = neighbors.nearest(area.z, frame.z, area.scale);
                    return Math.max(frame.nextOffset, rank(dx, dy, dz)) / 3;
                }

                private void refresh(Area area) {
                    while (area != null) {
                        int blocked = 0xffff, occupied = 0;
                        if (area.column != null) {
                            occupied = area.column.layers;
                            for (int visit = occupied; visit != 0; visit &= visit - 1) {
                                int layer = Integer.numberOfTrailingZeros(visit);
                                ActiveSection section = area.column.sections[layer];
                                if (section == null || section.remaining > 0 && !section.completed(visiting.block.type) && !section.paletteRejects(source))
                                    blocked &= ~(1 << layer);
                            }
                        } else {
                            for (Area child : area.children) {
                                occupied |= child.occupied;
                                blocked &= child.blocked(source, paletteEpoch);
                            }
                        }
                        if (area.occupied == occupied && area.blocked(source, paletteEpoch) == blocked) return;
                        area.occupied = occupied;
                        area.source = source;
                        area.epoch = paletteEpoch;
                        area.blocked = blocked;
                        area = area.parent;
                    }
                }

                private ActiveSection allowedSection(Frame<?> frame, Area area, int layer) {
                    ActiveSection section = section(area.column, area.x << 4, layer, area.z << 4);
                    BlockType type = frame.block.type;
                    if (section == null) return null;
                    if (section.complete(type, profile)) {
                        if (profile != null) profile.skippedSections++;
                        return null;
                    }
                    return rejectsPalette(frame, type, section, layer, cacheExclusions || watchPalettes) ? null : section;
                }

                private int fill(Frame<?> frame, RankedArea entry) {
                    Area area = entry.area;
                    ActiveSection section = entry.section;
                    BlockType type = frame.block.type;
                    int layer = entry.layer;
                    if (recheckQueuedSections && entry.revision != comparisonRevision
                            && rejectsPalette(frame, type, section, layer, cacheExclusions || watchPalettes)) {
                        refresh(area);
                        return -1;
                    }
                    viableSection = true;
                    int x = (area.x << 4) - frame.x, y = (layer << 4) - frame.y, z = (area.z << 4) - frame.z;
                    if (!section.hasCandidateInRange(type, x, y, z, step, profile)) return -1;
                    long started = profile == null ? 0 : System.nanoTime();
                    if (profile != null) profile.openedSections++;
                    projected += section.candidates(type);
                    Section classified = type == null || type.rejected == null ? null : section.types;
                    BitSet rejected = classified == null ? null : classified.rejections(type, profile);
                    int minimum = Integer.MAX_VALUE;
                    int minX = Math.max(0, -step - x), maxX = Math.min(15, step - x);
                    int minY = Math.max(0, -step - y), maxY = Math.min(15, step - y);
                    int minZ = Math.max(0, -step - z), maxZ = Math.min(15, step - z);
                    int end = (maxX << 8) | (maxY << 4) | maxZ;
                    int slot = section.nextCandidate(rejected, (minX << 8) | (minY << 4) | minZ);
                    while (slot >= 0 && slot <= end) {
                        int bx = slot >> 8, by = (slot >> 4) & 15, bz = slot & 15;
                        int next = slot + 1;
                        if (by < minY) next = (bx << 8) | (minY << 4) | minZ;
                        else if (by > maxY) next = ((bx + 1) << 8) | (minY << 4) | minZ;
                        else if (bz < minZ) next = (slot & ~15) | minZ;
                        else if (bz > maxZ) next = (slot & ~15) + 16 + minZ;
                        else if (classified != null && classified.rejects(type, slot)) {
                            if (rejected == null) rejected = classified.createRejections(type, profile);
                            rejected.set(slot);
                        } else {
                            int rank = rank(x + bx + step, y + by + step, z + bz + step);
                            if (rank >= frame.nextOffset) {
                                rankBits.set(rank / 3);
                                minimum = Math.min(minimum, rank / 3);
                            }
                        }
                        slot = section.nextCandidate(rejected, next);
                    }
                    if (profile != null) profile.indexNanos += System.nanoTime() - started;
                    return minimum == Integer.MAX_VALUE ? -1 : minimum;
                }

            }

            private static final class Area {

                private final int x, z, size, scale;
                private final Area parent;
                private Area[] children;
                private Column column;
                private int occupied = 0xffff, source = -1, epoch, blocked;

                private Area(int x, int z, int size, Area parent) {
                    this.x = x;
                    this.z = z;
                    this.size = size;
                    scale = Integer.numberOfTrailingZeros(size);
                    this.parent = parent;
                }

                private int blocked(int source, int epoch) {
                    return source == this.source && epoch == this.epoch ? blocked : ~occupied & 0xffff;
                }

            }

            private static final class RankedArea {

                private final Area area;
                private final int layer, rank, revision;
                private final ActiveSection section;

                private RankedArea(Area area, int layer, int rank) {
                    this(area, layer, rank, null, 0);
                }

                private RankedArea(Area area, int layer, int rank, ActiveSection section, int revision) {
                    this.area = area;
                    this.layer = layer;
                    this.rank = rank;
                    this.section = section;
                    this.revision = revision;
                }

            }

        }

        public boolean minesDuringSearch() {
            return harvest != null;
        }

        public Chunk inspectionChunk() {
            return window.selected.chunk;
        }

        @SuppressWarnings("unchecked")
        public Candidate<T> cachedState(BlockInfo.State state) {
            Candidate<T> candidate = (Candidate<T>) state.candidate;
            if (profile != null && candidate != null) profile.stateHits++;
            return candidate;
        }

        public Candidate<T> rememberState(BlockInfo.State state, Candidate<T> candidate) {
            state.candidate = candidate;
            window.comparisonLearned();
            if (profile != null) profile.cachedStates++;
            return candidate;
        }

        public static boolean rejectsCachedState(Candidate<?> from, BlockInfo.State state) {
            if (state == null) return false;
            Candidate<?> target = state.candidate;
            return target == Candidate.SKIP || (target != null && target.type != null && from.type != null && from.type.rejects(target.type));
        }

        public OreNames ores(ItemStack stack) {
            if (stack == null || stack.getItem() == null) return OreNames.EMPTY;
            return ores(stack.getItem(), stack.getItemDamage(), stack);
        }

        public OreNames ores(Item item, int metadata) {
            return item == null ? OreNames.EMPTY : ores(item, metadata, null);
        }

        private OreNames ores(Item item, int damage, ItemStack pick) {
            Map<Integer, OreNames> variants = itemOres.computeIfAbsent(item, key -> new HashMap<>());
            return variants.computeIfAbsent(damage, metadata -> {
                ItemStack stack = pick != null ? pick : new ItemStack(item, 1, metadata);
                Set<String> exact = new HashSet<>(), partial = new HashSet<>();
                Set<String> veinExact = veinPartial ? Collections.emptySet() : new HashSet<>();
                int veinKinds = 0;
                for (String name : OreDictCache.getOreDictName(stack)) {
                    if (name.isEmpty()) continue;
                    String lower = name.toLowerCase(Locale.ROOT);
                    if (allPartial) {
                        partial.add(lower);
                        for (String word : ORE_WORD_BOUNDARY.split(name)) partial.add(word.toLowerCase(Locale.ROOT));
                    } else if (allExact) exact.add(name);
                    if (veinPartial) veinKinds |= veinKinds(lower);
                    else if (veinKind(name) != null) veinExact.add(name);
                }
                if (veinKinds == 0 && veinExact.isEmpty() && exact.isEmpty() && partial.isEmpty()) return OreNames.EMPTY;
                return oreGroups.computeIfAbsent(new OreNames(veinExact, exact, partial, veinKinds, oreGroups.size()), group -> group);
            });
        }

        private enum OreMatch { NONE, VEIN, EXTENDED }

        private OreMatch oreMatch(OreNames from, OreNames to) {
            if (from.isEmpty() || to.isEmpty()) return OreMatch.NONE;
            if (from == to) return from.veinKinds != 0 || !from.veinExact.isEmpty() ? OreMatch.VEIN : OreMatch.EXTENDED;
            OreNames first = from.index < to.index ? from : to;
            OreNames second = first == from ? to : from;
            return oreMatches.computeIfAbsent(first, names -> new IdentityHashMap<>())
                    .computeIfAbsent(second, names -> matchesOreNames(first, names));
        }

        private OreMatch matchesOreNames(OreNames from, OreNames to) {
            if ((from.veinKinds & to.veinKinds) != 0 || !Collections.disjoint(from.veinExact, to.veinExact)) return OreMatch.VEIN;
            if (!Collections.disjoint(from.exact, to.exact) || !Collections.disjoint(from.partial, to.partial)) return OreMatch.EXTENDED;
            for (String left : from.partial)
                for (String right : to.partial)
                    if (left.contains(right) || right.contains(left)) return OreMatch.EXTENDED;
            return OreMatch.NONE;
        }

        public static final class OreNames {

            public static final OreNames EMPTY = new OreNames(Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), 0, -1);

            private final Set<String> veinExact, exact, partial;
            private final int veinKinds, index, hash;

            private OreNames(Set<String> veinExact, Set<String> exact, Set<String> partial, int veinKinds, int index) {
                this.veinExact = veinExact;
                this.exact = exact;
                this.partial = partial;
                this.veinKinds = veinKinds;
                this.index = index;
                hash = ((31 * veinExact.hashCode() + exact.hashCode()) * 31 + partial.hashCode()) * 31 + veinKinds;
            }

            public boolean isEmpty() {
                return this == EMPTY;
            }

            public boolean matchesVein() {
                return veinKinds != 0 || !veinExact.isEmpty();
            }

            @Override
            public boolean equals(Object other) {
                if (this == other) return true;
                if (!(other instanceof OreNames)) return false;
                OreNames names = (OreNames) other;
                return hash == names.hash && veinKinds == names.veinKinds && veinExact.equals(names.veinExact)
                        && exact.equals(names.exact) && partial.equals(names.partial);
            }

            @Override
            public int hashCode() {
                return hash;
            }

        }

        public static class Candidate<T> {

            private static final Candidate<?> SKIP = new Candidate<>(null, OreNames.EMPTY, null, null, null);

            private final Coord4D position;
            private final OreNames ores;
            private final T detail;
            private final Object state;
            private final Predicate<Coord4D> current;
            private boolean classified;
            private BlockType type;

            public Candidate(Coord4D position, OreNames ores, T detail, Object state, Predicate<Coord4D> current) {
                this.position = position;
                this.ores = ores;
                this.detail = detail;
                this.state = state;
                this.current = current;
            }

            public Coord4D position() {
                return position;
            }

            T detail() {
                return detail;
            }

            @SuppressWarnings("unchecked")
            public static <T> Candidate<T> skip() {
                return (Candidate<T>) SKIP; // Never compared or changed.
            }

            private boolean isCurrent(Coord4D position) {
                return current == null || current.test(position);
            }

        }

    }

}
