package dev.felnull.mekanismtweaks.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.GlintEffect;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.client.render.ModelCustomArmor;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.entity.Entity;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(LayerArmorBase.class)
public class GlintArmor {

    @ModifyArg(method = "renderEnchantedGlint", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V"), index = 1)
    private static float glintSpeed(float y) {
        return y * MekanismTweaks.glintVanillaSpeed;
    }

    @WrapOperation(method = "renderEnchantedGlint", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ModelBase;render(Lnet/minecraft/entity/Entity;FFFFFF)V"))
    private static void flagRenderingGlint(ModelBase instance, Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale, Operation<Void> original) {
        float extra = instance instanceof ModelCustomArmor ? MekanismTweaks.glintMekanismArmorScale : MekanismTweaks.glintVanillaArmorScale;
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlStateManager.pushMatrix();
        GlStateManager.scale(extra, extra, extra);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlintEffect.renderingGlint = true;
        original.call(instance, entityIn, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
        GlintEffect.renderingGlint = false;
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }

}
