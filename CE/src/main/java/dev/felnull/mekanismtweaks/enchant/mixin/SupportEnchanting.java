package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.mekasuit.common.item.ItemMekaSuitArmor;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Item.class)
public class SupportEnchanting {

    @ModifyReturnValue(method = "isEnchantable", at = @At("RETURN"))
    private boolean enchantable(boolean original, ItemStack stack) {
        return original || EnchantmentEffect.supportsEnchanting(stack);
    }

    /** The anvil asks this of an enchanted book only; other mods' ways ask canApply. */
    @ModifyReturnValue(method = "isBookEnchantable", at = @At("RETURN"), remap = false)
    private boolean bookEnchantable(boolean original, ItemStack stack, ItemStack book) {
        return original && (MekanismTweaks.bookEnchantable || !EnchantmentEffect.supportsEnchanting(stack));
    }

    @ModifyReturnValue(method = "getItemEnchantability(Lnet/minecraft/item/ItemStack;)I", at = @At("RETURN"), remap = false)
    private int enchantability(int original, ItemStack stack) {
        return EnchantmentEffect.supportsEnchanting(stack) ? MekanismTweaks.enchantability : original;
    }

    /** Vanilla's own, without the stack, which Forge's above calls and some mods ask, as Thaumic Tinkerer's Osmotic Enchanter; armor's is SupportEnchantingArmor. */
    @ModifyReturnValue(method = "getItemEnchantability()I", at = @At("RETURN"))
    private int enchantabilityOfItem(int original) {
        return EnchantmentEffect.supportsEnchanting((Item) (Object) this) ? MekanismTweaks.enchantability : original;
    }

    @ModifyReturnValue(method = "canApplyAtEnchantingTable", at = @At("RETURN"), remap = false)
    private boolean compatibleEnchantments(boolean original, ItemStack stack, Enchantment enchantment) {
        return EnchantmentEffect.canApplyPrimaryOrTreasure(original, stack, enchantment);
    }

}

/** Mekanism CE's modular gear refuses enchanting itself. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = {ItemMekaTool.class, ItemMekaSuitArmor.class})
class SupportEnchantingOverriddenEnchantable {

    @ModifyReturnValue(method = "isEnchantable", at = @At("RETURN"))
    private boolean enchantable(boolean original, ItemStack stack) {
        return original || EnchantmentEffect.supportsEnchanting(stack);
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
class SupportEnchantingOverriddenBook {

    @ModifyReturnValue(method = "isBookEnchantable", at = @At("RETURN"))
    private boolean bookEnchantable(boolean original, ItemStack stack, ItemStack book) {
        return EnchantmentEffect.supportsEnchanting(stack) ? MekanismTweaks.bookEnchantable : original;
    }

}
