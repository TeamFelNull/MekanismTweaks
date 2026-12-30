package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MinecraftUtil;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import mekanism.api.NBTConstants;
import mekanism.common.MekanismModules;
import mekanism.common.config.MekanismConfig;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.util.ItemDataUtils;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Supplier;

/** A render frame can reuse the last search until its inputs or the client world change. */
public final class MekaToolPreview {

    public static final MekaToolPreview client = new MekaToolPreview();
    public static final MekaToolPreview disassembler = new MekaToolPreview();
    private static final ThreadLocal<MekaToolPreview> active = new ThreadLocal<>();

    private WeakReference<World> world;
    private BlockPos pos;
    private IBlockState state;
    private EnumFacing facing;
    private EnumFacing hitFace;
    private int edges;
    private int vertical;
    private int neighbors;
    private boolean sneak;
    private boolean unifiedVein;
    private ItemStack stack;
    private GabaAna settings;
    private double storedEnergy;
    private double energyForAll = Double.POSITIVE_INFINITY;
    private boolean dirty, refreshing;
    private Map<BlockPos, IBlockState> displayed;
    private final Map<BlockPos, Boolean> visible = new HashMap<>();
    private final Long2IntOpenHashMap watched = new Long2IntOpenHashMap();
    private AtomicDisassemblerSearch pending;
    private Object2IntLinkedOpenHashMap<BlockPos> veinTargets;

    public Map<BlockPos, IBlockState> get(World level, EntityPlayer player, ItemStack tool, BlockPos target, IBlockState block, EnumFacing face,
                                        Supplier<Map<BlockPos, IBlockState>> search) {
        return get(level, player, tool, target, block, face, 0, search);
    }

    public Map<BlockPos, IBlockState> get(World level, EntityPlayer player, ItemStack tool, BlockPos target, IBlockState block, EnumFacing face,
                                        int hitEdges, Supplier<Map<BlockPos, IBlockState>> search) {
        if (!(level instanceof ClientWorld)) return search.get();
        EnumFacing currentFacing = player.getHorizontalFacing();
        int currentVertical = MinecraftUtil.verticalLook(player);
        boolean sneaking = player.isSneaking();
        boolean currentUnifiedVein = MekanismTweaks.atomicDisassemblerUnifiedVeinCalc;
        GabaAna currentSettings = GabaAna.of(player);
        int currentNeighbors = GabaAna.neighborRange();
        boolean energized = tool.getItem() instanceof ItemMekaTool || tool.getItem() instanceof ItemAtomicDisassembler;
        double energy = energized ? StorageUtils.getStoredEnergy(tool) : 0;
        boolean reuse = world != null && world.get() == level && pos.equals(target) && state == block
                && facing == currentFacing && hitFace == face && edges == hitEdges && vertical == currentVertical
                && neighbors == currentNeighbors && sneak == sneaking && unifiedVein == currentUnifiedVein && settings == currentSettings
                && (ItemStack.areItemStacksEqual(stack, tool) || energized && sameMiningSettings(stack, tool));
        if (reuse && !dirty && pending == null && (storedEnergy == energy || energy >= energyForAll)) return displayed;
        if (!reuse || dirty) {
            boolean keepDisplay = reuse && displayed != null && (energy >= storedEnergy || energy >= energyForAll);
            clearPending();
            refreshing = keepDisplay;
            if (refreshing) displayed.entrySet().removeIf(entry -> !level.isBlockLoaded(entry.getKey())
                    || level.getBlockState(entry.getKey()) != entry.getValue());
            else displayed = null;
        }

        long start = VeinProfile.ENABLED ? System.nanoTime() : 0;
        Map<BlockPos, IBlockState> found;
        energyForAll = Double.POSITIVE_INFINITY;
        active.set(this);
        try {
            observe(target);
            found = search.get();
            long searched = start == 0 ? 0 : System.nanoTime();
            if (!refreshing || pending == null) {
                Map<BlockPos, IBlockState> surface = new HashMap<>();
                BlockPos.MutableBlockPos adjacent = new BlockPos.MutableBlockPos();
                EnumFacing[] sides = EnumFacing.values();
                found.forEach((candidate, candidateState) -> {
                    if (candidate.equals(target) || visible.computeIfAbsent(candidate, blockPos -> !enclosed(level, blockPos, adjacent, sides))) {
                        surface.put(candidate, candidateState);
                    }
                });
                displayed = surface;
                refreshing = false;
            }
            if (start != 0) VeinProfile.miningPreview(target, found.size(), displayed.size(), searched - start, System.nanoTime() - searched);
        } finally {
            active.remove();
        }
        world = new WeakReference<>(level);
        pos = target.toImmutable();
        state = block;
        facing = currentFacing;
        hitFace = face;
        edges = hitEdges;
        vertical = currentVertical;
        neighbors = currentNeighbors;
        sneak = sneaking;
        unifiedVein = currentUnifiedVein;
        if (!reuse) stack = tool.copy();
        storedEnergy = energy;
        settings = currentSettings;
        return displayed;
    }

