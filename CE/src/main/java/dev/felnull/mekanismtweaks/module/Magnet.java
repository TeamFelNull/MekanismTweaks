package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MinecraftUtil;
import dev.felnull.mekanismtweaks.module.mixin.TrackedEntities;
import dev.felnull.mekanismtweaks.module.mixin.TrackedPosition;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTracker;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.WeakHashMap;

/**
 * Magnetic Attraction's pull. The server moves what it pulls, and so does the client of the player it goes to, as both move vanilla's experience orbs: what the server sends reaches
 * some of the client's ticks twice and others not at all, which would throw what follows the player a step back and forth.
 */
public class Magnet {

    private static final Magnet server = new Magnet(), client = new Magnet(); // Apart, as an entity equals the other side's.

    /**
     * Motion
     */
    private static final double PULL = 0.05; // Blocks per tick per block of the range, which it covers in a second.
    private static final double CHASE = 0.5; // The speed wanted per block off: 6% past the target and back, sooner than it would settle without passing it.
    private static final double BRAKE = 0.6; // How much of the way to the speed wanted each tick goes, as a wither's.
    private static final double GRAVITY = 0.04; // An item's, which falls before it moves.

    private final Map<EntityPlayer, PlayerStep> steps = new WeakHashMap<>();
    private final Map<Entity, Aim> aims = new WeakHashMap<>();

    /**
     * Speeds the entity up to a point drifting around the middle of the player's body, for steps and obstacles not to hold it, then to the feet once the player touches it, now or where
     * the player stood a tick ago. Straight there as the player sees it, at most as fast as the units pull plus as the player moves.
     */
    void steer(Entity entity, EntityPlayer player, int units) {
        PlayerStep step = steps.computeIfAbsent(player, key -> new PlayerStep());
        step.update(player);
        double x = player.posX - step.x - entity.posX, y = player.posY - step.y - entity.posY, z = player.posZ - step.z - entity.posZ;
        if (!entity.getEntityBoundingBox().intersects(player.getEntityBoundingBox().grow(1, 0.5, 1).expand(-step.x, -step.y, -step.z))) {
            Aim aim = aims.computeIfAbsent(entity, key -> new Aim());
            aim.update(entity);
            double half = player.height / 2;
            x += half * aim.x;
            y += half * (1 + aim.y);
            z += half * aim.z;
        }

        double distance = Math.max(1e-9, Math.sqrt(x * x + y * y + z * z));
        double pull = PULL * ModuleEffect.entityRange(units), along = (step.x * x + step.y * y + step.z * z) / distance;
        double fastest = Math.sqrt(along * along + pull * pull + 2 * pull * Math.sqrt(step.x * step.x + step.y * step.y + step.z * step.z)) - along; // With the player's step, as fast as both.
        double share = Math.min(CHASE, fastest / distance);
        entity.motionX += BRAKE * (step.x + share * x - entity.motionX);
        entity.motionY += BRAKE * (step.y + share * y - entity.motionY) + GRAVITY;
        entity.motionZ += BRAKE * (step.z + share * z - entity.motionZ);
    }

    /**
     * How far the player goes a tick, which the server's player does not keep: its motion is not the client's, and its previous position is already the current one.
     * Followed as the brake does, as the client's moves reach some of the server's ticks twice and others not at all.
     */
    private static final class PlayerStep {

        private static final double TELEPORT = 10; // The server takes no longer step from a player either.

        private int tick;
        private double posX, posY, posZ;
        private double x, y, z;

        void update(EntityPlayer player) {
            if (tick == player.ticksExisted) return;
            double movedX = player.posX - posX, movedY = player.posY - posY, movedZ = player.posZ - posZ;
            if (tick != player.ticksExisted - 1 || movedX * movedX + movedY * movedY + movedZ * movedZ > TELEPORT * TELEPORT) {
                x = y = z = 0;
            } else {
                x += BRAKE * (movedX - x);
                y += BRAKE * (movedY - y);
                z += BRAKE * (movedZ - z);
            }
            tick = player.ticksExisted;
            posX = player.posX;
            posY = player.posY;
            posZ = player.posZ;
        }

    }

    /** A normally distributed point of deviation 1 that drifts, the same on both sides, as the entity's ID and the world's time decide each tick's part. */
    private static final class Aim {

        private static final double KEPT = 0.8, NEW = Math.sqrt(1 - KEPT * KEPT); // Which keep the deviation.
        private static final int FORGOTTEN = 20; // Ticks after which a part hardly counts.

        private long time = Long.MIN_VALUE;
        private double x, y, z;

        void update(Entity entity) {
            long now = entity.world.getTotalWorldTime();
            if (now < time || now - FORGOTTEN > time) {
                time = now - FORGOTTEN;
                x = y = z = 0;
            }
            while (time < now) {
                time++;
                Random random = new Random(new SplittableRandom(((long) entity.getEntityId() << 32) + time).nextLong()); // Mixed, as Random starts alike from seeds next to each other.
                x = KEPT * x + NEW * random.nextGaussian();
                y = KEPT * y + NEW * random.nextGaussian();
                z = KEPT * z + NEW * random.nextGaussian();
            }
        }

    }

