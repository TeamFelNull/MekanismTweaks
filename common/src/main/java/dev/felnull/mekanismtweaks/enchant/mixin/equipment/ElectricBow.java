package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.ItemElectricBow;
import mekanism.common.util.ItemDataUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemElectricBow.class, remap = false)
public class ElectricBow {

    @ModifyArg(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z"), remap = true)
    private Entity enchantArrow(Entity entityIn, @Local(argsOnly = true) ItemStack itemstack) {
        EntityArrow arrow = (EntityArrow) entityIn;
        EnchantmentEffect.enchantArrow(arrow, itemstack, ItemDataUtils.getBoolean(itemstack, "fireState") ? 1 : 0);
        return arrow;
    }

    /** Infinity fires without arrows, as CoFH Core makes bows do. */
    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;isEmpty()Z"), remap = true)
    private boolean infinityWithoutAmmo(boolean original, @Local ItemStack itemStackIn) {
        return original && !EnchantmentEffect.hasInfinity(itemStackIn);
    }

}
