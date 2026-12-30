package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.misc.InductionMatrixSlots;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.common.tile.TileEntityInductionCasing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mekanism 1.7.10's slots set the cells' energy directly, outside the matrix's rate, so the passes are bounded by its Providers' total alone. */
@Mixin(value = TileEntityInductionCasing.class, remap = false)
public class InductionMatrixSlotRate {

    @WrapOperation(method = "onUpdate", at = {@At(value = "INVOKE", target = "Lmekanism/common/util/ChargeUtils;charge(ILmekanism/api/energy/IStrictEnergyStorage;)V"),
            @At(value = "INVOKE", target = "Lmekanism/common/util/ChargeUtils;discharge(ILmekanism/api/energy/IStrictEnergyStorage;)V")})
    private void transferWithinCapacity(int slotID, IStrictEnergyStorage storer, Operation<Void> original) {
        InductionMatrixSlots.transfer(storer::getEnergy, ((TileEntityInductionCasing) (Object) this).structure.transferCap, () -> original.call(slotID, storer));
    }

}
