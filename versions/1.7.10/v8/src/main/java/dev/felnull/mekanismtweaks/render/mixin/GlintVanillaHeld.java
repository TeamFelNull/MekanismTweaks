package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The glint of items held, which 1.7.10 draws apart from those dropped and in the GUI (GlintVanilla).
 */
@Mixin(ItemRenderer.class)
public class GlintVanillaHeld {

    @WrapOperation(method = "renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;ILnet/minecraftforge/client/IItemRenderer$ItemRenderType;)V", at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemIn2D(Lnet/minecraft/client/renderer/Tessellator;FFFFIIF)V", ordinal = 1, remap = true), @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemIn2D(Lnet/minecraft/client/renderer/Tessellator;FFFFIIF)V", ordinal = 2, remap = true)}, remap = false) // The glint's passes; the first draws the item.
    private void renderOwnGlint(Tessellator p_78439_0_, float p_78439_1_, float p_78439_2_, float p_78439_3_, float p_78439_4_, int p_78439_5_, int p_78439_6_, float p_78439_7_, Operation<Void> original, @Local IIcon iicon, @Local(argsOnly = true) ItemStack p_78443_2_, @Local(argsOnly = true) int p_78443_3_) {
        original.call(p_78439_0_, p_78439_1_, p_78439_2_, p_78439_3_, p_78439_4_, p_78439_5_, p_78439_6_, p_78439_7_);
        int tint = p_78443_2_.getItem().getColorFromItemStack(p_78443_2_, p_78443_3_); // The color its callers draw the item in.
        GlintEffect.renderVanillaItem(iicon, tint, () -> original.call(p_78439_0_, p_78439_1_, p_78439_2_, p_78439_3_, p_78439_4_, p_78439_5_, p_78439_6_, p_78439_7_));
    }

    @ModifyExpressionValue(method = "renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;ILnet/minecraftforge/client/IItemRenderer$ItemRenderType;)V", at = @At(value = "CONSTANT", args = "floatValue=0.125F"), remap = false)
    private float glintScale(float scale) {
        return scale * MekanismTweaks.glintVanillaItemScale;
    }

    @ModifyExpressionValue(method = "renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;ILnet/minecraftforge/client/IItemRenderer$ItemRenderType;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getSystemTime()J", remap = true), remap = false)
    private long glintSpeed(long original) {
        return (long) (original * (double) MekanismTweaks.glintVanillaItemSpeed * MekanismTweaks.glintVanillaItemScale); // As fast on the model at any scale.
    }

    @ModifyExpressionValue(method = "renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;ILnet/minecraftforge/client/IItemRenderer$ItemRenderType;)V", at = @At(value = "CONSTANT", args = "floatValue=8.0F"), remap = false)
    private float glintWrap(float texture) {
        return MekanismTweaks.glintVanillaItemScale > 0 ? texture / MekanismTweaks.glintVanillaItemScale : 0; // Still a whole texture when the flow wraps.
    }

}
