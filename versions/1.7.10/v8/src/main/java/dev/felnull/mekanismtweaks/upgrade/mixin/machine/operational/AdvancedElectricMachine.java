package dev.felnull.mekanismtweaks.upgrade.mixin.machine.operational;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.common.tile.TileEntityAdvancedElectricMachine;
import net.minecraft.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityAdvancedElectricMachine.class, remap = false)
public abstract class AdvancedElectricMachine {

    @Shadow public abstract void onUpdate();

    @Shadow public double secondaryEnergyPerTick;

    @Shadow public int secondaryEnergyThisTick;

    @Shadow public GasTank gasTank;

    @Shadow public abstract GasStack getItemGas(ItemStack itemStack);

    @Inject(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityAdvancedElectricMachine;operate(Lmekanism/common/recipe/machines/AdvancedMachineRecipe;)V"))
    private void confirmOperated(CallbackInfo ci) {
        Temp.hasOperated.set(true);
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityAdvancedElectricMachine;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityAdvancedElectricMachine instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @Inject(method = "onUpdate", at = @At("TAIL"))
    public void handleExcessOperations(CallbackInfo ci) {
        Temp.injectProgress((IProgressData) this, this::onUpdate);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityAdvancedElectricMachine;energyPerTick:D", opcode = Opcodes.GETFIELD))
    private double correctEnergyPerTick(double energyPerTick) {
        return Temp.correctEnergyPerTick(energyPerTick);
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityAdvancedElectricMachine;secondaryEnergyPerTick:D", opcode = Opcodes.GETFIELD))
    private double correctGasPerTick(TileEntityAdvancedElectricMachine instance) {
        return Temp.isInjecting.get() ? 0 : secondaryEnergyPerTick;
    }

    @Inject(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityAdvancedElectricMachine;secondaryEnergyThisTick:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void fuelFromSlot(CallbackInfo ci) {
        ItemStack[] inventory = ((TileEntityAdvancedElectricMachine) (Object) this).inventory;
        if (inventory[1] != null) inventory[1] = UseUnconvertedSecondaryFuel.use(inventory[1], gasTank, getItemGas(inventory[1]), 2 * secondaryEnergyThisTick); // Drawn each tick, and once more by the recipe on finishing.
    }

}
