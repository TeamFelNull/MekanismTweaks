package dev.felnull.mekanismtweaks.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.GlintEffect;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GlStateManager.class)
public class GlintBlend {

    /**
     * Mekanism's renderers and models set the blend and color for their translucent parts, which would turn the glint opaque.
     */
    @WrapMethod(method = {"enableBlend", "disableBlend"})
    private static void keepGlintBlend(Operation<Void> original) {
        if (!GlintEffect.renderingGlint) original.call();
    }

    @WrapMethod(method = "blendFunc(II)V")
    private static void keepGlintBlendFunc(int srcFactor, int dstFactor, Operation<Void> original) {
        if (!GlintEffect.renderingGlint) original.call(srcFactor, dstFactor);
    }

    @WrapMethod(method = "color(FFFF)V")
    private static void keepGlintColor(float colorRed, float colorGreen, float colorBlue, float colorAlpha, Operation<Void> original) {
        if (!GlintEffect.renderingGlint) original.call(colorRed, colorGreen, colorBlue, colorAlpha);
    }

}
