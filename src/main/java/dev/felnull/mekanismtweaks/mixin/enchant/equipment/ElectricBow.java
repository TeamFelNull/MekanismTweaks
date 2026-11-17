package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import mekanism.common.item.ItemElectricBow;
import mekanism.common.util.ItemDataUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Items;
import net.minecraft.item.ItemArrow;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemElectricBow.class, remap = false)
public class ElectricBow {

    /**
     * Mekanism checks whether the bow, not the ammo, is an arrow, so Infinity never keeps arrows.
     */
    @ModifyExpressionValue(method = "onPlayerStoppedUsing", at = @At(value = "CONSTANT", args = "classValue=net/minecraft/item/ItemArrow", ordinal = 0), remap = true)
    private boolean keepArrowsWithInfinity(boolean original, @Local(argsOnly = true) ItemStack itemstack, @Local EntityPlayer player, @Local(ordinal = 1) ItemStack ammo) {
        return player.capabilities.isCreativeMode || ammo.getItem() instanceof ItemArrow && ((ItemArrow) ammo.getItem()).isInfinite(ammo, itemstack, player);
    }

    /**
     * Mekanism passes the bow instead of the ammo, which loses tipped arrow effects.
     */
    @ModifyArg(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemArrow;createArrow(Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;)Lnet/minecraft/entity/projectile/EntityArrow;"), index = 1, remap = true)
    private ItemStack createArrowFromAmmo(ItemStack stack, @Local(ordinal = 1) ItemStack ammo) {
        return ammo;
    }

    @ModifyArg(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z"), remap = true)
    private Entity enchantArrow(Entity entityIn, @Local(argsOnly = true) ItemStack itemstack, @Local EntityPlayer player, @Local(ordinal = 1) ItemStack ammo) {
        EntityArrow arrow = (EntityArrow) entityIn;
        EnchantmentEffect.enchantArrow(arrow, itemstack, ItemDataUtils.getBoolean(itemstack, "fireState") ? 1 : 0);
        if (player.capabilities.isCreativeMode && (ammo.getItem() == Items.SPECTRAL_ARROW || ammo.getItem() == Items.TIPPED_ARROW))
            arrow.pickupStatus = EntityArrow.PickupStatus.CREATIVE_ONLY;
        return arrow;
    }

    @WrapWithCondition(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemElectricBow;setEnergy(Lnet/minecraft/item/ItemStack;D)V", remap = false), remap = true)
    private boolean saveEnergy(ItemElectricBow instance, ItemStack itemStack, double amount) {
        return !EnchantmentEffect.negateDamage(itemStack);
    }

    /**
     * Infinity fires without arrows, as CoFH Core makes bows do.
     */
    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;isEmpty()Z"), remap = true)
    private boolean infinityWithoutAmmo(boolean original, @Local ItemStack itemStackIn) {
        return original && !EnchantmentEffect.hasInfinity(itemStackIn);
    }

}
