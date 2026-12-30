package dev.felnull.mekanismtweaks.misc;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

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
        if (stack == null || stack.stackSize <= 0) return;
        if (insert(inventory, stack)) pending.add(stack);
        inventory.markDirty();
    }

    public void drain(IInventory inventory) {
        boolean changed = false;
        for (Iterator<ItemStack> it = pending.iterator(); it.hasNext();) {
            ItemStack stack = it.next();
            int before = stack.stackSize;
            if (!insert(inventory, stack)) it.remove();
            changed |= stack.stackSize != before;
        }
        if (changed) inventory.markDirty();
    }

    /** Returns whether any of the stack is still left. */
    private static boolean insert(IInventory inventory, ItemStack stack) {
        int limit = Math.min(stack.getMaxStackSize(), inventory.getInventoryStackLimit());
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            ItemStack existing = inventory.getStackInSlot(i);
            if (existing == null || !existing.isItemEqual(stack) || !ItemStack.areItemStackTagsEqual(existing, stack)) continue;
            int count = Math.min(stack.stackSize, limit - existing.stackSize);
            if (count <= 0) continue;
            existing.stackSize += count;
            stack.stackSize -= count;
            if (stack.stackSize <= 0) return false;
        }
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            if (inventory.getStackInSlot(i) != null) continue;
            int count = Math.min(stack.stackSize, limit);
            ItemStack placed = stack.copy();
            placed.stackSize = count;
            inventory.setInventorySlotContents(i, placed);
            stack.stackSize -= count;
            if (stack.stackSize <= 0) return false;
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
            item.setInteger("Amount", stack.stackSize);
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
            ItemStack stack = ItemStack.loadItemStackFromNBT(item);
            int count = item.getInteger("Amount");
            if (stack == null || count <= 0) continue;
            stack.stackSize = count;
            pending.add(stack);
        }
    }

    public void writeToItem(ItemStack stack) {
        if (isEmpty()) return;
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        write(stack.getTagCompound());
    }

}
