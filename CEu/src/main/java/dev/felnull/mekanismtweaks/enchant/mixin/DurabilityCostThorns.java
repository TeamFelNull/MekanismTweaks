package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.enchantment.EnchantmentThorns;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.ISpecialArmor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Forge leaves Thorns' durability to the armor's own damageArmor, which does nothing on Jetpack and the like. */
@Mixin(EnchantmentThorns.class)
public class DurabilityCostThorns {

    @Definition(id = "ISpecialArmor", type = ISpecialArmor.class)
    @Expression("? instanceof ISpecialArmor")
    @ModifyExpressionValue(method = "damageArmor", at = @At("MIXINEXTRAS:EXPRESSION"), remap = false)
    private static boolean leavesDurability(boolean special, @Local(argsOnly = true) ItemStack stack) {
        return special && !EnchantmentEffect.paysDurability(stack);
    }

}
