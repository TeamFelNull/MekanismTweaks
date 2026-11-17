package dev.felnull.mekanismtweaks.mixin.enchant;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Item.class)
public class SupportEnchantingTable {

    @ModifyReturnValue(method = "isEnchantable", at = @At("RETURN"))
    private boolean enchantable(boolean original, ItemStack stack) {
        return original || EnchantmentEffect.supportsEnchanting(stack);
    }

    @ModifyReturnValue(method = "getItemEnchantability(Lnet/minecraft/item/ItemStack;)I", at = @At("RETURN"), remap = false)
    private int enchantability(int original, ItemStack stack) {
        return EnchantmentEffect.supportsEnchanting(stack) ? MekanismTweaks.enchantability : original;
    }

    @ModifyReturnValue(method = "canApplyAtEnchantingTable", at = @At("RETURN"), remap = false)
    private boolean compatibleEnchantments(boolean original, ItemStack stack, Enchantment enchantment) {
        return original || EnchantmentEffect.canApplyEquipmentEnchantment(stack, enchantment);
    }

}
