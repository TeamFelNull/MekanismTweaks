package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.ItemElectricBow;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemElectricBow.class, remap = false)
public abstract class ElectricBow {

    @Shadow public abstract boolean getFireState(ItemStack itemstack);

    /** Infinity draws the bow without arrows, as the vanilla bow does; Mekanism asks for an arrow only here, and not for Infinity until the bow is released. */
    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/InventoryPlayer;hasItem(Lnet/minecraft/item/Item;)Z"), remap = true)
    private boolean drawWithInfinity(boolean original, @Local(argsOnly = true) ItemStack itemstack) {
        return original || EnchantmentEffect.hasInfinity(itemstack);
    }

    /** Power, Punch and Flame on the arrow, which Mekanism's bow does not give it, and Multishot's extra arrows (Mekanism's bow is not a CoFH Core bow, which makes them for its own). */
    @WrapOperation(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntityInWorld(Lnet/minecraft/entity/Entity;)Z"), remap = true)
    private boolean enchantArrows(World instance, Entity entityIn, Operation<Boolean> original, @Local(argsOnly = true) ItemStack itemstack, @Local(argsOnly = true) EntityPlayer player, @Local float f) {
        EntityArrow arrow = (EntityArrow) entityIn;
        int fire = getFireState(itemstack) ? 1 : 0;
        EnchantmentEffect.enchantArrow(arrow, itemstack, fire);
        boolean spawned = original.call(instance, arrow);
        EnchantmentEffect.multishotArrows(instance, player, itemstack, arrow, f, fire, extra -> original.call(instance, extra));
        return spawned;
    }

}
