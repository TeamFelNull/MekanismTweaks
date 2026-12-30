package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import mekanism.client.render.item.ItemRenderingHandler;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla draws no glint for items with their own renderers, so draw the model again as vanilla draws the glint on its items.
 */
@Mixin(value = ItemRenderingHandler.class, remap = false)
public class Glint {

    @WrapMethod(method = "renderItem")
    private void renderGlint(ItemRenderType type, ItemStack item, Object[] data, Operation<Void> original) {
        GlintEffect.renderItem(item, () -> original.call(type, item, data));
    }

    /** The Energy Cube's core sets the blend with GL11 itself, which would turn the glint opaque. */
    @WrapWithCondition(method = "renderItem", at = {@At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glEnable(I)V"), @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glDisable(I)V")})
    private boolean keepGlintBlend(int cap) {
        return !(GlintEffect.layer != null && cap == GL11.GL_BLEND);
    }

    @WrapWithCondition(method = "renderItem", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBlendFunc(II)V"))
    private boolean keepGlintBlendFunc(int sfactor, int dfactor) {
        return GlintEffect.layer == null;
    }

}
