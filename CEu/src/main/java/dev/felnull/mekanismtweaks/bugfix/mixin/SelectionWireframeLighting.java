package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import mekanism.client.render.SelectionWireframeRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SelectionWireframeRenderer.class, remap = false)
class SelectionWireframeLighting {

    /** The block highlight and the last world pass, where Mekanism draws selections, run with lighting off; turned on, it grays the chunk borders drawn right after. */
    @WrapWithCondition(method = "end", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;enableLighting()V", remap = true))
    private static boolean keepLightingOff() {
        return false;
    }

}
