package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TextureManager.class)
public class GlintTexture {

    /** Renderers and models bind their own textures, which would replace the glint texture; for the glint of their own textures they may. */
    @WrapMethod(method = "bindTexture")
    private void keepGlintTexture(ResourceLocation resource, Operation<Void> original) {
        if (GlintEffect.layer == GlintEffect.Layer.GLINT) return;
        original.call(resource);
        GlintEffect.bound(resource);
    }

}
