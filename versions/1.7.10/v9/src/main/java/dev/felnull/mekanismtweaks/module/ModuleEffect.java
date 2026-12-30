package dev.felnull.mekanismtweaks.module;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Map;

public class ModuleEffect {

    /**
     * Enchanting emulation
     */
    // The levels the modules give, by enchantment ID. They add to the gear's own as a level is read, so that the enchantments on it are only what was put on it, for whatever takes them off.
    private static final String MODULE_LEVELS = "MekanismTweaksModuleEnchantments";

    private static NBTTagCompound moduleLevels(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().hasKey(MODULE_LEVELS) ? stack.getTagCompound().getCompoundTag(MODULE_LEVELS) : null;
    }

    public static int moduleLevel(ItemStack stack, int enchantment) {
        NBTTagCompound levels = stack == null ? null : moduleLevels(stack);
        return levels == null ? 0 : levels.getInteger(String.valueOf(enchantment));
    }

    /** From the first enchantment on modular gear, the modules' levels are apart from its own. */
    public static void keepModuleLevels(ItemStack stack) {
        if (stack.getItem() instanceof IModularGear && moduleLevels(stack) == null) stack.setTagInfo(MODULE_LEVELS, new NBTTagCompound());
    }

    public static void setModuleLevel(ItemStack stack, Enchantment enchantment, int level) {
        if (moduleLevels(stack) == null) stack.setTagInfo(MODULE_LEVELS, new NBTTagCompound());
        if (level > 0) moduleLevels(stack).setInteger(String.valueOf(enchantment.effectId), level);
        else moduleLevels(stack).removeTag(String.valueOf(enchantment.effectId));
    }

    /** Mekanism writes the levels of the modules at work on the gear itself, and so has the gear from without MekanismTweaks. Whatever a module that is off would give is the gear's own. */
    public static void splitModuleLevels(ItemStack stack) {
        if (stack.getItem() instanceof IModularGear && stack.isItemEnchanted() && moduleLevels(stack) == null) {
            keepModuleLevels(stack);
            ((IModularGear) stack.getItem()).nin$splitModuleLevels(stack);
        }
    }

    /** Takes as many levels off the gear's own. */
    @SuppressWarnings("unchecked")
    public static void takeLevels(ItemStack stack, Enchantment enchantment, int levels) {
        Map<Integer, Integer> enchantments = EnchantmentHelper.getEnchantments(stack);
        if (levels <= 0 || !enchantments.containsKey(enchantment.effectId)) return;
        enchantments.computeIfPresent(enchantment.effectId, (id, own) -> own > levels ? own - levels : null);
        EnchantmentHelper.setEnchantments(enchantments, stack);
    }

    /**
     * What the units add up to
     */
    /** The distance an effect looks for entities or blocks within, no farther than chunks load around a player. */
    public static double reach(double distance) {
        return Math.min(distance, 1024);
    }

    /** 2, 4, 8, 16, 24, 32, 48, 64 blocks and on, by the square in steps of 8 from the 3rd unit. */
    public static float entityRange(int units) {
        return (float) reach(units < 3 ? 2 * units : (long) units * units / 8 * 8);
    }

    public static int attackDamage(int units) {
        return 8 * units;
    }

    public static int farmingDiameter(int units) {
        return 2 * units - 1;
    }

    /** The gas a tick, twice which is within int. */
    public static int breathing(int units) {
        return 1 << Math.min(29, units);
    }

    public static float sprintBoost(int units) {
        return 0.25F * units - 0.5F;
    }

    /** How much faster what the keys ask for beyond 1 goes, which vanilla takes as 1. */
    public static float stride(float strafe, float forward) {
        return Math.max(1, Math.max(Math.abs(strafe), Math.abs(forward)));
    }

    public static float jumpBoost(int units) {
        return 2F * units - 3;
    }

    public static float stepHeight(int units) {
        return 0.5F * units;
    }

    /**
     * Hydrostatic Repulsor
     */
    /** Adds the boost to the player's strokes in water each tick, as Forge's swim speed does on 1.12.2. */
    public static void boostSwimming(EntityPlayer player, int boost) {
        if (boost > 0 && player.isInWater()) player.moveFlying(player.moveStrafing, player.moveForward, 0.02F * boost);
    }

    /**
     * Vision Enhancement
     */
    /** The multiplier of the fog's distance, as Mekanism 10's up to its 4 units. */
    public static float fogDistanceScale(int units) {
        return (float) Math.pow(units, 1.25) / 4;
    }

    /**
     * Bait
     */
    public static double castSpeed(int lure) {
        return 1 + 0.5 * lure;
    }

    public static long fishingWait(int rolledWait, int lure) {
        return rolledWait - 100L * lure;
    }

    /** Catches in one tick from a nonpositive wait, as many casts as reach the hook within it. */
    public static int catches(long wait, double speed, double distance) {
        return (int) Math.max(1, Math.min(-(double) wait, speed / distance));
    }

}
