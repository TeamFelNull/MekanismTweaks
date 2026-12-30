package dev.felnull.mekanismtweaks.bugfix.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.tile.machine.TileEntityFormulaicAssemblicator;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityFormulaicAssemblicator.class, remap = false)
public abstract class PunctualAssemblicator {

    /** Crafts with the energy for a tick, which Mekanism neither checks nor uses on the tick it crafts. */
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/machine/TileEntityFormulaicAssemblicator;doSingleCraft()Z"))
    private boolean craftWithEnergy(TileEntityFormulaicAssemblicator instance, Operation<Boolean> original) {
        double energy = Temp.correctEnergyPerTick(instance.energyPerTick);
        if (instance.getEnergy() < energy || !original.call(instance)) return false;
        instance.setEnergy(instance.getEnergy() - energy);
        return true;
    }

    /** Counts the tick it crafts as one of ticksRequired, as Mekanism takes a tick more to craft. */
    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityFormulaicAssemblicator;operatingTicks:I", opcode = Opcodes.GETFIELD, ordinal = 0))
    private int countCraftTick(int operatingTicks) {
        return operatingTicks + 1;
    }

}
