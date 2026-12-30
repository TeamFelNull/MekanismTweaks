package dev.felnull.mekanismtweaks.upgrade.mixin.machine.operational;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.common.IUpgradeManagement;
import mekanism.common.tile.TileEntityAdvancedElectricMachine;
import mekanism.common.util.MekanismUtils;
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

    @Shadow public int SECONDARY_ENERGY_PER_TICK;

    @Shadow public GasTank gasTank;

    @Shadow public abstract GasStack getItemGas(ItemStack itemstack);

    @Inject(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityAdvancedElectricMachine;operate()V"))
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

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;getEnergyPerTick(Lmekanism/common/IUpgradeManagement;D)D"))
    private double correctEnergyPerTick(double energyPerTick) {
        return Temp.correctEnergyPerTick(energyPerTick);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;getSecondaryEnergyPerTick(Lmekanism/common/IUpgradeManagement;I)I"))
    private int correctGasNeeded(int secondaryEnergyPerTick) {
        return Temp.isInjecting.get() ? 0 : secondaryEnergyPerTick;
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;getSecondaryEnergyPerTickMean(Lmekanism/common/IUpgradeManagement;I)D"))
    private double correctGasPerTick(double secondaryEnergyPerTick) {
        return Temp.isInjecting.get() ? 0 : secondaryEnergyPerTick;
    }

    @Inject(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityAdvancedElectricMachine;handleSecondaryFuel()V", shift = At.Shift.AFTER))
    private void fuelFromSlot(CallbackInfo ci) {
        ItemStack[] inventory = ((TileEntityAdvancedElectricMachine) (Object) this).inventory;
        if (inventory[1] != null && !Temp.isInjecting.get()) inventory[1] = UseUnconvertedSecondaryFuel.use(inventory[1], gasTank, getItemGas(inventory[1]), MekanismUtils.getSecondaryEnergyPerTick((IUpgradeManagement) this, SECONDARY_ENERGY_PER_TICK));
    }

}
