package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GlStateManager.class)
public class GlintBlend {

    /** Renderers and models set the blend for their translucent parts, which would turn the glint opaque. */
    @WrapMethod(method = {"enableBlend", "disableBlend"})
    private static void keepGlintBlend(Operation<Void> original) {
        if (GlintEffect.layer == null) original.call();
    }

    @WrapMethod(method = "blendFunc(II)V")
    private static void keepGlintBlendFunc(int srcFactor, int dstFactor, Operation<Void> original) {
        if (GlintEffect.layer == null) original.call(srcFactor, dstFactor);
    }

}
