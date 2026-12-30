package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.energy.IEnergizedItem;
import mekanism.mekasuit.common.config.MekaSuitConfig;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.item.ItemStack;

/** The Meka-Tool's own hit: Attack Amplification's bonus on its base damage, for Mekanism's weapon energy per 4 of it. */
public final class MekaToolEnergy {

    public static EnchantmentEffect.Hit hit(ItemStack stack, EnumCreatureAttribute creature) {
        int bonus = MekaToolModuleHelper.getAttackDamage(stack);
        return EnchantmentEffect.meleeHit(stack, creature, MekaSuitConfig.toolBaseDamage, bonus, MekaSuitConfig.toolWeaponUsage * bonus / 4D, stored(stack));
    }

    /** What its enchantments add to its hit past its attack damage for the stored energy. */
    public static double meleeBonus(ItemStack stack, EnumCreatureAttribute creature) {
        int bonus = MekaToolModuleHelper.getAttackDamage(stack);
        return EnchantmentEffect.meleeBonus(stack, creature, MekaSuitConfig.toolBaseDamage, bonus, MekaSuitConfig.toolWeaponUsage * bonus / 4D, stored(stack));
    }

    private static double stored(ItemStack stack) {
        return ((IEnergizedItem) stack.getItem()).getEnergy(stack);
    }

}
