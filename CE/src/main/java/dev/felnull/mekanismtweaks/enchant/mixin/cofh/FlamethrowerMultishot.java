package dev.felnull.mekanismtweaks.enchant.mixin.cofh;

import cofh.core.init.CoreEnchantments;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.Pos3D;
import mekanism.common.CommonPlayerTickHandler;
import mekanism.common.entity.EntityFlame;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CommonPlayerTickHandler.class, remap = false)
public class FlamethrowerMultishot {

    /** Extra flames spread like CoFH Core's extra arrows, without using more hydrogen. */
    @WrapOperation(method = "tickEnd", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z", remap = true))
    private boolean spawnExtraFlames(World instance, Entity entityIn, Operation<Boolean> original, EntityPlayer player) {
        int multishot = MekanismTweaks.enableMultishot ? EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.multishot, player.inventory.getCurrentItem()) : 0;
        long volley = EnchantmentEffect.newVolley(instance, player);
        if (multishot > 0) EnchantmentEffect.setVolley(entityIn, volley);
        boolean spawned = original.call(instance, entityIn);
        for (int shot = 1; shot <= multishot; shot++) {
            EntityFlame flame = new EntityFlame(player);
            flame.setPosition(entityIn.posX, entityIn.posY, entityIn.posZ);
            double speed = Math.sqrt(flame.motionX * flame.motionX + flame.motionY * flame.motionY + flame.motionZ * flame.motionZ);
            double inaccuracy = 0.0075D * 2 * shot;
            flame.motionX += instance.rand.nextGaussian() * inaccuracy * speed;
            flame.motionY += instance.rand.nextGaussian() * inaccuracy * speed;
            flame.motionZ += instance.rand.nextGaussian() * inaccuracy * speed;
            flame.setHeading(new Pos3D(flame.motionX, flame.motionY, flame.motionZ));
            EnchantmentEffect.setVolley(flame, volley);
            original.call(instance, flame);
        }
        return spawned;
    }

}
