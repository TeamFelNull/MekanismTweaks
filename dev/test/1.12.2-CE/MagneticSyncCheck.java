// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.Magnet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTracker;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.SPacketEntity;
import net.minecraft.network.play.server.SPacketEntityTeleport;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.IntHashMap;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Sends a pulled item by the game's own tracker to a client whose ticks fall anywhere between the server's. */
public class MagneticSyncCheck {

    private static final List<Packet<?>> sent = new ArrayList<>();

    /** When the client ticks: between the tracker's packets and the magnet's, after both, or unevenly. */
    private enum Client {BETWEEN, AFTER, UNEVEN}

    public static void main(String[] args) throws Exception {
        GabaAnaCheck.initMinecraft();
        for (Client client : Client.values()) for (int units : new int[]{1, 4, 8}) for (double walk : new double[]{0, 0.2806}) for (int seenFrom = 0; seenFrom < 2; seenFrom++) follow(client, units, walk, seenFrom);
        MekanismTweaks.network = (Wire) GabaAnaCheck.unsafe.allocateInstance(Wire.class);
        for (double walk : new double[]{0.2158, 0.2806, 1.25}) {
            double others = own(walk, false), own = own(walk, true);
            GabaAnaCheck.check("The puller's own client keeps an item beside a player who moves " + walk + " a tick (off by up to " + own + " from one tick to the next, " + others + " by the server's positions alone)", own < 0.02 && others > walk / 2);
        }
        System.exit(GabaAnaCheck.fails == 0 ? 0 : 1);
    }

    private static void follow(Client client, int units, double walk, int seenFrom) throws Exception {
        IkistepCheck.CollisionWorld serverWorld = world(false), clientWorld = world(true);
        EntityItem item = new EntityItem(serverWorld, 1.5, 66, 8.5, new ItemStack(Items.DIAMOND)), seen = new EntityItem(clientWorld, 1.5, 66, 8.5, new ItemStack(Items.DIAMOND));
        EntityTrackerEntry entry = new EntityTrackerEntry(item, 64, 160, 20, true); // As EntityTracker.track.
        EntityPlayerMP watcher = (EntityPlayerMP) GabaAnaCheck.unsafe.allocateInstance(EntityPlayerMP.class);
        watcher.connection = (Connection) GabaAnaCheck.unsafe.allocateInstance(Connection.class);
        TrackerWorld tracking = (TrackerWorld) GabaAnaCheck.unsafe.allocateInstance(TrackerWorld.class);
        tracking.tracker = (EntityTracker) GabaAnaCheck.unsafe.allocateInstance(EntityTracker.class);
        set(World.class, "worldInfo", tracking, new WorldInfo(new NBTTagCompound()));
        IntHashMap<EntityTrackerEntry> entries = new IntHashMap<>();
        entries.addKey(item.getEntityId(), entry);
        set(EntityTracker.class, "trackedEntityHashTable", tracking.tracker, entries);
        FakePlayer player = (FakePlayer) GabaAnaCheck.unsafe.allocateInstance(FakePlayer.class);
        set(Entity.class, "rand", player, new Random(units));
        player.width = 0.6F;
        player.height = 1.8F;

        sent.clear();
        Random uneven = new Random(3);
        double farthest = 0;
        int apart = 0, longest = 0;
        for (int tick = 0; tick < 200; tick++) {
            item.onUpdate();
            if (tick == seenFrom) { // As EntityTrackerEntry.updatePlayerEntity: the spawn packet has the item where it is now.
                entry.trackingPlayers.add(watcher);
                EntityTracker.updateServerPosition(seen, item.posX, item.posY, item.posZ);
                seen.setPosition(item.posX, item.posY, item.posZ);
            }
            entry.updatePlayerList(Collections.emptyList());
            if (client == Client.BETWEEN) tick(seen);

            double x = 8.5 + walk * Math.min(tick, 20);
            player.posX = x;
            player.posY = 64;
            player.posZ = 8.5;
            player.setEntityBoundingBox(new AxisAlignedBB(x - 0.3, 64, 8.2, x + 0.3, 65.8, 8.8));
            player.ticksExisted++;
            tracking.setTotalWorldTime(tick);
            item.world = tracking;
            Magnet.pull(item, player, units);
            item.world = serverWorld;
            if (client == Client.AFTER) tick(seen);
            if (client == Client.UNEVEN) for (int times = tick < 60 ? uneven.nextInt(3) : 1; times > 0; times--) tick(seen);

            if (tick < 60 / units + 10) continue; // On its way.
            double away = item.getDistance(seen);
            farthest = Math.max(farthest, away);
            apart = away > 0.1 && tick > 30 + 60 / units ? apart + 1 : 0;
            longest = Math.max(longest, apart);
        }
        GabaAnaCheck.check(client + ", " + units + " units, walk " + walk + ", seen from tick " + seenFrom + ": the client's item is at the server's (up to " + farthest + " away, " + longest + " ticks in a row at rest)", longest <= 1);
    }

