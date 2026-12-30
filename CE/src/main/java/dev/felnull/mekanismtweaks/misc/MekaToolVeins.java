package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.misc.BlockInfo.Placed;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Candidate;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.OreNames;
import mekanism.api.Coord4D;
import dev.felnull.mekanismtweaks.misc.MekaGearLevels.Blasting;
import dev.felnull.mekanismtweaks.misc.MekaGearLevels.VeinTargets;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;

public final class MekaToolVeins {

    private static final Constructor<?> miningTarget = targetConstructor();

    public static Map<BlockPos, Object> find(World world, Map<BlockPos, IBlockState> initial, EntityPlayer player,
                                            ItemStack tool, BlockPos origin, int range, boolean extended,
                                            BiFunction<Coord4D, VeinTargets<BlockPos>, Harvest.Result> breakBlock) {
        Coord4D start = new Coord4D(origin, world);
        Blasting<?, ?> blasting = initial instanceof Blasting ? (Blasting<?, ?>) initial : null;
        VeinTargets<BlockPos> targets = new VeinTargets<>(range, blasting);
        return new Harvest(player, coordinate -> breakBlock.apply(coordinate, targets))
                .during(() -> find(world, initial, player, tool, origin, range, extended, targets));
    }

    private static Map<BlockPos, Object> find(World world, Map<BlockPos, IBlockState> initial, EntityPlayer player, ItemStack tool,
                                               BlockPos origin, int range, boolean extended, VeinTargets<BlockPos> targets) {
        Coord4D start = new Coord4D(origin, world);
        Set<Coord4D> found = new LinkedHashSet<>();
        GabaAna settings = GabaAna.searching();
        int neighbors = MiningPower.veinNeighbors(MekaToolModuleHelper.getBlastingRadius(tool));
        Search<Placed> search = new Search<>(start, found, 0, settings, extended, -1, world, neighbors);
        IBlockState originState = initial.get(origin);
        Vec3d center = new Vec3d(origin).add(.5, .5, .5);
        RayTraceResult hit = hit(world, origin, originState, player);
        BlockInfo blocks = new BlockInfo(world, player, tool, hit == null ? new RayTraceResult(center, EnumFacing.UP, origin) : hit, settings, extended);
        ItemStack pick = blocks.pick(originState, origin);
        if (range <= 0 || !extended && !search.ores(pick).matchesVein()) {
            Map<BlockPos, IBlockState> area = range > 0 && settings.selectiveVeinBlasting && initial instanceof Blasting // Off a vein, the area without the veins.
                    ? ((Blasting<BlockPos, IBlockState>) initial).only(pos -> !search.ores(blocks.pick(initial.get(pos), pos)).matchesVein()) : initial;
            area.keySet().forEach(pos -> targets.put(pos, target(0)));
            return targets;
        }
        List<Candidate<Placed>> starts = new ArrayList<>(initial.size());
        initial.forEach((pos, state) -> {
            if (!pos.equals(origin)) starts.add(candidate(world, search, blocks, pos, state, new Coord4D(pos, world), extended));
        });
        starts.sort(Comparator.comparingInt(seed -> search.rankOffset(seed.position().x - start.x, seed.position().y - start.y, seed.position().z - start.z)));
        starts.add(0, candidate(world, search, blocks, origin, originState, start, extended));
        search.limitExtraBlocks(targets::extraBlocks);
        search.prepareOrigins(settings.selectiveVeinBlasting ? 0 : -1, true, seeds -> {
            search.limitRange(position -> {
                for (Candidate<Placed> seed : seeds) {
                    Coord4D pos = seed.position();
                    if (MiningPower.withinVeinRange(position.x - pos.x, position.y - pos.y, position.z - pos.z, range)) return true;
                }
                return false;
            });
        });
        ItemStack drop = player.isSneaking() ? blocks.harvest(originState, origin) : ItemStack.EMPTY;
        search.follow(starts, (active, coord) -> {
            BlockPos pos = coord.getPos();
            Chunk chunk = active.inspectionChunk();
            if (chunk == null && !world.isBlockLoaded(pos)) return Candidate.skip();
            IBlockState state = chunk == null ? world.getBlockState(pos) : chunk.getBlockState(pos);
            if (state.getBlock() == Blocks.AIR || state.getMaterial().isLiquid()) return Candidate.skip();
            if (player.isSneaking() && (state.getBlock() != originState.getBlock()
                    || !BlockInfo.sameVariant(pick, blocks.pick(state, pos)) || !BlockInfo.sameDrop(drop, blocks.harvest(state, pos)))) return Candidate.skip();
            return candidate(world, active, blocks, pos, state, null, extended);
        }, blocks::links, blocks::kind, null);
        return targets;
    }

