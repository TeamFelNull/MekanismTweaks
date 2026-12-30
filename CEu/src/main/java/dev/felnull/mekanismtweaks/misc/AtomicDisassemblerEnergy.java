package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.config.MekanismConfig;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Energy curves and Adaptive corrections for the Atomic Disassembler. */
public class AtomicDisassemblerEnergy {

    public static final ThreadLocal<Float> healthDamage = new ThreadLocal<>(); // What its own hit takes off its target's health, recorded while Mekanism makes the hit; null outside it.
    public static final ThreadLocal<Float> neededHit = new ThreadLocal<>(); // The part of the tool's hit its target needed; null outside trackNeededHit or without Adaptive.

    /** Its own hit under its enchantments: Mekanism's, from the least damage unpowered to the most for the weapon energy. */
    public static EnchantmentEffect.Hit hit(ItemStack stack, EnumCreatureAttribute creature, double stored) {
        int unpowered = MekanismConfig.current().general.disassemblerDamageMin.val();
        return EnchantmentEffect.meleeHit(stack, creature, unpowered, MekanismConfig.current().general.disassemblerDamageMax.val() - unpowered,
                MekanismConfig.current().general.disassemblerEnergyUsageWeapon.val(), stored);
    }

    /** What its enchantments add to its hit past its attack damage, CEu's whole hit, for the stored energy. */
    public static double meleeBonus(ItemStack stack, EnumCreatureAttribute creature, double stored) {
        int unpowered = MekanismConfig.current().general.disassemblerDamageMin.val();
        return EnchantmentEffect.meleeBonus(stack, creature, unpowered, MekanismConfig.current().general.disassemblerDamageMax.val() - unpowered,
                MekanismConfig.current().general.disassemblerEnergyUsageWeapon.val(), stored);
    }

    /** Runs an attack, measuring the part of the tool's hit within it the target needs (measureNeededHit) when toolHit and Adaptive is on. */
    public static <T> T trackNeededHit(boolean toolHit, Supplier<T> attack) {
        Float previous = neededHit.get();
        if (toolHit && MekanismTweaks.atomicDisassemblerAdaptive) neededHit.set(1F);
        else if (previous != null) neededHit.remove();
        try {
            return attack.get();
        } finally {
            if (previous == null) neededHit.remove();
            else neededHit.set(previous);
        }
    }

    /** The tool's hit on the target, recording the part of it the target needed: all of it if it lives, the health it had of what the hit takes off if it dies, none if it takes nothing. */
    public static boolean measureNeededHit(Entity target, BooleanSupplier attack) {
        if (neededHit.get() == null || !(target instanceof EntityLivingBase)) return attack.getAsBoolean();
        EntityLivingBase living = (EntityLivingBase) target;
        float health = living.getHealth(), absorption = living.getAbsorptionAmount();
        Float previous = healthDamage.get();
        healthDamage.set(0F);
        try {
            boolean hit = attack.getAsBoolean();
            float damage = healthDamage.get() + absorption - living.getAbsorptionAmount();
            neededHit.set(damage > 0 ? Math.min(1, (health + absorption) / damage) : hit ? 1F : 0F); // All of one taken in another way, as by Target Dummy.
            return hit;
        } finally {
            if (previous == null) healthDamage.remove();
            else healthDamage.set(previous);
        }
    }

    /** The energy of a hit for the part of it the target needed, at least a fifth, as Mekanism's unpowered hit of 4 is to its full 20. */
    public static double neededHitEnergy(double energy) {
        Float needed = neededHit.get();
        return needed == null ? energy : energy * Math.max(needed, .2F);
    }

    /** The origin counts as the first block. A rejected candidate never increments the count. */
    public static double veinMultiplier(int minedCount) {
        return MiningPower.veinMultiplier(minedCount - 1);
    }

    /**
     * What a break uses of Mekanism's cost: the part of the tick it takes when it breaks within one, at least half, as Mekanism uses on a zero-hardness block, which
     * keeps its half.
     */
    public static double breakEnergy(double cost, IBlockState state, EntityPlayer player, World world, BlockPos pos) {
        ItemStack stack = player.getHeldItemMainhand();
        double stored = StorageUtils.getStoredEnergy(stack);
        double rate = MekanismConfig.current().general.disassemblerEnergyUsage.val();
        return breakEnergy(cost, rate, stored, state, player, world, pos, MekanismTweaks.atomicDisassemblerAdaptive)
                * GabaAna.Harvest.costMultiplier(player, pos.getX(), pos.getY(), pos.getZ());
    }

    public static double breakEnergy(double cost, double rate, double stored, IBlockState state, EntityPlayer player, World world, BlockPos pos, boolean adaptive) {
        boolean instant = state.getBlockHardness(world, pos) == 0;
        float strength = adaptive && !instant ? ForgeHooks.blockStrength(state, player, world, pos) : 1;
        return MiningPower.breakCost(cost, instant ? rate / 2 : rate, stored, strength);
    }

}
