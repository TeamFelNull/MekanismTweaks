package dev.felnull.mekanismtweaks.module;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Map;
import java.util.UUID;

public class ModuleEffect {

    /**
     * Enchanting emulation
     */
    // The levels the modules give, by enchantment name. They add to the gear's own as a level is read, so that the enchantments on it are only what was put on it, for whatever takes them off.
    private static final String MODULE_LEVELS = "MekanismTweaksModuleEnchantments";

    private static String key(Enchantment enchantment) {
        return String.valueOf(Enchantment.REGISTRY.getNameForObject(enchantment));
    }

    public static int moduleLevel(ItemStack stack, Enchantment enchantment) {
        NBTTagCompound levels = stack.getSubCompound(MODULE_LEVELS);
        return levels == null ? 0 : levels.getInteger(key(enchantment));
    }

    /** From the first enchantment on modular gear, the modules' levels are apart from its own. */
    public static void keepModuleLevels(ItemStack stack) {
        if (stack.getItem() instanceof IModularGear) stack.getOrCreateSubCompound(MODULE_LEVELS);
    }

    public static void setModuleLevel(ItemStack stack, Enchantment enchantment, int level) {
        NBTTagCompound levels = stack.getOrCreateSubCompound(MODULE_LEVELS);
        if (level > 0) levels.setInteger(key(enchantment), level);
        else levels.removeTag(key(enchantment));
    }

    /** Mekanism writes the levels of the modules at work on the gear itself, and so has the gear from without MekanismTweaks. Whatever a module that is off would give is the gear's own. */
    public static void splitModuleLevels(ItemStack stack) {
        if (stack.getItem() instanceof IModularGear && stack.isItemEnchanted() && stack.getSubCompound(MODULE_LEVELS) == null) {
            keepModuleLevels(stack);
            ((IModularGear) stack.getItem()).nin$splitModuleLevels(stack);
        }
    }

    /** Takes as many levels off the gear's own. */
    public static void takeLevels(ItemStack stack, Enchantment enchantment, int levels) {
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(stack);
        if (levels <= 0 || !enchantments.containsKey(enchantment)) return;
        enchantments.computeIfPresent(enchantment, (key, own) -> own > levels ? own - levels : null);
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
    private static final UUID SWIM_BOOST = UUID.fromString("42e1d260-e0b1-4e79-86c3-981c81dc540e");

    /** Adds the boost to the player's swim speed, 1 per Hydrostatic Repulsor Unit, or takes it away at 0. */
    public static void boostSwimming(EntityPlayer player, int boost) {
        IAttributeInstance speed = player.getEntityAttribute(EntityLivingBase.SWIM_SPEED);
        AttributeModifier current = speed.getModifier(SWIM_BOOST);
        if (current != null) {
            if (current.getAmount() == boost) return;
            speed.removeModifier(current);
        }
        if (boost > 0) speed.applyModifier(new AttributeModifier(SWIM_BOOST, "Swim Boost", boost, 0).setSaved(false));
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
