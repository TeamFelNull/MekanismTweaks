package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalLongRef;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.DiagnosticLog;
import mekanism.api.Coord4D;
import mekanism.common.content.miner.ThreadMinerSearch;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.BitSet;
import java.util.List;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
class DigitalMinerProfile {

    @Unique private boolean nin$profiling;
    @Unique private int nin$ticks, nin$attempts, nin$mined, nin$peakMined, nin$denied, nin$full, nin$missing;
    @Unique private long nin$firstTick, nin$tickTime, nin$peakTick, nin$eventTime, nin$dropTime, nin$insertTime, nin$replaceTime;
    @Unique private long nin$storeTime, nin$emptyCheckTime, nin$ejectTime, nin$guiTime, nin$countTime;
    @Unique private int nin$countCalls;

    @WrapMethod(method = "onUpdate")
    private void profileUpdate(Operation<Void> original) {
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        if (nin$profiling || miner.getWorld().isRemote) {
            original.call();
            return;
        }
        if (!miner.running || miner.oresToMine.isEmpty()) {
            if (nin$ticks != 0) nin$report(miner, System.nanoTime());
            original.call();
            return;
        }

        long started = System.nanoTime();
        if (nin$ticks == 0) nin$firstTick = started;
        int previouslyMined = nin$mined;
        nin$profiling = true;
        try {
            original.call();
        } finally {
            nin$profiling = false;
            long ended = System.nanoTime();
            long elapsed = ended - started;
            nin$tickTime += elapsed;
            nin$peakTick = Math.max(nin$peakTick, elapsed);
            nin$peakMined = Math.max(nin$peakMined, nin$mined - previouslyMined);
            if (++nin$ticks == 100 || miner.oresToMine.isEmpty()) nin$report(miner, ended);
        }
    }

    @WrapMethod(method = "canMine")
    private boolean profileBreakEvent(Coord4D coord, Operation<Boolean> original) {
        if (!nin$profiling) return original.call(coord);
        long started = System.nanoTime();
        boolean allowed = original.call(coord);
        nin$eventTime += System.nanoTime() - started;
        if (!allowed) nin$denied++;
        return allowed;
    }

