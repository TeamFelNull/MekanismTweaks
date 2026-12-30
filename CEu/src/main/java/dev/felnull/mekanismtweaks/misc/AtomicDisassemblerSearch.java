package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.BlockInfo.Placed;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Candidate;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Link;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.OreNames;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import mekanism.api.Coord4D;
import mekanism.common.content.gear.mekatool.ModuleVeinMiningUnit;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;

public final class AtomicDisassemblerSearch {

    private static final long PREVIEW_FRAME_BUDGET_NANOS = 6_000_000;

    private final World world;
    private final boolean extended;
    private final BlockInfo blocks;
    private final Search<Placed> search;
    private final Set<Coord4D> found = new LinkedHashSet<>();
    private MekaToolVeinMining.Range excavation;

    public AtomicDisassemblerSearch(EntityPlayer player, ItemStack tool, RayTraceResult hit, Coord4D start,
                                    boolean extended, int count, int reach, ObjIntConsumer<Coord4D> depth) {
        this(player, tool, hit, start, extended, count, reach, depth, -1);
    }

    public AtomicDisassemblerSearch(EntityPlayer player, ItemStack tool, RayTraceResult hit, Coord4D start,
                                    boolean extended, int count, int reach, ObjIntConsumer<Coord4D> depth, int neighborRange) {
        world = player.world;
        this.extended = extended;
        GabaAna settings = GabaAna.searching();
        blocks = new BlockInfo(world, player, tool, hit, settings, extended);
        search = neighborRange >= 0 ? new Search<>(start, found, count, settings, extended, reach, world, neighborRange)
                : new Search<>(start, found, count, settings, extended, reach, world);
        search.recordDepth(depth);
        if (world.isRemote) search.limitTime(PREVIEW_FRAME_BUDGET_NANOS);
    }

    public Set<Coord4D> find(Coord4D start, IBlockState state, ItemStack pick) {
        return find(start, state, pick, Collections.emptyMap());
    }

    public Set<Coord4D> find(Coord4D start, IBlockState state, ItemStack pick, Map<BlockPos, IBlockState> blast) {
        BlockPos pos = start.getPos();
        if (GabaAna.sneaking() || !GabaAna.searching().disassembler) {
            Block block = state.getBlock();
            ItemStack harvest = blocks.harvest(state, pos);
            boolean hasTile = blocks.state(state).hasTileEntity;
            OreNames ores = search.ores(pick);
            Candidate<Placed> origin = new Candidate<>(start, ores, null, null, null);
            Candidate<Placed> match = new Candidate<>(null, ores, null, null, null);
            search.follow(origin, (current, coord) -> {
                IBlockState next = state(current.inspectionChunk(), coord);
                if (next.getBlock() != block || (next != state && blocks.state(next).hasTileEntity != hasTile)) return Candidate.skip();
                BlockPos target = coord.getPos();
                return BlockInfo.sameVariant(pick, blocks.pick(next, target)) && BlockInfo.sameDrop(harvest, blocks.harvest(next, target))
                        && blocks.hardness(next, target) >= 0 ? match : Candidate.skip();
            }, (from, to, sameOreDict) -> true, null,
                    (from, chunk, layer, remember) -> outside(chunk)
                            || MiningSections.rejectsPalette(world, chunk, layer, block, (originBlock, next) -> next.getBlock() != originBlock, remember));
        } else {
            BiPredicate<Candidate<?>, IBlockState> rejected = (from, next) -> next.getBlock() == Blocks.AIR
                    || Search.rejectsCachedState(from, blocks.knownState(next));
            search.follow(origins(start, state, pick, blast), this::inspect, blocks::links, blocks::kind,
                    (from, chunk, layer, remember) -> {
                        if (outside(chunk)) return true;
                        return MiningSections.<Candidate<?>>rejectsPalette(world, chunk, layer, from,
                                rejected, remember);
                    });
        }
        return found;
    }

    /** Of the area's blocks, in their order, those the origin chains to, as SelectiveVeinBlasting picks the veins' origins. */
    public Map<BlockPos, IBlockState> aimedSeries(Coord4D start, IBlockState state, ItemStack pick, Map<BlockPos, IBlockState> area) {
        Set<BlockPos> picked = new HashSet<>();
        search.prepareOrigins(true, false, chosen -> {
            for (Candidate<Placed> candidate : chosen) picked.add(candidate.position().getPos());
        });
        boolean sameBlock = GabaAna.sneaking() || !GabaAna.searching().disassembler;
        Link<Placed> links = sameBlock ? (from, to, sameOreDict) -> from.state.getBlock() == to.state.getBlock() && BlockInfo.sameVariant(from.pick, to.pick) : blocks::links;
        search.follow(origins(start, state, pick, area), this::inspect, links, blocks::kind, null);
        Map<BlockPos, IBlockState> series = new LinkedHashMap<>();
        area.forEach((pos, value) -> {
            if (picked.contains(pos)) series.put(pos, value);
        });
        return series;
    }

