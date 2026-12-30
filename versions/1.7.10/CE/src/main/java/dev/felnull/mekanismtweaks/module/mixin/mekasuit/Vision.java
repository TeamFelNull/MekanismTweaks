package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.common.content.gear.MekaSuitVisionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitVisionHelper.class, remap = false)
class Vision {

    @ModifyReturnValue(method = "getFogDistanceScale", at = @At("RETURN"))
    private static float extendFogDistance(float scale, int installedCount) {
        return ModuleEffect.fogDistanceScale(installedCount);
    }

}
