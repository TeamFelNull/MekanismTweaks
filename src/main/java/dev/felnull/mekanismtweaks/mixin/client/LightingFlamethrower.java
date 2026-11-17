package dev.felnull.mekanismtweaks.mixin.client;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.client.render.entity.RenderFlame;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderFlame.class, remap = false)
public class LightingFlamethrower {

    @Inject(method = "doRender", at = @At(value = "INVOKE", target = "Lmekanism/client/render/MekanismRenderer;enableGlow()Lmekanism/client/render/MekanismRenderer$GlowInfo;", shift = At.Shift.AFTER))
    private void disableLighting(CallbackInfo ci) {
        if (MekanismTweaks.unlitFlame) GlStateManager.disableLighting();
    }

    @Inject(method = "doRender", at = @At(value = "INVOKE", target = "Lmekanism/client/render/MekanismRenderer;disableGlow(Lmekanism/client/render/MekanismRenderer$GlowInfo;)V"))
    private void enableLighting(CallbackInfo ci) {
        if (MekanismTweaks.unlitFlame) GlStateManager.enableLighting();
    }

}
