import dev.felnull.mekanismtweaks.module.Magnet;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;

/** Moves dropped items by their own update toward a player over real collision. */
public class MagneticPullCheck {

    private static final double WALK = 0.2806; // A sprint's blocks per tick.
    private static IkistepCheck.CollisionWorld world;
    private static Magnet magnet;

    public static void main(String[] args) throws Exception {
        GabaAnaCheck.initMinecraft();
        for (int units : new int[]{1, 2, 4, 8, Integer.MAX_VALUE}) {
            double range = Math.min(10, ModuleEffect.entityRange(units));
            check(units + " units bring an item from " + range + " blocks in about a second", median(range, 0, false, units), 26);

            check(units + " units bring an item up a step", median(6, 1, true, units), (int) Math.ceil(14 / (0.1 * units)) + 10);
            check(units + " units bring an item over a block to the same floor", median(6, 1, false, units), (int) Math.ceil(24 / (0.1 * units)) + 40);

            flat();
            FakePlayer player = player(2.5, 64, 8.5, 3);
            EntityItem item = item(2.5, 64, 8.5);
            double farthest = 0, slowest = 1;
            for (int tick = 0; tick < 36; tick++) {
                double before = item.posX;
                tick(item, player, units, WALK);
                if (tick < 10) continue; // Up to the player's speed.
                farthest = Math.max(farthest, Math.abs(player.posX - item.posX));
                slowest = Math.min(slowest, item.posX - before);
            }
            GabaAnaCheck.check(units + " units keep an item with a sprinting player, every tick (up to " + farthest + " away, at least " + slowest + " a tick)", farthest < 0.05 && slowest > WALK - 0.05);
        }
        check("8 units bring an item over a wall of 2 blocks", median(6, 2, false, 8), 80);

        flat();
        FakePlayer player = player(12.5, 64, 8.5, 4);
        EntityItem item = item(2.5, 64, 8.5);
        double start = item.posX;
        for (int tick = 0; tick < 60; tick++) tick(item, player, 1, 0);
        double speed = (item.posX - start) / 60;
        GabaAnaCheck.check("A still player's magnet pulls at up to its full speed (" + speed + ")", speed > 0.07 && speed <= 0.1);

        flat();
        player = player(2.5, 70, 8.5, 7);
        item = item(2.5, 70, 8.5);
        double back = 0, most = 0;
        for (int tick = 0; tick < 36; tick++) { // Two moves in one tick and none in the next, as the client's ticks fall between the server's.
            double before = item.posX;
            tick(item, player, 8, tick % 2 * 2 * WALK);
            if (tick <= 10) continue; // Its own random speed as it is dropped goes away.
            back = Math.max(back, before - item.posX);
            most = Math.max(most, Math.abs(item.posX - before - WALK));
        }
        GabaAnaCheck.check("An item never goes back while the player's moves come unevenly (" + back + "), and evens them out (off by up to " + most + " a tick, the player by " + WALK + ")", back < 1e-9 && most < 0.7 * WALK);

        flat();
        player = player(2.5, 70, 8.5, 9);
        item = item(2.5, 70, 8.5);
        for (int tick = 0; tick < 30; tick++) tick(item, player, 8, WALK);
        double past = 0;
        int settled = 0;
        for (int tick = 1; tick <= 40; tick++) {
            tick(item, player, 8, 0);
            past = Math.max(past, item.posX - player.posX);
            if (Math.abs(item.posX - player.posX) > 0.05) settled = tick;
        }
        GabaAnaCheck.check("An item passes a player who stops sprinting by little, and comes back at once (" + past + " past, " + settled + " ticks)", past < 0.25 && settled <= 8);

        flat();
        player = player(2.5, 70, 8.5, 8);
        item = item(8.5, 70, 8.5);
        double farthestAhead = 0;
        for (int tick = 0; tick < 36; tick++) {
            tick(item, player, 1, WALK);
            farthestAhead = Math.max(farthestAhead, item.posX - 8.5);
            if (item.getEntityBoundingBox().intersects(player.getEntityBoundingBox())) break;
        }
        GabaAnaCheck.check("An item ahead of the player comes to meet them (" + farthestAhead + ")", farthestAhead <= 0);

        flat();
        checkClient("beside a walking player", 64, 0.2158);
        flat();
        checkClient("beside a sprinting player", 64, WALK);
        flat();
        checkClient("with a hovering player", 70, 0);
        System.exit(GabaAnaCheck.fails == 0 ? 0 : 1);
    }

