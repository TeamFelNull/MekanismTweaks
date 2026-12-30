package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.MekaToolEnergy;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Meka-Tool's enchantments multiply its powered damage in place of vanilla's addition to its attack damage. Attacks, tooltips and other mods all ask here for it. */
@RequiresMod("mekanismmekasuit")
@Mixin(EnchantmentHelper.class)
class ModularGearMelee {

    @ModifyReturnValue(method = "getModifierForCreature", at = @At("RETURN"))
    private static float enchantedDamage(float modifier, ItemStack stack, EnumCreatureAttribute creatureAttribute) {
        return stack != null && stack.getItem() instanceof ItemMekaTool && EnchantmentEffect.isModularGear(stack.getItem()) ? (float) MekaToolEnergy.meleeBonus(stack, creatureAttribute) : modifier;
    }

}
