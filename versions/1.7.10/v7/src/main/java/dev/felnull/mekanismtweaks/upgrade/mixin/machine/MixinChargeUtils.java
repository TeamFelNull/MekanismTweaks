package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.tile.TileEntityElectricBlock;
import mekanism.common.util.ChargeUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ChargeUtils.class, remap = false)
public class MixinChargeUtils {

    @Inject(method = "discharge", at = @At("HEAD"), cancellable = true)
    private static void correctNeeded(int slotID, TileEntityElectricBlock storer, CallbackInfo ci) {
        if (Temp.isInjecting.get()) ci.cancel();
    }

}
