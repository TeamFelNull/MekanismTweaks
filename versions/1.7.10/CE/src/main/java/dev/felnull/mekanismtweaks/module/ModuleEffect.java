package dev.felnull.mekanismtweaks.module;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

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

    /** The joules an enchantment at the level the modules give takes each time it works. */
    public static double enchantingEnergy(Enchantment enchantment, int level) {
        return level > 0 ? EnchantingEnergy.perUse(enchantment.getWeight(), level, enchantment.getMinEnchantability(level)) : 0;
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
     * Geothermal Generator
     */
    /** How far over 300 K the hottest around the player is, of the fluids the body is in and the Nether as Heat Generator has it. */
    public static double degreesAround(EntityPlayer player) {
        double degrees = player.worldObj.provider.dimensionId == -1 ? 30 : 0;
        AxisAlignedBB box = player.boundingBox.contract(0.1, 0.4, 0.1); // As lava burns.
        for (int x = MathHelper.floor_double(box.minX); x <= MathHelper.floor_double(box.maxX); x++)
            for (int y = MathHelper.floor_double(box.minY); y <= MathHelper.floor_double(box.maxY); y++)
                for (int z = MathHelper.floor_double(box.minZ); z <= MathHelper.floor_double(box.maxZ); z++) {
                    Fluid fluid = FluidRegistry.lookupFluidForBlock(player.worldObj.getBlock(x, y, z));
                    if (fluid != null) degrees = Math.max(degrees, fluid.getTemperature(player.worldObj, x, y, z) - 300);
                }
        return degrees;
    }

    /**
     * Soul Surfer
     */
    private static final UUID SOUL_SPEED = UUID.fromString("0f0c1f0e-6d2f-4e0b-9a55-3a1d6a5a7c42");
    private static final Map<EntityPlayer, ChunkCoordinates> SURFED = new WeakHashMap<>(); // The soul sand each has paid for or could not.

    /** Speeds the player up on soul sand as Soul Speed of the level, for a part of its energy for each block crossed, or no longer. */
    public static void surf(EntityPlayer player, ItemStack boots, int level) {
        if (level > 0 && !player.onGround) return;
        ChunkCoordinates below = new ChunkCoordinates(MathHelper.floor_double(player.posX), MathHelper.floor_double(player.boundingBox.minY - 0.2), MathHelper.floor_double(player.posZ));
        if (level <= 0 || player.worldObj.getBlock(below.posX, below.posY, below.posZ) != Blocks.soul_sand) {
            SURFED.remove(player);
            setSoulSpeed(player, 0);
        } else if (!below.equals(SURFED.put(player, below))) {
            setSoulSpeed(player, EnchantingUnits.useEnergy(player, boots, EnchantingEnergy.GROUND_USE * EnchantingEnergy.perUse(1, level, 10 * level)) ? 0.03 * (1 + 0.35 * level) : 0); // As the very rare Soul Speed.
        }
    }

    /** Clients get it from the server. */
    public static boolean isSurfing(EntityPlayer player) {
        return player.getEntityAttribute(SharedMonsterAttributes.movementSpeed).getModifier(SOUL_SPEED) != null;
    }

    private static void setSoulSpeed(EntityPlayer player, double boost) {
        IAttributeInstance speed = player.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        AttributeModifier current = speed.getModifier(SOUL_SPEED);
        if (current == null ? boost == 0 : current.getAmount() == boost) return;
        if (current != null) speed.removeModifier(current);
        if (boost > 0) speed.applyModifier(new AttributeModifier(SOUL_SPEED, "Soul Surfer", boost, 0).setSaved(false));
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
