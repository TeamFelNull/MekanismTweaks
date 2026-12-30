package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.RequiresMod;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import shadows.ench.enchantments.EnchantmentNatureBless;
import shadows.ench.enchantments.EnchantmentTempting;

/** Apotheosis' enchantments of a hoe, for Meka-Tool, which tills as one. Atomic Disassembler does not here. */
@RequiresMod("apotheosis")
@Mixin(value = {EnchantmentTempting.class, EnchantmentNatureBless.class}, remap = false)
public class SupportHoeEnchantment {

    @ModifyReturnValue(method = "canApply", at = @At("RETURN"), remap = true)
    private boolean appliesToTillingTool(boolean original, ItemStack stack) {
        return original || nin$tills(stack);
    }

    @ModifyReturnValue(method = "canApplyAtEnchantingTable", at = @At("RETURN"))
    private boolean appliesToTillingToolAtTable(boolean original, ItemStack stack) {
        return original || nin$tills(stack);
    }

    @Unique
    private static boolean nin$tills(ItemStack stack) {
        return EnchantmentEffect.isModularGear(stack.getItem()) && EnchantmentEffect.takesDisassemblerEnchant(stack.getItem());
    }

}
