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
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;

public final class MekaToolVeins {

    private static final String HELPER = "mekanism.mekasuit.common.content.gear.MekaToolMiningHelper";
    private static final Constructor<?> coord = constructor("Coord", int.class, int.class, int.class);
    private static final Constructor<?> miningTarget = constructor("MiningTarget", int.class, boolean.class);
    private static final Constructor<?> blockState = constructor("BlockState", Block.class, int.class);

    public static Map<Object, Object> find(World world, Map<Coord4D, Object> initial, EntityPlayer player,
                                          ItemStack tool, Coord4D start, int range, boolean extended, Blasting<?, ?> blasting,
                                          BiFunction<Coord4D, VeinTargets<Object>, Harvest.Result> breakBlock) {
        VeinTargets<Object> targets = new VeinTargets<>(range, blasting);
        return new Harvest(player, coordinate -> breakBlock.apply(coordinate, targets))
                .during(() -> find(world, initial, player, tool, start, range, extended, blasting, targets));
    }

    private static Map<Object, Object> find(World world, Map<Coord4D, Object> initial, EntityPlayer player, ItemStack tool,
                                            Coord4D start, int range, boolean extended, Blasting<?, ?> blasting, VeinTargets<Object> targets) {
        Set<Coord4D> found = new LinkedHashSet<>();
        GabaAna settings = GabaAna.searching();
        int neighbors = MiningPower.veinNeighbors(MekaToolModuleHelper.getBlastingRadius(tool));
        Search<Placed> search = new Search<>(start, found, 0, settings, extended, -1, world, neighbors);
        MovingObjectPosition hit = hit(world, start, player);
        if (hit == null) hit = new MovingObjectPosition(start.xCoord, start.yCoord, start.zCoord, 1,
                Vec3.createVectorHelper(start.xCoord + .5, start.yCoord + .5, start.zCoord + .5));
        BlockInfo blocks = new BlockInfo(world, player, tool, hit, settings, extended);
        Block originBlock = start.getBlock(world);
        int originMeta = start.getMetadata(world);
        ItemStack pick = blocks.pick(originBlock, originMeta, start.xCoord, start.yCoord, start.zCoord);
        if (range <= 0 || !extended && !search.ores(pick).matchesVein()) {
            Collection<?> area = range > 0 && settings.selectiveVeinBlasting && blasting != null ? blasting.only(pos -> { // Off a vein, the area without the veins.
                Coord4D coordinate = ((Position) pos).nin$coordinate(start.dimensionId);
                return !search.ores(blocks.pick(coordinate.getBlock(world), coordinate.getMetadata(world), coordinate.xCoord, coordinate.yCoord, coordinate.zCoord)).matchesVein();
            }).keySet() : initial.values();
            area.forEach(pos -> targets.put(pos, nativeValue(miningTarget, 0, false)));
            return targets;
        }
        List<Candidate<Placed>> starts = new ArrayList<>(initial.size());
        for (Coord4D pos : initial.keySet()) {
            if (!pos.equals(start)) starts.add(candidate(world, search, blocks, pos, pos.getBlock(world), pos.getMetadata(world), true, extended));
        }
        starts.sort(Comparator.comparingInt(seed -> search.rankOffset(seed.position().xCoord - start.xCoord,
                seed.position().yCoord - start.yCoord, seed.position().zCoord - start.zCoord)));
        starts.add(0, candidate(world, search, blocks, start, originBlock, originMeta, true, extended));
        search.limitExtraBlocks(targets::extraBlocks);
        search.prepareOrigins(settings.selectiveVeinBlasting ? 0 : -1, true, seeds -> {
            search.limitRange(position -> {
                for (Candidate<Placed> seed : seeds) {
                    Coord4D pos = seed.position();
                    if (MiningPower.withinVeinRange(position.xCoord - pos.xCoord, position.yCoord - pos.yCoord, position.zCoord - pos.zCoord, range)) return true;
                }
                return false;
            });
        });
        ItemStack drop = player.isSneaking() ? blocks.harvest(originBlock, originMeta, start.xCoord, start.yCoord, start.zCoord) : null;
        search.follow(starts, (active, pos) -> {
            int x = pos.xCoord, y = pos.yCoord, z = pos.zCoord;
            Chunk chunk = active.inspectionChunk();
            if (chunk == null && !world.blockExists(x, y, z)) return Candidate.skip();
            Block block = chunk == null ? world.getBlock(x, y, z) : chunk.getBlock(x & 15, y, z & 15);
            if (block == Blocks.air || block.getMaterial().isLiquid()) return Candidate.skip();
            int metadata = chunk == null ? world.getBlockMetadata(x, y, z) : chunk.getBlockMetadata(x & 15, y, z & 15);
            if (player.isSneaking() && (block != originBlock || !BlockInfo.sameVariant(pick, blocks.pick(block, metadata, x, y, z))
                    || !BlockInfo.sameDrop(drop, blocks.harvest(block, metadata, x, y, z)))) return Candidate.skip();
            return candidate(world, active, blocks, pos, block, metadata, false, extended);
        }, blocks::links, blocks::kind, null);
        return targets;
    }

