package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ImpactWaveHandler;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleImpactWaveUnit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** By the area as well as the damage of a block fallen, and not by how far the fall is. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ImpactWaveHandler.class, remap = false)
class ImpactWaveEnergy {

    @ModifyVariable(method = "onLivingFall", at = @At("STORE"), ordinal = 0)
    private double useByArea(double usage, @Local ModuleImpactWaveUnit unit) {
        return (double) MekanismTweaks.energyUsageImpactWave * unit.getDamageMultiplier() * unit.getRadius() * unit.getRadius();
    }

}
