package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderItem.class)
public class GlintVanilla {

    @WrapOperation(method = "renderDroppedItem(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/util/IIcon;IFFFFI)V", at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemIn2D(Lnet/minecraft/client/renderer/Tessellator;FFFFIIF)V", ordinal = 1, remap = true), @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemIn2D(Lnet/minecraft/client/renderer/Tessellator;FFFFIIF)V", ordinal = 2, remap = true)}, remap = false) // The glint's passes; the first draws the item.
    private void renderOwnGlint(Tessellator p_78439_0_, float p_78439_1_, float p_78439_2_, float p_78439_3_, float p_78439_4_, int p_78439_5_, int p_78439_6_, float p_78439_7_, Operation<Void> original, @Local(argsOnly = true) IIcon p_77020_2_, @Local(argsOnly = true, ordinal = 1) float p_77020_5_, @Local(argsOnly = true, ordinal = 2) float p_77020_6_, @Local(argsOnly = true, ordinal = 3) float p_77020_7_) {
        original.call(p_78439_0_, p_78439_1_, p_78439_2_, p_78439_3_, p_78439_4_, p_78439_5_, p_78439_6_, p_78439_7_);
        int tint = (int) (p_77020_5_ * 255) << 16 | (int) (p_77020_6_ * 255) << 8 | (int) (p_77020_7_ * 255); // The color the item is drawn in.
        GlintEffect.renderVanillaItem(p_77020_2_, tint, () -> original.call(p_78439_0_, p_78439_1_, p_78439_2_, p_78439_3_, p_78439_4_, p_78439_5_, p_78439_6_, p_78439_7_));
    }

    @WrapOperation(method = "renderItemIntoGUI(Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/client/renderer/texture/TextureManager;Lnet/minecraft/item/ItemStack;IIZ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/RenderItem;renderEffect(Lnet/minecraft/client/renderer/texture/TextureManager;II)V", ordinal = 0), remap = false) // Items drawn in passes.
    private void renderOwnGlintInGui(RenderItem instance, TextureManager manager, int x, int y, Operation<Void> original, @Local IIcon iicon) {
        GlintEffect.renderVanillaGuiIcon(iicon, x, y, instance.zLevel);
        original.call(instance, manager, x, y);
    }

    @WrapOperation(method = "renderItemIntoGUI(Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/client/renderer/texture/TextureManager;Lnet/minecraft/item/ItemStack;IIZ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/RenderItem;renderEffect(Lnet/minecraft/client/renderer/texture/TextureManager;II)V", ordinal = 1), remap = false) // Items drawn at once, whose icon is kept as an Object.
    private void renderOwnGlintInGuiAtOnce(RenderItem instance, TextureManager manager, int x, int y, Operation<Void> original, @Local(argsOnly = true) ItemStack p_77015_3_) {
        GlintEffect.renderVanillaGuiIcon(p_77015_3_.getIconIndex(), x, y, instance.zLevel);
        original.call(instance, manager, x, y);
    }

    @ModifyExpressionValue(method = "renderDroppedItem(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/util/IIcon;IFFFFI)V", at = @At(value = "CONSTANT", args = "floatValue=0.125F"), remap = false) // Forge's, with the pass.
    private float glintScale(float scale) {
        return scale * MekanismTweaks.glintVanillaItemScale;
    }

    @ModifyExpressionValue(method = "renderGlint", at = @At(value = "CONSTANT", args = "floatValue=0.00390625F"))
    private float glintScaleInGui(float scale) {
        return scale * MekanismTweaks.glintVanillaItemScale;
    }

    @ModifyExpressionValue(method = "renderDroppedItem(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/util/IIcon;IFFFFI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getSystemTime()J", remap = true), remap = false)
    private long glintSpeed(long original) {
        return (long) (original * (double) MekanismTweaks.glintVanillaItemSpeed * MekanismTweaks.glintVanillaItemScale); // As fast on the model at any scale.
    }

    @ModifyExpressionValue(method = "renderGlint", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getSystemTime()J"))
    private long glintSpeedInGui(long original) {
        return (long) (original * (double) MekanismTweaks.glintVanillaItemSpeed * MekanismTweaks.glintVanillaItemScale);
    }

    @ModifyExpressionValue(method = "renderDroppedItem(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/util/IIcon;IFFFFI)V", at = @At(value = "CONSTANT", args = "floatValue=8.0F"), remap = false)
    private float glintWrap(float texture) {
        return MekanismTweaks.glintVanillaItemScale > 0 ? texture / MekanismTweaks.glintVanillaItemScale : 0; // Still a whole texture when the flow wraps.
    }

    @ModifyExpressionValue(method = "renderGlint", at = @At(value = "CONSTANT", args = "floatValue=256.0F"))
    private float glintWrapInGui(float texture) {
        return MekanismTweaks.glintVanillaItemScale > 0 ? texture / MekanismTweaks.glintVanillaItemScale : 0;
    }

}
