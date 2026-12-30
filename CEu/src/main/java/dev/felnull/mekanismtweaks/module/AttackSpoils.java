package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.MinecraftUtil;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the Automatic Attack Unit kills or breaks leaves appears at the player, whatever mod's it is, with a tick's items and experience merged. */
public final class AttackSpoils {

    private static final ThreadLocal<EntityPlayer> attacker = new ThreadLocal<>();
    private static final Map<EntityPlayer, AtomicDisassemblerDrops> gathered = new HashMap<>();

    private AttackSpoils() {
    }

    public static boolean attack(EntityPlayer player, Entity target, BooleanSupplier attack) {
        boolean hit = bring(target instanceof EntityPlayer ? null : player, attack);
        if (target instanceof Victim && !AttackTarget.isAlive(target)) ((Victim) target).nin$killedBy(player);
        return hit;
    }

    /** Mobs leave experience at the end of their death. */
    public static void die(EntityLivingBase victim, EntityPlayer killer, Runnable update) {
        bring(victim instanceof EntityPlayer ? null : killer, () -> {
            update.run();
            return true;
        });
    }

    private static boolean bring(EntityPlayer player, BooleanSupplier action) {
        if (player == null || player.isDead) return action.getAsBoolean();
        EntityPlayer outer = attacker.get();
        attacker.set(player);
        try {
            return gathered.computeIfAbsent(player, AtomicDisassemblerDrops::at).gather(action);
        } finally {
            attacker.set(outer);
        }
    }

    /** Ends the attacks of a tick, or the deaths. */
    public static void leave() {
        List<AtomicDisassemblerDrops> drops = new ArrayList<>(gathered.values());
        gathered.clear();
        drops.forEach(AtomicDisassemblerDrops::flush);
    }

    public static void spawned(Entity entity) {
        EntityPlayer player = attacker.get();
        if (player != null && player.world == entity.world && MinecraftUtil.isPickedUp(entity)) entity.setPosition(player.posX, player.posY + 0.25, player.posZ);
    }

    public interface Victim {

        void nin$killedBy(EntityPlayer player);

    }

}