    @WrapOperation(method = "tryMineBlock", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MinerUtils;getDrops(Lnet/minecraft/world/World;Lmekanism/api/Coord4D;ZLnet/minecraft/util/math/BlockPos;)Ljava/util/List;"))
    private List<ItemStack> profileDrops(World world, Coord4D coord, boolean silk, BlockPos minerPosition, Operation<List<ItemStack>> original) {
        if (!nin$profiling) return original.call(world, coord, silk, minerPosition);
        long started = System.nanoTime();
        List<ItemStack> drops = original.call(world, coord, silk, minerPosition);
        nin$dropTime += System.nanoTime() - started;
        nin$attempts++;
        return drops;
    }

    @WrapMethod(method = "canInsert")
    private boolean profileOutput(List<ItemStack> stacks, Operation<Boolean> original) {
        if (!nin$profiling) return original.call(stacks);
        long started = System.nanoTime();
        boolean fits = original.call(stacks);
        nin$insertTime += System.nanoTime() - started;
        if (!fits) nin$full++;
        return fits;
    }

    @WrapMethod(method = "setReplace")
    private boolean profileReplacement(Coord4D obj, int index, boolean inverseMatch, Operation<Boolean> original) {
        if (!nin$profiling) return original.call(obj, index, inverseMatch);
        long started = System.nanoTime();
        boolean replaced = original.call(obj, index, inverseMatch);
        nin$replaceTime += System.nanoTime() - started;
        if (replaced) nin$mined++;
        else nin$missing++;
        return replaced;
    }

    @WrapMethod(method = "add")
    private void profileStore(List<ItemStack> stacks, Operation<Void> original) {
        if (!nin$profiling) {
            original.call(stacks);
            return;
        }
        long started = System.nanoTime();
        original.call(stacks);
        nin$storeTime += System.nanoTime() - started;
    }

    @WrapOperation(method = "tryMineBlock", at = @At(value = "INVOKE", target = "Ljava/util/BitSet;cardinality()I"))
    private int profileChunkEmptyCheck(BitSet set, Operation<Integer> original) {
        if (!nin$profiling) return original.call(set);
        long started = System.nanoTime();
        int count = original.call(set);
        nin$emptyCheckTime += System.nanoTime() - started;
        return count;
    }

    @Inject(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityDigitalMiner;doEject:Z", opcode = Opcodes.GETFIELD))
    private void profileEject(CallbackInfo ci, @Share("minerPhaseTime") LocalLongRef phaseStarted) {
        if (nin$profiling) phaseStarted.set(System.nanoTime());
    }

    @Inject(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Ljava/util/Set;isEmpty()Z"))
    private void profileGui(CallbackInfo ci, @Share("minerPhaseTime") LocalLongRef phaseStarted) {
        if (!nin$profiling) return;
        long started = System.nanoTime();
        nin$ejectTime += started - phaseStarted.get();
        phaseStarted.set(started);
    }

    @Inject(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityDigitalMiner;prevEnergy:D", opcode = Opcodes.PUTFIELD))
    private void finishGui(CallbackInfo ci, @Share("minerPhaseTime") LocalLongRef phaseStarted) {
        if (nin$profiling) nin$guiTime += System.nanoTime() - phaseStarted.get();
    }

    @WrapMethod(method = "getSize")
    private int profileRemainingCount(Operation<Integer> original) {
        if (!nin$profiling) return original.call();
        long started = System.nanoTime();
        int count = original.call();
        nin$countTime += System.nanoTime() - started;
        nin$countCalls++;
        return count;
    }

    @Unique
    private void nin$report(TileEntityDigitalMiner miner, long ended) {
        DiagnosticLog.LOGGER.info("Digital Miner dim={} pos={} ticks={} wall-ms={} in-tick-ms={} peak-tick-ms={} attempts={} mined={} peak-mined/tick={} delay={} max-operations={} event-denied={} output-full={} replacement-missing={} event-us={} drops-us={} insert-us={} replace-us={}",
                miner.getWorld().provider.getDimension(), miner.getPos(), nin$ticks, (ended - nin$firstTick) / 1_000_000,
                nin$tickTime / 1_000_000, nin$peakTick / 1_000_000, nin$attempts, nin$mined, nin$peakMined, miner.getDelay(),
                MekanismTweaks.maxOperationsDigitalMiner, nin$denied, nin$full, nin$missing, nin$eventTime / 1000,
                nin$dropTime / 1000, nin$insertTime / 1000, nin$replaceTime / 1000);
        long other = nin$tickTime - nin$eventTime - nin$dropTime - nin$insertTime - nin$replaceTime
                - nin$storeTime - nin$emptyCheckTime - nin$ejectTime - nin$guiTime;
        DiagnosticLog.LOGGER.info("Digital Miner detail store-us={} chunk-empty-check-us={} eject-us={} gui-us={} (remaining-count-us={} calls={}) other-us={}",
                nin$storeTime / 1000, nin$emptyCheckTime / 1000, nin$ejectTime / 1000, nin$guiTime / 1000,
                nin$countTime / 1000, nin$countCalls, other / 1000);
        nin$ticks = nin$attempts = nin$mined = nin$peakMined = nin$denied = nin$full = nin$missing = 0;
        nin$tickTime = nin$peakTick = nin$eventTime = nin$dropTime = nin$insertTime = nin$replaceTime = 0;
        nin$storeTime = nin$emptyCheckTime = nin$ejectTime = nin$guiTime = nin$countTime = 0;
        nin$countCalls = 0;
    }

}

@Mixin(value = ThreadMinerSearch.class, remap = false)
class DigitalMinerSearchProfile {

    @Shadow public int found;

    @WrapMethod(method = "run")
    private void profileSearch(Operation<Void> original) {
        long started = System.nanoTime();
        original.call();
        DiagnosticLog.LOGGER.info("Digital Miner search elapsed-ms={} found={}", (System.nanoTime() - started) / 1_000_000, found);
    }

}
