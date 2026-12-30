import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.EntityDisplay;
import dev.felnull.mekanismtweaks.module.EntityDisplayDrawing;
import mekanism.api.gear.IModule;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import mekanism.common.util.StorageUtils;
import moremekasuitmodules.common.MekaSuitMoreModules;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleEntityDisplayBoxUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleEntityDisplayBoxUnit.Range;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTracker;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

/** How far the Entity Display Box Unit tells its player of mobs, past the 80 blocks of the game. */
// devtest: with Mixins
public class EntityDisplayCheck extends Gear {

    static class Viewer extends FakePlayer {

        ItemStack helmet = ItemStack.EMPTY;
        boolean creative;

        Viewer() { super(null, null); }

        @Override public boolean isCreative() { return creative; }
        @Override public boolean isSpectator() { return false; }
        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return slot == EntityEquipmentSlot.HEAD ? helmet : ItemStack.EMPTY; }

    }

    static class Tracker extends EntityTracker {

        int looks;

        Tracker() { super(null); }

        @Override public void updateVisibility(EntityPlayerMP player) { looks++; }

    }

    static class Zombie extends EntityZombie {

        Zombie() { super(null); }

    }

    private static Viewer player;

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.energyUsageEntityDisplay = 250;
        String ranges = Arrays.stream(Range.values()).map(range -> range.getTextComponent().getUnformattedText()).collect(Collectors.joining(" "));
        check("Its ranges are " + ranges, Arrays.equals(Arrays.stream(Range.values()).mapToInt(Range::getRadius).toArray(), new int[]{0, 8, 16, 32, 64, 128, 256, 512}));

        player = (Viewer) unsafe.allocateInstance(Viewer.class);
        WorldServer world = (WorldServer) unsafe.allocateInstance(WorldServer.class);
        set(World.class, "playerEntities", world, Collections.singletonList(player));
        Tracker tracker = (Tracker) unsafe.allocateInstance(Tracker.class);
        set(EntityTracker.class, "world", tracker, world);
        set(EntityTracker.class, "entries", tracker, new HashSet<>());

        player.helmet = ItemStack.EMPTY;
        tracker.tick();
        check("Without the unit the game's 80 blocks stay", tracker.looks == 0 && seesMob(80) && !seesMob(81));
        for (Object[] c : new Object[][]{{Range.ULTRA, true, 80}, {Range.values()[5], true, 128}, {Range.values()[7], true, 512}, {Range.values()[7], false, 80}}) {
            player.helmet = helmet((Range) c[0], (boolean) c[1]);
            int before = tracker.looks, reach = (int) c[2];
            for (int i = 0; i < 3; i++) tracker.tick();
            check("At " + ((Range) c[0]).getRadius() + ((boolean) c[1] ? "" : " but disabled") + " mobs are told of to " + reach + " blocks, looked for once", seesMob(reach) && !seesMob(reach + 1) && tracker.looks == before + 1);
        }
        player.helmet = helmet(Range.values()[7], true);
        tracker.tick();
        check("Items stay at the game's", !sees(new EntityItem(null), 100, 64, 1000));
        check("The server's view distance still bounds it", !sees(mob(), 113, 80, 112) && sees(mob(), 112, 80, 112));

        for (int stored : new int[]{127999, 128000, 300000}) {
            store(player.helmet, stored);
            boolean powered = stored >= 128000;
            check(stored + " J at 512, 250 J a block: " + (powered ? "shows" : "none"), EntityDisplay.range(player) == (powered ? 512 : 0));
            IModule<ModuleEntityDisplayBoxUnit> module = ModuleHelper.get().load(player.helmet, MekaSuitMoreModules.ENTITY_DISPLAY_BOX_UNIT);
            module.getCustomInstance().tickServer(module, player);
            check("  a tick leaves " + StorageUtils.getStoredEnergy(player.helmet), StorageUtils.getStoredEnergy(player.helmet) == (powered ? stored - 128000 : stored));
        }
        store(player.helmet, 0);
        player.creative = true;
        check("In creative it shows without energy", EntityDisplay.range(player) == 512);
        checkOverlaps();

        System.exit(fails == 0 ? 0 : 1);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ItemStack helmet(Range range, boolean enabled) {
        ItemMekaSuitHelmet item = new ItemMekaSuitHelmet();
        ItemStack stack = new ItemStack(item);
        item.addModule(stack, MekaSuitMoreModules.ENTITY_DISPLAY_BOX_UNIT);
        Module<?> module = (Module<?>) ModuleHelper.get().load(stack, MekaSuitMoreModules.ENTITY_DISPLAY_BOX_UNIT);
        for (ModuleConfigItem setting : module.getConfigItems()) {
            if (setting.getName().equals(Module.ENABLED_KEY)) setting.set(enabled);
            if (setting.getName().equals("range")) setting.set(range);
        }
        store(stack, 1000000);
        return stack;
    }

    private static void store(ItemStack stack, double energy) {
        StorageUtils.getEnergyContainer(stack, 0).setEnergy(energy);
    }

    private static Entity mob() throws Exception {
        return (Entity) unsafe.allocateInstance(Zombie.class);
    }

    private static boolean seesMob(int distance) throws Exception {
        return sees(mob(), distance, 80, 1000);
    }

    private static boolean sees(Entity entity, int distance, int range, int viewDistance) {
        entity.posX = distance;
        return new EntityTrackerEntry(entity, range, viewDistance, 3, true).isVisibleTo(player);
    }

    /** The displays drawn over each other: how much of each shows, the furthest drawn first. */
    private static void checkOverlaps() {
        check("Alone: in full", opacities(0, 10).equals("10:255 0:255"));
        check("At the same place: only the nearest", opacities(0, 0, 0).equals("0:255"));
        check("Half of it under a nearer one: by half", opacities(0, 5).equals("5:128 0:255"));
        check("Under one that is faded itself: by as much less", opacities(0, 5, 10).equals("10:191 5:128 0:255"));
    }

    /** Of displays 10 wide, the nearest first, each at a place. */
    private static String opacities(int... places) {
        List<String> drawn = new ArrayList<>();
        EntityDisplayDrawing drawing = new EntityDisplayDrawing();
        for (int place : places) {
            drawing.next();
            drawing.addRect(place, 0, place + 10, 5, 0xFF336699, color -> drawn.add(place + ":" + (color >>> 24)));
        }
        drawing.draw();
        return String.join(" ", drawn);
    }

}
