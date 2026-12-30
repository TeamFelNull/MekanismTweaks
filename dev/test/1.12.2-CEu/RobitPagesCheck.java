// devtest: with Mixins

import cofh.core.init.CoreEnchantments;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.Robit;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.MekanismItems;
import mekanism.common.entity.EntityRobit;
import mekanism.common.entity.EntityRobit.ContainerType;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Robit's inventory on Holding's pages, with the Mixins applied: the slots, picking items up to all of them, and the items kept through its item and saving. */
public class RobitPagesCheck extends Gear {

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        register(4901, MekanismItems.Robit);

        PickingRobit plain = new PickingRobit();
        check("No Holding: 27 slots besides the energy's and the furnace's", plain.getInventorySlots(null).size() == 31 && ((Holding.Pages) plain).nin$getPages() == 1);

        ItemStack item = new ItemStack(MekanismItems.Robit);
        enchant(item, CoreEnchantments.holding, 4);
        PickingRobit robit = new PickingRobit();
        Robit.equip(robit, item);
        List<IInventorySlot> slots = robit.getContainerInventorySlots(ContainerType.INVENTORY);
        Holding.Pages pages = (Holding.Pages) robit;
        check("Holding IV: 16 pages of 27 (" + slots.size() + ")", pages.nin$getPages() == 16 && slots.size() == 432 && robit.getInventorySlots(null).size() == 436);
        boolean placed = true;
        for (int turned = 0; turned < 16; turned++) {
            for (int slot = 0; slot < slots.size(); slot++) {
                InventoryContainerSlot shown = (InventoryContainerSlot) slots.get(slot).createContainerSlot();
                placed &= shown.xPos == 8 + slot % 9 * 18 && shown.yPos == 18 + slot % 27 / 9 * 18 && shown.isEnabled() == (slot / 27 == turned);
            }
            pages.nin$turnPage(1);
        }
        check("Holding IV: in the same places, one page at a time", placed && pages.nin$getPage() == 0);

        Method collect = EntityRobit.class.getDeclaredMethod("collectItems");
        collect.setAccessible(true);
        for (int i = 0; i < 433; i++) {
            pick(robit, new ItemStack(Items.IRON_SWORD));
            collect.invoke(robit);
        }
        boolean full = true;
        for (IInventorySlot slot : slots) full &= slot.getStack().getItem() == Items.IRON_SWORD;
        check("Picks items up to all pages, and leaves the one too many", full && !robit.near.get(0).isDead);
        boolean others = true;
        for (int slot = 27; slot < 31; slot++) others &= robit.getInventorySlots(null).get(slot).isEmpty();
        check("Not into the energy's and the furnace's slots", others);

        slots.get(431).setStack(new ItemStack(Items.DIAMOND, 5));
        robit.getInventorySlots(null).get(28).setStack(new ItemStack(Blocks.IRON_ORE, 2));
        NBTTagCompound saved = new NBTTagCompound();
        robit.writeEntityToNBT(saved);
        PickingRobit loaded = new PickingRobit();
        loaded.readEntityFromNBT(saved);
        check("Loaded: 16 pages, the last item and the furnace's", ((Holding.Pages) loaded).nin$getPages() == 16
                && loaded.getContainerInventorySlots(ContainerType.INVENTORY).get(431).getCount() == 5 && loaded.getInventorySlots(null).get(28).getCount() == 2);

        ItemStack taken = new ItemStack(MekanismItems.Robit); // As it drops itself and is placed again.
        Robit.unequip(robit, taken);
        MekanismItems.Robit.setInventory(robit.getInventory(), taken);
        PickingRobit placedAgain = new PickingRobit();
        Robit.equip(placedAgain, taken);
        placedAgain.setInventory(MekanismItems.Robit.getInventory(taken));
        check("Placed again: the last item and the furnace's", placedAgain.getContainerInventorySlots(ContainerType.INVENTORY).get(431).getCount() == 5
                && placedAgain.getInventorySlots(null).get(28).getCount() == 2);

        System.exit(fails == 0 ? 0 : 1);
    }

    static void pick(PickingRobit robit, ItemStack stack) throws Exception {
        EntityItem item = new EntityItem(robit.world);
        item.setItem(stack);
        robit.near = Collections.singletonList(item);
        ((ItemWorld) robit.world).items = robit.near;
    }

    static class PickingRobit extends EntityRobit {

        List<EntityItem> near = new ArrayList<>();

        PickingRobit() throws Exception { super(world()); }

        @Override public void onItemPickup(Entity entity, int quantity) { }

        @Override public void playSound(SoundEvent sound, float volume, float pitch) { }

    }

    static World world() throws Exception {
        World world = (World) unsafe.allocateInstance(ItemWorld.class);
        set(World.class, "provider", world, new WorldProviderSurface());
        return world;
    }

    static class ItemWorld extends TestWorld {

        List<EntityItem> items;

        @SuppressWarnings("unchecked")
        @Override public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB box) { return (List<T>) items; }

    }

}
