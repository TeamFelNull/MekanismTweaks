package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.api.gear.IModule;
import mekanism.client.ClientTickHandler;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.ModuleHelper;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientTickHandler.class, remap = false)
class Vision {

    @Inject(method = "onFog", at = @At("HEAD"), cancellable = true)
    private void useDistanceFog(EntityViewRenderEvent.RenderFogEvent event, CallbackInfo ci) {
        ci.cancel();
    }

}

@Mixin(EntityRenderer.class)
class VisionDistance {

    @Shadow @Final private Minecraft mc;
    @Shadow private float farPlaneDistance;
    @Shadow private boolean cloudFog;

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void extendVision(int startCoords, float partialTicks, CallbackInfo ci, @Local IBlockState iblockstate) {
        Entity camera = mc.getRenderViewEntity();
        if (!(camera instanceof EntityPlayer) || !ClientTickHandler.visionEnhancement) return;
        EntityPlayer player = (EntityPlayer) camera;
        if (player.isPotionActive(MobEffects.BLINDNESS)) return;
        IModule<?> module = ModuleHelper.get().load(player.getItemStackFromSlot(EntityEquipmentSlot.HEAD), MekanismModules.VISION_ENHANCEMENT_UNIT);
        if (module == null) return;
        Material material = iblockstate.getMaterial();
        float distance = farPlaneDistance;
        if (material == Material.LAVA) distance = player.isPotionActive(MobEffects.FIRE_RESISTANCE) ? 3 : 1;
        else if (material == Material.WATER) {
            float density = player.isPotionActive(MobEffects.WATER_BREATHING) ? 0.01F : 0.1F - 0.03F * EnchantmentHelper.getRespirationModifier(player);
            distance = 1 / Math.max(density, 0.01F);
        } else if (cloudFog) distance = 10;
        else if (mc.world.provider.doesXZShowFog((int) player.posX, (int) player.posZ) || mc.ingameGUI.getBossOverlay().shouldCreateFog())
            distance = Math.min(farPlaneDistance, 192) * 0.5F;

        if (distance < 20) distance = material == Material.LAVA ? 24 * distance : (float) (5 + 2.5 * Math.exp(0.16 * distance));
        GlStateManager.setFog(GlStateManager.FogMode.LINEAR);
        GlStateManager.setFogStart(-8);
        GlStateManager.setFogEnd(Math.min(distance, farPlaneDistance) * ModuleEffect.fogDistanceScale(module.getInstalledCount()));
    }

}
