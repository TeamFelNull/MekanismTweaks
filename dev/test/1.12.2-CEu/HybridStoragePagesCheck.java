// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.tile.TileEntityHybridStorage;
import mekanism.common.tile.TileEntityPersonalChest;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.List;

/** The pages that Holding adds to the Hybrid Storage's item slots, and to the Personal Chest's. */
public class HybridStoragePagesCheck extends Machines {

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.enableHolding = true;
        TileEntityHybridStorage storage = place(new TileEntityHybridStorage());
        List<IInventorySlot> slots = storage.getInventorySlots(null);
        slots.get(5).setStack(new ItemStack(Items.STICK, 5));
        check("CEu's 128 slots without Holding", slots.size() == 128 && ((Holding.Pages) storage).nin$getPages() == 1);

        ((Holding.Tile) storage).nin$setHoldingLevel(2);
        slots = storage.getInventorySlots(null);
        check("Holding II: 8 pages of 120 (" + slots.size() + "), what was in stays", slots.size() == 968 && slots.get(5).getStack().getCount() == 5);
        slots.get(967).setStack(new ItemStack(Items.STICK, 7));
        check("The pages lie on the first", x(slots, 128) == x(slots, 0) && y(slots, 128) == y(slots, 0) && x(slots, 967) == x(slots, 119) && y(slots, 967) == y(slots, 119));
        check("The first page shows", shown(slots, 0) && !shown(slots, 128) && shown(slots, 120));
        ((Holding.Pages) storage).nin$setPage(7);
        check("The last page shows alone, along with the tanks' slots", !shown(slots, 0) && !shown(slots, 128) && shown(slots, 848) && shown(slots, 967) && shown(slots, 120));

        storage.facing = EnumFacing.NORTH;
        int most = 0;
        for (EnumFacing side : EnumFacing.values()) most = Math.max(most, storage.getInventorySlots(side).size());
        check("The sides reach all the pages (" + most + ")", most == 960);
        for (EnumFacing side : EnumFacing.values()) if (storage.getInventorySlots(side).size() == 960)
            check("  " + side + " puts in or takes out the last slot", storage.canInsertItem(967, new ItemStack(Items.STICK), side) || storage.canExtractItem(967, new ItemStack(Items.STICK), side));

        NBTTagCompound nbt = new NBTTagCompound();
        storage.writeCustomNBT(nbt);
        TileEntityHybridStorage loaded = place(new TileEntityHybridStorage());
        loaded.readCustomNBT(nbt);
        check("Saved and loaded: both stay", loaded.getInventorySlots(null).get(5).getStack().getCount() == 5 && loaded.getInventorySlots(null).get(967).getStack().getCount() == 7);
        for (int level = 0; level <= 4; level++) {
            ((Holding.Tile) loaded).nin$setHoldingLevel(level);
            check("Holding " + level + ": " + ((Holding.Pages) loaded).nin$getPages() + " pages", loaded.getInventorySlots(null).size() == 8 + 120 * Math.max(1, 4 * level));
        }

        TileEntityPersonalChest chest = place(new TileEntityPersonalChest());
        chest.getInventorySlots(null).get(53).setStack(new ItemStack(Items.STICK, 3));
        ((Holding.Tile) chest).nin$setHoldingLevel(2);
        check("Personal Chest at Holding II: 8 pages of 54, what was in stays", chest.getInventorySlots(null).size() == 432 && chest.getInventorySlots(null).get(53).getStack().getCount() == 3);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static <T extends TileEntityContainerBlock> T place(T tile) throws Exception {
        TestWorld world = (TestWorld) unsafe.allocateInstance(TestWorld.class);
        world.tiles = new HashMap<>();
        world.tiles.put(BlockPos.ORIGIN, tile);
        tile.setWorld(world);
        tile.setPos(BlockPos.ORIGIN);
        return tile;
    }

    private static int x(List<IInventorySlot> slots, int slot) {
        return ((BasicInventorySlot) slots.get(slot)).getGuiX();
    }

    private static int y(List<IInventorySlot> slots, int slot) {
        return ((BasicInventorySlot) slots.get(slot)).getGuiY();
    }

    private static boolean shown(List<IInventorySlot> slots, int slot) {
        return slots.get(slot).createContainerSlot().isEnabled();
    }

}