    public AtomicDisassemblerSearch veinBudget(IntBinaryOperator extraBlocks) {
        search.limitExtraBlocks(extraBlocks);
        return this;
    }

    public boolean hasRemaining() {
        return search.hasRemaining();
    }

    public boolean resumePreview() {
        return search.resume(PREVIEW_FRAME_BUDGET_NANOS);
    }

    public AtomicDisassemblerSearch costs(VeinPositions positions) {
        search.recordCostDistances((position, distance) -> positions.put(position.getPos(), distance));
        search.recordDistanceCosts((position, cost) -> positions.distanceCost(position.getPos(), cost));
        return this;
    }

    public static class VeinPositions extends Object2IntLinkedOpenHashMap<BlockPos> {

        private Long2DoubleOpenHashMap distanceCosts;

        private void distanceCost(BlockPos position, double cost) {
            if (distanceCosts == null) distanceCosts = new Long2DoubleOpenHashMap();
            distanceCosts.put(position.toLong(), cost);
        }

        public double multiplier(BlockPos position, int count, int jump) {
            return distanceCosts == null ? MiningPower.veinMultiplier(count) * jump * jump : distanceCosts.get(position.toLong());
        }

    }

    public AtomicDisassemblerSearch edges(BiConsumer<Coord4D, Coord4D> onEdge) {
        search.recordEdges(onEdge);
        return this;
    }

    public AtomicDisassemblerSearch excavation(int reach, boolean aimedOnly, BiConsumer<Coord4D, Coord4D> onEdge, Consumer<BlockPos> onDirect) {
        search.recordEdges(onEdge);
        search.prepareOrigins(aimedOnly, !extended, direct -> {
            for (Candidate<Placed> block : direct) onDirect.accept(block.position().getPos());
        });
        search.recordSeeds(seeds -> {
            List<BlockPos> positions = new ArrayList<>(seeds.size());
            for (Candidate<Placed> seed : seeds) positions.add(seed.position().getPos());
            excavation = new MekaToolVeinMining.Range(positions, reach);
            search.limitRange(candidate -> excavation.contains(candidate.x, candidate.y, candidate.z));
        });
        return this;
    }

    private boolean outside(Chunk chunk) {
        return MekanismTweaks.atomicDisassemblerUnifiedVeinCalc && chunk != null && excavation != null
                && !excavation.intersectsSection(chunk.x << 4, chunk.z << 4);
    }

    public void linkBlasting(Coord4D start, IBlockState state, ItemStack pick, Map<BlockPos, IBlockState> blast) {
        List<Candidate<Placed>> candidates = origins(start, state, pick, blast);
        for (Candidate<Placed> candidate : candidates) blocks.keep(candidate.detail());
        MiningEffects.linkBlastingAfterHarvest((mined, link) -> {
            candidates.removeIf(candidate -> !mined.test(candidate.position().getPos().toLong()));
            search.recordEdges(link);
            search.groupOrigins(candidates, blocks::links, blocks::kind);
        });
    }

    private List<Candidate<Placed>> origins(Coord4D start, IBlockState state, ItemStack pick, Map<BlockPos, IBlockState> blast) {
        BlockPos pos = start.getPos();
        List<Candidate<Placed>> roots = new ArrayList<>(blast.size() + 1);
        roots.add(origin(start, state, pick));
        blast.forEach((target, blastState) -> {
            if (!target.equals(pos) && ModuleVeinMiningUnit.canVeinBlock(blastState)) {
                roots.add(origin(new Coord4D(target, world), blastState, blocks.pick(blastState, target)));
            }
        });
        return roots;
    }

    private Candidate<Placed> origin(Coord4D start, IBlockState state, ItemStack pick) {
        BlockPos pos = start.getPos();
        Placed placed = new Placed(pos, state, pick, blocks.hardness(state, pos));
        Predicate<Coord4D> valid = search.minesDuringSearch() ? position -> {
            if (!world.isBlockLoaded(pos) || world.getBlockState(pos) != state) return false;
            blocks.keep(placed);
            return true;
        } : null;
        return new Candidate<>(start, search.ores(pick), placed, state, valid);
    }

    private Candidate<Placed> inspect(Search<Placed> current, Coord4D coord) {
        IBlockState state = state(current.inspectionChunk(), coord);
        if (state.getBlock() == Blocks.AIR || !ModuleVeinMiningUnit.canVeinBlock(state)) return Candidate.skip();
        if (MekanismTweaks.atomicDisassemblerUnifiedVeinCalc && excavation != null && !excavation.contains(coord.x, coord.y, coord.z)) return Candidate.skip();
        return blocks.inspect(current, coord, state);
    }

    private IBlockState state(Chunk chunk, Coord4D coord) {
        if (chunk != null) return chunk.getBlockState(coord.x, coord.y, coord.z);
        BlockPos pos = coord.getPos();
        return world.isBlockLoaded(pos) ? world.getBlockState(pos) : Blocks.AIR.getDefaultState();
    }

}
