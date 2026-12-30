// devtest: with Mixins

import cofh.core.init.CoreEnchantments;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.MekanismBlocks;
import mekanism.common.block.states.BlockStateMachine.MachineType;
import mekanism.common.inventory.InventoryPersonalChest;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.tile.TileEntityPersonalChest;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.MinecraftDummyContainer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.List;

/** The pages of a Personal Chest of CEu with Holding, with the Mixins applied: their number and places, which one shows, and the items kept through the change and saving. */
public class PersonalChestCheck extends Gear {

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();

        TileEntityPersonalChest chest = new TileEntityPersonalChest();
        check("No Holding: 54 slots", chest.getInventorySlots(null).size() == 54);
        chest.getInventorySlots(null).get(0).setStack(new ItemStack(Items.DIAMOND));
        chest.getInventorySlots(null).get(53).setStack(new ItemStack(Items.EMERALD, 7));

        ((Holding.Tile) chest).nin$setHoldingLevel(1);
        checkPages("Holding I", chest.getInventorySlots(null), (Holding.Pages) chest, 4);
        check("Holding I: the items kept", chest.getInventorySlots(null).get(0).getStack().getItem() == Items.DIAMOND && chest.getInventorySlots(null).get(53).getCount() == 7);

        ((Holding.Tile) chest).nin$setHoldingLevel(4);
        checkPages("Holding IV", chest.getInventorySlots(null), (Holding.Pages) chest, 16);
        chest.getInventorySlots(null).get(863).setStack(new ItemStack(Items.GOLD_INGOT, 3));

        NBTTagCompound saved = new NBTTagCompound();
        chest.writeCustomNBT(saved);
        TileEntityPersonalChest loaded = new TileEntityPersonalChest();
        loaded.readCustomNBT(saved);
        checkPages("Loaded", loaded.getInventorySlots(null), (Holding.Pages) loaded, 16);
        check("Loaded: Holding IV and the last item", ((Holding.Tile) loaded).nin$getHoldingLevel() == 4 && loaded.getInventorySlots(null).get(863).getCount() == 3);

        ((Holding.Pages) loaded).nin$setPage(15);
        ((Holding.Tile) loaded).nin$setHoldingLevel(0);
        checkPages("Disenchanted", loaded.getInventorySlots(null), (Holding.Pages) loaded, 1);
        check("Disenchanted: the first items kept", loaded.getInventorySlots(null).get(53).getCount() == 7);

        set(Loader.class, "minecraft", Loader.instance(), new MinecraftDummyContainer("1.12.2")); // Whose the blocks' event handlers are.
        MekanismBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        MekanismBlocks.registerItemBlocks(ForgeRegistries.ITEMS);
        ItemStack held = MachineType.PERSONAL_CHEST.getStack();
        enchant(held, CoreEnchantments.holding, 4);
        InventoryPersonalChest inventory = new InventoryPersonalChest(held, EnumHand.MAIN_HAND);
        checkPages("In hand", inventory.getInventorySlots(null), (Holding.Pages) inventory, 16);
        long start = System.nanoTime();
        for (IInventorySlot slot : inventory.getInventorySlots(null)) slot.setStack(new ItemStack(Items.GOLD_INGOT, 3));
        long ms = (System.nanoTime() - start) / 1000000;
        check("In hand: all 864 slots filled one by one, as its GUI does on opening (" + ms + " ms)", ms < 1000);
        inventory = new InventoryPersonalChest(held, EnumHand.MAIN_HAND);
        check("In hand: opened again, the last item kept", inventory.getInventorySlots(null).get(863).getCount() == 3);

        System.exit(fails == 0 ? 0 : 1);
    }

    /** As many pages of 6 rows of 9, only the one turned to showing. */
    static void checkPages(String name, List<IInventorySlot> slots, Holding.Pages chest, int pages) {
        check(name + ": " + pages + " pages (" + chest.nin$getPages() + ", " + slots.size() + " slots)", chest.nin$getPages() == pages && slots.size() == 54 * pages);
        boolean placed = true;
        for (int turned = 0; turned < pages; turned++) {
            for (int slot = 0; slot < slots.size(); slot++) {
                InventoryContainerSlot shown = (InventoryContainerSlot) slots.get(slot).createContainerSlot();
                placed &= shown.xPos == 8 + slot % 9 * 18 && shown.yPos == 18 + slot % 54 / 9 * 18 && shown.isEnabled() == (slot / 54 == chest.nin$getPage());
            }
            placed &= chest.nin$getPage() == turned;
            chest.nin$turnPage(1);
        }
        check(name + ": in the same places, one page at a time, and back to the first", placed && chest.nin$getPage() == 0);
        chest.nin$turnPage(-1);
        check(name + ": the last before the first", chest.nin$getPage() == pages - 1);
        chest.nin$setPage(0);
    }

}