    /** Of the Blasting area's blocks, in their order, those the origin chains to, as SelectiveVeinBlasting picks the veins' origins. */
    public static Map<BlockPos, IBlockState> aimedSeries(World world, Blasting<BlockPos, IBlockState> area, EntityPlayer player, ItemStack tool, BlockPos origin) {
        Coord4D start = new Coord4D(origin, world);
        return GabaAna.mining(player, tool, start, () -> {
            GabaAna settings = GabaAna.searching();
            Search<Placed> search = new Search<>(start, new LinkedHashSet<>(), 0, settings, true, -1, world);
            IBlockState originState = area.get(origin);
            RayTraceResult hit = hit(world, origin, originState, player);
            BlockInfo blocks = new BlockInfo(world, player, tool, hit == null ? new RayTraceResult(new Vec3d(origin).add(.5, .5, .5), EnumFacing.UP, origin) : hit, settings, true);
            List<Candidate<Placed>> starts = new ArrayList<>(area.size());
            starts.add(candidate(world, search, blocks, origin, originState, start, true));
            area.forEach((pos, state) -> {
                if (!pos.equals(origin)) starts.add(candidate(world, search, blocks, pos, state, new Coord4D(pos, world), true));
            });
            boolean sameBlock = GabaAna.sneaking() || !settings.disassembler;
            search.prepareOrigins(0, false, null);
            search.groupOrigins(starts, sameBlock ? (from, to, sameOreDict) -> from.state.getBlock() == to.state.getBlock() && BlockInfo.sameVariant(from.pick, to.pick)
                    : blocks::links, blocks::kind);
            Set<BlockPos> picked = new HashSet<>();
            for (Candidate<Placed> candidate : starts) picked.add(candidate.position().getPos());
            Map<BlockPos, IBlockState> series = new LinkedHashMap<>();
            area.forEach((pos, state) -> {
                if (picked.contains(pos)) series.put(pos, state);
            });
            return series;
        }, Map::size);
    }

    public static Blasting<BlockPos, IBlockState> blast(World world, BlockPos origin, IBlockState state, EntityPlayer player, int radius) {
        RayTraceResult hit = hit(world, origin, state, player);
        if (hit == null) return null;
        EnumFacing.Axis normal = hit.sideHit.getAxis();
        EnumFacing.Axis u = normal == EnumFacing.Axis.X ? EnumFacing.Axis.Z : EnumFacing.Axis.X;
        EnumFacing.Axis v = normal == EnumFacing.Axis.Y ? EnumFacing.Axis.Z : EnumFacing.Axis.Y;
        double x = hit.hitVec.x - origin.getX(), y = hit.hitVec.y - origin.getY(), z = hit.hitVec.z - origin.getZ();
        GabaAna settings = GabaAna.of(player);
        int edgeU = Blasting.edge(u == EnumFacing.Axis.X ? x : z, settings.blastingTrim);
        int edgeV = Blasting.edge(v == EnumFacing.Axis.Y ? y : z, settings.blastingTrim);
        Blasting<BlockPos, IBlockState> blocks = new Blasting<>(radius, 2 * radius + (edgeU == 0 ? 1 : 0), 2 * radius + (edgeV == 0 ? 1 : 0));
        for (int a = -radius + (edgeU > 0 ? 1 : 0); a <= radius - (edgeU < 0 ? 1 : 0); a++) {
            for (int b = -radius + (edgeV > 0 ? 1 : 0); b <= radius - (edgeV < 0 ? 1 : 0); b++) {
                BlockPos pos = origin.add(u == EnumFacing.Axis.X ? a : 0, v == EnumFacing.Axis.Y ? b : 0,
                        normal == EnumFacing.Axis.Y ? b : normal == EnumFacing.Axis.X ? a : 0);
                if (!world.isBlockLoaded(pos)) continue;
                IBlockState candidate = world.getBlockState(pos);
                float hardness = candidate.getBlockHardness(world, pos);
                if (candidate.getBlock() != Blocks.AIR && !candidate.getMaterial().isLiquid()
                        && (hardness > 0 || settings.blastingZeroHardness && hardness == 0)) blocks.put(pos, candidate, a, b);
            }
        }
        return blocks;
    }

    private static RayTraceResult hit(World world, BlockPos origin, IBlockState state, EntityPlayer player) {
        Vec3d eye = player.getPositionEyes(1);
        double reach = player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue();
        return state.collisionRayTrace(world, origin, eye, eye.add(player.getLook(1).scale(reach)));
    }

    private static Candidate<Placed> candidate(World world, Search<Placed> search, BlockInfo blocks, BlockPos pos, IBlockState state,
                                               Coord4D origin, boolean extended) {
        if (origin == null) {
            Candidate<Placed> cached = search.cachedState(blocks.state(state));
            if (cached != null) return cached;
        }
        float hardness = blocks.hardness(state, pos);
        if (hardness < 0 && origin == null) return Candidate.skip();
        ItemStack pick = blocks.pick(state, pos);
        OreNames ores = search.ores(pick);
        if (origin == null && !extended && ores.isEmpty()) return Candidate.skip();
        Placed placed = new Placed(pos, state, pick, hardness);
        Predicate<Coord4D> current = position -> {
            BlockPos target = position.getPos();
            if (!world.isBlockLoaded(target) || world.getBlockState(target) != state) return false;
            blocks.keep(placed);
            return true;
        };
        Candidate<Placed> candidate = new Candidate<>(origin, ores, placed, state, current);
        return origin == null && blocks.canShareComparison(state, pos, pick)
                ? search.rememberState(blocks.state(state), candidate) : candidate;
    }

    public static Object target(int distance) {
        try {
            return miningTarget.newInstance(distance, false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** CE's harvest loop consumes its own private MiningTarget values. */
    private static Constructor<?> targetConstructor() {
        try {
            Constructor<?> target = Class.forName("mekanism.mekasuit.common.content.gear.MekaToolMiningHelper$MiningTarget").getDeclaredConstructor(int.class, boolean.class);
            target.setAccessible(true);
            return target;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

}
