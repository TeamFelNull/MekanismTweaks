package dev.felnull.mekanismtweaks.module;

import mekanism.api.energy.IEnergizedItem;
import mekanism.mekasuit.api.gear.ModuleData;
import mekanism.mekasuit.api.gear.ModuleTarget;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitModules;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** The units that work as enchantments, and their energy from the gear. */
public final class EnchantingUnits {

    /** Uses the energy. False without as much, for the enchantment not to work this time. */
    public static boolean useEnergy(EntityLivingBase user, ItemStack stack, double cost) {
        if (cost == 0 || user instanceof EntityPlayer && ((EntityPlayer) user).capabilities.isCreativeMode) return true;
        IEnergizedItem item = (IEnergizedItem) stack.getItem();
        double stored = item.getEnergy(stack);
        if (stored < cost) return false;
        item.setEnergy(stack, stored - cost);
        return true;
    }

    /** The Fortune a block drops with, less the units' levels without their energy. */
    public static int payForFortune(EntityPlayer harvester, ItemStack tool, Enchantment enchantment, int fortune) {
        int level = tool != null && tool.getItem() instanceof ItemMekaTool ? Math.min(fortune, MekaToolModuleHelper.getFortuneLevel(tool)) : 0;
        return level == 0 || useEnergy(harvester, tool, ModuleEffect.enchantingEnergy(enchantment, level)) ? fortune : fortune - level;
    }

    /** The level Frost Walker Units give the boots, 0 without any on. */
    public static int frostWalker(ItemStack boots) {
        if (boots == null || !(boots.getItem() instanceof IModularGear)) return 0;
        ModuleData units = MekaSuitMobilityHelper.getEnabled(boots, ModuleTarget.BOOTS, MekaSuitModules.FROST_WALKER_UNIT);
        return units == null ? 0 : units.getInstalledCount();
    }

}
