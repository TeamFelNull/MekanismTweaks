package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect.BaitedHook;
import mekanism.common.item.ItemMekaFishingRod;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Lure and Luck of the Sea, which Mekanism's own cast leaves out, on top of the modules. */
@Mixin(ItemMekaFishingRod.class)
public class MekaFishingRod {

    @Unique private static final double nin$maxSyncSpeed = 3.9; // Spawn and velocity packets clamp each axis at this speed.

    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "NEW", target = "net/minecraft/entity/projectile/EntityFishHook"))
    private EntityFishHook castEnchanted(EntityFishHook hook, @Local ItemStack stack) {
        hook.setLureSpeed(EnchantmentEffect.hookLure(stack));
        hook.setLuck(EnchantmentEffect.hookLuck(stack));
        return hook;
    }

    @ModifyArg(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/projectile/EntityFishHook;setLureSpeed(I)V"))
    private int leaveBaitToHook(int modules, @Local ItemStack stack, @Local EntityFishHook entityfishhook) {
        ((BaitedHook) entityfishhook).nin$bait(modules);
        return EnchantmentEffect.hookLure(stack);
    }

    @ModifyArg(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/projectile/EntityFishHook;setLuck(I)V"))
    private int addLuckOfTheSea(int modules, @Local ItemStack stack) {
        return modules + EnchantmentEffect.hookLuck(stack);
    }

    @Inject(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z"))
    private void castFaster(World world, EntityPlayer player, EnumHand hand, CallbackInfoReturnable<ActionResult<ItemStack>> cir, @Local EntityFishHook entityfishhook) {
        double speed = EnchantmentEffect.castSpeed(((BaitedHook) entityfishhook).nin$lure());
        double magnitude = Math.sqrt(entityfishhook.motionX * entityfishhook.motionX + entityfishhook.motionY * entityfishhook.motionY + entityfishhook.motionZ * entityfishhook.motionZ);
        if (magnitude > 0) speed = Math.min(speed, nin$maxSyncSpeed / magnitude);
        entityfishhook.motionX *= speed;
        entityfishhook.motionY *= speed;
        entityfishhook.motionZ *= speed;
    }

}
