package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.ISpecialArmor.ArmorProperties;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemStack.class)
public class DurabilityCost {

    @ModifyExpressionValue(method = {"attemptDamageItem", "damageItem"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;isItemStackDamageable()Z"))
    private boolean wears(boolean damageable) {
        return damageable || EnchantmentEffect.paysDurability((ItemStack) (Object) this);
    }

    @WrapOperation(method = "attemptDamageItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;setItemDamage(I)V"))
    private void payDurability(ItemStack instance, int meta, Operation<Void> original, @Local(argsOnly = true) int amount) {
        if (EnchantmentEffect.paysDurability(instance)) EnchantmentEffect.payDurability(instance, amount);
        else original.call(instance, meta);
    }

}

/** Damage is left to what Mekanism's armor itself pays to absorb it. */
@Mixin(ArmorProperties.class)
class DurabilityCostArmor {

    @WrapWithCondition(method = "ApplyArmor", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;damageItem(ILnet/minecraft/entity/EntityLivingBase;)V", remap = true), remap = false)
    private static boolean wearsByDamage(ItemStack instance, int amount, EntityLivingBase entityIn) {
        return !EnchantmentEffect.paysDurability(instance);
    }

}

@Mixin(InventoryPlayer.class)
class DurabilityCostPlayerArmor {

    @WrapWithCondition(method = "damageArmor", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;damageItem(ILnet/minecraft/entity/EntityLivingBase;)V"))
    private boolean wearsByDamage(ItemStack instance, int amount, EntityLivingBase entityIn) {
        return !EnchantmentEffect.paysDurability(instance);
    }

}

/** An anvil or another block fallen on the head. */
@Mixin(EntityLivingBase.class)
class DurabilityCostHelmet {

    @WrapWithCondition(method = "attackEntityFrom", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;damageItem(ILnet/minecraft/entity/EntityLivingBase;)V"))
    private boolean wearsByDamage(ItemStack instance, int amount, EntityLivingBase entityIn) {
        return !EnchantmentEffect.paysDurability(instance);
    }

}
