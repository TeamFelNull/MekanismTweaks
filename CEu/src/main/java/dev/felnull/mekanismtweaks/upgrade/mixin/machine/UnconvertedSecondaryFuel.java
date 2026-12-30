package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraOrganicFarm;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.api.gas.GasStack;
import mekanism.common.InfuseStorage;
import mekanism.common.inventory.slot.HybridInventorySlot;
import mekanism.common.recipe.cache.CachedRecipe;
import mekanism.common.recipe.cache.ItemStackConstantFarmCachedRecipe;
import mekanism.common.recipe.cache.ItemStackConstantGasCachedRecipe;
import mekanism.common.recipe.cache.TwoInputCachedRecipe;
import mekanism.common.recipe.cache.inputs.IInputHandler;
import mekceumoremachine.common.tile.machine.TierOrganicFarm.TileEntityTierOrganicFarm;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

@Mixin(value = ItemStackConstantGasCachedRecipe.class, remap = false)
abstract class UnconvertedGas {

    @Shadow private long gasUsageMultiplier;

    /** Before reading the gas, has the machine convert items in its slot for what this tick's operations draw: each tick, and once more on finishing. */
    @WrapOperation(method = "calculateOperationsThisTick", at = @At(value = "INVOKE", target = "Lmekanism/common/recipe/cache/inputs/IInputHandler;getRecipeInput(Ljava/lang/Object;)Ljava/lang/Object;", ordinal = 1))
    private Object useUnconvertedGas(IInputHandler<?, ?> instance, Object recipeIngredient, Operation<Object> original, @Local(argsOnly = true) CachedRecipe.OperationTracker tracker) {
        IExcessOperations recipe = (IExcessOperations) this;
        if (recipe.nin$machine() instanceof UseUnconvertedSecondaryFuel.Machine && recipeIngredient instanceof GasStack)
            ((UseUnconvertedSecondaryFuel.Machine) recipe.nin$machine()).nin$useUnconvertedSecondaryFuel(recipeIngredient, 2 * ((GasStack) recipeIngredient).amount * gasUsageMultiplier * recipe.nin$usedOperations(tracker.getCurrentMaxOperations()));
        return original.call(instance, recipeIngredient);
    }

}

@Mixin(value = TwoInputCachedRecipe.class, remap = false)
abstract class UnconvertedInfuse {

    @Shadow @Final private IInputHandler<?, ?> inputHandler;
    @Shadow @Final private Supplier<?> inputSupplier;
    @Shadow @Final private Supplier<?> secondaryInputSupplier;

    /** Before reading the inputs, has the machine convert items in its slot for the infuse this tick's operations use, as many as its input allows. */
    @Inject(method = "calculateOperationsThisTick", at = @At(value = "INVOKE", target = "Lmekanism/common/recipe/cache/CachedRecipeHelper;twoInputCalculateOperationsThisTick"))
    private void useUnconvertedInfuse(CachedRecipe.OperationTracker tracker, CallbackInfo ci) {
        Object machine = ((IExcessOperations) this).nin$machine(), infuse = secondaryInputSupplier.get(), ingredient = inputSupplier.get(), input = inputHandler.getInput();
        if (!(machine instanceof UseUnconvertedSecondaryFuel.Machine) || !(infuse instanceof InfuseStorage) || !(ingredient instanceof ItemStack) || !(input instanceof ItemStack)) return;
        long operations = Math.min(tracker.getCurrentMaxOperations(), ((ItemStack) input).getCount() / Math.max(1, ((ItemStack) ingredient).getCount()));
        ((UseUnconvertedSecondaryFuel.Machine) machine).nin$useUnconvertedSecondaryFuel(infuse, ((InfuseStorage) infuse).getAmount() * operations);
    }

}

@Mixin(value = ItemStackConstantFarmCachedRecipe.class, remap = false)
abstract class UnconvertedFarmFuel {

    @Shadow private long secondaryUsageMultiplier;

    @WrapOperation(method = "calculateOperationsThisTick", at = @At(value = "INVOKE", target = "Lmekanism/common/recipe/cache/inputs/IInputHandler;getRecipeInput(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object useUnconvertedFuel(IInputHandler<?, ?> instance, Object recipeIngredient, Operation<Object> original, @Local(argsOnly = true) CachedRecipe.OperationTracker tracker) {
        IExcessOperations recipe = (IExcessOperations) this;
        if (recipe.nin$machine() instanceof UseUnconvertedSecondaryFuel.Machine) {
            UseUnconvertedSecondaryFuel.Machine machine = (UseUnconvertedSecondaryFuel.Machine) recipe.nin$machine();
            long uses = secondaryUsageMultiplier * recipe.nin$usedOperations(tracker.getCurrentMaxOperations());
            if (recipeIngredient instanceof GasStack) {
                machine.nin$useUnconvertedSecondaryFuel(recipeIngredient, uses * ((GasStack) recipeIngredient).amount);
            } else if (recipeIngredient instanceof FluidStack) {
                FluidStack fluid = (FluidStack) recipeIngredient;
                machine.nin$useUnconvertedSecondaryFuel(fluid, uses * fluid.amount);
            }
        }
        return original.call(instance, recipeIngredient);
    }

}

@RequiresMod("mekceumoremachine")
@Mixin(value = TileEntityTierOrganicFarm.class, remap = false)
abstract class OrganicFarmFuelSlot implements UseUnconvertedSecondaryFuel.Machine {

    @Shadow public HybridInventorySlot mergedTankSlot;

    @ModifyArg(method = "recalculateUpgradables", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I"), index = 0)
    private int keepExcessProgress(int a) {
        return Integer.MIN_VALUE;
    }

    @Override
    public void nin$useUnconvertedSecondaryFuel(Object ingredient, long needed) {
        Object storage = ingredient instanceof FluidStack ? mergedTankSlot.getFluidTank() : mergedTankSlot.getGasTank();
        mergedTankSlot.setStack(UseUnconvertedSecondaryFuel.use(mergedTankSlot.getStack(), storage, ingredient, needed));
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraOrganicFarm.class, remap = false)
abstract class ExtraOrganicFarmFuelSlot implements UseUnconvertedSecondaryFuel.Machine {

    @Shadow public HybridInventorySlot mergedTankSlot;

    @ModifyArg(method = "recalculateUpgradables", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I"), index = 0)
    private int keepExcessProgress(int a) {
        return Integer.MIN_VALUE;
    }

    @Override
    public void nin$useUnconvertedSecondaryFuel(Object ingredient, long needed) {
        Object storage = ingredient instanceof FluidStack ? mergedTankSlot.getFluidTank() : mergedTankSlot.getGasTank();
        mergedTankSlot.setStack(UseUnconvertedSecondaryFuel.use(mergedTankSlot.getStack(), storage, ingredient, needed));
    }

}