    /** How far an item midair moves in a client tick from beside the player who pulls it, whose client's ticks come unevenly between the server's. */
    private static double own(double walk, boolean told) throws Exception {
        IkistepCheck.CollisionWorld serverWorld = world(false), clientWorld = world(true);
        EntityItem item = new EntityItem(serverWorld, 1.5, 100, 8.5, new ItemStack(Items.DIAMOND)), seen = new EntityItem(clientWorld, 1.5, 100, 8.5, new ItemStack(Items.DIAMOND));
        seen.setEntityId(item.getEntityId());
        IntHashMap<Entity> byId = new IntHashMap<>();
        byId.addKey(seen.getEntityId(), seen);
        set(World.class, "entitiesById", clientWorld, byId);
        EntityTrackerEntry entry = new EntityTrackerEntry(item, 64, 160, 20, true);
        EntityPlayerMP watcher = (EntityPlayerMP) GabaAnaCheck.unsafe.allocateInstance(EntityPlayerMP.class);
        watcher.connection = (Connection) GabaAnaCheck.unsafe.allocateInstance(Connection.class);
        entry.trackingPlayers.add(watcher);
        TrackerWorld tracking = (TrackerWorld) GabaAnaCheck.unsafe.allocateInstance(TrackerWorld.class);
        tracking.tracker = (EntityTracker) GabaAnaCheck.unsafe.allocateInstance(EntityTracker.class);
        set(World.class, "worldInfo", tracking, new WorldInfo(new NBTTagCompound()));
        IntHashMap<EntityTrackerEntry> entries = new IntHashMap<>();
        entries.addKey(item.getEntityId(), entry);
        set(EntityTracker.class, "trackedEntityHashTable", tracking.tracker, entries);
        FakePlayer server = player(tracking), client = player(clientWorld);
        place(client, 2);

        sent.clear();
        Random uneven = new Random(3);
        double most = 0, before = 0;
        int early = 0;
        for (int tick = 0; tick < 200; tick++) {
            item.onUpdate();
            entry.updatePlayerList(Collections.emptyList());
            place(server, client.posX);
            server.ticksExisted++;
            tracking.setTotalWorldTime(tick);
            item.world = tracking;
            Magnet.pull(item, server, 8);
            item.world = serverWorld;
            if (told) Magnet.tick(server);
            int times = uneven.nextInt(5) > 0 ? 1 : early > 0 ? 0 : 2; // One tick in some ahead, then back.
            early += times - 1;
            for (; times > 0; times--) {
                place(client, client.posX + walk);
                client.ticksExisted++;
                clientWorld.setTotalWorldTime(clientWorld.getTotalWorldTime() + 1);
                receive(seen);
                Magnet.tick(client);
                seen.onUpdate();
                double off = seen.posX - client.posX;
                if (tick > 60) most = Math.max(most, Math.abs(off - before));
                before = off;
            }
        }
        return most;
    }

    private static FakePlayer player(World world) throws Exception {
        FakePlayer player = (FakePlayer) GabaAnaCheck.unsafe.allocateInstance(FakePlayer.class);
        player.world = world;
        player.setEntityId(1000000);
        player.width = 0.6F;
        player.height = 1.8F;
        return player;
    }

