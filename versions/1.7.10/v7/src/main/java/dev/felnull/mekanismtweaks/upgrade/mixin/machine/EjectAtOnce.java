package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import dev.felnull.mekanismtweaks.upgrade.OutputEjector;
import mekanism.common.SideData;
import mekanism.common.tile.TileEntityContainerBlock;
import mekanism.common.tile.component.TileComponentEjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = TileComponentEjector.class, remap = false)
public abstract class EjectAtOnce implements OutputEjector {

    @Shadow public TileEntityContainerBlock tileEntity;

    @Shadow public int tickDelay;

    @Shadow public SideData sideData;

    @Shadow public abstract void tick();

    @Override
    public boolean nin$eject() {
        long held = nin$held();
        tickDelay = 0;
        tick();
        return nin$held() < held;
    }

    @Unique
    private long nin$held() {
        long held = 0;
        for (int slot : sideData.availableSlots) if (tileEntity.getStackInSlot(slot) != null) held += tileEntity.getStackInSlot(slot).stackSize;
        return held;
    }

}