    /** Resumes the preview and returns the candidates for read-only traversal in this frame. */
    public static Object2IntMap<BlockPos> resumeTargets() {
        MekaToolPreview preview = active.get();
        if (preview == null || preview.veinTargets == null) return null;
        if (preview.pending != null && preview.pending.resumePreview()) preview.pending = null;
        return preview.veinTargets;
    }

    public static Object2IntMap<BlockPos> keepSearch(AtomicDisassemblerSearch search, Object2IntLinkedOpenHashMap<BlockPos> targets) {
        MekaToolPreview preview = active.get();
        if (preview == null) return targets;
        preview.pending = search.hasRemaining() ? search : null;
        preview.veinTargets = targets;
        return targets;
    }

    public void clearPending() {
        pending = null;
        veinTargets = null;
        visible.clear();
        watched.clear();
        dirty = false;
        energyForAll = Double.POSITIVE_INFINITY;
    }

    public static void observe(BlockPos pos) {
        if (pos.getY() >= 0 && pos.getY() < 256) observe(pos.getX() >> 4, pos.getZ() >> 4, 1 << (pos.getY() >> 4));
    }

    static void observe(int chunkX, int chunkZ, int sections) {
        MekaToolPreview preview = active.get();
        if (preview == null) return;
        long key = ChunkPos.asLong(chunkX, chunkZ);
        int known = preview.watched.get(key);
        if ((known & sections) != sections) preview.watched.put(key, known | sections);
    }

