package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.gear.IModule;
import mekanism.common.MekanismModules;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.gear.mekatool.ModuleAttackAmplificationUnit;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** The Meka-Tool's powered damage and Adaptive mining costs. */
public final class MekaToolEnergy {

    /** Its own hit under its enchantments: Attack Amplification's bonus on its base damage, for Mekanism's weapon energy per 4 of it. */
    public static EnchantmentEffect.Hit hit(ItemStack stack, EnumCreatureAttribute creature, double stored) {
        int bonus = amplification(stack);
        return EnchantmentEffect.meleeHit(stack, creature, MekanismConfig.current().meka.mekaToolBaseDamage.val(), bonus, weaponEnergy(stack), stored);
    }

    /** What its enchantments add to its hit past its attack damage, CEu's whole hit, for the stored energy. */
    public static double meleeBonus(ItemStack stack, EnumCreatureAttribute creature, double stored) {
        int bonus = amplification(stack);
        return EnchantmentEffect.meleeBonus(stack, creature, MekanismConfig.current().meka.mekaToolBaseDamage.val(), bonus, weaponEnergy(stack), stored);
    }

    /** The energy of its hit without what enchantments add. */
    private static double weaponEnergy(ItemStack stack) {
        return MekanismConfig.current().meka.mekaToolEnergyUsageWeapon.val() * amplification(stack) / 4;
    }

    private static int amplification(ItemStack stack) {
        IModule<ModuleAttackAmplificationUnit> module = ((ItemMekaTool) stack.getItem()).getModule(stack, MekanismModules.ATTACK_AMPLIFICATION_UNIT);
        return module != null && module.isEnabled() ? module.getCustomInstance().getDamage() : 0;
    }

    public static double breakEnergy(double cost, IBlockState state, EntityPlayer player, World world, BlockPos pos) {
        ItemStack stack = player.getHeldItemMainhand();
        if (!(stack.getItem() instanceof ItemMekaTool)) return cost;
        ItemMekaTool tool = (ItemMekaTool) stack.getItem();
        double rate = tool.getDestroyEnergy(tool.isModuleEnabled(stack, MekanismModules.SILK_TOUCH_UNIT));
        return AtomicDisassemblerEnergy.breakEnergy(cost, rate, StorageUtils.getStoredEnergy(stack), state, player, world, pos, MekanismTweaks.atomicDisassemblerAdaptive);
    }

    public static double veinEnergy(int limit, int additional, double jumpSquared) {
        return MiningPower.veinEnergy(MekanismConfig.current().meka.mekaToolEnergyUsage.val(), limit, additional, jumpSquared);
    }

}
