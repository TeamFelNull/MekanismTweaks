package dev.felnull.mekanismtweaks.module;

import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.gear.IModule;
import mekanism.api.gear.ModuleData;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.IFluidBlock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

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

    /** The joules an enchantment at the level the modules give takes each time it works. */
    public static double enchantingEnergy(Enchantment enchantment, int level) {
        return level > 0 ? EnchantingEnergy.perUse(enchantment.getRarity().getWeight(), level, enchantment.getMinEnchantability(level)) : 0;
    }

    /** Uses the energy of the modules' part of the enchantment, whole or a part of a use. False without as much, for the enchantment not to work this time. */
    public static boolean useEnchanting(EntityLivingBase user, ItemStack stack, Enchantment enchantment, int level, double uses) {
        if (!affordsEnchanting(user, stack, enchantment, level, uses)) return false;
        double cost = enchantingCost(user, enchantment, level, uses);
        if (cost > 0) StorageUtils.getEnergyContainer(stack, 0).extract(cost, Action.EXECUTE, AutomationType.MANUAL);
        return true;
    }

    public static boolean affordsEnchanting(EntityLivingBase user, ItemStack stack, Enchantment enchantment, int level, double uses) {
        double cost = enchantingCost(user, enchantment, level, uses);
        return cost == 0 || StorageUtils.getStoredEnergy(stack) >= cost;
    }

    private static double enchantingCost(EntityLivingBase user, Enchantment enchantment, int level, double uses) {
        double cost = uses * enchantingEnergy(enchantment, level);
        return cost > 0 && user instanceof EntityPlayer && ((EntityPlayer) user).isCreative() ? 0 : cost;
    }

    /** The Fortune a block drops with, less the units' levels without their energy. */
    public static int payForFortune(EntityPlayer harvester, int fortune) {
        ItemStack tool = harvester == null ? ItemStack.EMPTY : harvester.getHeldItemMainhand();
        IModule<?> units = tool.getItem() instanceof ItemMekaTool ? ((ItemMekaTool) tool.getItem()).getModule(tool, MekanismModules.FORTUNE_UNIT) : null;
        int level = units == null || !units.isEnabled() ? 0 : Math.min(fortune, UnitLevels.of(units));
        return level == 0 || useEnchanting(harvester, tool, Enchantments.FORTUNE, level, 1) ? fortune : fortune - level;
    }

    /** The module's in each of what is worn. */
    public static List<IModule<?>> worn(EntityLivingBase wearer, ModuleData<?> type) {
        List<IModule<?>> modules = new ArrayList<>();
        for (ItemStack stack : wearer.getArmorInventoryList()) {
            IModule<?> module = stack.getItem() instanceof IModuleContainerItem ? ((IModuleContainerItem) stack.getItem()).getModule(stack, type) : null;
            if (module != null && module.isEnabled()) modules.add(module);
        }
        return modules;
    }

    /** One the game asks the Looting level for again for each of its loot. */
    public interface Victim {

        /** Pays for Looting once for its death. */
        boolean nin$payForLooting(BooleanSupplier pay);

    }

    /**
     * What the units add up to
     */
    /** The distance an effect looks for entities or blocks within, no farther than chunks load around a player. */
    public static double reach(double distance) {
        return Math.min(distance, 1024);
    }

    /** From the 6th unit, after MoreMekaSuitModules' 20 ticks: 10, 5, then 0 attacks every tick, and each below adds an attack to it. */
    public static int attackDelay(int units) {
        return units == 6 ? 10 : units == 7 ? 5 : 8 - units;
    }

    public static double oreRange(int units) {
        return Math.pow(2, units + 1D);
    }

    /** 60, 45, 30 and 15 seconds, 5, 1, then 5 ticks, and from the 8th unit: 0 scans every tick, and each below multiplies the mining of each scan. */
    public static int oreScanTicks(int units) {
        return units < 5 ? 300 * (5 - units) : units == 5 ? 100 : units == 6 ? 20 : units == 7 ? 5 : 8 - units;
    }

    public static double impactRadius(int units) {
        return 5 * units;
    }

    public static double impactDamage(int units) {
        return (5 + 4D * units) / 20;
    }

    public static double impactHeight(int units) {
        return 20 - 5 * (units - 1);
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

    public static float verticalSpeed(int stage) {
        return 1 + 0.5F * stage;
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
    /** How far over 300 K the dimension is, where Heat Generator takes heat from it. */
    public static double ambientDegrees(World world) {
        return world.provider.getDimension() == -1 ? 30 : 0;
    }

    /** The materials of the fluids in the box. */
    public static Set<Material> fluidMaterials(World world, AxisAlignedBB box) {
        Set<Material> materials = new HashSet<>();
        for (BlockPos pos : BlockPos.getAllInBoxMutable(new BlockPos(box.minX, box.minY, box.minZ), new BlockPos(box.maxX, box.maxY, box.maxZ))) {
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof IFluidBlock || state.getBlock() instanceof BlockLiquid) materials.add(state.getMaterial());
        }
        return materials;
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
     * Multiple Catching
     */
    /** The Multiple Catching Module's, up to a stack at 64 units and stacks beyond, though of no more than 64 where a mod lets stacks hold more. */
    public static int multipleCatches(ItemStack stack, int units) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(stack.getCount(), (Math.min(stack.getMaxStackSize(), 64) * (long) units + 63) / 64));
    }

}
