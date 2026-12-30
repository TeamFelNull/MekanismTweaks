package dev.felnull.mekanismtweaks.misc;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class DigitalMinerOverflow {

    private static final String TAG = "MekanismTweaksOverflow";
    private static final int OUTPUT_SLOTS = 27;

    private final List<ItemStack> pending = new ArrayList<>();

    public interface Holder {
        DigitalMinerOverflow nin$getOverflow();
        boolean nin$hasClientOverflow();
    }

    public boolean isEmpty() {
        return pending.isEmpty();
    }

    public void store(IInventory inventory, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (insert(inventory, stack)) pending.add(stack);
        inventory.markDirty();
    }

    public void drain(IInventory inventory) {
        boolean changed = false;
        for (Iterator<ItemStack> it = pending.iterator(); it.hasNext();) {
            ItemStack stack = it.next();
            int before = stack.getCount();
            if (!insert(inventory, stack)) it.remove();
            changed |= stack.getCount() != before;
        }
        if (changed) inventory.markDirty();
    }

    /** Returns whether any of the stack is still left. */
    private static boolean insert(IInventory inventory, ItemStack stack) {
        int limit = Math.min(stack.getMaxStackSize(), inventory.getInventoryStackLimit());
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            ItemStack existing = inventory.getStackInSlot(i);
            if (existing.isEmpty() || !ItemHandlerHelper.canItemStacksStack(existing, stack)) continue;
            int count = Math.min(stack.getCount(), limit - existing.getCount());
            if (count <= 0) continue;
            existing.grow(count);
            stack.shrink(count);
            if (stack.isEmpty()) return false;
        }
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) continue;
            int count = Math.min(stack.getCount(), limit);
            ItemStack placed = stack.copy();
            placed.setCount(count);
            inventory.setInventorySlotContents(i, placed);
            stack.shrink(count);
            if (stack.isEmpty()) return false;
        }
        return true;
    }

    public void write(NBTTagCompound tag) {
        if (isEmpty()) {
            tag.removeTag(TAG);
            return;
        }
        NBTTagList items = new NBTTagList();
        for (ItemStack stack : pending) {
            NBTTagCompound item = stack.writeToNBT(new NBTTagCompound());
            item.setByte("Count", (byte) 1);
            item.setInteger("Amount", stack.getCount());
            items.appendTag(item);
        }
        tag.setTag(TAG, items);
    }

    public void read(NBTTagCompound tag) {
        pending.clear();
        if (tag == null) return;
        NBTTagList items = tag.getTagList(TAG, 10);
        for (int i = 0; i < items.tagCount(); i++) {
            NBTTagCompound item = items.getCompoundTagAt(i);
            ItemStack stack = new ItemStack(item);
            int count = item.getInteger("Amount");
            if (stack.isEmpty() || count <= 0) continue;
            stack.setCount(count);
            pending.add(stack);
        }
    }

    public void writeToItem(ItemStack stack) {
        if (isEmpty()) return;
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        write(stack.getTagCompound());
    }

}
