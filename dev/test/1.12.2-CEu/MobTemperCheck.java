// devtest: with Mixins

import com.google.common.base.Predicate;
import dev.felnull.mekanismtweaks.module.AttackTarget;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import moremekasuitmodules.common.MekaSuitMoreModules;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.util.FakePlayer;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Which kind of target mobs are, by the AI they really have. */
public class MobTemperCheck extends Machines {

    /** As dark as it is told. */
    static class Lit extends TestWorld {

        float brightness;
        List<Entity> mobs = new ArrayList<>();

        @Override public float getLightBrightness(BlockPos pos) { return brightness; }
        @Override public boolean isBlockLoaded(BlockPos pos) { return true; }
        @Override public EnumDifficulty getDifficulty() { return EnumDifficulty.NORMAL; }
        @Override public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB box, Predicate<? super T> filter) {
            List<T> found = new ArrayList<>();
            if (mobs != null) for (Entity mob : mobs) if (type.isInstance(mob)) found.add(type.cast(mob));
            return found;
        }

    }

    static class Seen extends FakePlayer {

        Entity vehicle;
        ItemStack helmet = ItemStack.EMPTY;

        Seen() { super(null, null); }

        @Override public UUID getUniqueID() { return new UUID(0, 1); }
        @Override public Team getTeam() { return null; }
        @Override public boolean isCreative() { return false; }
        @Override public boolean isSpectator() { return false; }
        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return slot == EntityEquipmentSlot.HEAD && helmet != null ? helmet : ItemStack.EMPTY; }
        @Override public boolean isRiding() { return vehicle != null; }
        @Override public Entity getRidingEntity() { return vehicle; }

    }

    private static Lit world;
    private static Seen player;

    public static void main(String[] args) throws Exception {
        setUp();
        world = (Lit) unsafe.allocateInstance(Lit.class);
        set(World.class, "provider", world, new WorldProviderSurface());
        set(World.class, "rand", world, new Random(1));
        set(World.class, "worldInfo", world, unsafe.allocateInstance(WorldInfo.class));
        player = (Seen) unsafe.allocateInstance(Seen.class);
        player.world = world;
        player.capabilities = new PlayerCapabilities();
        player.capabilities.disableDamage = true; // Not to be found by the search itself.
        set(World.class, "worldScoreboard", world, new Scoreboard());
        set(World.class, "playerEntities", world, Collections.<EntityPlayer>singletonList(player));

        String vanilla = "net.minecraft.entity.";
        for (String name : new String[]{"monster.EntityZombie", "monster.EntitySkeleton", "monster.EntityCreeper", "monster.EntityEnderman", "monster.EntityShulker", "monster.EntityGuardian", "monster.EntityWitch", "monster.EntityBlaze",
                "monster.EntityGhast", "monster.EntitySlime", "monster.EntityEndermite", "monster.EntityVindicator", "monster.EntityVex", "monster.EntitySilverfish", "boss.EntityWither", "monster.EntityHusk"})
            is(vanilla + name, "HOSTILE");
        for (String name : new String[]{"monster.EntityPigZombie", "monster.EntityIronGolem", "passive.EntityWolf", "monster.EntityPolarBear", "passive.EntityLlama"}) is(vanilla + name, "NEUTRAL");
        for (String name : new String[]{"passive.EntityCow", "passive.EntityVillager", "passive.EntityOcelot", "monster.EntitySnowman", "passive.EntityBat", "passive.EntityChicken"}) is(vanilla + name, "FRIENDLY");
        for (float light : new float[]{0, 1}) {
            world.brightness = light;
            is(vanilla + "monster.EntitySpider", light < 0.5F ? "HOSTILE" : "NEUTRAL");
        }
        is("vazkii.quark.world.entity.EntityFoxhound", "HOSTILE");
        is("thaumcraft.common.entities.monster.EntityPech", "NEUTRAL");
        is("thaumcraft.common.entities.monster.EntityBrainyZombie", "HOSTILE");
        is("twilightforest.entity.EntityTFWraith", "HOSTILE");
        is("twilightforest.entity.EntityTFRedcap", "HOSTILE");
        is("lumien.randomthings.entitys.EntitySpirit", "OTHER");

        EntityPigZombie piglin = new EntityPigZombie(world);
        set(EntityPigZombie.class, "angerLevel", piglin, 400);
        check("An angry Zombie Pigman is " + AttackTarget.of(piglin, player), AttackTarget.of(piglin, player) == AttackTarget.HOSTILE);
        EntityWolf wolf = new EntityWolf(world);
        set(EntityLiving.class, "attackTarget", wolf, player);
        check("A wolf after the player is " + AttackTarget.of(wolf, player), AttackTarget.of(wolf, player) == AttackTarget.HOSTILE);

        EntityPigZombie seen = new EntityPigZombie(world);
        AttackTarget calm = AttackTarget.of(seen, player);
        set(EntityPigZombie.class, "angerLevel", seen, 400);
        check("A Zombie Pigman seen " + calm + " is " + AttackTarget.of(seen, player) + " once angry", calm == AttackTarget.NEUTRAL && AttackTarget.of(seen, player) == AttackTarget.PROVOKED);
        NBTTagCompound nbt = new NBTTagCompound();
        seen.writeToNBT(nbt);
        EntityPigZombie loaded = new EntityPigZombie(world);
        loaded.readFromNBT(nbt);
        set(EntityPigZombie.class, "angerLevel", loaded, 400);
        check("Saved and loaded, it is still " + AttackTarget.of(loaded, player), AttackTarget.of(loaded, player) == AttackTarget.PROVOKED);
        set(EntityPigZombie.class, "angerLevel", seen, 0);
        check("Calm again, it is " + AttackTarget.of(seen, player), AttackTarget.of(seen, player) == AttackTarget.NEUTRAL);
        EntityWolf hit = new EntityWolf(world);
        AttackTarget.of(hit, player);
        set(EntityLiving.class, "attackTarget", hit, player);
        check("A wolf seen neutral is " + AttackTarget.of(hit, player) + " once after the player", AttackTarget.of(hit, player) == AttackTarget.PROVOKED);

        for (boolean worn : new boolean[]{false, true}) {
            player.helmet = worn ? helmet() : ItemStack.EMPTY;
            EntityPigZombie hurt = new EntityPigZombie(world), other = new EntityPigZombie(world);
            world.mobs = Arrays.asList(hurt, other);
            set(EntityLivingBase.class, "revengeTarget", hurt, player);
            for (EntityAITasks.EntityAITaskEntry task : hurt.targetTasks.taskEntries) if (task.action instanceof EntityAIHurtByTarget) task.action.startExecuting();
            check("Told by the one hurt, " + (worn ? "with" : "without") + " the unit, another Zombie Pigman is angry (" + other.isAngry() + ") and " + AttackTarget.of(other, player),
                    other.isAngry() && other.getAttackTarget() == player && AttackTarget.of(other, player) == (worn ? AttackTarget.PROVOKED : AttackTarget.HOSTILE));
            EntityIronGolem golem = new EntityIronGolem(world);
            golem.setAttackTarget(player);
            check("  an Iron Golem set on the player is " + AttackTarget.of(golem, player), AttackTarget.of(golem, player) == (worn ? AttackTarget.PROVOKED : AttackTarget.HOSTILE));
            Entity pech = (Entity) Class.forName("thaumcraft.common.entities.monster.EntityPech").getConstructor(World.class).newInstance(world);
            Method angry = pech.getClass().getDeclaredMethod("becomeAngryAt", Entity.class);
            angry.setAccessible(true);
            angry.invoke(pech, player);
            check("  a Pech made angry is " + AttackTarget.of(pech, player), AttackTarget.of(pech, player) == (worn ? AttackTarget.PROVOKED : AttackTarget.HOSTILE));
            EntityZombie zombie = new EntityZombie(world);
            zombie.setAttackTarget(player);
            check("  a Zombie is " + AttackTarget.of(zombie, player), AttackTarget.of(zombie, player) == AttackTarget.HOSTILE);
        }
        world.mobs = null;

        Entity crystal = new EntityEnderCrystal(world), boat = new EntityBoat(world);
        check("An End Crystal is " + AttackTarget.of(crystal, player) + " and a boat " + AttackTarget.of(boat, player), AttackTarget.of(crystal, player) == AttackTarget.NONLIVING && AttackTarget.of(boat, player) == AttackTarget.NONLIVING);
        player.vehicle = boat;
        check("The boat ridden is " + AttackTarget.of(boat, player), AttackTarget.of(boat, player) == AttackTarget.NEVER);
        player.vehicle = null;
        Entity shot = (Entity) unsafe.allocateInstance(Class.forName("com.brandon3055.draconicevolution.entity.EntityGuardianProjectile"));
        check("A Chaos Guardian's shot is " + AttackTarget.of(shot, player), AttackTarget.of(shot, player) == AttackTarget.HOSTILE);
        shot.getClass().getField("shooter").set(shot, player);
        check("One's own is " + AttackTarget.of(shot, player), AttackTarget.of(shot, player) == AttackTarget.NEVER);
        System.exit(fails == 0 ? 0 : 1);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ItemStack helmet() {
        ItemMekaSuitHelmet item = new ItemMekaSuitHelmet();
        ItemStack stack = new ItemStack(item);
        item.addModule(stack, MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT);
        for (ModuleConfigItem setting : ((Module<?>) item.getModule(stack, MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT)).getConfigItems()) if (setting.getName().equals(Module.ENABLED_KEY)) setting.set(true);
        return stack;
    }

    private static void is(String type, String kind) throws Exception {
        String name = type.substring(type.lastIndexOf('.') + 1);
        try {
            AttackTarget target = AttackTarget.of((Entity) Class.forName(type).getConstructor(World.class).newInstance(world), player);
            check(name + " is " + target, target.name().equals(kind));
        } catch (Exception | LinkageError e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            check(name + ": " + cause + " at " + Arrays.asList(cause.getStackTrace()).subList(0, Math.min(4, cause.getStackTrace().length)), false);
        }
    }

}
