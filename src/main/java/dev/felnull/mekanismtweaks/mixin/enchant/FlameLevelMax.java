package dev.felnull.mekanismtweaks.mixin.enchant;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import net.minecraft.enchantment.EnchantmentArrowFire;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantmentArrowFire.class)
public class FlameLevelMax {

    /**
     * Flame II exists while each level adds burn duration.
     */
    @ModifyReturnValue(method = "getMaxLevel", at = @At("RETURN"))
    private int flameLevelMax(int original) {
        return MekanismTweaks.enableFlameLevels ? 2 : original;
    }

    @ModifyReturnValue(method = "getMinEnchantability", at = @At("RETURN"))
    private int minEnchantability(int original, int enchantmentLevel) {
        return MekanismTweaks.enableFlameLevels ? original + (enchantmentLevel - 1) * 15 : original; // Vanilla's same range for every level would always give Flame II; 15 per level, between Punch II and Power V.
    }

    @ModifyReturnValue(method = "getMaxEnchantability", at = @At("RETURN"))
    private int maxEnchantability(int original, int enchantmentLevel) {
        return MekanismTweaks.enableFlameLevels ? original + (enchantmentLevel - 1) * 15 : original;
    }

}
