package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import mekanism.common.Upgrade;
import mekanism.common.base.IUpgradeTile;
import mekanism.qioprocessing.api.resource.PortableResourceDescriptor;
import mekanism.qioprocessing.common.content.processor.QIOProcessorLaneRuntime;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/** QIO Processing's processing ticks, 200 to the power of (8 − SpeedUpgrades) / 8 rounded up, which reach 1 tick at 8 upgrades: the curve goes on beyond them as excess progress. */
@Mixin(value = mekanism.qioprocessing.common.tile.QIOCraftingProcessor.class, remap = false)
public abstract class QIOCraftingProcessor implements IExcessOperations.Processor {

    @Shadow @Final private static int WORKBENCH_BASE_PROCESSING_TICKS;

    @Unique private int nin$progress; // The excess progress kept under 20.

    @Shadow public abstract long getOperationsPerBatch();

    @Unique
    private static double nin$ticks(int speed) {
        return Math.pow(WORKBENCH_BASE_PROCESSING_TICKS, (8 - speed) / 8D);
    }

    /** Over 8 SpeedUpgrades, the curve rather than the upgrade limit, at least 1 tick. */
    @WrapMethod(method = "workbenchProcessingTicks")
    private static int extendCurve(int installedSpeedUpgrades, int speedUpgradeLimit, Operation<Integer> original) {
        if (installedSpeedUpgrades <= 0) return original.call(installedSpeedUpgrades, speedUpgradeLimit);
        return (int) Math.ceil(Math.max(1, nin$ticks(installedSpeedUpgrades)));
    }

    @Override
    public long nin$operationsPerDispatch() {
        long batch = getOperationsPerBatch();
        double ticks = nin$ticks(((IUpgradeTile) this).getInstalledUpgrades(Upgrade.SPEED));
        if (ticks >= 1) return batch;

        int excess = (int) Math.min(Math.ceil(20 * (1 / ticks - 1)), 20D * (Integer.MAX_VALUE / 20 - 1));
        int batches = 1 + (nin$progress % 20 + excess) / 20;
        nin$progress = nin$progress % 20 + excess - 20 * (batches - 1);
        return batch > Long.MAX_VALUE / batches ? Long.MAX_VALUE : batch * batches;
    }

    /** QIO Processing verifies the recipe once per operation on finishing, though the same each time: once for all. */
    @Definition(id = "getOperationCount", method = "Lmekanism/qioprocessing/common/content/processor/QIOProcessorLaneRuntime;getOperationCount()J")
    @Expression("? < @(?.getOperationCount())")
    @ModifyExpressionValue(method = "tickWorkbenchLane", at = @At("MIXINEXTRAS:EXPRESSION"))
    private long craftOnce(long operationCount) {
        return Math.min(1, operationCount);
    }

    @Inject(method = "tickWorkbenchLane", at = @At(value = "INVOKE", target = "Lmekanism/qioprocessing/common/planning/QIOWorkbenchRecipePattern;getExpectedOutputs()Ljava/util/Map;"))
    private void outputAll(QIOProcessorLaneRuntime lane, CallbackInfoReturnable<Boolean> cir, @Local Map<PortableResourceDescriptor, Long> actualOutputs) {
        long operationCount = lane.getOperationCount();
        actualOutputs.replaceAll((resource, amount) -> Math.multiplyExact(amount, operationCount));
    }

    /** Uses energy for a batch, as the excess progress takes none. */
    @ModifyArg(method = "tickWithNewProcessorRuntime", at = @At(value = "INVOKE", target = "Lmekanism/qioprocessing/common/processor/QIOCraftingProcessorRuntime;tick(Lmekanism/qioprocessing/common/processor/QIOCraftingProcessorState;Lmekanism/qioprocessing/api/processor/QIOCraftingProcessorDefinition;DIIJJ)Lmekanism/qioprocessing/common/processor/QIOCraftingProcessorRuntime$TickResult;"), index = 6)
    private long useEnergyOfBatch(long operationMultiplier) {
        return Math.min(operationMultiplier, getOperationsPerBatch());
    }

}
