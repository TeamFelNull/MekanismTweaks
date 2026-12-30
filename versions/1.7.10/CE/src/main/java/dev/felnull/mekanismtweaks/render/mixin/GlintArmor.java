package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(RendererLivingEntity.class)
public class GlintArmor {

    @ModifyArg(method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glTranslatef(FFF)V", ordinal = 1, remap = false), index = 1) // The glint's; the first places the model.
    private float glintSpeed(float y) {
        return y * MekanismTweaks.glintVanillaArmorSpeed * MekanismTweaks.glintVanillaArmorScale; // As fast on the model at any scale.
    }

    @WrapOperation(method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ModelBase;render(Lnet/minecraft/entity/Entity;FFFFFF)V", ordinal = 2)) // The glint's, after the armor and its overlay.
    private void renderArmorGlint(ModelBase instance, Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale, Operation<Void> original, @Local(ordinal = 2) int k) {
        GlintEffect.renderArmor(instance, k, () -> original.call(instance, entityIn, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale));
    }

}
