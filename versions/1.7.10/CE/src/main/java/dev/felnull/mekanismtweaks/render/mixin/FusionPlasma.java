package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalLongRef;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.render.FusionPlasmaEffect;
import mekanism.generators.client.render.RenderReactor;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@RequiresMod("mekanismgenerators")
@Mixin(value = RenderReactor.class, remap = false)
public class FusionPlasma {

    /** Mekanism pulses and turns by (ticksPassed + partialTick) × scaledTemp, which this replaces with the ticks for each, with scaledTemp 1. */
    @ModifyVariable(method = "renderAModelAt", at = @At("STORE"))
    private long plasmaTemperature(long scaledTemp, @Share("scaledTemp") LocalLongRef temperature) {
        temperature.set(scaledTemp);
        return 1;
    }

    @Definition(id = "partialTick", local = @Local(type = float.class, argsOnly = true))
    @Expression("? + partialTick") // MekanismClient.ticksPassed + partialTick.
    @ModifyExpressionValue(method = "renderAModelAt", at = {@At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 0), @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 3), @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 6)}) // Each part's pulsing, before its two turnings.
    private float plasmaPulse(float ticks, @Share("scaledTemp") LocalLongRef temperature) {
        return FusionPlasmaEffect.pulse(ticks, temperature.get());
    }

    @Definition(id = "partialTick", local = @Local(type = float.class, argsOnly = true))
    @Expression("? + partialTick")
    @ModifyExpressionValue(method = "renderAModelAt", at = {@At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 1), @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 2), @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 4), @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 5), @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 7), @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 8)})
    private float plasmaTurn(float ticks, @Share("scaledTemp") LocalLongRef temperature) {
        return FusionPlasmaEffect.turn(ticks, temperature.get());
    }

    @ModifyVariable(method = "renderAModelAt", at = @At("STORE"), ordinal = 3) // Each part's pulsing size, after x, y and z.
    private double plasmaSize(double scale) {
        return scale * MekanismTweaks.plasmaSize;
    }

    /** The plasma is translucent, and on 1.12.2 its back faces show through its front; 1.7.10 culls them, which leaves it fainter. */
    @Inject(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lmekanism/client/render/MekanismRenderer;glowOn()V"))
    private void drawBackFaces(CallbackInfo ci, @Share("cull") LocalBooleanRef cull) {
        cull.set(GL11.glIsEnabled(GL11.GL_CULL_FACE));
        GL11.glDisable(GL11.GL_CULL_FACE);
    }

    @Inject(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lmekanism/client/render/MekanismRenderer;glowOff()V", shift = At.Shift.AFTER))
    private void restoreCulling(CallbackInfo ci, @Share("cull") LocalBooleanRef cull) {
        if (cull.get()) GL11.glEnable(GL11.GL_CULL_FACE);
    }

}
