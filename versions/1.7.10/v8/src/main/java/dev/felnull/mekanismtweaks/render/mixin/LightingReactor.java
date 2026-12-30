package dev.felnull.mekanismtweaks.render.mixin;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.generators.client.render.RenderReactor;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@RequiresMod("mekanismgenerators")
@Mixin(value = RenderReactor.class, remap = false)
public class LightingReactor {

    /** glowOn turns the lighting off on 1.7.10, after pushing it for glowOff to pop. */
    @Inject(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lmekanism/client/render/MekanismRenderer;glowOn()V", shift = At.Shift.AFTER))
    private void restoreLighting(CallbackInfo ci) {
        if (MekanismTweaks.unlitPlasma) return;
        GL11.glPopAttrib(); // The lighting before glowOn,
        GL11.glPushAttrib(GL11.GL_LIGHTING_BIT); // pushed again for glowOff.
    }

}
