package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import mekanism.common.item.ItemElectricBow;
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
public class ElectricBowAmmo {

    /** Mekanism checks whether the bow, not the ammo, is an arrow, so neither creative mode nor Infinity keeps arrows. */
    @ModifyExpressionValue(method = "onPlayerStoppedUsing", at = @At(value = "CONSTANT", args = "classValue=net/minecraft/item/ItemArrow", ordinal = 0), remap = true)
    private boolean keepArrows(boolean original, @Local(argsOnly = true) ItemStack itemstack, @Local EntityPlayer player, @Local(ordinal = 1) ItemStack ammo) {
        return player.capabilities.isCreativeMode || ammo.getItem() instanceof ItemArrow && ((ItemArrow) ammo.getItem()).isInfinite(ammo, itemstack, player);
    }

    /** Mekanism passes the bow instead of the ammo, which loses tipped arrow effects. */
    @ModifyArg(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemArrow;createArrow(Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;)Lnet/minecraft/entity/projectile/EntityArrow;"), index = 1, remap = true)
    private ItemStack createArrowFromAmmo(ItemStack stack, @Local(ordinal = 1) ItemStack ammo) {
        return ammo;
    }

    /** Spectral and tipped arrows shot in creative mode are not picked up, as from the vanilla bow. */
    @ModifyArg(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z"), remap = true)
    private Entity keepCreativeArrows(Entity entityIn, @Local EntityPlayer player, @Local(ordinal = 1) ItemStack ammo) {
        if (player.capabilities.isCreativeMode && (ammo.getItem() == Items.SPECTRAL_ARROW || ammo.getItem() == Items.TIPPED_ARROW))
            ((EntityArrow) entityIn).pickupStatus = EntityArrow.PickupStatus.CREATIVE_ONLY;
        return entityIn;
    }

}
