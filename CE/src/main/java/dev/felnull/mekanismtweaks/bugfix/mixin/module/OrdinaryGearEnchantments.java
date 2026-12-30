package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.item.ItemMekaSuitArmor;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Worn with a MekaSuit piece, ordinary leggings and boots counted as having no units and lost their Depth Strider and Frost Walker. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHelper.class, remap = false)
class OrdinaryGearEnchantments {

    @WrapWithCondition(method = "synchronizeMovementEnchantments", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaSuitMobilityHelper;synchronizeEnchantment(Lnet/minecraft/item/ItemStack;Lnet/minecraft/enchantment/Enchantment;I)V"))
    private static boolean onlyMekaSuit(ItemStack stack, Enchantment enchantment, int level) {
        return stack.getItem() instanceof ItemMekaSuitArmor;
    }

}
