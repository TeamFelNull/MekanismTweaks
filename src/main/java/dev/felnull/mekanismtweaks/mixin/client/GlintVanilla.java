package dev.felnull.mekanismtweaks.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderItem;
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
        return (long) (original * (double) MekanismTweaks.glintVanillaSpeed * MekanismTweaks.glintVanillaItemScale); // As fast on the model at any scale.
    }

    @ModifyArg(method = "renderEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V"), index = 0)
    private float glintWrap(float x) {
        return MekanismTweaks.glintVanillaItemScale > 0 ? x / MekanismTweaks.glintVanillaItemScale : 0; // Still a whole texture when the flow wraps.
    }

}
