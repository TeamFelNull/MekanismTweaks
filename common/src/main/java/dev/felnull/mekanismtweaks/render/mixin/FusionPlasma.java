package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.llamalad7.mixinextras.sugar.ref.LocalLongRef;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.render.FusionPlasmaEffect;
import mekanism.generators.client.render.RenderReactor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@RequiresMod("mekanismgenerators")
@Mixin(value = RenderReactor.class, remap = false)
public class FusionPlasma {

    /** Mekanism pulses and turns by ticks × scaledTemp, which this splits into the ticks for each, with scaledTemp 1. */
    @ModifyVariable(method = "render", at = @At("STORE"), ordinal = 2) // After partialTick and alpha.
    private float plasmaPulse(float ticks, @Local LocalLongRef scaledTemp, @Share("turn") LocalFloatRef turn) {
        turn.set(FusionPlasmaEffect.turn(ticks, scaledTemp.get()));
        float pulse = FusionPlasmaEffect.pulse(ticks, scaledTemp.get());
        scaledTemp.set(1);
        return pulse;
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lmekanism/generators/client/render/RenderReactor;renderPart(Lmekanism/api/EnumColor;DFJIIII)V"), index = 2)
    private float plasmaTurn(float ticks, @Share("turn") LocalFloatRef turn) {
        return turn.get();
    }

    @ModifyVariable(method = "render", at = @At("STORE"), ordinal = 3) // Each part's pulsing size, after x, y and z.
    private double plasmaSize(double scale) {
        return scale * MekanismTweaks.plasmaSize;
    }

}
