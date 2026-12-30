package dev.felnull.mekanismtweaks.enchant.mixin.cofh;

import cofh.core.enchantment.EnchantmentHolding;
import cofh.core.enchantment.EnchantmentMultishot;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {EnchantmentHolding.class, EnchantmentMultishot.class}, remap = false)
public class SupportCoFHEnchant {

    /** CoFH Core's Holding and Multishot override canApply to take only its own items (an inventory item, its bow), without calling super, which SupportEnchantment adds to. */
    @ModifyReturnValue(method = "canApply", at = @At("RETURN"), remap = true)
    private boolean canApplyToEquipment(boolean original, ItemStack stack) {
        Enchantment enchantment = (Enchantment) (Object) this;
        if (enchantment instanceof EnchantmentMultishot && !MekanismTweaks.enableMultishot) return original;
        return EnchantmentEffect.canApply(original, stack, enchantment);
    }

}
