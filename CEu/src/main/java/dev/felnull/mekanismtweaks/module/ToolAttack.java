package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.module.mixin.mekasuit.AttackCooldown;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.MekanismDamageSource;
import mekanism.common.util.StorageUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.text.ITextComponent;

import java.util.ArrayList;
import java.util.List;

/** Automatic Attack's hits: the player's own at full strength with what is in hand, without wearing it out. */
public final class ToolAttack {

    private static final ThreadLocal<ToolAttack> current = new ThreadLocal<>();
    private static final int RESTED = 1 << 20; // Ticks since the last swing, for the attack of any speed.

    private boolean hit;

    private ToolAttack() {
    }

    /** Hits each of the hitboxes the times, through the time the target is invulnerable after a hit, for the energy of the hit that takes the most, as machines do several operations in a tick. */
    public static boolean attack(EntityPlayer player, Entity target, List<Entity> hitboxes, int times) {
        List<Charge> charges = new ArrayList<>();
        charges.add(new Charge(player.getHeldItemMainhand()));
        for (ItemStack stack : player.getArmorInventoryList()) charges.add(new Charge(stack));

        AttackCooldown cooldown = (AttackCooldown) player;
        int ticksSinceLastSwing = cooldown.nin$ticksSinceLastSwing();
        ToolAttack attack = new ToolAttack();
        current.set(attack);
        try {
            for (int i = 0; i < times * hitboxes.size() && AttackTarget.isAlive(target); i++) {
                target.hurtResistantTime = 0;
                cooldown.nin$ticksSinceLastSwing(RESTED);
                charges.forEach(Charge::restore);
                player.attackTargetEntityWithCurrentItem(hitboxes.get(i % hitboxes.size()));
                charges.forEach(Charge::measure);
            }
        } finally {
            current.remove();
            cooldown.nin$ticksSinceLastSwing(ticksSinceLastSwing);
            charges.forEach(Charge::pay);
        }
        return attack.hit;
    }

    public static boolean isAttacking() {
        return current.get() != null;
    }

    public static void measureHit(boolean hit) {
        if (isAttacking()) current.get().hit |= hit;
    }

    public static boolean spares(ItemStack stack, EntityLivingBase wielder) {
        return isAttacking() && stack == wielder.getHeldItemMainhand();
    }

    /** The player's own damage, but for telling of a death by Automatic Attack. */
    public static final class Source extends EntityDamageSource {

        public Source(EntityPlayer player) {
            super("player", player);
        }

        @Override
        public ITextComponent getDeathMessage(EntityLivingBase victim) {
            return MekanismDamageSource.SMARTATTACKDAMAGE.getDeathMessage(victim);
        }

    }

    /** What the hits take from an item. */
    private static final class Charge {

        private final IEnergyContainer container;
        private final double stored;
        private double most;

        private Charge(ItemStack stack) {
            container = StorageUtils.getEnergyContainer(stack, 0);
            stored = container == null ? 0 : container.getEnergy();
        }

        private void measure() {
            if (container != null) most = Math.max(most, stored - container.getEnergy());
        }

        private void restore() {
            leave(stored);
        }

        private void pay() {
            leave(stored - most);
        }

        private void leave(double energy) {
            if (container != null && container.getEnergy() != energy) container.setEnergy(energy);
        }

    }

}
