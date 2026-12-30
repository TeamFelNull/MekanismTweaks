// devtest: with Mixins

import cofh.core.enchantment.EnchantmentHolding;
import cofh.core.init.CoreEnchantments;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.Robit;
import mekanism.common.entity.EntityRobit;
import mekanism.common.inventory.container.ContainerPersonalChest;
import mekanism.common.inventory.container.robit.ContainerRobitInventory;
import mekanism.common.item.ItemRobit;
import mekanism.common.tile.TileEntityPersonalChest;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.ForgeRegistry;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Holding's pages of Personal Chest and Robit with the Mixins applied: where the slots are and which show, moving items between them, and the items kept through saving. */
public class HoldingPagesCheck {

    static int fails;

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Machines.setUp();
        Field mods = ModPresence.class.getDeclaredField("mods"); // CoFH Core's Holding, which MixinPlugin reads once.
        mods.setAccessible(true);
        mods.set(null, Collections.singleton("cofhcore"));
        CoreEnchantments.holding = new EnchantmentHolding("mekanismtweaks:dev_holding");
        ((ForgeRegistry<Enchantment>) ForgeRegistries.ENCHANTMENTS).unfreeze(); // Stacks keep enchantments by their registry ids.
        ForgeRegistries.ENCHANTMENTS.register(CoreEnchantments.holding);
        MekanismTweaks.enableHolding = true;
        TileEntity.register("devtest:personal_chest", TileEntityPersonalChest.class);
        InventoryPlayer inventory = new InventoryPlayer(null);

        TileEntityPersonalChest chest = new TileEntityPersonalChest();
        chest.setInventorySlotContents(53, new ItemStack(Items.EMERALD, 7));
        checkPages("Chest without Holding", new ContainerPersonalChest(inventory, chest), chest, 1, 6, 26, 0);
        ((Holding.Tile) chest).nin$setHoldingLevel(4);
        ContainerPersonalChest container = new ContainerPersonalChest(inventory, chest);
        checkPages("Chest with Holding IV", container, chest, 16, 6, 26, 0);
        check("Chest: the items kept", chest.getStackInSlot(53).getCount() == 7);
        for (int slot = 0; slot < 863; slot++) chest.setInventorySlotContents(slot, new ItemStack(Items.IRON_SWORD));
        checkMove("Chest", container, inventory, 864);
        TileEntityPersonalChest loaded = new TileEntityPersonalChest();
        loaded.setWorld(chest.getWorld());
        loaded.readFromNBT(chest.writeToNBT(new NBTTagCompound()));
        check("Chest loaded: Holding IV and all items", loaded.getSizeInventory() == 864 && filled(loaded, 863) && loaded.getStackInSlot(863).getCount() == 5);
        TileEntityPersonalChest placed = new TileEntityPersonalChest();
        ((Holding.Tile) placed).nin$setHoldingLevel(4);
        placed.setInventory(chest.getInventory());
        check("Chest placed again: all items", filled(placed, 863) && placed.getStackInSlot(863).getCount() == 5);

        ItemRobit item = new ItemRobit(); // Read back by its registry name.
        ((ForgeRegistry<Item>) ForgeRegistries.ITEMS).unfreeze();
        ForgeRegistries.ITEMS.register(item.setRegistryName("devtest:robit"));
        ItemStack stack = new ItemStack(item);
        stack.addEnchantment(CoreEnchantments.holding, 4);
        PickingRobit robit = new PickingRobit();
        checkPages("Robit without Holding", new ContainerRobitInventory(inventory, robit), robit, 1, 3, 18, 4);
        Robit.equip(robit, stack);
        ContainerRobitInventory pages = new ContainerRobitInventory(inventory, robit);
        checkPages("Robit with Holding IV", pages, robit, 16, 3, 18, 4);
        Method collect = EntityRobit.class.getDeclaredMethod("collectItems");
        collect.setAccessible(true);
        for (int i = 0; i < 431; i++) {
            EntityItem sword = new EntityItem(robit.world);
            sword.setItem(new ItemStack(Items.IRON_SWORD));
            ((ItemWorld) robit.world).items = Collections.singletonList(sword);
            collect.invoke(robit);
        }
        boolean reserved = true;
        for (int slot = 27; slot < 31; slot++) reserved &= robit.getStackInSlot(slot).isEmpty();
        check("Robit picks items up to all pages, not into the energy's and the furnace's slots", filled(pages, 431) && pages.getSlot(431).getStack().isEmpty() && reserved);
        checkMove("Robit", pages, inventory, 432);
        robit.setInventorySlotContents(28, new ItemStack(Blocks.IRON_ORE, 2));
        NBTTagCompound saved = new NBTTagCompound();
        robit.writeEntityToNBT(saved);
        PickingRobit read = new PickingRobit();
        read.readEntityFromNBT(saved);
        ContainerRobitInventory readPages = new ContainerRobitInventory(inventory, read);
        check("Robit loaded: all items and the furnace's", filled(readPages, 431) && readPages.getSlot(431).getStack().getCount() == 5 && read.getStackInSlot(28).getCount() == 2);
        ItemStack taken = new ItemStack(item);
        Robit.unequip(robit, taken);
        PickingRobit again = new PickingRobit();
        Robit.equip(again, taken);
        again.setInventory(robit.getInventory());
        ContainerRobitInventory againPages = new ContainerRobitInventory(inventory, again);
        check("Robit placed again: all items and the furnace's", filled(againPages, 431) && againPages.getSlot(431).getStack().getCount() == 5 && again.getStackInSlot(28).getCount() == 2);

