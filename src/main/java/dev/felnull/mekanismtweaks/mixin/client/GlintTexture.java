package dev.felnull.mekanismtweaks.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.GlintEffect;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TextureManager.class)
public class GlintTexture {

    /**
     * Mekanism's renderers and models bind their own textures, which would replace the glint.
     */
    @WrapMethod(method = "bindTexture")
    private void keepGlintTexture(ResourceLocation resource, Operation<Void> original) {
        if (!GlintEffect.renderingGlint) original.call(resource);
    }

}
