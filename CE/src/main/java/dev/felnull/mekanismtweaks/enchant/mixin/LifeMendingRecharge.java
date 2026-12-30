package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.RequiresMod;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import shadows.ApotheosisObjects;
import shadows.ench.EnchModule;

/** Apotheosis' Life Mending repairs what is damaged for health; Mekanism's equipment never is, so recharge it at half an XP for a durability, as vanilla Mending repairs 2 for an XP. */
@RequiresMod("apotheosis")
@Mixin(value = EnchModule.class, remap = false)
public class LifeMendingRecharge {

    @ModifyExpressionValue(method = "lifeMend", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;isItemDamaged()Z", remap = true))
    private boolean needsRecharge(boolean damaged, @Local ItemStack stack) {
        return damaged || nin$level(stack) > 0 && EnchantmentEffect.missingXp(stack) > 0;
    }

    @ModifyExpressionValue(method = "lifeMend", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;getItemDamage()I", remap = true))
    private int missingDurability(int damage, @Local ItemStack stack) {
        return stack.isItemDamaged() ? damage : (int) (2 * EnchantmentEffect.missingXp(stack)); // Rounded down as Mending, so a last partial durability is free.
    }

    /** Even a hit of 0 makes one flinch. */
    @WrapWithCondition(method = "lifeMend", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", remap = true))
    private boolean takesHealth(EntityLivingBase entity, DamageSource source, float amount) {
        return amount > 0;
    }

    @WrapOperation(method = "lifeMend", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;setItemDamage(I)V", remap = true))
    private void rechargeEquipment(ItemStack stack, int meta, Operation<Void> original) {
        if (stack.isItemDamaged()) original.call(stack, meta);
        else EnchantmentEffect.recharge(stack, nin$level(stack) / 2D);
    }

    @Unique
    private static int nin$level(ItemStack stack) {
        return EnchantmentHelper.getEnchantmentLevel(ApotheosisObjects.LIFE_MENDING, stack);
    }

}
