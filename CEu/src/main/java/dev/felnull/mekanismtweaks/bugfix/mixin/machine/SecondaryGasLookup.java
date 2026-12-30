package dev.felnull.mekanismtweaks.bugfix.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.api.gas.Gas;
import mekanism.common.capabilities.gas.BasicGasTank;
import mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Finds the recipe by the gas there is, where Mekanism takes that of the last tick: none once loaded, which loses the progress, and in CEu none for a tank
 * filled at once with the item already in, not looked for again until either changes.
 */
@Mixin(value = TileEntityAdvancedElectricMachine.class, remap = false)
public abstract class SecondaryGasLookup {

    @Shadow public BasicGasTank gasTank;

    @ModifyExpressionValue(method = "getInput", at = @At(value = "FIELD", target = "Lmekanism/common/tile/prefab/TileEntityAdvancedElectricMachine;prevGas:Lmekanism/api/gas/Gas;", opcode = Opcodes.GETFIELD))
    private Gas findByGasInTank(Gas prevGas) {
        return gasTank.getGasType() == null ? prevGas : gasTank.getGasType();
    }

}
