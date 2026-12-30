package dev.felnull.mekanismtweaks.upgrade.mixin.machine.operational;

import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.common.InfuseStorage;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.tile.machine.TileEntityMetallurgicInfuser;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = TileEntityMetallurgicInfuser.class, remap = false)
public abstract class MetallurgicInfuser implements UseUnconvertedSecondaryFuel.Machine {

    @Shadow public InfuseStorage infuseStored;

    @Shadow private InputInventorySlot extraSlot;

    @Override
    public void nin$useUnconvertedSecondaryFuel(Object ingredient, long needed) {
        extraSlot.setStack(UseUnconvertedSecondaryFuel.use(extraSlot.getStack(), infuseStored, ingredient, needed));
    }

}
