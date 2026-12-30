package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import mekanism.client.render.item.MekanismItemStackRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla draws no glint over an item with a built-in renderer; a glinting Mekanism 3D item goes down vanilla's path for other items instead, with its model
 * drawn by Mekanism, so that vanilla's renderEffect, with what other mods add to it, draws its glint, each pass drawing the model again (GlintVanilla).
 */
@Mixin(RenderItem.class)
public class Glint {

    @ModifyExpressionValue(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/model/IBakedModel;isBuiltInRenderer()Z"))
    private boolean glintAsOthers(boolean builtIn, @Local(argsOnly = true) ItemStack stack) {
        return builtIn && !(stack.hasEffect() && stack.getItem().getTileEntityItemStackRenderer() instanceof MekanismItemStackRenderer);
    }

    /** Draws such an item as vanilla does a built-in one, with the blend back as it was: Mekanism leaves it off after translucent parts, as the Jetpack's, while vanilla's glint takes it as on. */
    @WrapOperation(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderItem;renderModel(Lnet/minecraft/client/renderer/block/model/IBakedModel;Lnet/minecraft/item/ItemStack;)V"))
    private void renderMekanismItem(RenderItem instance, IBakedModel model, ItemStack stack, Operation<Void> original) {
        if (!model.isBuiltInRenderer()) {
            original.call(instance, model, stack);
            return;
        }
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.enableRescaleNormal();
        nin$renderInColor(stack.getItem().getTileEntityItemStackRenderer(), stack, () -> stack.getItem().getTileEntityItemStackRenderer().renderByItem(stack));
        if (blend) GlStateManager.enableBlend();
    }

    /** Mekanism's 3D items, glinting or not, drawn in their color, as their models take the current one. */
    @WrapOperation(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/tileentity/TileEntityItemStackRenderer;renderByItem(Lnet/minecraft/item/ItemStack;)V"))
    private void renderMekanismItemInColor(TileEntityItemStackRenderer instance, ItemStack stack, Operation<Void> original) {
        nin$renderInColor(instance, stack, () -> original.call(instance, stack));
    }

    /**
     * Sets in GL itself, before a Mekanism model, the color Random Things' Dyeing Machine gives the item (its rtDye), as Random Things sets for worn armor
     * since it colors items only by their quads, or white; GL itself, as vanilla's GlStateManager.color(1, 1, 1, 1) leaves GL as it is when GlStateManager
     * takes it as white already, as after the Dyeing Machine draws its arrow in the dye's color with GL11.
     */
    @Unique
    private static void nin$renderInColor(TileEntityItemStackRenderer renderer, ItemStack stack, Runnable render) {
        if (renderer instanceof MekanismItemStackRenderer) {
            NBTTagCompound tag = stack.getTagCompound();
            int color = tag != null && tag.hasKey("rtDye") ? tag.getInteger("rtDye") : 0xFFFFFF;
            float r = (color >> 16 & 255) / 255F, g = (color >> 8 & 255) / 255F, b = (color & 255) / 255F;
            GlStateManager.color(r, g, b, 1);
            GL11.glColor4f(r, g, b, 1);
        }
        render.run();
    }

    @WrapOperation(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderItem;renderEffect(Lnet/minecraft/client/renderer/block/model/IBakedModel;)V"))
    private void keepMekanismItem(RenderItem instance, IBakedModel model, Operation<Void> original, @Local(argsOnly = true) ItemStack stack) {
        if (model.isBuiltInRenderer()) GlintEffect.mekanismItem = () -> stack.getItem().getTileEntityItemStackRenderer().renderByItem(stack);
        original.call(instance, model);
        GlintEffect.mekanismItem = null;
    }

}