    private static void place(FakePlayer player, double x) {
        player.posX = x;
        player.posY = 100;
        player.posZ = 8.5;
        player.setEntityBoundingBox(new AxisAlignedBB(x - 0.3, 100, 8.2, x + 0.3, 101.8, 8.8));
    }

    /** Magnet's channel, from the server to the client at once. */
    static class Wire extends SimpleNetworkWrapper {

        Wire() {
            super("test");
        }

        @Override
        public void sendTo(IMessage message, EntityPlayerMP player) {
            ByteBuf buf = Unpooled.buffer();
            message.toBytes(buf);
            Magnet.Pulled received = new Magnet.Pulled();
            received.fromBytes(buf);
            received.onMessage(received, null);
        }

    }

    private static void tick(EntityItem seen) throws Exception {
        receive(seen);
        seen.onUpdate();
    }

    /** As the client's network handler, with MagneticMotion. */
    private static void receive(EntityItem seen) {
        for (Packet<?> packet : sent) {
            if (packet instanceof SPacketEntityVelocity) {
                if (Magnet.moves(seen)) continue;
                SPacketEntityVelocity velocity = (SPacketEntityVelocity) packet;
                seen.setVelocity(velocity.getMotionX() / 8000D, velocity.getMotionY() / 8000D, velocity.getMotionZ() / 8000D);
            } else if (packet instanceof SPacketEntityTeleport) {
                SPacketEntityTeleport to = (SPacketEntityTeleport) packet;
                EntityTracker.updateServerPosition(seen, to.getX(), to.getY(), to.getZ());
                if (Magnet.passed(seen, to.getX(), to.getY(), to.getZ())) continue;
                if (Math.abs(seen.posX - to.getX()) >= 0.03125 || Math.abs(seen.posY - to.getY()) >= 0.015625 || Math.abs(seen.posZ - to.getZ()) >= 0.03125) seen.setPosition(to.getX(), to.getY(), to.getZ());
            } else if (packet instanceof SPacketEntity.S15PacketEntityRelMove || packet instanceof SPacketEntity.S17PacketEntityLookMove) {
                SPacketEntity by = (SPacketEntity) packet;
                seen.serverPosX += by.getX();
                seen.serverPosY += by.getY();
                seen.serverPosZ += by.getZ();
                seen.setPosition(seen.serverPosX / 4096D, seen.serverPosY / 4096D, seen.serverPosZ / 4096D);
            }
        }
        sent.clear();
    }

    private static IkistepCheck.CollisionWorld world(boolean remote) throws Exception {
        IkistepCheck.CollisionWorld world = (IkistepCheck.CollisionWorld) GabaAnaCheck.unsafe.allocateInstance(IkistepCheck.CollisionWorld.class);
        world.initialize();
        set(World.class, "provider", world, new WorldProviderSurface());
        set(World.class, "profiler", world, new Profiler());
        set(World.class, "rand", world, new Random(5));
        set(World.class, "worldInfo", world, new WorldInfo(new NBTTagCompound()));
        GabaAnaCheck.unsafe.putBoolean(world, GabaAnaCheck.unsafe.objectFieldOffset(World.class.getDeclaredField("isRemote")), remote);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) world.put(x, 63, z, Blocks.STONE.getDefaultState());
        return world;
    }

    private static void set(Class<?> owner, String name, Object target, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        GabaAnaCheck.unsafe.putObject(target, GabaAnaCheck.unsafe.objectFieldOffset(field), value);
    }

    static class Connection extends NetHandlerPlayServer {

        Connection() {
            super(null, null, null);
        }

        @Override
        public void sendPacket(Packet<?> packet) {
            sent.add(packet);
        }

    }

    static class TrackerWorld extends WorldServer {

        EntityTracker tracker;

        TrackerWorld() {
            super(null, null, null, 0, null);
        }

        @Override
        public EntityTracker getEntityTracker() {
            return tracker;
        }

    }

}
