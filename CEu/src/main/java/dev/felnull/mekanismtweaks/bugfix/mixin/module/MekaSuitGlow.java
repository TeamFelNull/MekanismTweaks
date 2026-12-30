package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import mekanism.client.model.mekasuitarmour.ModelMekAsuitBody;
import mekanism.client.model.mekasuitarmour.ModelMekAsuitBodyArm;
import mekanism.client.model.mekasuitarmour.ModelMekAsuitBoot;
import mekanism.client.model.mekasuitarmour.ModelMekAsuitHead;
import mekanism.client.model.mekasuitarmour.ModelMekAsuitLeg;
import mekanism.client.model.mekasuitarmour.ModuleElytraWing;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Draws the glow where the armor is, as enlarging it from the model's origin moves it away the farther a part is, off its place or into the armor. */
@Mixin(value = {ModelMekAsuitBody.class, ModelMekAsuitBodyArm.class, ModelMekAsuitBoot.class, ModelMekAsuitHead.class, ModelMekAsuitLeg.class, ModuleElytraWing.class}, remap = false)
class MekaSuitGlow {

    @WrapWithCondition(method = {"renderBloom", "renderGlow"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;scale(FFF)V", remap = true))
    private boolean keepPlace(float x, float y, float z) {
        return false;
    }

}
