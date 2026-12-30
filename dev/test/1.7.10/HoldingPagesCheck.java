// devtest: with Mixins

import cofh.core.enchantment.CoFHEnchantment;
import cofh.core.enchantment.EnchantmentHolding;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.FMLInjectionData;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.Robit;
import mekanism.api.Coord4D;
import mekanism.common.Mekanism;
import mekanism.common.entity.EntityRobit;
import mekanism.common.integration.MekanismHooks;
import mekanism.common.inventory.container.ContainerRobitInventory;
import mekanism.common.item.ItemRobit;
import mekanism.common.tile.TileEntityContainerBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.util.FakePlayer;
import sun.misc.Unsafe;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Holding's pages of Personal Chest (Electric Chest before Mekanism 9) and Robit with the Mixins applied: the slots and which show, moving items between them, and the items kept through saving. */
public class HoldingPagesCheck {

    static int fails;
    static Unsafe unsafe;

    public static void main(String[] args) throws Exception {
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        Launch.minecraftHome = Files.createTempDirectory("mekanismtweaks-devtest").toFile();
        set(FMLInjectionData.class, "minecraftHome", null, Launch.minecraftHome);
        set(Loader.class, "instance", null, unsafe.allocateInstance(Loader.class));
        set(ModPresence.class, "mods", null, Collections.singleton("cofhcore")); // CoFH Core's Holding, which MixinPlugin reads once.
        Bootstrap.register();
        CoFHEnchantment.holding = new EnchantmentHolding(100);
        MekanismTweaks.enableHolding = true;
        Mekanism.hooks = new MekanismHooks();

        boolean electric = Class.forName("mekanism.common.tile.TileEntityPersonalChest").isInterface(); // As MixinVerify gives what a version does not have.
        Class<?> chestType = Class.forName("mekanism.common.tile.TileEntity" + (electric ? "ElectricChest" : "PersonalChest"));
        Class<?> containerType = Class.forName("mekanism.common.inventory.container.Container" + (electric ? "ElectricChest" : "PersonalChest"));
        TileEntity.addMapping(chestType.asSubclass(TileEntity.class), "devtest:chest");
        Constructor<?> openChest = containerType.getConstructors()[0];
        EntityPlayer player = (EntityPlayer) unsafe.allocateInstance(FakePlayer.class);
        InventoryPlayer inventory = new InventoryPlayer(player);
        World world = world();

        TileEntityContainerBlock chest = chest(chestType, world, 0);
        int energy = chest.getSizeInventory() - 54;
        chest.setInventorySlotContents(53, new ItemStack(Items.emerald, 7));
        checkPages("Chest without Holding", open(openChest, inventory, chest), chest, 1, 6, energy, energy);
        ((Holding.Tile) chest).nin$setHoldingLevel(4);
        Container container = open(openChest, inventory, chest);
        checkPages("Chest with Holding IV", container, chest, 16, 6, energy, energy);
        check("Chest: the items kept", chest.getStackInSlot(53).stackSize == 7);
        for (int slot = 0; slot < 863; slot++) container.getSlot(slot).putStack(new ItemStack(Items.iron_sword));
        checkMove("Chest", container, inventory, 864, energy);
        NBTTagCompound saved = new NBTTagCompound();
        chest.writeToNBT(saved);
        TileEntityContainerBlock loaded = chest(chestType, world, 0);
        loaded.readFromNBT(saved);
        Container loadedPages = open(openChest, inventory, loaded);
        check("Chest loaded: Holding IV and all items", loaded.getSizeInventory() == 864 + energy && filled(loadedPages, 863) && count(loadedPages.getSlot(863)) == 5);
        TileEntityContainerBlock placed = chest(chestType, world, 4);
        placed.setInventory(chest.getInventory());
        Container placedPages = open(openChest, inventory, placed);
        check("Chest placed again: all items", filled(placedPages, 863) && count(placedPages.getSlot(863)) == 5);

        ItemRobit item = new ItemRobit(); // Read back by its registry id.
        Item.itemRegistry.addObject(5000, "devtest:robit", item);
        ItemStack stack = new ItemStack(item);
        stack.addEnchantment(CoFHEnchantment.holding, 4);
        PickingRobit robit = new PickingRobit(world);
        checkPages("Robit without Holding", new ContainerRobitInventory(inventory, robit), robit, 1, 3, 4, 0);
        Robit.equip(robit, stack);
        ContainerRobitInventory pages = new ContainerRobitInventory(inventory, robit);
        checkPages("Robit with Holding IV", pages, robit, 16, 3, 4, 0);
        Method collect = EntityRobit.class.getDeclaredMethod("collectItems");
        collect.setAccessible(true);
        for (int i = 0; i < 431; i++) {
            ((ItemWorld) world).items = Collections.singletonList(new EntityItem(world, 0, 0, 0, new ItemStack(Items.iron_sword)));
            collect.invoke(robit);
        }
        boolean reserved = true;
        for (int slot = 27; slot < 31; slot++) reserved &= robit.getStackInSlot(slot) == null;
        check("Robit picks items up to all pages, not into the energy's and the furnace's slots", filled(pages, 431) && !pages.getSlot(431).getHasStack() && reserved);
        checkMove("Robit", pages, inventory, 432, 0);
        robit.setInventorySlotContents(28, new ItemStack(Blocks.iron_ore, 2));
        saved = new NBTTagCompound();
        robit.writeEntityToNBT(saved);
        PickingRobit read = new PickingRobit(world);
        read.readEntityFromNBT(saved);
        ContainerRobitInventory readPages = new ContainerRobitInventory(inventory, read);
        check("Robit loaded: all items and the furnace's", filled(readPages, 431) && count(readPages.getSlot(431)) == 5 && read.getStackInSlot(28).stackSize == 2);
        ItemStack taken = new ItemStack(item);
        Robit.unequip(robit, taken);
        PickingRobit again = new PickingRobit(world);
        Robit.equip(again, taken);
        again.setInventory(robit.getInventory());
        ContainerRobitInventory againPages = new ContainerRobitInventory(inventory, again);
        check("Robit placed again: all items and the furnace's", filled(againPages, 431) && count(againPages.getSlot(431)) == 5 && again.getStackInSlot(28).stackSize == 2);

        System.exit(fails == 0 ? 0 : 1);
    }

