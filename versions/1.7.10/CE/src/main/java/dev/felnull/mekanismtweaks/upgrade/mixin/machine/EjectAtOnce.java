package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import dev.felnull.mekanismtweaks.upgrade.OutputEjector;
import mekanism.api.gas.GasTank;
import mekanism.api.transmitters.TransmissionType;
import mekanism.common.SideData;
import mekanism.common.base.ITankManager;
import mekanism.common.tile.TileEntityContainerBlock;
import mekanism.common.tile.component.TileComponentEjector;
import net.minecraftforge.fluids.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Map;

@Mixin(value = TileComponentEjector.class, remap = false)
public abstract class EjectAtOnce implements OutputEjector {

    @Shadow public TileEntityContainerBlock tileEntity;

    @Shadow public int tickDelay;

    @Shadow public Map<TransmissionType, SideData> sideData;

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
        for (Map.Entry<TransmissionType, SideData> outputs : sideData.entrySet()) {
            int[] slots = outputs.getValue().availableSlots;
            if (outputs.getKey() == TransmissionType.ITEM) {
                for (int slot : slots) if (tileEntity.getStackInSlot(slot) != null) held += tileEntity.getStackInSlot(slot).stackSize;
            } else if (tileEntity instanceof ITankManager && ((ITankManager) tileEntity).getTanks() != null) {
                Object tank = ((ITankManager) tileEntity).getTanks()[slots[0]];
                if (tank instanceof GasTank) held += ((GasTank) tank).getStored();
                else if (tank instanceof FluidTank) held += ((FluidTank) tank).getFluidAmount();
            }
        }
        return held;
    }

}
