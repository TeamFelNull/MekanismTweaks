package dev.felnull.mekanismtweaks.enchant;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Where a paged storage has room for an item: its empty slots and, for each kind of item, the slots not full of it, kept up to date by the slots' notices of change. */
public class PagedRoom {

    private static final Hash.Strategy<ItemStack> KIND = new Hash.Strategy<ItemStack>() {
        @Override
        public int hashCode(ItemStack stack) {
            return 31 * (31 * System.identityHashCode(stack.getItem()) + stack.getMetadata()) + Objects.hashCode(stack.getTagCompound());
        }

        @Override
        public boolean equals(ItemStack stack, ItemStack other) {
            return stack == other || stack != null && other != null && ItemHandlerHelper.canItemStacksStack(stack, other);
        }
    };

    // The storage's lists of slots by side, themselves the same object until the slots are made again.
    private final Map<List<IInventorySlot>, Slots> lists = new IdentityHashMap<>();

    /** The first slot from the given one that may take the item, or the number of slots. */
    public synchronized int nextSlot(List<IInventorySlot> list, int from, ItemStack stack) {
        return lists.computeIfAbsent(list, Slots::new).next(from, stack);
    }

    /** The slots were made again. */
    public synchronized void clear() {
        lists.clear();
    }

    private class Slots {

        private final IInventorySlot[] slots;
        private final BitSet changed = new BitSet();
        private final BitSet open = new BitSet(); // Empty, or of a kind of slot with rules of its own.
        private final Map<ItemStack, BitSet> partial = new Object2ObjectOpenCustomHashMap<>(KIND);
        private final ItemStack[] partialKinds;

        Slots(List<IInventorySlot> list) {
            slots = list.toArray(new IInventorySlot[0]);
            partialKinds = new ItemStack[slots.length];
            for (int i = 0; i < slots.length; i++) {
                int slot = i;
                if (slots[i].getClass() == BasicInventorySlot.class) ((Watched) slots[i]).nin$watch(() -> change(slot));
            }
            changed.set(0, slots.length);
        }

        private void change(int slot) {
            synchronized (PagedRoom.this) {
                changed.set(slot);
            }
        }

        int next(int from, ItemStack stack) {
            for (int slot = changed.nextSetBit(0); slot >= 0; slot = changed.nextSetBit(slot + 1)) update(slot);
            changed.clear();

            int empty = open.nextSetBit(from);
            BitSet sameKind = partial.get(stack);
            int same = sameKind == null ? -1 : sameKind.nextSetBit(from);
            return empty < 0 ? same < 0 ? slots.length : same : same < 0 ? empty : Math.min(empty, same);
        }

        private void update(int slot) {
            if (partialKinds[slot] != null) {
                BitSet sameKind = partial.get(partialKinds[slot]);
                sameKind.clear(slot);
                if (sameKind.isEmpty()) partial.remove(partialKinds[slot]);
                partialKinds[slot] = null;
            }

            ItemStack stack = slots[slot].getStack();
            boolean basic = slots[slot].getClass() == BasicInventorySlot.class;
            open.set(slot, stack.isEmpty() || !basic);
            if (stack.isEmpty() || !basic || stack.getCount() >= slots[slot].getLimit(stack)) return;
            partialKinds[slot] = ItemHandlerHelper.copyStackWithSize(stack, 1);
            partial.computeIfAbsent(partialKinds[slot], kind -> new BitSet()).set(slot);
        }

    }

    /** A slot telling of every change to its stack. */
    public interface Watched {

        void nin$watch(Runnable watcher);

    }

    /** A storage, or its handler for a side, that tells where to put an item at once. */
    public interface Finder<S> {

        int nin$nextSlot(int from, ItemStack stack, S side);

    }

}