    private static TileEntityContainerBlock chest(Class<?> type, World world, int level) throws Exception {
        TileEntityContainerBlock chest = (TileEntityContainerBlock) type.newInstance();
        chest.setWorldObj(world);
        if (level > 0) ((Holding.Tile) chest).nin$setHoldingLevel(level);
        return chest;
    }

    /** As many pages of rows of 9, only the one turned to showing, and the slots after them, of which there are more than the player's 36 by some, always. */
    private static void checkPages(String name, Container container, IInventory inventory, int pages, int rows, int reserved, int more) throws Exception {
        Holding.Pages turned = (Holding.Pages) container;
        Method isEnabled = Slot.class.getDeclaredMethod("isEnabled");
        int size = rows * 9, top = container.getSlot(0).yDisplayPosition;
        check(name + ": " + pages + " pages of " + size, turned.nin$getPages() == pages && container.inventorySlots.size() == size * pages + more + 36 && inventory.getSizeInventory() == size * pages + reserved);
        boolean placed = true;
        for (int page = 0; page < pages; page++) {
            for (int i = 0; i < size * pages; i++) {
                Slot slot = container.getSlot(i);
                placed &= slot.xDisplayPosition == 8 + i % 9 * 18 && slot.yDisplayPosition == top + i % size / 9 * 18 && (Boolean) isEnabled.invoke(slot) == (i / size == page) && slot.getSlotIndex() == (i < size ? i : i + reserved);
            }
            turned.nin$turnPage(1);
        }
        boolean after = true;
        for (int i = size * pages; i < container.inventorySlots.size(); i++) after &= (Boolean) isEnabled.invoke(container.getSlot(i)) && container.getSlot(i).yDisplayPosition < 256;
        check(name + ": in the same places, one page at a time", placed && after && turned.nin$getPage() == 0);
    }

    /** Into the one slot left, the last, and back by shift-clicking. */
    private static void checkMove(String name, Container container, InventoryPlayer inventory, int size, int more) {
        inventory.setInventorySlotContents(0, new ItemStack(Items.diamond, 5));
        container.transferStackInSlot(inventory.player, size + more + 27);
        boolean in = count(container.getSlot(size - 1)) == 5 && inventory.getStackInSlot(0) == null;
        container.transferStackInSlot(inventory.player, size - 1);
        boolean out = !container.getSlot(size - 1).getHasStack() && inventory.hasItemStack(new ItemStack(Items.diamond));
        check(name + ": shift-clicked to the last page and back", in && out);
        for (int slot = 0; slot < 36; slot++) inventory.setInventorySlotContents(slot, null);
        container.getSlot(size - 1).putStack(new ItemStack(Items.diamond, 5));
    }

    /** Mekanism CE passes the slot it is held in too. */
    private static Container open(Constructor<?> container, InventoryPlayer inventory, TileEntityContainerBlock chest) throws Exception {
        return (Container) (container.getParameterCount() == 4 ? container.newInstance(inventory, chest, chest, true) : container.newInstance(inventory, chest, chest, true, 0));
    }

    private static int count(Slot slot) {
        return slot.getHasStack() ? slot.getStack().stackSize : 0;
    }

    private static boolean filled(Container container, int slots) {
        for (int slot = 0; slot < slots; slot++) if (!container.getSlot(slot).getHasStack() || container.getSlot(slot).getStack().getItem() != Items.iron_sword) return false;
        return true;
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

    private static void set(Class<?> owner, String name, Object of, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        if (java.lang.reflect.Modifier.isFinal(field.getModifiers())) unsafe.putObject(of, unsafe.objectFieldOffset(field), value);
        else field.set(of, value);
    }

    static class PickingRobit extends EntityRobit {

        PickingRobit(World world) {
            super(world);
            homeLocation = new Coord4D(0, 0, 0);
        }

        @Override public void onItemPickup(Entity entity, int quantity) { }

        @Override public void playSound(String sound, float volume, float pitch) { }

    }

    private static World world() throws Exception {
        World world = (World) unsafe.allocateInstance(ItemWorld.class);
        set(World.class, "provider", world, new WorldProviderSurface());
        set(World.class, "rand", world, new Random(1));
        set(World.class, "theProfiler", world, new Profiler());
        return world;
    }

    /** Made without its constructor, holding no blocks. */
    static class ItemWorld extends World {

        List<EntityItem> items;

        ItemWorld() { super(null, null, null, (net.minecraft.world.WorldSettings) null, null); }

        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected int func_152379_p() { return 0; }
        @Override public Entity getEntityByID(int id) { return null; }
        @Override public net.minecraft.block.Block getBlock(int x, int y, int z) { return Blocks.air; }
        @Override public int getBlockMetadata(int x, int y, int z) { return 0; }
        @Override public void markTileEntityChunkModified(int x, int y, int z, TileEntity tile) { }
        @Override public void func_147453_f(int x, int y, int z, net.minecraft.block.Block block) { }
        @Override public void playSoundEffect(double x, double y, double z, String sound, float volume, float pitch) { }
        @SuppressWarnings("rawtypes")
        @Override public List getEntitiesWithinAABB(Class type, AxisAlignedBB box) { return items; }

    }

}
