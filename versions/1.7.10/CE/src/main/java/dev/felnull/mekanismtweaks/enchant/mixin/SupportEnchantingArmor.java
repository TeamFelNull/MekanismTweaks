package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemArmor.class)
public class SupportEnchantingArmor {

    /** Vanilla's own enchantability without the stack, which armor overrides with its material's, 0 for Mekanism's equipment (SupportEnchanting). */
    @ModifyReturnValue(method = "getItemEnchantability()I", at = @At("RETURN"))
    private int enchantabilityOfItem(int original) {
        return EnchantmentEffect.supportsEnchanting((Item) (Object) this) ? MekanismTweaks.enchantability : original;
    }

}
