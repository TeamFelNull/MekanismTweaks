package dev.felnull.mekanismtweaks.enchant;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MixinPlugin;
import ganymedes01.etfuturum.ModEnchantments;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.DoubleConsumer;

/**
 * Robit's enchantments while it is placed, as its item had them. Each armor enchantment is on a stack in the armor slot it applies to, so vanilla reads it as on any
 * mob's armor (Protection in the damage before Robit turns it into energy, Thorns), and the rest on a stack in the held slot, which Robit neither uses nor shows:
 * Holding, Unbreaking, Efficiency (the furnace and the walking speed) and Mending, which act here.
 */
public final class Robit {

    /** Efficiency's walking speed, +20% a level as Speed and Haste, kept in the Robit's saved attributes. */
    private static final UUID EFFICIENCY_SPEED = UUID.fromString("7a4f2b3e-9c51-4d0a-8f6e-2b1c5d9e8a03");

    private Robit() {
    }

    /** Enchantments Robit takes besides those of Mekanism's equipment: armor's, which act through vanilla, and Efficiency, for its furnace. */
    public static boolean takes(Enchantment enchantment) {
        return MekanismTweaks.allowSuitableEnchantRobit && (slot(enchantment) != 0 || enchantment == Enchantment.efficiency);
    }

    /** The equipment slot: 0 the held item, 1 to 4 the armor from the feet up. */
    private static int slot(Enchantment enchantment) {
        if (enchantment == null || enchantment.type == null) return 0;
        switch (enchantment.type) {
            case armor: return 3; // As Protection, which applies to all armor, counted once.
            case armor_head: return 4;
            case armor_torso: return 3;
            case armor_legs: return 2;
            case armor_feet: return 1;
            default: return 0;
        }
    }

    /** Puts the item's enchantments on the placed Robit. */
    @SuppressWarnings("unchecked")
    public static void equip(EntityLiving robit, ItemStack item) {
        Map<Integer, Map<Integer, Integer>> bySlot = new TreeMap<>();
        ((Map<Integer, Integer>) EnchantmentHelper.getEnchantments(item)).forEach((id, level) -> bySlot.computeIfAbsent(slot(Enchantment.enchantmentsList[id]), slot -> new LinkedHashMap<>()).put(id, level));
        bySlot.forEach((slot, enchantments) -> {
            ItemStack carrier = new ItemStack(item.getItem());
            EnchantmentHelper.setEnchantments(enchantments, carrier);
            robit.setCurrentItemOrArmor(slot, carrier);
            robit.setEquipmentDropChance(slot, 0);
        });
        int efficiency = EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, item);
        if (efficiency > 0) robit.getEntityAttribute(SharedMonsterAttributes.movementSpeed).applyModifier(new AttributeModifier(EFFICIENCY_SPEED, "Robit Efficiency", 0.2 * efficiency, 2));
    }

    /** Gives the Robit's enchantments back to its item. */
    @SuppressWarnings("unchecked")
    public static void unequip(EntityLiving robit, ItemStack item) {
        Map<Integer, Integer> enchantments = new LinkedHashMap<>();
        for (int slot = 0; slot <= 4; slot++) {
            ItemStack carrier = robit.getEquipmentInSlot(slot);
            if (carrier != null) enchantments.putAll(EnchantmentHelper.getEnchantments(carrier));
        }
        EnchantmentHelper.setEnchantments(enchantments, item);
    }

    /** The stack of Robit's own enchantments, as Holding's, or null. */
    public static ItemStack enchantments(EntityLivingBase robit) {
        return robit.getHeldItem();
    }

    /** Whether Unbreaking spares energy Robit loses, walking or hurt. */
    public static boolean spares(EntityLivingBase robit) {
        return enchantments(robit) != null && EnchantmentEffect.negateDamage(enchantments(robit));
    }

    /**
     * Furnace
     */
    /** Robit's furnace, which Efficiency runs (level² + 2) furnace ticks a game tick, burning its fuel as fast, so a fuel item smelts as many items. */
    public interface Furnace {

        int nin$getBurnTime();

        void nin$setBurnTime(int ticks);

        int nin$getCookTime();

        void nin$setCookTime(int ticks);

        boolean nin$canSmelt();

        void nin$smelt();

        /** Burns a fuel item, giving its burn time, or 0 without one. */
        int nin$burnFuel();

    }

    public static int furnaceTicks(EntityLivingBase robit) {
        return EnchantmentEffect.efficiencyMultiplier(EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, enchantments(robit)));
    }

    /** The furnace ticks beyond the one Mekanism runs, as many at once as the fuel and the items allow. */
    public static void runFurnace(Furnace furnace, int ticks) {
        while (ticks > 0) {
            if (furnace.nin$getBurnTime() == 0 && furnace.nin$canSmelt()) furnace.nin$setBurnTime(furnace.nin$burnFuel());
            if (furnace.nin$getBurnTime() == 0 || !furnace.nin$canSmelt()) {
                furnace.nin$setBurnTime(Math.max(0, furnace.nin$getBurnTime() - ticks));
                furnace.nin$setCookTime(0);
                return;
            }
            int step = Math.min(ticks, Math.min(furnace.nin$getBurnTime(), 200 - furnace.nin$getCookTime()));
            furnace.nin$setBurnTime(furnace.nin$getBurnTime() - step);
            furnace.nin$setCookTime(furnace.nin$getCookTime() + step);
            ticks -= step;
            if (furnace.nin$getCookTime() >= 200) {
                furnace.nin$setCookTime(0);
                furnace.nin$smelt();
            }
        }
    }

    /**
     * Mending
     */
    /** Takes the experience orbs within reach into energy, as much as there is room for. */
    @SuppressWarnings("unchecked")
    public static void collectExperience(EntityLivingBase robit, double room, DoubleConsumer charge) {
        if (!MekanismTweaks.enableMending || !MixinPlugin.etfuturum || ModEnchantments.mending == null) return; // Et Futurum Requiem's, also off in its config.
        if (EnchantmentHelper.getEnchantmentLevel(ModEnchantments.mending.effectId, enchantments(robit)) == 0) return;
        for (EntityXPOrb orb : (List<EntityXPOrb>) robit.worldObj.getEntitiesWithinAABB(EntityXPOrb.class, robit.boundingBox.expand(1.5, 1.5, 1.5))) {
            int xp = (int) Math.min(orb.xpValue, room / MekanismTweaks.energyPerXp);
            if (xp <= 0 || orb.isDead) continue;
            charge.accept(xp * (double) MekanismTweaks.energyPerXp);
            room -= xp * (double) MekanismTweaks.energyPerXp;
            orb.xpValue -= xp;
            if (orb.xpValue <= 0) orb.setDead();
        }
    }

}
