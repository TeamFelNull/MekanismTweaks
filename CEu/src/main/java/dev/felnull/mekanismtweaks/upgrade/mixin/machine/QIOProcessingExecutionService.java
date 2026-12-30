package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import mekanism.qioprocessing.common.planning.QIOWorkbenchRecipePattern;
import mekanism.qioprocessing.common.tile.QIOCraftingProcessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = mekanism.qioprocessing.common.execution.QIOProcessingExecutionService.class, remap = false)
public abstract class QIOProcessingExecutionService {

    /** A lane takes more operations for the processor's excess progress. */
    @WrapOperation(method = "dispatchWorkbench", at = @At(value = "INVOKE", target = "Lmekanism/qioprocessing/common/tile/QIOCraftingProcessor;getOperationsPerBatch()J"))
    private long dispatchExcess(QIOCraftingProcessor instance, Operation<Long> original, @Local QIOWorkbenchRecipePattern pattern) {
        long most = pattern.getExpectedOutputs().values().stream().mapToLong(Long::longValue).max().orElse(1);
        return Math.min(((IExcessOperations.Processor) instance).nin$operationsPerDispatch(), Long.MAX_VALUE / Math.max(1, most)); // Their outputs are counted in a long.
    }

}
