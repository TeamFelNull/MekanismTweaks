package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.misc.InductionMatrixSlots;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.common.content.matrix.SynchronizedMatrixData;
import mekanism.common.tile.TileEntityInductionCasing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityInductionCasing.class, remap = false)
public class InductionMatrixSlotRate {

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/ChargeUtils;charge(ILmekanism/api/energy/IStrictEnergyStorage;)V"))
    private void chargeWithinOutput(int slotID, IStrictEnergyStorage storer, Operation<Void> original) {
        SynchronizedMatrixData structure = ((TileEntityInductionCasing) (Object) this).structure;
        InductionMatrixSlots.transfer(storer::getEnergy, structure.getRemainingOutput(), () -> original.call(slotID, storer));
    }

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/ChargeUtils;discharge(ILmekanism/api/energy/IStrictEnergyStorage;)V"))
    private void dischargeWithinInput(int slotID, IStrictEnergyStorage storer, Operation<Void> original) {
        SynchronizedMatrixData structure = ((TileEntityInductionCasing) (Object) this).structure;
        InductionMatrixSlots.transfer(storer::getEnergy, structure.getRemainingInput(), () -> original.call(slotID, storer));
    }

}
