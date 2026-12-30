// devtest: with Mixins

import com.google.common.base.Predicate;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.IModule;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.mekasuit.ModuleMagneticAttractionUnit;
import mekanism.common.content.gear.mekasuit.ModuleMagneticAttractionUnit.Range;
import mekanism.common.item.armor.ItemMekaSuitBoots;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTracker;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.IntHashMap;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.util.FakePlayer;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

public class MagneticAttractionCheck extends Machines {

    private static class SneakingPlayer extends FakePlayer {
        SneakingPlayer() { super(null, null); }
        @Override public boolean isSneaking() { return true; }
    }

    private static class StandingPlayer extends FakePlayer {
        StandingPlayer() { super(null, null); }
        @Override public boolean isSneaking() { return false; }
        @Override public boolean isCreative() { return true; }
    }

    public static class ItemWorld extends WorldServer {

        EntityItem item;
        List<Entity> others;
        EntityTracker tracker;

        ItemWorld() {
            super(null, null, null, 0, null);
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> clazz, AxisAlignedBB aabb, Predicate<? super T> filter) {
            if (clazz == EntityItem.class) return item == null ? Collections.emptyList() : (List<T>) Collections.singletonList(item);
            return (List<T>) others.stream().filter(entity -> clazz.isInstance(entity) && filter.apply((T) entity)).collect(Collectors.toList());
        }

        @Override
        public EntityTracker getEntityTracker() {
            return tracker;
        }

    }

    /** Another mod's, as Thaumcraft 4's vis. */
    private static class Orb extends Entity {

        int touched;

        Orb() { super(null); }
        @Override protected void entityInit() { }
        @Override protected void readEntityFromNBT(NBTTagCompound compound) { }
        @Override protected void writeEntityToNBT(NBTTagCompound compound) { }
        @Override public void onCollideWithPlayer(EntityPlayer player) { if (player.xpCooldown == 0) touched++; }

    }

    private static class Untouchable extends Entity {

        Untouchable() { super(null); }
        @Override protected void entityInit() { }
        @Override protected void readEntityFromNBT(NBTTagCompound compound) { }
        @Override protected void writeEntityToNBT(NBTTagCompound compound) { }

    }

    private static void checkOrbs(IModule<ModuleMagneticAttractionUnit> module) throws Exception {
        ItemWorld world = (ItemWorld) unsafe.allocateInstance(ItemWorld.class);
        world.tracker = (EntityTracker) unsafe.allocateInstance(EntityTracker.class);
        set(World.class, "worldInfo", world, new WorldInfo(new NBTTagCompound()));
        set(EntityTracker.class, "trackedEntityHashTable", world.tracker, new IntHashMap<>());
        FakePlayer player = (StandingPlayer) unsafe.allocateInstance(StandingPlayer.class);
        set(Entity.class, "rand", player, new Random(1));
        player.world = world;
        player.width = 0.6F;
        player.height = 1.8F;
        player.posY = 80;
        player.xpCooldown = 2;
        player.setEntityBoundingBox(new AxisAlignedBB(-0.3, 80, -0.3, 0.3, 81.8, 0.3));
        Orb far = new Orb(), near = new Orb(), dead = new Orb();
        Entity other = new Untouchable(), arrow = new EntityTippedArrow(null);
        dead.isDead = true;
        world.others = Arrays.asList(far, near, dead, other, arrow);
        for (Entity entity : world.others) {
            entity.world = world;
            entity.setPosition(entity == near ? 0 : 10, 80, 0);
        }
        module.getCustomInstance().tickServer(module, player);
        check("Another mod's orb is pulled (" + far.motionX + " a tick)", far.motionX < 0);
        check("One at the player is gathered in spite of the wait after experience, which stays", near.touched == 1 && near.motionX == 0 && player.xpCooldown == 2);
        check("What touching does nothing to, arrows and what is gone stay", other.motionX == 0 && arrow.motionX == 0 && dead.motionX == 0);
    }

