package dev.felnull.mekanismtweaks.render.mixin;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.client.render.entity.RenderFlame;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderFlame.class, remap = false)
public class LightingFlamethrower {

    /** glowOn turns the lighting off on 1.7.10, after pushing it for glowOff to pop. */
    @Inject(method = "doRender(Lmekanism/common/entity/EntityFlame;DDDFF)V", at = @At(value = "INVOKE", target = "Lmekanism/client/render/MekanismRenderer;glowOn()V", shift = At.Shift.AFTER))
    private void restoreLighting(CallbackInfo ci) {
        if (MekanismTweaks.unlitFlame) return;
        GL11.glPopAttrib(); // The lighting before glowOn,
        GL11.glPushAttrib(GL11.GL_LIGHTING_BIT); // pushed again for glowOff.
    }

}
