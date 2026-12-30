package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(RenderItem.class)
public class GlintVanilla {

    @WrapOperation(method = "renderEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;scale(FFF)V"))
    private void glintScale(float x, float y, float z, Operation<Void> original) {
        float multiplier = MekanismTweaks.glintVanillaItemScale;
        original.call(x * multiplier, y * multiplier, z * multiplier);
    }

    @ModifyExpressionValue(method = "renderEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getSystemTime()J"))
    private long glintSpeed(long original) {
        return (long) (original * (double) MekanismTweaks.glintVanillaItemSpeed * MekanismTweaks.glintVanillaItemScale); // As fast on the model at any scale.
    }

    @ModifyArg(method = "renderEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V"), index = 0)
    private float glintWrap(float x) {
        return MekanismTweaks.glintVanillaItemScale > 0 ? x / MekanismTweaks.glintVanillaItemScale : 0; // Still a whole texture when the flow wraps.
    }

    @WrapOperation(method = "renderEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderItem;renderModel(Lnet/minecraft/client/renderer/block/model/IBakedModel;I)V"))
    private void renderOwnGlint(RenderItem instance, IBakedModel model, int color, Operation<Void> original) {
        if (GlintEffect.mekanismItem != null) { // A Mekanism 3D item (Glint), whose built-in model has no faces.
            GlintEffect.renderMekanismItemPass(color);
            return;
        }
        original.call(instance, model, color);
        GlintEffect.renderVanillaItem(model);
    }

    @WrapOperation(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderItem;renderEffect(Lnet/minecraft/client/renderer/block/model/IBakedModel;)V"))
    private void keepGlintItem(RenderItem instance, IBakedModel model, Operation<Void> original, @Local(argsOnly = true) ItemStack stack) {
        GlintEffect.vanillaItem = stack;
        original.call(instance, model);
        GlintEffect.vanillaItem = null;
    }

}
