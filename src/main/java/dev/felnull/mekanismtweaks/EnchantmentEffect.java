package dev.felnull.mekanismtweaks;

import cofh.core.init.CoreEnchantments;
import mekanism.api.EnumColor;
import mekanism.api.energy.IEnergizedItem;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.IGasItem;
import mekanism.common.MekanismFluids;
import mekanism.common.MekanismItems;
import mekanism.common.tier.BaseTier;
import mekanism.common.base.ITierItem;
import mekanism.common.block.states.BlockStateMachine.MachineType;
import mekanism.common.config.MekanismConfig;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.item.ItemBlockGasTank;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.item.ItemConfigurator;
import mekanism.common.item.ItemElectricBow;
import mekanism.common.item.ItemFlamethrower;
import mekanism.common.item.ItemFreeRunners;
import mekanism.common.item.ItemGasMask;
import mekanism.common.item.ItemGaugeDropper;
import mekanism.common.item.ItemJetpack;
import mekanism.common.item.ItemNetworkReader;
import mekanism.common.item.ItemPortableTeleporter;
import mekanism.common.item.ItemScubaTank;
import mekanism.common.item.ItemSeismicReader;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentDurability;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraft.util.ResourceLocation;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public class EnchantmentEffect {

    public static boolean supportsEnchanting(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof ItemAtomicDisassembler || item instanceof ItemElectricBow || item instanceof ItemFlamethrower
                || item instanceof ItemFreeRunners || item instanceof ItemGasMask || item instanceof ItemJetpack || item instanceof ItemScubaTank
                || item instanceof ItemConfigurator || item instanceof ItemNetworkReader || item instanceof ItemSeismicReader || item instanceof ItemPortableTeleporter
                || item instanceof ItemGaugeDropper || item == MekanismItems.EnergyTablet || isHohlraum(item) || isHoldingStorage(stack);
    }

    public static boolean canApplyEquipmentEnchantment(ItemStack stack, Enchantment enchantment) {
        if (!supportsEnchanting(stack)) return false;
        if (HOLDING.equals(enchantment.getRegistryName())) return canHold(stack);
        if (isHoldingStorage(stack)) return false;
        Item item = stack.getItem();
        if (enchantment.type == EnumEnchantmentType.ALL) return true;
        if (enchantment == Enchantments.UNBREAKING) return canNegateDamage(item);
        if (enchantment == Enchantments.MENDING) return canRecharge(stack);
        if (enchantment == Enchantments.INFINITY) return allowInfinity(item);
        if (item instanceof ItemAtomicDisassembler)
            return enchantment.type == EnumEnchantmentType.DIGGER || enchantment.type == EnumEnchantmentType.WEAPON;
        if (item instanceof ItemElectricBow || item instanceof ItemFlamethrower)
            return enchantment.type == EnumEnchantmentType.BOW;
        return false;
    }

    private static final ResourceLocation HOHLRAUM = new ResourceLocation("mekanismgenerators", "hohlraum"); // By name, since Mekanism Generators may be absent.

    public static boolean isHohlraum(Item item) {
        return HOHLRAUM.equals(item.getRegistryName());
    }

    /**
     * Unbreaking
     */
    private static boolean canNegateDamage(Item item) {
        return MekanismTweaks.enableUnbreaking && energyPerUse(item) + gasPerUse(item) > 0;
    }

    private static double energyPerUse(Item item) {
        if (item instanceof ItemAtomicDisassembler) return MekanismConfig.current().general.disassemblerEnergyUsage.val() * 20;
        if (item instanceof ItemElectricBow) return 120;
        if (item instanceof ItemFreeRunners) return 50;
        if (item instanceof ItemConfigurator || item instanceof ItemNetworkReader) return 400;
        if (item instanceof ItemSeismicReader) return 250;
        if (item instanceof ItemPortableTeleporter) return MekanismConfig.current().usage.teleporterBase.val();
        return 0;
    }

    private static int gasPerUse(Item item) {
        if (isHohlraum(item)) return 10; // A Hohlraum is used up with its 10 mB of D-T fuel.
        return item instanceof ItemFlamethrower || item instanceof ItemJetpack || item instanceof ItemScubaTank ? 1 : 0;
    }

    public static boolean negateDamage(ItemStack stack) {
        if (!MekanismTweaks.enableUnbreaking) return false;
        int level = EnchantmentHelper.getEnchantmentLevel(Enchantments.UNBREAKING, stack);
        return EnchantmentDurability.negateDamage(stack, level, ThreadLocalRandom.current());
    }

    /**
     * Infinity
     */
    private static boolean allowInfinity(Item item) {
        return MekanismTweaks.enableInfinity && (item instanceof ItemElectricBow || item instanceof ItemFlamethrower || isHohlraum(item));
    }

    public static boolean hasInfinity(ItemStack stack) {
        return MekanismTweaks.enableInfinity && EnchantmentHelper.getEnchantmentLevel(Enchantments.INFINITY, stack) > 0;
    }

    /**
     * Mending
     */
    public static boolean canRecharge(ItemStack stack) {
        Item item = stack.getItem();
        return MekanismTweaks.enableMending && (energyPerXp(item) > 0 || gasPerXp(item) > 0 || fluidPerXp(item) > 0);
    }

    private static double energyPerXp(Item item) {
        if (item == MekanismItems.EnergyTablet) return MekanismTweaks.enableMendingEnergyTablet ? MekanismTweaks.mendingEnergy : 0;
        return energyPerUse(item) > 0 ? MekanismTweaks.mendingEnergy : 0;
    }

    private static int gasPerXp(Item item) {
        if (item instanceof ItemGaugeDropper) return fluidPerXp(item);
        return gasPerUse(item) > 0 ? MekanismTweaks.mendingGas : 0;
    }

    private static int fluidPerXp(Item item) {
        return item instanceof ItemGaugeDropper && MekanismTweaks.enableMendingGaugeDropper ? MekanismTweaks.mendingGas : 0;
    }

    private static int xpToFillEnergy(ItemStack stack) {
        double perXp = energyPerXp(stack.getItem());
        if (perXp <= 0) return 0;
        IEnergizedItem energized = (IEnergizedItem) stack.getItem();
        return (int) Math.ceil((energized.getMaxEnergy(stack) - energized.getEnergy(stack)) / perXp);
    }

    private static int xpToFillGas(ItemStack stack) {
        int perXp = gasPerXp(stack.getItem());
        if (perXp <= 0) return 0;
        IGasItem gasItem = (IGasItem) stack.getItem();
        GasStack gas = gasItem.getGas(stack);
        if (gas == null && stack.getItem() instanceof ItemGaugeDropper) return 0; // An empty Gauge Dropper has no gas or fluid to increase.
        int missing = gasItem.getMaxGas(stack) - (gas == null ? 0 : gas.amount);
        return (missing + perXp - 1) / perXp;
    }

    private static int xpToFillFluid(ItemStack stack) {
        int perXp = fluidPerXp(stack.getItem());
        IFluidHandlerItem handler = FluidUtil.getFluidHandler(stack);
        if (perXp <= 0 || handler == null) return 0;
        IFluidTankProperties tank = handler.getTankProperties()[0];
        if (tank.getContents() == null) return 0;
        return (tank.getCapacity() - tank.getContents().amount + perXp - 1) / perXp;
    }

    private static int xpToRepair(ItemStack stack) {
        return stack.isItemDamaged() ? (int) Math.ceil(stack.getItemDamage() / stack.getItem().getXpRepairRatio(stack)) : 0;
    }

    public static int recharge(ItemStack stack, int xp) {
        int[] needed = {xpToFillEnergy(stack), xpToFillGas(stack), xpToFillFluid(stack), xpToRepair(stack)};
        int[] shares = new int[needed.length];
        int left = xp;
        while (left > 0) { // Share equally. Vanilla repairs durability with what remains.
            int unfilled = 0;
            for (int i = 0; i < needed.length; i++)
                if (shares[i] < needed[i]) unfilled++;
            if (unfilled == 0) break;
            int share = Math.max(1, left / unfilled);
            for (int i = 0; i < needed.length && left > 0; i++) {
                int add = Math.min(Math.min(share, needed[i] - shares[i]), left);
                if (add <= 0) continue;
                shares[i] += add;
                left -= add;
            }
        }
        Item item = stack.getItem();
        if (shares[0] > 0) {
            IEnergizedItem energized = (IEnergizedItem) item;
            double filled = Math.min(energized.getMaxEnergy(stack) - energized.getEnergy(stack), shares[0] * energyPerXp(item));
            energized.setEnergy(stack, energized.getEnergy(stack) + filled);
            shares[0] = (int) (filled / energyPerXp(item)); // Rounded down as vanilla, so a last partial XP is free.
        }
        if (shares[1] > 0) {
            IGasItem gasItem = (IGasItem) item;
            GasStack gas = gasItem.getGas(stack);
            int stored = gas == null ? 0 : gas.amount;
            Gas type = gas != null ? gas.getGas() : item instanceof ItemScubaTank ? MekanismFluids.Oxygen : isHohlraum(item) ? MekanismFluids.FusionFuel : MekanismFluids.Hydrogen;
            int filled = Math.min(gasItem.getMaxGas(stack) - stored, shares[1] * gasPerXp(item));
            gasItem.setGas(stack, new GasStack(type, stored + filled));
            shares[1] = filled / gasPerXp(item);
        }
        if (shares[2] > 0) {
            IFluidHandlerItem handler = FluidUtil.getFluidHandler(stack);
            FluidStack contents = handler.getTankProperties()[0].getContents();
            shares[2] = handler.fill(new FluidStack(contents, shares[2] * fluidPerXp(item)), true) / fluidPerXp(item);
        }
        return shares[0] + shares[1] + shares[2];
    }

    /**
     * Holding
     */
    private static final ResourceLocation HOLDING = new ResourceLocation("cofhcore", "holding"); // By name, since CoFH Core may be absent.

    private static boolean canHold(ItemStack stack) {
        Item item = stack.getItem();
        return MekanismTweaks.enableHolding && (isHoldingStorage(stack) || !(item instanceof ItemGasMask || item == MekanismItems.EnergyTablet || isHohlraum(item)));
    }

    public static boolean isHoldingStorage(ItemStack stack) {
        Item item = stack.getItem();
        boolean storage = item instanceof ItemBlockEnergyCube || item instanceof ItemBlockGasTank
                || item instanceof ItemBlockMachine && (MachineType.get(stack) == MachineType.FLUID_TANK || MachineType.get(stack) == MachineType.PERSONAL_CHEST);
        return storage && ((ITierItem) item).getBaseTier(stack) != BaseTier.CREATIVE;
    }

    public static double holdingCapacity(double capacity, int level) {
        return capacity * (1 + level / 2D);
    }

    public static int holdingCapacity(int capacity, int level) {
        return (int) Math.min(Integer.MAX_VALUE, holdingCapacity((double) capacity, level));
    }

    public static double holdingCapacity(double capacity, ItemStack stack) {
        return holdingCapacity(capacity, EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, stack));
    }

    public static int holdingCapacity(int capacity, ItemStack stack) {
        return holdingCapacity(capacity, EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, stack));
    }

    public static int holdingSlots(int slots, int level) {
        return slots + 9 * level; // A row per level, as Thermal's Strongbox does.
    }

    public static int holdingSlots(int slots, ItemStack stack) {
        return holdingSlots(slots, EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, stack));
    }

    public static int chestRows(int slots) {
        return Math.min(9, (slots + 8) / 9); // As Thermal's Strongbox: rows grow up to 9, then columns.
    }

    public static int chestColumns(int slots) {
        int rows = chestRows(slots);
        return (slots + rows - 1) / rows;
    }

    /**
     * Weapon
     */
    public static float meleeDamage(ItemStack stack, EntityLivingBase target, float damage) {
        return damage + EnchantmentHelper.getModifierForCreature(stack, target.getCreatureAttribute());
    }

    public static void enchantArrow(EntityArrow arrow, ItemStack bow, int extraFlame) {
        int power = EnchantmentHelper.getEnchantmentLevel(Enchantments.POWER, bow);
        if (power > 0) arrow.setDamage(arrow.getDamage() + power * 0.5D + 0.5D);
        int punch = EnchantmentHelper.getEnchantmentLevel(Enchantments.PUNCH, bow);
        if (punch > 0) arrow.setKnockbackStrength(punch);
        int flame = EnchantmentHelper.getEnchantmentLevel(Enchantments.FLAME, bow) + extraFlame;
        if (flame > 0) arrow.setFire(100);
        addFlame(arrow, flame);
    }

    public static float powerDamage(int power, float damage) {
        return power > 0 ? damage * (1 + 0.25F * (power + 1)) : damage; // About what Power adds to vanilla arrows.
    }

    public static void punch(int punch, Entity projectile, Entity target) {
        if (punch <= 0) return;
        double length = Math.sqrt(projectile.motionX * projectile.motionX + projectile.motionZ * projectile.motionZ);
        if (length > 0) target.addVelocity(projectile.motionX * punch * 0.6D / length, 0.1D, projectile.motionZ * punch * 0.6D / length);
    }

    /**
     * Multishot
     */
    public static final String VOLLEY = "MekanismTweaksVolley"; // Flames fired together hit through each other's invulnerability, as CoFH Core does for arrows.

    public static void setVolley(Entity flame, long volley) {
        flame.getEntityData().setLong(VOLLEY, volley);
    }

    public static void ignoreFlameInvulnerability(Entity flame, Entity target) {
        long volley = flame.getEntityData().getLong(VOLLEY);
        if (MekanismTweaks.flamethrowerIgnoreInvulnerability || volley != 0 && target.getEntityData().getLong(VOLLEY) == volley) target.hurtResistantTime = 0;
    }

    public static void recordVolleyHit(Entity flame, Entity target) {
        long volley = flame.getEntityData().getLong(VOLLEY);
        if (volley != 0) target.getEntityData().setLong(VOLLEY, volley);
    }

    /**
     * Flame
     */
    public static final String FLAME = "Flame";

    public static void addFlame(EntityArrow arrow, int level) {
        if (level <= 0 || !MekanismTweaks.enableFlameLevels) return;
        NBTTagCompound data = arrow.getEntityData();
        data.setInteger(FLAME, data.getInteger(FLAME) + level);
    }

    public static void addFlame(EntityArrow arrow, ItemStack bow) {
        addFlame(arrow, EnchantmentHelper.getEnchantmentLevel(Enchantments.FLAME, bow));
    }

    public static int flameDuration(int duration, int level) {
        return MekanismTweaks.enableFlameLevels ? duration * (1 + level) : duration;
    }

    public static int flameDuration(int duration, EntityArrow arrow) {
        int level = arrow.getEntityData().getInteger(FLAME);
        return level > 0 ? flameDuration(duration, level - 1) : duration; // Flame I is vanilla's 5 seconds.
    }

    /**
     * Atomic Disassembler
     */
    public static int disassemblerEfficiency(ItemStack stack, int efficiency) {
        return efficiency * (2 + EnchantmentHelper.getEnchantmentLevel(Enchantments.EFFICIENCY, stack)) / 2; // Energy use follows, instead of vanilla's added speed.
    }

    public static String disassemblerEfficiencyFormula(ItemStack stack, int efficiency) {
        int level = EnchantmentHelper.getEnchantmentLevel(Enchantments.EFFICIENCY, stack);
        if (level <= 0 || efficiency <= 0) return null;
        return EnumColor.PINK.toString() + disassemblerEfficiency(stack, efficiency) + EnumColor.INDIGO + "=" + EnumColor.AQUA + efficiency
                + EnumColor.INDIGO + "x" + EnumColor.PINK + String.format(Locale.ROOT, "%.1f", 1 + level / 2D); // 384=128x3.0
    }

    // PlayerInteractionManager.tryHarvestBlock without the tool's own handling, which would start another vein and use energy twice.
    public static boolean harvestVeinBlock(EntityPlayerMP player, BlockPos pos, ItemStack stack) {
        World world = player.world;
        int exp = ForgeHooks.onBlockBreakEvent(world, player.interactionManager.getGameType(), player, pos);
        if (exp == -1) return false;
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        TileEntity tile = world.getTileEntity(pos);
        world.playEvent(Constants.WorldEvents.BREAK_BLOCK_EFFECTS, pos, Block.getStateId(state));
        boolean canHarvest = block.canHarvestBlock(world, pos, player);
        if (!block.removedByPlayer(state, world, pos, player, canHarvest)) return false;
        block.onPlayerDestroy(world, pos, state);
        if (canHarvest) block.harvestBlock(world, player, pos, state, tile, stack.copy());
        if (exp > 0) block.dropXpOnBlockBreak(world, pos, exp);
        return true;
    }

}
