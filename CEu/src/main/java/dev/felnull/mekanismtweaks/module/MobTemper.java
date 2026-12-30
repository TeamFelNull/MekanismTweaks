package dev.felnull.mekanismtweaks.module;

import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;

import javax.annotation.Nullable;

/** How a mob takes players as it is now, which only its AI tells: asked as if it had found the player, it goes for them or, as a calm Zombie Pigman, does not. */
public enum MobTemper {

    AGGRESSIVE,
    CALM, // Goes for players only at times, as once angry, and fights back.
    DEFENSIVE, // Only fights back.
    PEACEFUL;

    private static EntityPlayer found; // Whom a search for players finds while a mob is asked, on the server's thread as all their AI.

    public static MobTemper of(EntityLiving mob, EntityPlayer player) {
        if (mob.getAttackTarget() == player) return AGGRESSIVE;
        boolean seeks = false, fightsBack = false;
        found = player;
        try {
            for (EntityAITaskEntry task : mob.targetTasks.taskEntries) {
                fightsBack |= task.action instanceof EntityAIHurtByTarget;
                if (!(task.action instanceof PlayerSeeker) || !((PlayerSeeker) task.action).nin$seeksPlayers()) continue;
                if (task.using || task.action.shouldExecute()) return AGGRESSIVE; // Not asked while at work, as it would forget whom it is after.
                seeks = true;
            }
        } finally {
            found = null;
        }
        return !fightsBack ? PEACEFUL : seeks ? CALM : DEFENSIVE;
    }

    @Nullable
    public static EntityPlayer found() {
        return found;
    }

    /** An AI that targets the nearest of a class. */
    public interface PlayerSeeker {

        boolean nin$seeksPlayers();

    }

}
