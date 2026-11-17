package dev.felnull.mekanismtweaks.mixin.client;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.generators.client.render.RenderReactor;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@RequiresMod("mekanismgenerators")
@Mixin(value = RenderReactor.class, remap = false)
public class LightingReactor {

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lmekanism/client/render/MekanismRenderer;enableGlow()Lmekanism/client/render/MekanismRenderer$GlowInfo;", shift = At.Shift.AFTER))
    private void disableLighting(CallbackInfo ci) {
        if (MekanismTweaks.unlitFusionPlasma) GlStateManager.disableLighting();
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lmekanism/client/render/MekanismRenderer;disableGlow(Lmekanism/client/render/MekanismRenderer$GlowInfo;)V"))
    private void enableLighting(CallbackInfo ci) {
        if (MekanismTweaks.unlitFusionPlasma) GlStateManager.enableLighting();
    }

}