    public static Object target(int distance) {
        return nativeValue(miningTarget, distance, false);
    }

    /** Of the Blasting area's blocks, in their order, those the origin chains to, as SelectiveVeinBlasting picks the veins' origins. */
    public static Map<Object, Object> aimedSeries(World world, Blasting<Object, Object> area, EntityPlayer player, ItemStack tool, Coord4D start) {
        return GabaAna.mining(player, tool, start, () -> {
            GabaAna settings = GabaAna.searching();
            Search<Placed> search = new Search<>(start, new LinkedHashSet<>(), 0, settings, true, -1, world);
            MovingObjectPosition hit = hit(world, start, player);
            if (hit == null) hit = new MovingObjectPosition(start.xCoord, start.yCoord, start.zCoord, 1,
                    Vec3.createVectorHelper(start.xCoord + .5, start.yCoord + .5, start.zCoord + .5));
            BlockInfo blocks = new BlockInfo(world, player, tool, hit, settings, true);
            List<Candidate<Placed>> starts = new ArrayList<>(area.size());
            starts.add(candidate(world, search, blocks, start, start.getBlock(world), start.getMetadata(world), true, true));
            Map<Coord4D, Object> keys = new HashMap<>();
            for (Object key : area.keySet()) {
                Coord4D pos = ((Position) key).nin$coordinate(start.dimensionId);
                keys.put(pos, key);
                if (!pos.equals(start)) starts.add(candidate(world, search, blocks, pos, pos.getBlock(world), pos.getMetadata(world), true, true));
            }
            boolean sameBlock = GabaAna.sneaking() || !settings.disassembler;
            search.prepareOrigins(0, false, null);
            search.groupOrigins(starts, sameBlock ? (from, to, sameOreDict) -> from.block == to.block && BlockInfo.sameVariant(from.pick, to.pick)
                    : blocks::links, blocks::kind);
            Set<Object> picked = new HashSet<>();
            for (Candidate<Placed> candidate : starts) picked.add(keys.get(candidate.position()));
            Map<Object, Object> series = new LinkedHashMap<>();
            area.forEach((key, value) -> {
                if (picked.contains(key)) series.put(key, value);
            });
            return series;
        }, Map::size);
    }

    public static Object position(Coord4D pos) {
        return nativeValue(coord, pos.xCoord, pos.yCoord, pos.zCoord);
    }

