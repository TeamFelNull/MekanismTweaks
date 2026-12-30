// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.PagedRoom;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.capabilities.proxy.ProxyItemHandler;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.lib.inventory.HandlerTransitRequest;
import mekanism.common.tile.TileEntityHybridStorage;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import java.util.List;
import java.util.HashMap;
import java.util.Random;

/** A paged storage takes the same items into the same slots as when every slot is tried in turn (PagedRoom). */
public class PagedRoomCheck extends Machines {

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.enableHolding = true;
        Random random = new Random(5);
        TileEntityHybridStorage quick = storage(2), slow = storage(2);
        EnumFacing side = side(quick);
        IItemHandler quickHandler = new ProxyItemHandler(quick, side, null), slowHandler = new ItemStackHandler(slow.getInventorySlots(side).size()) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return slow.getInventorySlots(side).get(slot).insertItem(stack, mekanism.api.Action.get(!simulate), mekanism.api.AutomationType.EXTERNAL);
            }
        };
        List<IInventorySlot> ours = quick.getInventorySlots(side), theirs = slow.getInventorySlots(side);
        check("Told where to put items (" + ours.size() + " slots)", quickHandler instanceof PagedRoom.Finder && ours.size() == 8 * 120);

        int differences = 0, put = 0;
        for (int step = 0; step < 40000; step++) {
            int slot = random.nextInt(ours.size()), action = random.nextInt(10);
            ItemStack item = item(random);
            if (action < 6) {
                int count = put(quickHandler, item);
                put += count;
                if (count != put(slowHandler, item)) differences++;
            } else if (action == 6) for (List<IInventorySlot> slots : new List[]{ours, theirs}) slots.get(slot).extractItem(1 + step % 64, mekanism.api.Action.EXECUTE, mekanism.api.AutomationType.INTERNAL);
            else if (action == 7) for (List<IInventorySlot> slots : new List[]{ours, theirs}) ((BasicInventorySlot) slots.get(slot)).setStackUncheckedNoUpdate(step % 3 == 0 ? ItemStack.EMPTY : item);
            else if (action == 8) for (List<IInventorySlot> slots : new List[]{ours, theirs}) slots.get(slot).deserializeNBT(slots.get((slot + 7) % slots.size()).serializeNBT());
            else for (List<IInventorySlot> slots : new List[]{ours, theirs}) slots.get(slot).setStackSize(step % 65, mekanism.api.Action.EXECUTE);
            if (step % 50 == 0) for (int i = 0; i < ours.size(); i++) if (!ItemStack.areItemStacksEqual(ours.get(i).getStack(), theirs.get(i).getStack())) differences++;
        }
        check("The same slots take the same items (" + put + " put, " + differences + " differences)", differences == 0 && put > 10000);

        for (IInventorySlot slot : ours) slot.setStack(new ItemStack(Items.STICK, 64));
        check("Refuses at once when full", put(quickHandler, new ItemStack(Items.STICK, 5)) == 0 && ((PagedRoom.Finder<?>) quickHandler).nin$nextSlot(0, new ItemStack(Items.STICK), null) == ours.size());
        ours.get(500).setStack(new ItemStack(Items.STICK, 60));
        check("Takes what fits as soon as there is room", put(quickHandler, new ItemStack(Items.STICK, 5)) == 4 && ours.get(500).getCount() == 64);
        ((Holding.Tile) quick).nin$setHoldingLevel(3);
        check("Uses the pages a higher level brings", put(quickHandler, new ItemStack(Items.STICK, 5)) == 5 && quick.getInventorySlots(side).get(960).getCount() == 5);
        ((Holding.Tile) quick).nin$setHoldingLevel(0);
        check("Without pages, as in Mekanism", ((PagedRoom.Finder<?>) quickHandler).nin$nextSlot(3, new ItemStack(Items.STICK), null) == 3);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static ItemStack item(Random random) {
        return new ItemStack(random.nextInt(4) == 0 ? Items.DYE : random.nextBoolean() ? Items.ENDER_PEARL : Items.STICK, 1 + random.nextInt(16), random.nextInt(20));
    }

    private static TileEntityHybridStorage storage(int level) throws Exception {
        TileEntityHybridStorage storage = place(new TileEntityHybridStorage());
        ((Holding.Tile) storage).nin$setHoldingLevel(level);
        return storage;
    }

    private static EnumFacing side(TileEntityHybridStorage storage) {
        for (EnumFacing side : EnumFacing.values()) if (storage.getInventorySlots(side).size() > 100) return side;
        throw new AssertionError("no side takes items");
    }

    private static int put(IItemHandler inventory, ItemStack stack) {
        ItemStackHandler from = new ItemStackHandler(1);
        from.setStackInSlot(0, stack.copy());
        HandlerTransitRequest request = new HandlerTransitRequest(from);
        request.addItem(from.getStackInSlot(0), 0);
        return request.addToInventoryUnchecked(inventory, 0).getSendingAmount();
    }

    private static <T extends TileEntityContainerBlock> T place(T tile) throws Exception {
        TestWorld world = (TestWorld) unsafe.allocateInstance(TestWorld.class);
        world.tiles = new HashMap<>();
        world.tiles.put(BlockPos.ORIGIN, tile);
        tile.setWorld(world);
        tile.setPos(BlockPos.ORIGIN);
        return tile;
    }

}