    /** The client's item, which moves by the velocity sent as it is set. */
    private static void checkClient(String name, double y, double walk) throws Exception {
        FakePlayer player = player(2.5, y, 8.5, 6);
        EntityItem item = item(2.5, y, 8.5), seen = item(2.5, y, 8.5);
        double farthest = 0;
        for (int tick = 0; tick < 36; tick++) {
            place(player, player.posX + walk, player.posY, player.posZ);
            player.ticksExisted++;
            steer(item, player, 1);
            seen.motionX = (int) (item.motionX * 8000) / 8000D; // As SPacketEntityVelocity.
            seen.motionY = (int) (item.motionY * 8000) / 8000D;
            seen.motionZ = (int) (item.motionZ * 8000) / 8000D;
            item.onUpdate();
            seen.onUpdate();
            farthest = Math.max(farthest, item.getDistance(seen));
        }
        GabaAnaCheck.check("The client sees an item " + name + " where it is without its position sent (up to " + farthest + " away)", farthest < 0.02);
    }

    private static void steer(Entity entity, FakePlayer player, int units) throws Exception {
        world.setTotalWorldTime(world.getTotalWorldTime() + 1);
        Method steer = Magnet.class.getDeclaredMethod("steer", Entity.class, EntityPlayer.class, int.class); // Magnet.pull also sends the velocity.
        steer.setAccessible(true);
        steer.invoke(magnet, entity, player, units);
    }

    private static void check(String name, int ticks, int limit) {
        GabaAnaCheck.check(name + " (" + ticks + " ticks)", ticks >= 0 && ticks <= limit);
    }

    /** Of 21 tries, from the player's side, over a wall in the middle or onto one as wide as the player's floor. */
    private static int median(double distance, int wall, boolean onto, int units) throws Exception {
        int[] ticks = new int[21];
        for (int seed = 0; seed < ticks.length; seed++) {
            flat();
            for (int x = 9; x < (onto ? 16 : 10); x++) for (int y = 64; y < 64 + wall; y++) for (int z = 0; z < 16; z++) world.put(x, y, z, Blocks.STONE.getDefaultState());
            int taken = ticksToTouch(item(12.5 - distance, 64, 8.5), player(12.5, onto ? 64 + wall : 64, 8.5, seed), units, 0);
            ticks[seed] = taken < 0 ? Integer.MAX_VALUE : taken;
        }
        java.util.Arrays.sort(ticks);
        return ticks[ticks.length / 2];
    }

    private static int ticksToTouch(EntityItem item, FakePlayer player, int units, double walk) throws Exception {
        for (int tick = 1; tick <= 300; tick++) {
            tick(item, player, units, walk);
            if (item.getEntityBoundingBox().intersects(player.getEntityBoundingBox())) return tick;
        }
        return -1;
    }

    private static void tick(EntityItem item, FakePlayer player, int units, double walk) throws Exception {
        place(player, player.posX + walk, player.posY, player.posZ);
        player.ticksExisted++;
        steer(item, player, units);
        item.onUpdate();
    }

    private static void flat() throws Exception {
        world = (IkistepCheck.CollisionWorld) GabaAnaCheck.unsafe.allocateInstance(IkistepCheck.CollisionWorld.class);
        world.initialize();
        set(World.class, "provider", world, new WorldProviderSurface());
        set(World.class, "profiler", world, new Profiler());
        set(World.class, "rand", world, new Random(5));
        set(World.class, "worldInfo", world, new WorldInfo(new NBTTagCompound()));
        magnet = new Magnet();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) world.put(x, 63, z, Blocks.STONE.getDefaultState());
    }

    private static EntityItem item(double x, double y, double z) {
        return new EntityItem(world, x, y, z, new ItemStack(Items.DIAMOND));
    }

    private static FakePlayer player(double x, double y, double z, long seed) throws Exception {
        FakePlayer player = (FakePlayer) GabaAnaCheck.unsafe.allocateInstance(FakePlayer.class);
        set(Entity.class, "rand", player, new Random(seed));
        player.width = 0.6F;
        player.height = 1.8F;
        place(player, x, y, z);
        return player;
    }

    private static void place(FakePlayer player, double x, double y, double z) {
        player.posX = x;
        player.posY = y;
        player.posZ = z;
        player.setEntityBoundingBox(new AxisAlignedBB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3));
    }

    private static void set(Class<?> owner, String name, Object target, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        GabaAnaCheck.unsafe.putObject(target, GabaAnaCheck.unsafe.objectFieldOffset(field), value);
    }

}
