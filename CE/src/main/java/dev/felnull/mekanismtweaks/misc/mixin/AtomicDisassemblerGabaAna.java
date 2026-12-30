package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.BlockInfo;
import dev.felnull.mekanismtweaks.misc.BlockInfo.Placed;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Candidate;
import dev.felnull.mekanismtweaks.misc.MiningSections;
import mekanism.api.Coord4D;
import mekanism.common.config.MekanismConfig;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemAtomicDisassembler.Finder;
import mekanism.common.item.ItemAtomicDisassembler.Mode;
import mekanism.common.util.ItemDataUtils;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.BiPredicate;

@Mixin(value = Finder.class, remap = false)
abstract class AtomicDisassemblerGabaAna {

    @Unique private GabaAna nin$settings; // The miner's.
    @Unique private BlockInfo nin$blocks;

    @Shadow @Final private EntityPlayer player;
    @Shadow @Final public World world;
    @Shadow @Final public ItemStack stack;
    @Shadow @Final public Coord4D location;
    @Shadow @Final public Set<Coord4D> found;
    @Shadow @Final private RayTraceResult rayTraceResult;
    @Shadow @Final private int maxCount;

    /** The native break loop consumes this set in discovery order. */
    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "java/util/HashSet"))
    private HashSet<Coord4D> orderedVein(Operation<HashSet<Coord4D>> original) {
        return new LinkedHashSet<>();
    }

    /**
     * Follows veins through nearby blocks by Ore Dictionary matches. Extended mode also compares the blocks and keeps different harvests apart.
     * Sneaking or with GabaAnaDisassembler disabled, follows the same block only.
     */
    @WrapOperation(method = "calc", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Finder;loop(Lmekanism/api/Coord4D;)V"))
    private void findGabaAna(Finder finder, Coord4D start, Operation<Void> original) {
        if (!MekanismTweaks.enableGabaAna) {
            original.call(finder, start);
            return;
        }
        nin$settings = GabaAna.searching();
        boolean extended = Mode.getFromInt(ItemDataUtils.getInt(player.getHeldItemMainhand(), "mode")) == Mode.EXTENDED_VEIN;
        nin$blocks = new BlockInfo(world, player, player.getHeldItemMainhand(), rayTraceResult, nin$settings, extended);
        if (GabaAna.sneaking() || !nin$settings.disassembler) {
            nin$findSameBlock(start, extended);
            return;
        }
        int reach = Math.max(1, MekanismConfig.current().general.disassemblerMiningRange.val());
        Search<Placed> search = new Search<>(location, found, maxCount, nin$settings, extended, reach, world);
        BlockPos startPos = start.getPos();
        IBlockState startState = world.getBlockState(startPos);
        Placed first = new Placed(startPos, startState, stack, nin$blocks.hardness(startState, startPos));
        BiPredicate<Candidate<?>, IBlockState> rejected = (from, state) -> state.getBlock() == Blocks.AIR
                || Search.rejectsCachedState(from, nin$blocks.knownState(state));
        search.follow(new Candidate<>(start, search.ores(stack), first, startState, null), this::nin$inspect,
                nin$blocks::links, nin$blocks::kind,
                (from, chunk, layer, remember) -> MiningSections.rejectsPalette(world, chunk, layer, from, rejected, remember));
    }

    /** Follows the same block, Pick Block and harvest as the start. */
    @Unique
    private void nin$findSameBlock(Coord4D start, boolean extended) {
        BlockPos startPos = start.getPos();
        IBlockState startState = world.getBlockState(startPos);
        Block block = startState.getBlock();
        boolean hasTileEntity = nin$blocks.state(startState).hasTileEntity;
        ItemStack harvest = nin$blocks.harvest(startState, startPos);
        int reach = Math.max(1, MekanismConfig.current().general.disassemblerMiningRange.val());
        GabaAna.followSameBlock(start, found, maxCount, nin$settings, extended, reach, world, stack, (chunk, position) -> {
            int x = position.x, y = position.y, z = position.z;
            BlockPos pos = new BlockPos(x, y, z);
            IBlockState state;
            if (chunk != null) state = chunk.getBlockState(x, y, z);
            else {
                if (!world.isBlockLoaded(pos)) return false;
                state = world.getBlockState(pos);
            }
            return state.getBlock() == block && (state == startState || nin$blocks.state(state).hasTileEntity == hasTileEntity)
                    && BlockInfo.sameVariant(stack, nin$blocks.pick(state, pos))
                    && BlockInfo.sameDrop(harvest, nin$blocks.harvest(state, pos)) && nin$blocks.hardness(state, pos) >= 0;
        }, (from, chunk, layer, remember) -> MiningSections.rejectsPalette(world, chunk, layer, block, (origin, state) -> state.getBlock() != origin, remember));
    }

    @Unique
    private Candidate<Placed> nin$inspect(Search<Placed> search, Coord4D coord) {
        Chunk chunk = search.inspectionChunk();
        IBlockState state;
        if (chunk != null) state = chunk.getBlockState(coord.x, coord.y, coord.z);
        else {
            BlockPos pos = coord.getPos();
            if (!world.isBlockLoaded(pos)) return Candidate.skip();
            state = world.getBlockState(pos);
        }
        return state.getBlock() == Blocks.AIR ? Candidate.skip() : nin$blocks.inspect(search, coord, state);
    }

}

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
abstract class AtomicDisassemblerGabaAnaStart {

    /** Vein mode starts on any block AtomicDisassemblerGabaAna follows, logs and resource blocks too; Mekanism starts only on ores and wood logs. */
    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Ljava/lang/String;startsWith(Ljava/lang/String;)Z"))
    private boolean startOnVeinName(String instance, String prefix, Operation<Boolean> original, @Local(argsOnly = true) EntityPlayer player) {
        return original.call(instance, prefix) || GabaAna.of(player).disassembler && GabaAna.veinKind(instance) != null;
    }

    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Finder;calc()Ljava/util/Set;"))
    private Set<Coord4D> searchAsMiner(Finder instance, Operation<Set<Coord4D>> original, @Local(argsOnly = true) EntityPlayer player) {
        AtomicDisassemblerDrops.startVein();
        return GabaAna.mining(player, instance.stack, instance.location, () -> original.call(instance));
    }

}
