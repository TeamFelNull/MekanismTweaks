package dev.felnull.mekanismtweaks.bugfix.mixin;

import mekanism.api.heat.HeatAPI;
import mekanism.common.util.CableUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** CEu caps what a block pushes into its neighbours a tick at 2^40 J (439.8 GRF); its own bound keeping energy finite is HeatAPI.MAX_HEAT. */
@Mixin(value = CableUtils.class, remap = false)
abstract class EnergyEmitLimit {

    @ModifyArg(method = "clampEnergyTransfer", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(DD)D"), index = 1)
    private static double finiteLimit(double limit) {
        return HeatAPI.MAX_HEAT;
    }

}
