package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.google.common.util.concurrent.ListenableFuture;
import dev.felnull.mekanismtweaks.misc.DigitalMinerBlockSet;
import dev.felnull.mekanismtweaks.misc.DigitalMinerPlan;
import dev.felnull.mekanismtweaks.misc.MiningSections;
import dev.felnull.mekanismtweaks.misc.MiningSections.LoadedColumn;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import mekanism.api.Chunk3D;
import mekanism.common.content.miner.MinerFilter;
import mekanism.common.content.miner.ThreadMinerSearch;
import mekanism.common.content.miner.ThreadMinerSearch.State;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Mixin(value = ThreadMinerSearch.class, remap = false)
abstract class DigitalMinerSearch implements DigitalMinerPlan.Search {

    @Shadow @Final private static int SNAPSHOT_BATCH_SIZE;
    @Shadow @Final private static int MAX_PENDING_SNAPSHOT_BATCHES;
    @Shadow @Final private TileEntityDigitalMiner tileEntity;
    @Shadow @Final private Map<Chunk3D, BitSet> oresToMine;
    @Shadow @Final private Int2ObjectOpenHashMap<MinerFilter> replaceMap;
    @Shadow abstract boolean isCancelled();
    @Shadow private int captureIndex;
    @Shadow private boolean captureEndQueued;
    @Unique private DigitalMinerPlan nin$plan;
    @Unique private LoadedColumn nin$column;
    @Unique private int nin$runEnd;

    @Override
    public void nin$usePlan(DigitalMinerPlan plan) {
        nin$plan = plan;
    }

    @WrapMethod(method = "captureSnapshotBatch")
    private void fillSnapshotQueue(Operation<Void> original) {
        if (Temp.isInjecting.get()) return;
        int operations = tileEntity instanceof IProgressData ? 1 - ((IProgressData) tileEntity).nin$ticksRequired() / 20 : 1;
        int batches = Math.max(MAX_PENDING_SNAPSHOT_BATCHES, (operations + SNAPSHOT_BATCH_SIZE - 1) / SNAPSHOT_BATCH_SIZE);
        if (nin$plan != null) nin$column = new LoadedColumn(nin$plan.world());
        try {
            for (int batch = 0; batch < batches; batch++) {
                int before = captureIndex;
                nin$runEnd = before;
                original.call();
                if (captureIndex == before || captureEndQueued) break;
            }
        } finally {
            nin$column = null;
        }
    }

    @ModifyVariable(method = "captureSnapshotBatch", at = @At(value = "LOAD", ordinal = 0), name = "offset")
    private int skipEmptyRuns(int offset, @Local(name = "batchStart") int first, @Local(name = "batchSize") int size) {
        if (nin$column == null || offset >= size || first + offset < nin$runEnd) return offset;
        int width = nin$plan.diameter();
        int next = MiningSections.nextOccupiedIndex(nin$column, nin$plan.startX(), nin$plan.startY(), nin$plan.startZ(), width, first + offset, first + size);
        int inRow = next % width;
        nin$runEnd = next + MiningSections.rowRun(width, inRow, nin$plan.startX() + inRow);
        return next - first;
    }

    @WrapOperation(method = "captureSnapshotBatch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldServer;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;", remap = true))
    private IBlockState readLoadedChunk(WorldServer world, BlockPos pos, Operation<IBlockState> original) {
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        Chunk chunk = nin$column == null ? MiningSections.getLoadedChunk(world, x, z) : nin$column.chunk(x, z);
        if (chunk == null) return Blocks.AIR.getDefaultState();
        if (world.getClass() == WorldServer.class && world.getWorldType() != WorldType.DEBUG_ALL_BLOCK_STATES) {
            return pos.getY() >= 0 && pos.getY() < world.getHeight() ? chunk.getBlockState(pos) : Blocks.AIR.getDefaultState();
        }
        return original.call(world, pos);
    }

    @Inject(method = "run", at = @At(value = "FIELD", target = "Lmekanism/common/content/miner/ThreadMinerSearch;found:I", opcode = Opcodes.PUTFIELD, ordinal = 0, shift = At.Shift.AFTER))
    private void publishBatch(CallbackInfo ci) {
        DigitalMinerPlan plan = nin$plan;
        if (plan == null || oresToMine.isEmpty() || isCancelled()) return;
        Map<Chunk3D, BitSet> blocks = new HashMap<>(oresToMine);
        Int2ObjectMap<MinerFilter> replacements = new Int2ObjectOpenHashMap<>(replaceMap);
        oresToMine.clear();
        replaceMap.clear();
        plan.world().addScheduledTask(() -> {
            if (isCancelled() || tileEntity.isInvalid() || tileEntity.searcher != (Object) this) return;
            if (!plan.nin$matches(tileEntity)) {
                tileEntity.reset();
                return;
            }
            blocks.forEach((chunk, positions) -> tileEntity.oresToMine.merge(chunk, positions, (existing, incoming) -> {
                existing.or(incoming);
                return existing;
            }));
            tileEntity.replaceMap.putAll(replacements);
        });
    }

    @WrapOperation(method = "publishResults", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldServer;addScheduledTask(Ljava/lang/Runnable;)Lcom/google/common/util/concurrent/ListenableFuture;", remap = true))
    private ListenableFuture<?> keepPublishedBatches(WorldServer world, Runnable publish, Operation<ListenableFuture<?>> original) {
        if (nin$plan == null) return original.call(world, publish);
        return original.call(world, (Runnable) () -> {
            Map<Chunk3D, BitSet> blocks = tileEntity.oresToMine;
            Int2ObjectMap<MinerFilter> replacements = tileEntity.replaceMap;
            publish.run();
            if (tileEntity.searcher == (Object) this && tileEntity.oresToMine == oresToMine) {
                tileEntity.oresToMine = blocks;
                tileEntity.replaceMap = replacements;
            }
        });
    }

}

@Mixin(targets = "mekanism.common.content.miner.ThreadMinerSearch$SearchConfig", remap = false)
abstract class DigitalMinerSearchConfig implements DigitalMinerPlan {

    @Shadow @Final private WorldServer world;
    @Shadow @Final private int startX, startY, startZ, diameter;

    @Override public WorldServer world() { return world; }
    @Override public int startX() { return startX; }
    @Override public int startY() { return startY; }
    @Override public int startZ() { return startZ; }
    @Override public int diameter() { return diameter; }

    @Override
    @Invoker("matches")
    public abstract boolean nin$matches(TileEntityDigitalMiner miner);

    @Inject(method = "capture", at = @At("RETURN"))
    private static void rememberPlan(TileEntityDigitalMiner tile, WorldServer world, CallbackInfoReturnable<?> cir) {
        ((DigitalMinerPlan.Search) tile.searcher).nin$usePlan((DigitalMinerPlan) cir.getReturnValue());
    }

}

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
class DigitalMinerSearchMining {

    @Shadow public ThreadMinerSearch searcher;

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/content/miner/ThreadMinerSearch$State;FINISHED:Lmekanism/common/content/miner/ThreadMinerSearch$State;"))
    private State minePublishedBatches(State finished) {
        return searcher.state == State.SEARCHING ? State.SEARCHING : finished;
    }

}

@Mixin(value = ThreadMinerSearch.class, remap = false)
class DigitalMinerBlockCounts {

    @ModifyArg(method = "set", at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"), index = 1)
    private Function<Chunk3D, BitSet> countedCandidates(Function<Chunk3D, BitSet> mappingFunction) {
        return chunk -> new DigitalMinerBlockSet();
    }

}
