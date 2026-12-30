// devtest: with Mixins

import dev.felnull.mekanismtweaks.module.AttackSpoils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.FakePlayer;
import thaumcraft.common.entities.EntityFollowingItem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** What a mob killed by the Automatic Attack Unit leaves, of the game's, of Thaumcraft's vis crystals and of no known kind, by the way every entity spawns. */
public class AttackSpoilsCheck extends Machines {

    static class Field extends TestWorld {

        List<Entity> spawned;
        GameRules rules;

        Chunk chunk;

        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) { return true; }
        @Override public Chunk getChunk(int x, int z) { return chunk; }
        @Override public GameRules getGameRules() { return rules; }
        @Override public void onEntityAdded(Entity entity) { spawned.add(entity); }

        static Field create() throws Exception {
            Field world = (Field) unsafe.allocateInstance(Field.class);
            world.spawned = new ArrayList<>();
            world.rules = new GameRules();
            world.chunk = (Chunk) unsafe.allocateInstance(Ground.class);
            set(World.class, "rand", world, new Random(1));
            set(World.class, "eventListeners", world, new ArrayList<>());
            set(World.class, "loadedEntityList", world, new ArrayList<>());
            set(World.class, "profiler", world, new Profiler());
            set(World.class, "provider", world, new WorldProviderSurface());
            return world;
        }

    }

    static class Ground extends Chunk {

        Ground() { super(null, 0, 0); }

        @Override public void addEntity(Entity entity) { }

    }

    /** As another mod's orb of something a player gathers by touch. */
    static class Orb extends Entity {

        Orb(World world) { super(world); }

        @Override protected void entityInit() { }
        @Override protected void readEntityFromNBT(NBTTagCompound compound) { }
        @Override protected void writeEntityToNBT(NBTTagCompound compound) { }
        @Override public void onCollideWithPlayer(EntityPlayer player) { }

    }

    static class Victim extends EntityZombie {

        Victim(World world) { super(world); }

        @Override protected void initEntityAI() { }
        @Override protected int getExperiencePoints(EntityPlayer player) { return 5; }
        @Override public boolean isWet() { return false; }
        @Override public boolean isBurning() { return false; }

        void decay() {
            deathTime = 19;
            recentlyHit = 60;
            onEntityUpdate();
        }

    }

    static class Killer extends FakePlayer {

        Killer() { super(null, null); }

    }

    private static final Vec3d PLACE = new Vec3d(40, 70, -30);
    private static Field world;

    public static void main(String[] args) throws Exception {
        setUp();
        world = Field.create();
        Killer player = (Killer) unsafe.allocateInstance(Killer.class);
        player.world = world;
        player.posX = 1;
        player.posY = 64;
        player.posZ = 2;

        Victim victim = victim();
        List<Entity> left = left(), others = Arrays.asList(place(new EntityTNTPrimed(world)), place(new Victim(world)), place(new EntityTippedArrow(world)));
        AttackSpoils.attack(player, victim, () -> {
            left.forEach(world::spawnEntity);
            others.forEach(world::spawnEntity);
            victim.setHealth(0);
            return true;
        });
        Victim next = victim();
        AttackSpoils.attack(player, next, () -> {
            for (int i = 0; i < 70; i++) world.spawnEntity(new EntityItem(world, PLACE.x, PLACE.y, PLACE.z, new ItemStack(Items.DIAMOND)));
            world.spawnEntity(new EntityItem(world, PLACE.x, PLACE.y, PLACE.z, new ItemStack(Items.APPLE)));
            next.setHealth(0);
            return true;
        });
        check("Items and experience wait for the end of the attacks", world.spawned.stream().noneMatch(entity -> entity instanceof EntityItem || entity.getClass() == EntityXPOrb.class));
        AttackSpoils.leave();
        List<Integer> diamonds = new ArrayList<>();
        for (Entity entity : world.spawned) if (entity.getClass() == EntityItem.class && ((EntityItem) entity).getItem().getItem() == Items.DIAMOND) diamonds.add(((EntityItem) entity).getItem().getCount());
        check("The 71 diamonds of two targets come in stacks of " + diamonds, diamonds.size() == 2 && diamonds.stream().mapToInt(count -> count).sum() == 71);
        check("All that is left appears at the player", world.spawned.stream().filter(entity -> !others.contains(entity)).allMatch(entity -> isAt(entity, player)));
        for (Entity entity : left.subList(1, left.size())) check(entity.getClass().getName() + " appears at the player", isAt(entity, player));
        for (Entity entity : others) check(entity.getClass().getSimpleName() + " stays where it is", isAt(entity, null));

        world.spawned.clear();
        victim.decay();
        next.decay();
        AttackSpoils.leave();
        int experience = 0;
        for (Entity orb : world.spawned) experience += ((EntityXPOrb) orb).getXpValue();
        check("The 10 experience of both deaths comes together as " + world.spawned.size() + " orbs", experience == 10 && world.spawned.size() == 2 && world.spawned.stream().allMatch(orb -> orb instanceof EntityXPOrb && isAt(orb, player)));

        world.spawned.clear();
        Victim another = victim();
        another.setHealth(0);
        another.decay();
        left().forEach(world::spawnEntity);
        check("What dies otherwise leaves all where it is", world.spawned.size() > 4 && world.spawned.stream().allMatch(entity -> isAt(entity, null)));

        world.spawned.clear();
        Victim survivor = victim();
        AttackSpoils.attack(player, survivor, () -> true);
        survivor.setHealth(0);
        survivor.decay();
        check("So does what the attack left alive", world.spawned.stream().allMatch(entity -> isAt(entity, null)));
        System.exit(fails == 0 ? 0 : 1);
    }

    private static List<Entity> left() {
        ItemStack stack = new ItemStack(Items.DIAMOND);
        return Arrays.asList(new EntityItem(world, PLACE.x, PLACE.y, PLACE.z, stack), new EntityXPOrb(world, PLACE.x, PLACE.y, PLACE.z, 3),
                new EntityFollowingItem(world, PLACE.x, PLACE.y, PLACE.z, stack), place(new Orb(world)));
    }

    private static Victim victim() {
        return (Victim) place(new Victim(world));
    }

    private static Entity place(Entity entity) {
        entity.setPosition(PLACE.x, PLACE.y, PLACE.z);
        return entity;
    }

    private static boolean isAt(Entity entity, EntityPlayer player) {
        return entity.getDistanceSq(player == null ? PLACE.x : player.posX, player == null ? PLACE.y : player.posY + 0.25, player == null ? PLACE.z : player.posZ) < 1e-6;
    }

}