    /**
     * Server
     */
    private final Map<EntityPlayer, Pulled> pulled = new WeakHashMap<>(); // To tell the player at the end of the tick.

    public static void pull(Entity entity, EntityPlayer player, int units) {
        server.steer(entity, player, units);
        Pulled told = server.pulled.computeIfAbsent(player, key -> new Pulled());
        told.units = units;
        told.entities.add(entity.getEntityId());

        EntityTracker tracker = ((WorldServer) entity.world).getEntityTracker();
        tracker.sendToTracking(entity, new SPacketEntityVelocity(entity)); // Now, as the tracker sends what friction and gravity leave after the move, while the next move starts from another velocity again.
        entity.isAirBorne = true; // For the tracker to send where it is after each move, not once in 20 ticks: at these speeds a tick more or less on the client is blocks away.
        EntityTrackerEntry entry = ((TrackedEntities) tracker).nin$entries().lookup(entity.getEntityId());
        if (entry != null) ((TrackedPosition) entry).nin$ticksSinceTeleport(400); // As a position, not a move from the last: a client that starts to see it as it moves counts that move twice, and stays off by it.
    }

    /** What a player gathers by touch besides items, which the unit itself looks for: experience and other mods' orbs. */
    public static boolean isOrb(Entity entity) {
        return !entity.isDead && !(entity instanceof EntityItem) && MinecraftUtil.isPickedUp(entity) && !(entity instanceof EntityXPOrb && ((EntityXPOrb) entity).delayBeforeCanPickup != 0);
    }

    public static void pullOrb(Entity orb, EntityPlayer player, int units) {
        if (!orb.getEntityBoundingBox().intersects(player.getEntityBoundingBox())) {
            pull(orb, player, units);
            return;
        }
        int cooldown = player.xpCooldown;
        player.xpCooldown = 0;
        try {
            orb.onCollideWithPlayer(player);
        } finally {
            player.xpCooldown = cooldown;
        }
    }

    /** At the end of each player's tick, on both sides. */
    public static void tick(EntityPlayer player) {
        if (player.world.isRemote) {
            client.move(player);
            return;
        }
        Pulled told = server.pulled.remove(player);
        if (told == null) return;
        told.player = player.getEntityId();
        MekanismTweaks.network.sendTo(told, (EntityPlayerMP) player);
        if (!told.entities.isEmpty()) server.pulled.put(player, new Pulled()); // Tells that nothing is pulled any longer, once.
    }

    /**
     * Client
     */
    private static final int REMEMBERED = 20; // Ticks for the server's positions to come late by.
    private static volatile Pulled told = new Pulled();

    private final Map<Integer, Deque<double[]>> paths = new HashMap<>(); // Where those the client moves were.
    private Pulled heard = told;
    private int silence;

    private void move(EntityPlayer player) {
        Pulled told = Magnet.told;
        if (told.player != player.getEntityId()) return;
        silence = told == heard ? silence + 1 : 0;
        heard = told;
        if (silence > REMEMBERED) paths.clear();
        else paths.keySet().retainAll(told.entities);
        if (silence > REMEMBERED) return;

        for (int id : told.entities) {
            Entity entity = player.world.getEntityByID(id);
            if (entity == null) continue;
            steer(entity, player, told.units);
            Deque<double[]> path = paths.computeIfAbsent(id, key -> new ArrayDeque<>());
            path.addLast(new double[]{entity.posX, entity.posY, entity.posZ});
            if (path.size() > REMEMBERED) path.removeFirst();
        }
    }

    /** Whether this client moves the entity itself. */
    public static boolean moves(Entity entity) {
        return client.paths.containsKey(entity.getEntityId());
    }

    /** Whether it does and came by the server's position. Where it did not, it goes on from there. */
    public static boolean passed(Entity entity, double x, double y, double z) {
        Deque<double[]> path = client.paths.get(entity.getEntityId());
        if (path == null) return false;
        double near = 1 + Math.sqrt(entity.motionX * entity.motionX + entity.motionY * entity.motionY + entity.motionZ * entity.motionZ);
        for (double[] at : path) if ((at[0] - x) * (at[0] - x) + (at[1] - y) * (at[1] - y) + (at[2] - z) * (at[2] - z) < near * near) return true;
        path.clear();
        path.addLast(new double[]{x, y, z});
        return false;
    }

    /** What the server pulls to the player in a tick. */
    public static class Pulled implements IMessage, IMessageHandler<Pulled, IMessage> {

        private int player = -1, units;
        private final Set<Integer> entities = new LinkedHashSet<>();

        @Override
        public void fromBytes(ByteBuf buf) {
            player = buf.readInt();
            units = buf.readInt();
            while (buf.isReadable()) entities.add(buf.readInt());
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(player);
            buf.writeInt(units);
            for (int entity : entities) buf.writeInt(entity);
        }

        @Override
        public IMessage onMessage(Pulled message, MessageContext context) {
            told = message;
            return null;
        }

    }

}