    public static Blasting<Object, Object> blast(World world, Coord4D origin, EntityPlayer player, int radius) {
        MovingObjectPosition hit = hit(world, origin, player);
        if (hit == null || hit.sideHit < 0) return null;
        boolean vertical = hit.sideHit < 2;
        boolean x = hit.sideHit < 4;
        double u = x ? hit.hitVec.xCoord - origin.xCoord : hit.hitVec.zCoord - origin.zCoord;
        double v = vertical ? hit.hitVec.zCoord - origin.zCoord : hit.hitVec.yCoord - origin.yCoord;
        GabaAna settings = GabaAna.of(player);
        int edgeU = Blasting.edge(u, settings.blastingTrim), edgeV = Blasting.edge(v, settings.blastingTrim);
        Blasting<Object, Object> blocks = new Blasting<>(radius, 2 * radius + (edgeU == 0 ? 1 : 0), 2 * radius + (edgeV == 0 ? 1 : 0));
        for (int a = -radius + (edgeU > 0 ? 1 : 0); a <= radius - (edgeU < 0 ? 1 : 0); a++) {
            for (int b = -radius + (edgeV > 0 ? 1 : 0); b <= radius - (edgeV < 0 ? 1 : 0); b++) {
                int px = origin.xCoord + (x ? a : 0), py = origin.yCoord + (vertical ? 0 : b);
                int pz = origin.zCoord + (vertical ? b : x ? 0 : a);
                if (!world.blockExists(px, py, pz)) continue;
                Block block = world.getBlock(px, py, pz);
                float hardness = block.getBlockHardness(world, px, py, pz);
                if (block != Blocks.air && !block.getMaterial().isLiquid() && (hardness > 0 || settings.blastingZeroHardness && hardness == 0))
                    blocks.put(nativeValue(coord, px, py, pz), nativeValue(blockState, block, world.getBlockMetadata(px, py, pz)), a, b);
            }
        }
        return blocks;
    }

    private static MovingObjectPosition hit(World world, Coord4D origin, EntityPlayer player) {
        Vec3 eye = Vec3.createVectorHelper(player.posX, player.posY + player.getEyeHeight(), player.posZ);
        Vec3 look = player.getLook(1);
        double distance = Math.sqrt(player.getDistanceSq(origin.xCoord + .5, origin.yCoord + .5, origin.zCoord + .5)) + 2;
        return origin.getBlock(world).collisionRayTrace(world, origin.xCoord, origin.yCoord, origin.zCoord, eye,
                eye.addVector(look.xCoord * distance, look.yCoord * distance, look.zCoord * distance));
    }

    private static Candidate<Placed> candidate(World world, Search<Placed> search, BlockInfo blocks, Coord4D pos, Block block, int metadata,
                                               boolean origin, boolean extended) {
        int x = pos.xCoord, y = pos.yCoord, z = pos.zCoord;
        float hardness = blocks.hardness(block, metadata, x, y, z);
        if (hardness < 0 && !origin) return Candidate.skip();
        ItemStack pick = blocks.pick(block, metadata, x, y, z);
        OreNames ores = search.ores(pick);
        if (!origin && !extended && ores.isEmpty()) return Candidate.skip();
        Placed placed = new Placed(pos.clone(), block, metadata, pick, hardness);
        Predicate<Coord4D> current = position -> {
            if (!world.blockExists(position.xCoord, position.yCoord, position.zCoord)
                    || position.getBlock(world) != block || position.getMetadata(world) != metadata) return false;
            blocks.keep(placed);
            return true;
        };
        return new Candidate<>(origin ? pos : null, ores, placed, Block.getIdFromBlock(block) << 4 | metadata, current);
    }

    private static Object nativeValue(Constructor<?> constructor, Object... args) {
        try {
            return constructor.newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** CE's harvest loop consumes its own private coordinates and MiningTarget values. */
    private static Constructor<?> constructor(String nestedClass, Class<?>... parameters) {
        try {
            Constructor<?> target = Class.forName(HELPER + "$" + nestedClass).getDeclaredConstructor(parameters);
            target.setAccessible(true);
            return target;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public interface Position {

        Coord4D nin$coordinate(int dimension);

    }

}
