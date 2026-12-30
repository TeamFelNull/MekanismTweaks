package dev.felnull.mekanismtweaks.misc.mixin;

import com.jerry.mekextras.common.content.matrix.SynchronizedExtraMatrixData;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.InductionMatrixSlots;
import mekanism.common.content.matrix.SynchronizedMatrixData;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** CEu's matrix moves only what it takes out of its cells, so the passes are bounded by its Providers' total alone. */
@Mixin(value = SynchronizedMatrixData.class, remap = false)
public class InductionMatrixSlotRate {

    @WrapOperation(method = "manageInventory", at = {@At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/EnergyInventorySlot;drainContainer()V"),
            @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/EnergyInventorySlot;fillContainerOrConvert()V")})
    private void transferWithinCapacity(EnergyInventorySlot slot, Operation<Void> original) {
        SynchronizedMatrixData matrix = (SynchronizedMatrixData) (Object) this;
        InductionMatrixSlots.transfer(matrix::getEnergy, matrix.getTransferCap(), () -> original.call(slot));
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = SynchronizedExtraMatrixData.class, remap = false)
class ExtraInductionMatrixSlotRate {

    @WrapOperation(method = "manageInventory", at = {@At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/EnergyInventorySlot;drainContainer()V"),
            @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/EnergyInventorySlot;fillContainerOrConvert()V")})
    private void transferWithinCapacity(EnergyInventorySlot slot, Operation<Void> original) {
        SynchronizedExtraMatrixData matrix = (SynchronizedExtraMatrixData) (Object) this;
        InductionMatrixSlots.transfer(matrix::getEnergy, matrix.getTransferCap(), () -> original.call(slot));
    }

}
