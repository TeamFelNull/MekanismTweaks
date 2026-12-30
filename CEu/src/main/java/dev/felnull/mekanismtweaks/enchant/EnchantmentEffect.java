package dev.felnull.mekanismtweaks.enchant;

import cofh.core.init.CoreEnchantments;
import com.jerry.mekextras.common.item.ItemNaquadahHohlraum;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MixinPlugin;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.MekaToolEnergy;
import dev.felnull.mekanismtweaks.module.IModularGear;
import mekanism.api.EnumColor;
import mekanism.api.energy.IEnergizedItem;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasRegistry;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.IGasHandler;
import mekanism.api.gas.IGasItem;
import mekanism.common.MekanismFluids;
import mekanism.common.block.BlockTransmitter;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import mekanism.common.item.*;
import mekanism.common.item.ItemElectricBow;
import mekanism.common.item.armor.ItemHazmatSuitArmor;
import mekanism.common.util.StorageUtils;
import mekanism.generators.common.GeneratorsItems;
import mekanism.tools.item.ItemMekanismPaxel;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentDamage;
import net.minecraft.enchantment.EnchantmentDurability;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import shadows.ApotheosisObjects;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class EnchantmentEffect {

    // Items whose enchantments the Paxel and the Atomic Disassembler may take, made once they are first needed.
    private static class Reference {

        static final ItemStack AXE = new ItemStack(Items.DIAMOND_AXE);
        static final ItemStack SWORD = new ItemStack(Items.DIAMOND_SWORD);

    }

    public static boolean supportsEnchanting(ItemStack stack) {
        return supportsEnchanting(stack.getItem()) || isStorage(stack) || isTransmitter(stack.getItem());
    }

    /**
     * The items of these, as the old Item.getItemEnchantability asks without a stack: all but Holding's storage and transmitters. Any item holding Mekanism's
     * energy or gas, as add-ons' too, but blocks, whose placed side would need its own way to take the enchantments. Besides, Gas Mask, and Hazmat Suit,
     * armor of no durability without anything of Mekanism to tell it by but IC2's interface, there only with IC2.
     */
    public static boolean supportsEnchanting(Item item) {
        if (item instanceof IModularGear) return isModularGear(item);
        return (item instanceof IEnergizedItem || item instanceof IGasItem) && !(item instanceof ItemBlock) || item instanceof ItemGasMask || item instanceof ItemHazmatSuitArmor;
    }

    /** Enchantments the enchanting table may offer, unless treasure, as Mending, which it never offers: what Item.canApplyAtEnchantingTable answers, also asked for the anvil through Enchantment.canApply. */
    public static boolean canApplyPrimaryOrTreasure(boolean original, ItemStack stack, Enchantment enchantment) {
        if (isPaxel(stack)) return original || MekanismTweaks.allowAxeEnchantPaxel && enchantment.canApplyAtEnchantingTable(Reference.AXE); // As an axe at the enchanting table; canApplySecondary adds the anvil's.
        if (!supportsEnchanting(stack)) return original;
        if (MixinPlugin.cofh && enchantment == CoreEnchantments.holding) return canHold(stack); // CoFH Core's class only once it is there.
        Item item = stack.getItem();
        if (enchantment.type == EnumEnchantmentType.ALL) return true;
        if (enchantment == Enchantments.UNBREAKING) return canNegateDamage(stack);
        if (enchantment == Enchantments.MENDING || MixinPlugin.apotheosis && enchantment == ApotheosisObjects.LIFE_MENDING) return canRecharge(stack);
        if (enchantment == Enchantments.INFINITY) return allowInfinity(item);
        if (item instanceof ItemRobit) return Robit.takes(enchantment);
        if (takesDisassemblerEnchant(item)) {
            if (enchantment == Enchantments.EFFICIENCY) return MekanismTweaks.enableEfficiencyAtomicDisassembler;
            if (swordEnchantAtomicDisassembler(enchantment) && enchantment.canApplyAtEnchantingTable(Reference.SWORD)) return true; // As a sword at the enchanting table; canApplySecondary adds the anvil's.
            return enchantment.type == EnumEnchantmentType.DIGGER;
        }
        return enchantment.type != null && enchantment.type.canEnchantItem(item); // As vanilla, with typeIncludes; Apotheosis has some of no type.
    }

    /** Enchantments only the anvil applies, which Enchantment.canApply adds on top: the Paxel and the Atomic Disassembler take there what an axe and a sword take there, as Sharpness on an axe. */
    public static boolean canApplySecondary(ItemStack stack, Enchantment enchantment) {
        if (isPaxel(stack)) return MekanismTweaks.allowAxeEnchantPaxel && enchantment.canApply(Reference.AXE);
        Item item = stack.getItem();
        return takesDisassemblerEnchant(item) && swordEnchantAtomicDisassembler(enchantment) && enchantment.canApply(Reference.SWORD);
    }

    /** The Atomic Disassembler, and the Meka-Tool, which takes the same enchantments. */
    public static boolean takesDisassemblerEnchant(Item item) {
        return item instanceof ItemAtomicDisassembler || isModularGear(item) && item instanceof ItemEnergized;
    }

    // A sword's enchantment the Atomic Disassembler may take: not Sweeping Edge, as it sweeps only with a sword, and Sharpness and the like only while their effect is enabled.
    private static boolean swordEnchantAtomicDisassembler(Enchantment enchantment) {
        return MekanismTweaks.allowSwordEnchantAtomicDisassembler && enchantment != Enchantments.SWEEPING && (!(enchantment instanceof EnchantmentDamage) || MekanismTweaks.enableDamageAtomicDisassembler);
    }

    /** The Electric Bow and the Flamethrower are bows, and the Atomic Disassembler a tool, and a sword while it may take sword enchantments, to the enchantment type, which other mods ask besides canApply, as Thaumic Tinkerer's Osmotic Enchanter and Botania's Mana Enchanter. */
    public static boolean typeIncludes(EnumEnchantmentType type, Item item) {
        if (item instanceof ItemElectricBow || item instanceof ItemFlamethrower) return type == EnumEnchantmentType.BOW;
        return takesDisassemblerEnchant(item) && (type == EnumEnchantmentType.DIGGER || type == EnumEnchantmentType.WEAPON && MekanismTweaks.allowSwordEnchantAtomicDisassembler);
    }

    private static boolean isPaxel(ItemStack stack) {
        return MixinPlugin.tools && stack.getItem() instanceof ItemMekanismPaxel; // Mekanism Tools' class only once it is there.
    }

    public static boolean isHohlraum(Item item) {
        return MixinPlugin.generators && item == GeneratorsItems.Hohlraum || MixinPlugin.extras && item instanceof ItemNaquadahHohlraum; // The mods' classes only once they are there.
    }

    /** Modular gear, as the Meka-Tool and the MekaSuit, while enchanting it is allowed. */
    public static boolean isModularGear(Item item) {
        return MekanismTweaks.allowAdditiveEnchantModularGear && item instanceof IModularGear;
    }

    /**
     * Lure and Luck of the Sea
     */
    public static int hookLure(ItemStack rod) {
        return supportsEnchanting(rod) ? EnchantmentHelper.getFishingSpeedBonus(rod) : 0;
    }

    public static int hookLuck(ItemStack rod) {
        return supportsEnchanting(rod) ? EnchantmentHelper.getFishingLuckBonus(rod) : 0;
    }

    public static double castSpeed(long lure) {
        return 1 + 0.5 * lure;
    }

    /** Catches in one tick from a wait of 0 or less, as many casts as reach the hook within it. */
    public static int catches(long wait, double speed, double distance) {
        return (int) Math.max(1, Math.min(1 - (double) wait, speed / distance));
    }

    /** A hook with Bait Modules, which go on after what its Lure takes off the wait. */
    public interface BaitedHook {

        void nin$bait(int units);

        long nin$lure();

    }

    /**
     * Unbreaking
     */
    private static boolean canNegateDamage(ItemStack stack) {
        Item item = stack.getItem();
        if (!MekanismTweaks.enableUnbreaking) return false;
        return item instanceof ItemEnergized || item instanceof ItemFreeRunners || isModularGear(item) // Modular gear uses energy in many ways, its modules' too.
                || item instanceof IGasItem && !givesFluid(stack); // For its own use.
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
        return isHohlraum(item) ? MekanismTweaks.enableInfinityHohlraum : MekanismTweaks.enableInfinityProjectile && (item instanceof ItemElectricBow || item instanceof ItemFlamethrower);
    }

    public static boolean hasInfinity(ItemStack stack) {
        return (isHohlraum(stack.getItem()) ? MekanismTweaks.enableInfinityHohlraum : MekanismTweaks.enableInfinityProjectile) && EnchantmentHelper.getEnchantmentLevel(Enchantments.INFINITY, stack) > 0;
    }

    /**
     * Mending
     */
    /** Mending turns experience into what an item holds, and into what other things may draw from it only while its AllowMending*Storage setting is on. */
    public static boolean canRecharge(ItemStack stack) {
        Item item = stack.getItem();
        if (!MekanismTweaks.enableMending) return false;
        if (holdsEnergy(stack)) return MekanismTweaks.allowMendingEnergyStorage || !givesEnergy(stack);
        return (item instanceof IGasItem || fluid(stack) != null) && (MekanismTweaks.allowMendingFluidStorage || !givesFluid(stack));
    }

    /** Machines' items, as Fluid Tank's, are energized items too, holding none. */
    private static boolean holdsEnergy(ItemStack stack) {
        return stack.getItem() instanceof IEnergizedItem && ((IEnergizedItem) stack.getItem()).getMaxEnergy(stack) > 0;
    }

    /** Whether other things may draw its energy once it has some: storage blocks when placed, and what Mekanism lets give energy, as Energy Tablet. */
    private static boolean givesEnergy(ItemStack stack) {
        if (isStorage(stack)) return true;
        IEnergizedItem energized = (IEnergizedItem) stack.getItem();
        ItemStack full = stack.copy();
        energized.setEnergy(full, energized.getMaxEnergy(full));
        return energized.canSend(full);
    }

    /** Whether other things may draw its gas or liquid once it has some, as Gauge Dropper and Fluid Tank. */
    private static boolean givesFluid(ItemStack stack) {
        if (isStorage(stack) || !(stack.getItem() instanceof IGasItem)) return true;
        IGasItem gasItem = (IGasItem) stack.getItem();
        ItemStack filled = stack.copy();
        if (gasItem.getGas(stack) == null) {
            Gas type = takenGas(stack, gasItem);
            if (type == null) return false;
            gasItem.setGas(filled, new GasStack(type, gasItem.getMaxGas(filled)));
        }
        IGasHandler handler = GasInventorySlot.getCapability(filled);
        return handler == null ? gasItem.canProvideGas(filled, null) : handler.canDrawGas(EnumFacing.UP, null); // From outside, as an item gives anything to its own use.
    }

    /** The gas an empty item takes: Hydrogen, which tanks take with any other, or else the first it takes, as Oxygen for Scuba Tank and the D-T fuel for Hohlraum. */
    private static Gas takenGas(ItemStack stack, IGasItem item) {
        if (item.canReceiveGas(stack, MekanismFluids.Hydrogen)) return MekanismFluids.Hydrogen;
        for (Gas gas : GasRegistry.getRegisteredGasses()) if (item.canReceiveGas(stack, gas)) return gas;
        return null;
    }

    private static IFluidHandlerItem fluid(ItemStack stack) {
        return stack.getCapability(CapabilityFluidHandler.FLUID_HANDLER_ITEM_CAPABILITY, null);
    }

    /** The XP the stack may take. */
    public static double missingXp(ItemStack stack) {
        return canRecharge(stack) ? recharge(stack.copy(), Integer.MAX_VALUE) : 0;
    }

    /** Returns the XP it took. An item holds only one of energy, gas and fluid, so all the XP goes to it. */
    public static double recharge(ItemStack stack, double xp) {
        Item item = stack.getItem();
        if (holdsEnergy(stack)) {
            double energyPerXp = MekanismTweaks.energyPerXp;
            IEnergizedItem energized = (IEnergizedItem) item;
            double filled = Math.min(energized.getMaxEnergy(stack) - energized.getEnergy(stack), xp * energyPerXp);
            energized.setEnergy(stack, energized.getEnergy(stack) + filled);
            return filled / energyPerXp;
        }
        double perXp = MekanismTweaks.fluidPerXp;
        int budget = (int) Math.ceil(xp * perXp);
        GasStack gas = item instanceof IGasItem ? ((IGasItem) item).getGas(stack) : null;
        if (gas == null && givesFluid(stack)) { // A source without gas: its fluid, if any, as an empty one has nothing to increase.
            IFluidHandlerItem fluid = fluid(stack);
            FluidStack contents = fluid == null ? null : fluid.drain(Integer.MAX_VALUE, false);
            return contents == null ? 0 : fluid.fill(new FluidStack(contents, budget), true) / perXp;
        }
        IGasItem gasItem = (IGasItem) item;
        int stored = gas == null ? 0 : gas.amount;
        Gas type = gas != null ? gas.getGas() : takenGas(stack, gasItem);
        if (type == null) return 0;
        int filled = Math.min(gasItem.getMaxGas(stack) - stored, budget);
        gasItem.setGas(stack, new GasStack(type, stored + filled));
        return filled / perXp;
    }

    /**
     * Durability
     */
    /** What wears equipment by durability, as other mods' enchantments, wears what it holds instead, as it has no durability. */
    public static boolean paysDurability(ItemStack stack) {
        return !stack.isItemStackDamageable() && (holdsEnergy(stack) || stack.getItem() instanceof IGasItem);
    }

    /** Half of an XP's a point, as vanilla Mending repairs 2 for an XP. */
    public static void payDurability(ItemStack stack, int durability) {
        double xp = durability / 2D;
        if (holdsEnergy(stack)) {
            IEnergizedItem energized = (IEnergizedItem) stack.getItem();
            double left = Math.max(0, energized.getEnergy(stack) - xp * MekanismTweaks.energyPerXp);
            energized.setEnergy(stack, left); // Not through what Unbreaking spares, as it has already spared some of the durability.
            return;
        }
        IGasItem gasItem = (IGasItem) stack.getItem();
        GasStack gas = gasItem.getGas(stack);
        if (gas != null) gasItem.setGas(stack, new GasStack(gas.getGas(), Math.max(0, gas.amount - (int) Math.ceil(xp * MekanismTweaks.fluidPerXp))));
    }

    /**
     * Holding
     */
    public static boolean canHold(ItemStack stack) {
        Item item = stack.getItem();
        return MekanismTweaks.enableHolding && supportsEnchanting(stack) && (isStorage(stack) || !(item instanceof ItemGasMask));
    }

    /** Mekanism's storage blocks, lasers and multiblocks' blocks as items: Holding gives them room and speed, a creative one speed only. */
    public static boolean isStorage(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof Holding.StorageItem || item instanceof ItemBlockEnergyCube || item instanceof ItemBlockGasTank
                || item instanceof ItemBlock && ((ItemBlock) item).getBlock() instanceof Holding.StorageBlock
                || Holding.isPlacedTile(stack);
    }

    /** Transmitters as items, add-ons' too, whose blocks are Mekanism's transmitters: Holding gives them capacity and speed. */
    public static boolean isTransmitter(Item item) {
        return item instanceof ItemBlock && (((ItemBlock) item).getBlock() instanceof BlockTransmitter || ((ItemBlock) item).getBlock() instanceof Holding.TransmitterBlock);
    }

    /** A capacity or a rate under Holding; a creative one's unbounded capacity stays the largest value. */
    public static double holdingCapacity(double capacity, int level) {
        return Math.min(Double.MAX_VALUE, capacity * Math.pow(4, holdingLevel(level)));
    }

    public static int holdingCapacity(int capacity, int level) {
        return (int) Math.min(Integer.MAX_VALUE, holdingCapacity((double) capacity, level));
    }

    public static double holdingCapacity(double capacity, ItemStack stack) {
        return holdingCapacity(capacity, holdingOn(stack));
    }

    public static int holdingCapacity(int capacity, ItemStack stack) {
        return holdingCapacity(capacity, holdingOn(stack));
    }

    public static int holdingPages(int level) {
        return Math.max(1, 4 * holdingLevel(level));
    }

    public static int holdingPages(ItemStack stack) {
        return holdingPages(holdingOn(stack));
    }

    /** The level Holding works at: none while EnableHolding is off, as if removed. */
    private static int holdingLevel(int level) {
        return MekanismTweaks.enableHolding ? level : 0;
    }

    /** What the enchantments add to the Atomic Disassembler's and the Meka-Tool's hit, in place of vanilla's addition to their attack damage. */
    public static float toolMeleeBonus(ItemStack stack, EnumCreatureAttribute creature, float modifier) {
        Item item = stack.getItem();
        if (item instanceof ItemAtomicDisassembler && MekanismTweaks.enableDamageAtomicDisassembler) {
            return (float) AtomicDisassemblerEnergy.meleeBonus(stack, creature, StorageUtils.getStoredEnergy(stack));
        }
        if (item instanceof ItemMekaTool && isModularGear(item) && MekanismTweaks.enableDamageAtomicDisassembler) return (float) MekaToolEnergy.meleeBonus(stack, creature, StorageUtils.getStoredEnergy(stack));
        return modifier;
    }

    /** The level of Holding on the stack, none without CoFH Core, whose enchantment it is: also for Robit, which takes it outside CoFH Core's mixins. */
    private static int holdingOn(ItemStack stack) {
        return MixinPlugin.cofh ? EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, stack) : 0;
    }

    /**
     * Weapon
     */
    private static final int MOST_LEVEL_SEARCHED = 1 << 26; // Keeps the enchantability of the level within int, as Sharpness's 11 a level.

    /** A hit's damage and the energy it takes. */
    public static final class Hit {

        public final double damage, energy;

        Hit(double damage, double energy) {
            this.damage = damage;
            this.energy = energy;
        }

    }

    /**
     * The Atomic Disassembler's and modular gear's own hit, as far as the stored energy goes. Its powered part, past the unpowered damage, is times 1 + what its
     * enchantments add on a sword against the creature (Sharpness, Smite, Bane of Arthropods and other mods'), taking the weapon's own energy plus meleeEnchantEnergy.
     * Short of energy, the enchantments' part goes first, then the powered part in proportion, as Mekanism's own.
     */
    public static Hit meleeHit(ItemStack stack, EnumCreatureAttribute creature, double unpowered, double powered, double energy, double stored) {
        if (energy > 0 && stored < energy) return new Hit(unpowered + powered * Math.max(0, stored) / energy, Math.max(0, stored));
        boolean enchanted = MekanismTweaks.enableDamageAtomicDisassembler && (!(stack.getItem() instanceof IModularGear) || isModularGear(stack.getItem()));
        float modifier = enchanted ? swordModifier(stack, creature) : 0;
        if (modifier <= 0) return new Hit(unpowered + powered, energy);

        double share = 1;
        if (energy + meleeEnchantEnergy(stack, creature, powered, stored) > stored) {
            double low = 0, high = 1;
            for (int i = 0; i < 40; i++) {
                double middle = (low + high) / 2;
                if (energy + meleeEnchantEnergy(stack, creature, powered * middle, stored) <= stored) low = middle;
                else high = middle;
            }
            share = low;
        }
        return new Hit(unpowered + powered * (1 + modifier * share), energy + meleeEnchantEnergy(stack, creature, powered * share, stored));
    }

    /** What the stack's enchantments add on a sword, as the tools' own answer EnchantmentHelper with their meleeBonus. */
    private static float swordModifier(ItemStack stack, EnumCreatureAttribute creature) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setTagCompound(stack.getTagCompound());
        return EnchantmentHelper.getModifierForCreature(sword, creature);
    }

    /** What the enchantments add to the hit past the damage the weapon's attack damage already gives for the stored energy. */
    public static double meleeBonus(ItemStack stack, EnumCreatureAttribute creature, double unpowered, double powered, double energy, double stored) {
        double own = unpowered + powered * (energy > 0 ? Math.min(1, Math.max(0, stored) / energy) : 1);
        return meleeHit(stack, creature, unpowered, powered, energy, stored).damage - own;
    }

    /**
     * The energy of the enchantments' part of a hit on the powered damage: for each, the experience to reach the enchanting table's level for the level of it that
     * would add as much as it multiplies, at EnergyPerXP a point, as Mending turns experience into energy. Past the stored energy, only more than it.
     */
    private static double meleeEnchantEnergy(ItemStack stack, EnumCreatureAttribute creature, double powered, double stored) {
        double experience = 0;
        for (Map.Entry<Enchantment, Integer> entry : EnchantmentHelper.getEnchantments(stack).entrySet()) {
            Enchantment enchantment = entry.getKey();
            double added = powered * enchantment.calcDamageByCreature(entry.getValue(), creature);
            if (added > 0) experience += LevelExperience.to(enchantment.getMinEnchantability(levelAdding(enchantment, creature, added)), stored / MekanismTweaks.energyPerXp);
        }
        return experience * MekanismTweaks.energyPerXp;
    }

    /** The lowest level of the enchantment adding the damage on a sword, its damage growing with its level. */
    private static int levelAdding(Enchantment enchantment, EnumCreatureAttribute creature, double damage) {
        int low = 0, high = 1;
        while (enchantment.calcDamageByCreature(high, creature) < damage) {
            if (high >= MOST_LEVEL_SEARCHED) return high;
            low = high;
            high *= 2;
        }
        while (high - low > 1) {
            int middle = (low + high) >>> 1;
            if (enchantment.calcDamageByCreature(middle, creature) < damage) low = middle;
            else high = middle;
        }
        return high;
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
    public static final String VOLLEY = "MekanismTweaksVolley"; // Flames fired together hit through each other's invulnerability.

    /** The volley of what a player fires this tick. */
    public static long newVolley(World world, Entity shooter) {
        return (world.getTotalWorldTime() << 20 ^ shooter.getEntityId()) | 1;
    }

    public static void setVolley(Entity flame, long volley) {
        flame.getEntityData().setLong(VOLLEY, volley);
    }

    public static void ignoreVolleyInvulnerability(Entity projectile, Entity target) {
        long volley = projectile.getEntityData().getLong(VOLLEY);
        if (volley != 0 && target.getEntityData().getLong(VOLLEY) == volley) target.hurtResistantTime = 0;
    }

    public static void recordVolleyHit(Entity projectile, Entity target) {
        long volley = projectile.getEntityData().getLong(VOLLEY);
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
        return MekanismTweaks.enableFlameLevels && level > 0 ? Math.max(duration, 5 * level) : duration;
    }

    /**
     * Atomic Disassembler
     */
    public static int disassemblerEfficiency(ItemStack stack, int efficiency) {
        return efficiency * disassemblerEfficiencyMultiplier(stack);
    }

    public static int disassemblerEfficiencyMultiplier(ItemStack stack) {
        return MekanismTweaks.enableEfficiencyAtomicDisassembler ? efficiencyMultiplier(EnchantmentHelper.getEnchantmentLevel(Enchantments.EFFICIENCY, stack)) : 1;
    }

    // 1 + the mining speed vanilla's Efficiency adds (level² + 1), as the Atomic Disassembler's hit takes 1 + the damage vanilla adds; energy use follows.
    public static int efficiencyMultiplier(int level) {
        return level > 0 ? level * level + 2 : 1;
    }

    public static String disassemblerEfficiencyFormula(ItemStack stack, int efficiency) {
        int level = EnchantmentHelper.getEnchantmentLevel(Enchantments.EFFICIENCY, stack);
        if (!MekanismTweaks.enableEfficiencyAtomicDisassembler || level <= 0 || efficiency <= 0) return null;
        return EnumColor.PINK.toString() + disassemblerEfficiency(stack, efficiency) + EnumColor.GREY + "=" + EnumColor.INDIGO + efficiency
                + EnumColor.GREY + "x" + EnumColor.PINK + efficiencyMultiplier(level); // 3456=128x27
    }

}
