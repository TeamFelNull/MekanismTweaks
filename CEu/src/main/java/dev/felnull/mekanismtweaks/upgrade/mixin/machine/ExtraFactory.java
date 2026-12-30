package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.jerry.mekextras.common.tile.factory.TileEntityExtraFactory;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.api.gas.GasStack;
import mekanism.common.InfuseStorage;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.gas.BasicGasTank;
import mekanism.common.inventory.slot.InputInventorySlot;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** As Factory, for Extras Legacy copies the factory. */
@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraFactory.class, remap = false)
public abstract class ExtraFactory implements UseUnconvertedSecondaryFuel.Machine {

    @Shadow private BasicGasTank gasTank;

    @Shadow private BasicFluidTank fluidTank;

    @Shadow private InputInventorySlot extraSlot;

    @Shadow @Final private InfuseStorage infuseStored;

    @ModifyExpressionValue(method = "getScaledProgress*", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tile/factory/TileEntityExtraFactory;getTicksRequired(Lmekanism/common/recipe/machines/MachineRecipe;)I"))
    private int showExcessProgress(int ticksRequired) {
        return ticksRequired > 0 ? ticksRequired : 20;
    }

    @Override
    public void nin$useUnconvertedSecondaryFuel(Object ingredient, long needed) {
        Object storage = ingredient instanceof GasStack ? gasTank : ingredient instanceof FluidStack ? fluidTank : infuseStored;
        extraSlot.setStack(UseUnconvertedSecondaryFuel.use(extraSlot.getStack(), storage, ingredient, needed));
    }

}
