package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import mekanism.api.gas.GasStack;
import mekanism.common.recipe.cache.CachedRecipe.OperationTracker;
import mekanism.common.recipe.cache.ItemStackConstantFarmCachedRecipe;
import mekanism.common.recipe.cache.ItemStackConstantGasCachedRecipe;
import mekanism.common.recipe.cache.inputs.IInputHandler;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemStackConstantGasCachedRecipe.class, remap = false)
abstract class ExcessOperationsGas {

    @Shadow private long gasUsageMultiplier;

    @WrapOperation(method = "calculateOperationsThisTick", at = @At(value = "INVOKE", target = "Lmekanism/common/recipe/cache/inputs/IInputHandler;calculateOperationsCanSupport(Lmekanism/common/recipe/cache/CachedRecipe$OperationTracker;Ljava/lang/Object;I)V"))
    private void shareGas(IInputHandler<GasStack, ?> instance, OperationTracker tracker, Object recipeInput, int usageMultiplier, Operation<Void> original) {
        IExcessOperations recipe = (IExcessOperations) this;
        if (recipe.nin$batches() == 0) {
            original.call(instance, tracker, recipeInput, usageMultiplier);
            return;
        }
        GasStack stored = instance.getInput();
        recipe.nin$limitSecondary(tracker, stored == null ? 0 : stored.amount, (long) ((GasStack) recipeInput).amount * usageMultiplier);
    }

    @ModifyArg(method = "finishProcessing", at = @At(value = "INVOKE", target = "Lmekanism/api/math/MathUtils;clampToInt(J)I"))
    private long useBatchGas(long toUse, @Local(argsOnly = true) int operations) {
        IExcessOperations recipe = (IExcessOperations) this;
        return recipe.nin$batches() == 0 ? toUse : gasUsageMultiplier * recipe.nin$usedOperations(operations);
    }

}

@Mixin(value = ItemStackConstantFarmCachedRecipe.class, remap = false)
abstract class ExcessOperationsFarmFuel {

    @Shadow private long secondaryUsageMultiplier;

    @WrapOperation(method = "calculateOperationsThisTick", at = @At(value = "INVOKE", target = "Lmekanism/common/recipe/cache/inputs/IInputHandler;calculateOperationsCanSupport(Lmekanism/common/recipe/cache/CachedRecipe$OperationTracker;Ljava/lang/Object;I)V"))
    private void shareSecondary(IInputHandler<?, ?> instance, OperationTracker tracker, Object recipeInput, int usageMultiplier, Operation<Void> original) {
        IExcessOperations recipe = (IExcessOperations) this;
        if (recipe.nin$batches() == 0) {
            original.call(instance, tracker, recipeInput, usageMultiplier);
            return;
        }
        Object stored = instance.getInput();
        if (recipeInput instanceof GasStack) {
            recipe.nin$limitSecondary(tracker, stored == null ? 0 : ((GasStack) stored).amount, (long) ((GasStack) recipeInput).amount * usageMultiplier);
        } else {
            recipe.nin$limitSecondary(tracker, stored == null ? 0 : ((FluidStack) stored).amount, (long) ((FluidStack) recipeInput).amount * usageMultiplier);
        }
    }

    @ModifyArg(method = "finishProcessing", at = @At(value = "INVOKE", target = "Lmekanism/api/math/MathUtils;clampToInt(J)I"))
    private long useBatchFuel(long toUse, @Local(argsOnly = true) int operations) {
        IExcessOperations recipe = (IExcessOperations) this;
        return recipe.nin$batches() == 0 ? toUse : secondaryUsageMultiplier * recipe.nin$usedOperations(operations);
    }

}
