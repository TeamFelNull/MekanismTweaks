package dev.felnull.mekanismtweaks.module;

import mekanism.common.entity.EntityRobit;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.IAnimals;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.registry.IThrowableEntity;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * What an entity is to the Automatic Attack Unit's settings. Pets and shots are as their owners.
 */
public enum AttackTarget {

    NEVER, PLAYER, HOSTILE, NEUTRAL,
    PROVOKED, // Seen neutral before it went for the player, and both to the settings.
    FRIENDLY, OTHER, NONLIVING;

    private static final String SEEN_NEUTRAL = "MekanismTweaksSeenNeutral";

    public static AttackTarget of(Entity entity, EntityPlayer player) {
        UUID owner = ownerId(entity);
        if (owner != null) return owner.equals(player.getUniqueID()) ? NEVER : PLAYER;
        if (isShot(entity)) {
            Entity shooter = shooter(entity);
            return shooter == null ? HOSTILE : of(shooter, player);
        }

        if (entity == player || entity == player.getLowestRidingEntity()) return NEVER;
        if (entity instanceof EntityPlayer) return entity instanceof FakePlayer ? NEVER : PLAYER;
        if (!(entity instanceof EntityLivingBase)) return entity instanceof MultiPartEntityPart ? NEVER : NONLIVING; // Parts are hit with the whole.
        if (!(entity instanceof IAnimals)) return OTHER; // Which every IMob is.

        MobTemper temper = entity instanceof EntityLiving ? MobTemper.of((EntityLiving) entity, player) : MobTemper.PEACEFUL;
        if (entity instanceof IMob ? temper == MobTemper.CALM : temper == MobTemper.CALM || temper == MobTemper.DEFENSIVE) {
            entity.getEntityData().setBoolean(SEEN_NEUTRAL, true);
            return NEUTRAL;
        }
        if (temper == MobTemper.PEACEFUL && !(entity instanceof IMob)) return FRIENDLY;
        return entity.getEntityData().getBoolean(SEEN_NEUTRAL) ? PROVOKED : HOSTILE;
    }

    /** By its health, as some answer isEntityAlive otherwise: a Target Dummy never and a Chaos Guardian's crystal still when broken. */
    public static boolean isAlive(Entity entity) {
        return !entity.isDead && (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) entity).getHealth() > 0);
    }

    /** A pet's, known even while the owner is away. */
    @Nullable
    private static UUID ownerId(Entity entity) {
        if (entity instanceof IEntityOwnable) return ((IEntityOwnable) entity).getOwnerId();
        if (entity instanceof AbstractHorse) return ((AbstractHorse) entity).getOwnerUniqueId();
        return entity instanceof EntityRobit ? ((EntityRobit) entity).getOwnerUUID() : null;
    }

    public static boolean isShot(Entity entity) {
        return entity instanceof EntityThrowable || entity instanceof EntityFireball || entity instanceof IThrowableEntity || entity instanceof Shot;
    }

    @Nullable
    private static Entity shooter(Entity shot) {
        if (shot instanceof Shot) return ((Shot) shot).nin$shooter();
        if (shot instanceof EntityThrowable) return ((EntityThrowable) shot).getThrower();
        return shot instanceof EntityFireball ? ((EntityFireball) shot).shootingEntity : ((IThrowableEntity) shot).getThrower();
    }

    /** The entity itself where the cursor finds it, or else its parts within the area, as the Ender Dragon's. */
    public static List<Entity> hitboxes(Entity entity, AxisAlignedBB area) {
        if (entity.canBeCollidedWith() || entity.getParts() == null) return Collections.singletonList(entity);
        return Arrays.stream(entity.getParts()).filter(part -> part.canBeCollidedWith() && part.getEntityBoundingBox().intersects(area)).collect(Collectors.toList());
    }

    /** What is shot without telling by whom as Forge has mods' projectiles do. */
    public interface Shot {

        @Nullable
        Entity nin$shooter();

    }

}
