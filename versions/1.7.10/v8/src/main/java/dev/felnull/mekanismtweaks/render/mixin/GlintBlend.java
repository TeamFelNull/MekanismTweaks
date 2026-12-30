package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import mekanism.client.render.MekanismRenderer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = MekanismRenderer.class, remap = false)
public class GlintBlend {

    /** Mekanism's renderers and models set an alpha blend for their translucent parts (and Mekanism 9's Energy Cube item), which would turn the glint opaque. */
    @WrapMethod(method = {"blendOn", "blendOff"})
    private static void keepGlintBlend(Operation<Void> original) {
        if (GlintEffect.layer == null) original.call();
    }

}
