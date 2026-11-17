package dev.felnull.mekanismtweaks.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.generators.client.render.RenderReactor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@RequiresMod("mekanismgenerators")
@Mixin(value = RenderReactor.class, remap = false)
public class FusionPlasma {

    @ModifyVariable(method = "render", at = @At("STORE"), ordinal = 2) // After partialTick and alpha.
    private float plasmaSpeed(float ticks) {
        return ticks * MekanismTweaks.fusionPlasmaSpeed;
    }

    @ModifyExpressionValue(method = "render", at = {@At(value = "CONSTANT", args = "doubleValue=0.7"), @At(value = "CONSTANT", args = "doubleValue=0.8"), @At(value = "CONSTANT", args = "doubleValue=0.9")})
    private double plasmaPulse(double original) {
        return original * MekanismTweaks.fusionPlasmaPulse;
    }

    @ModifyVariable(method = "renderPart", at = @At("STORE"), ordinal = 1) // After ticks.
    private float plasmaRotation(float ticksScaledTemp) {
        return ticksScaledTemp * MekanismTweaks.fusionPlasmaRotation;
    }

}