    /** Midair, where an item keeps most of its speed, beside a player who walks and then stands. */
    private static void checkMidair(IModule<ModuleMagneticAttractionUnit> module, double walk) throws Exception {
        ItemWorld world = (ItemWorld) unsafe.allocateInstance(ItemWorld.class);
        world.tracker = (EntityTracker) unsafe.allocateInstance(EntityTracker.class);
        set(World.class, "worldInfo", world, new WorldInfo(new NBTTagCompound()));
        set(EntityTracker.class, "trackedEntityHashTable", world.tracker, new IntHashMap<>());
        FakePlayer player = (StandingPlayer) unsafe.allocateInstance(StandingPlayer.class);
        set(Entity.class, "rand", player, new Random(1));
        player.world = world;
        player.width = 0.6F;
        player.height = 1.8F;
        world.others = Collections.emptyList();
        EntityItem item = world.item = new EntityItem(null, 6, 80, 0);
        item.world = world;

        double beside = 0, past = 0;
        for (int tick = 0; tick < 80; tick++) {
            double step = tick < 40 ? walk : 0;
            player.posX += step;
            player.posY = 80;
            player.setEntityBoundingBox(new AxisAlignedBB(player.posX - 0.3, 80, -0.3, player.posX + 0.3, 81.8, 0.3));
            player.ticksExisted++;
            module.getCustomInstance().tickServer(module, player);
            item.motionY -= 0.03999999910593033D; // As EntityItem.onUpdate.
            item.setPosition(item.posX + item.motionX, item.posY + item.motionY, item.posZ + item.motionZ);
            item.motionX *= 0.98F;
            item.motionY *= 0.9800000190734863D;
            item.motionZ *= 0.98F;
            if (tick >= 40 && tick < 50) past = Math.max(past, item.getDistance(player));
            else if (tick >= 20) beside = Math.max(beside, item.getDistance(player));
        }
        check("Midair, an item stays with a player who walks " + walk + " a tick and stops (up to " + beside + " away, " + past + " past for up to 10 ticks)", beside < 0.02 && past < 0.2);
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.maxMagnet = 8;
        ItemMekaSuitBoots boots = new ItemMekaSuitBoots();
        ItemStack stack = new ItemStack(boots);
        for (int count = 1; count <= 8; count++) {
            boots.addModule(stack, MekanismModules.MAGNETIC_ATTRACTION_UNIT);
            IModule<ModuleMagneticAttractionUnit> module = boots.getModule(stack, MekanismModules.MAGNETIC_ATTRACTION_UNIT);
            ModuleConfigItem<?> range = ((Module<?>) module).getConfigItems().stream()
                  .filter(item -> item.getName().equals("range")).findFirst().get();
            ModuleEnumData<Range> choices = (ModuleEnumData<Range>) range.getData();
            check("Range choices with " + count + " units", choices.getEnums().size() == count + 1);
            for (Range choice : choices.getEnums()) {
                choices.set(choice);
                float expected = new float[]{0, 2, 4, 8, 16, 24, 32, 48, 64}[choice.ordinal()];
                check("Range " + choice.ordinal() + ": value (" + choice.getRange() + "), label (" + choice.getTextComponent().getUnformattedText() + ") and choice (" + choices.get() + ")", choice.getRange() == expected
                      && choice.getTextComponent().getUnformattedText().equals(Integer.toString((int) expected)) && choices.get() == choice);
            }
            module.getCustomInstance().tickServer(module, (SneakingPlayer) unsafe.allocateInstance(SneakingPlayer.class));
        }
        check("Sneaking skips attraction even with no world", true);
        IModule<ModuleMagneticAttractionUnit> module = boots.getModule(stack, MekanismModules.MAGNETIC_ATTRACTION_UNIT);
        ModuleConfigItem<?> strongest = ((Module<?>) module).getConfigItems().stream().filter(item -> item.getName().equals("range")).findFirst().get();
        ((ModuleEnumData<Range>) strongest.getData()).set(Range.values()[8]);
        checkMidair(module, 0);
        checkMidair(module, 0.2158);
        checkOrbs(module);
        System.exit(fails == 0 ? 0 : 1);
    }

}