    public static void changed(World level, int chunkX, int chunkZ, int sections) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        client.invalidate(level, key, sections);
        disassembler.invalidate(level, key, sections);
    }

    private void invalidate(World level, long key, int sections) {
        if (!dirty && world != null && world.get() == level && (watched.get(key) & sections) != 0) dirty = true;
    }

    public static void recordFullBudget(double budget) {
        MekaToolPreview preview = active.get();
        if (preview != null) preview.energyForAll = budget;
    }

    private static boolean sameMiningSettings(ItemStack previous, ItemStack tool) {
        if (!ItemStack.areItemsEqual(previous, tool) || previous.getCount() != tool.getCount()) return false;
        NBTTagCompound before = previous.getTagCompound(), after = tool.getTagCompound();
        return sameTagsExcept(before, after, ItemDataUtils.DATA_ID)
                && sameTagsExcept(mekanismData(before), mekanismData(after), NBTConstants.ENERGY_CONTAINERS);
    }

    private static NBTTagCompound mekanismData(NBTTagCompound tag) {
        NBTBase data = tag == null ? null : tag.getTag(ItemDataUtils.DATA_ID);
        return data instanceof NBTTagCompound ? (NBTTagCompound) data : null;
    }

    private static boolean sameTagsExcept(NBTTagCompound before, NBTTagCompound after, String ignored) {
        if (before == after) return true;
        int beforeSize = before == null ? 0 : before.getSize() - (before.hasKey(ignored) ? 1 : 0);
        int afterSize = after == null ? 0 : after.getSize() - (after.hasKey(ignored) ? 1 : 0);
        if (beforeSize != afterSize) return false;
        if (beforeSize == 0) return true;
        for (String key : before.getKeySet()) {
            if (!ignored.equals(key) && !before.getTag(key).equals(after.getTag(key))) return false;
        }
        return true;
    }

    public static Map<BlockPos, IBlockState> affordableBlocks(ItemMekaTool tool, World world, EntityPlayer player, ItemStack stack,
                                                             BlockPos origin, IBlockState originState, Object2IntMap<BlockPos> blocks) {
        if (blocks.isEmpty()) return Collections.emptyMap();
        boolean silk = tool.isModuleEnabled(stack, MekanismModules.SILK_TOUCH_UNIT);
        double blastEnergy = tool.getDestroyEnergy(stack, silk);
        double originCost = tool.getDestroyEnergy(blastEnergy, originState.getBlockHardness(world, origin));
        double left = StorageUtils.getStoredEnergy(stack) - MekaToolEnergy.breakEnergy(originCost, originState, player, world, origin);
        if (left < 0) return Collections.emptyMap();

        int nativeVeinLimit = MekanismConfig.current().general.disassemblerMiningCount.val();
        MekaToolVeinMining.Targets targets = blocks instanceof MekaToolVeinMining.Targets ? (MekaToolVeinMining.Targets) blocks : null;
        Map<BlockPos, IBlockState> affordable = new HashMap<>();
        double fullBudget = originCost;
        int additional = 0;
        Iterator<Object2IntMap.Entry<BlockPos>> entries = blocks.object2IntEntrySet().iterator();
        while (entries.hasNext()) {
            Object2IntMap.Entry<BlockPos> entry = entries.next();
            BlockPos candidate = entry.getKey();
            if (candidate.equals(origin)) {
                if (!originState.getBlock().isAir(originState, world, origin)) affordable.put(origin, originState);
                continue;
            }
            if (left < 0 || !world.isBlockLoaded(candidate) || !world.getWorldBorder().contains(candidate)) continue;
            IBlockState state = world.getBlockState(candidate);
            float hardness = state.getBlockHardness(world, candidate);
            if (hardness < 0 || state.getBlock().isAir(state, world, candidate)) continue;
            int distance = entry.getIntValue();
            boolean vein = distance > 0;
            double fullCost = !vein ? tool.getDestroyEnergy(blastEnergy, hardness)
                    : targets == null ? MekaToolEnergy.veinEnergy(nativeVeinLimit, additional + 1, 1) : targets.energy(candidate, additional + 1, distance);
            double cost = vein ? fullCost : MekaToolEnergy.breakEnergy(fullCost, state, player, world, candidate);
            if (cost > left) {
                left = -1;
                fullBudget = Double.POSITIVE_INFINITY;
            } else {
                left -= cost;
                fullBudget = Math.nextUp(fullBudget + fullCost);
                if (vein) additional++;
                affordable.put(candidate, state);
            }
        }
        recordFullBudget(fullBudget);
        return affordable;
    }

    private static boolean enclosed(World level, BlockPos pos, BlockPos.MutableBlockPos adjacent, EnumFacing[] sides) {
        for (EnumFacing side : sides) {
            adjacent.setPos(pos.getX() + side.getXOffset(), pos.getY() + side.getYOffset(), pos.getZ() + side.getZOffset());
            observe(adjacent);
            if (!level.isBlockLoaded(adjacent) || !level.getBlockState(adjacent).isOpaqueCube()) return false;
        }
        return true;
    }

    public interface ClientWorld {}

}
