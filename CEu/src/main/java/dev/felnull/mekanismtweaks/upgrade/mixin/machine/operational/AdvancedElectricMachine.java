package dev.felnull.mekanismtweaks.upgrade.mixin.machine.operational;

import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.common.capabilities.gas.BasicGasTank;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = TileEntityAdvancedElectricMachine.class, remap = false)
public abstract class AdvancedElectricMachine implements UseUnconvertedSecondaryFuel.Machine {

    @Shadow public BasicGasTank gasTank;

    @Shadow protected GasInventorySlot gasSlot;

    @Override
    public void nin$useUnconvertedSecondaryFuel(Object ingredient, long needed) {
        gasSlot.setStack(UseUnconvertedSecondaryFuel.use(gasSlot.getStack(), gasTank, ingredient, needed));
    }

}