        System.exit(fails == 0 ? 0 : 1);
    }

    /** As many pages of rows of 9, only the one turned to showing, and the player's slots after them where they were. */
    private static void checkPages(String name, Container container, IInventory inventory, int pages, int rows, int top, int reserved) {
        Holding.Pages turned = (Holding.Pages) container;
        int size = rows * 9;
        check(name + ": " + pages + " pages of " + size, turned.nin$getPages() == pages && container.inventorySlots.size() == size * pages + 36 && inventory.getSizeInventory() == size * pages + reserved);
        boolean placed = true;
        for (int page = 0; page < pages; page++) {
            for (int i = 0; i < size * pages; i++) {
                Slot slot = container.getSlot(i);
                placed &= slot.xPos == 8 + i % 9 * 18 && slot.yPos == top + i % size / 9 * 18 && slot.isEnabled() == (i / size == page) && slot.getSlotIndex() == (i < size ? i : i + reserved);
            }
            turned.nin$turnPage(1);
        }
        Slot first = container.getSlot(size * pages);
        check(name + ": in the same places, one page at a time", placed && turned.nin$getPage() == 0 && first.isEnabled() && first.xPos == 8 && first.inventory instanceof InventoryPlayer);
    }

    /** Into the one slot left, the last, and back by shift-clicking. */
    private static void checkMove(String name, Container container, InventoryPlayer inventory, int size) {
        inventory.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 5));
        container.transferStackInSlot(null, size + 27);
        boolean in = container.getSlot(size - 1).getStack().getCount() == 5 && inventory.getStackInSlot(0).isEmpty();
        container.transferStackInSlot(null, size - 1);
        boolean out = container.getSlot(size - 1).getStack().isEmpty() && inventory.hasItemStack(new ItemStack(Items.DIAMOND));
        check(name + ": shift-clicked to the last page and back", in && out);
        inventory.clear();
        container.getSlot(size - 1).putStack(new ItemStack(Items.DIAMOND, 5));
    }

    private static boolean filled(IInventory inventory, int slots) {
        for (int slot = 0; slot < slots; slot++) if (inventory.getStackInSlot(slot).getItem() != Items.IRON_SWORD) return false;
        return true;
    }

    private static boolean filled(Container container, int slots) {
        for (int slot = 0; slot < slots; slot++) if (container.getSlot(slot).getStack().getItem() != Items.IRON_SWORD) return false;
        return true;
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

    static class PickingRobit extends EntityRobit {

        PickingRobit() throws Exception {
            super(world());
            setOwnerUUID(new UUID(0, 1));
        }

        @Override public void onItemPickup(Entity entity, int quantity) { }

        @Override public void playSound(SoundEvent sound, float volume, float pitch) { }

    }

    private static World world() throws Exception {
        World world = (World) Machines.unsafe.allocateInstance(ItemWorld.class);
        Field provider = World.class.getDeclaredField("provider");
        provider.setAccessible(true);
        provider.set(world, new WorldProviderSurface());
        return world;
    }

    static class ItemWorld extends Machines.TestWorld {

        List<EntityItem> items;

        @SuppressWarnings("unchecked")
        @Override public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB box) { return (List<T>) items; }

    }

}
