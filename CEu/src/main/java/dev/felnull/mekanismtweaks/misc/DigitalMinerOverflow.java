package dev.felnull.mekanismtweaks.misc;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;
import java.util.function.UnaryOperator;

public final class DigitalMinerOverflow {

    private static final String TAG = "MekanismTweaksOverflow";

    private final List<ItemStack> pending = new ArrayList<>();

    public interface Holder {
        DigitalMinerOverflow nin$getOverflow();
        boolean nin$hasClientOverflow();
        void nin$drainOverflow();
    }

    public boolean isEmpty() {
        return pending.isEmpty();
    }

    public void store(ItemStack stack) {
        if (!stack.isEmpty()) pending.add(stack.copy());
    }

    public boolean drain(UnaryOperator<ItemStack> insert) {
        boolean changed = false;
        for (ListIterator<ItemStack> it = pending.listIterator(); it.hasNext();) {
            ItemStack stack = it.next();
            int count = stack.getCount();
            ItemStack remainder = insert.apply(stack);
            if (remainder.isEmpty()) it.remove();
            else it.set(remainder);
            changed |= remainder.getCount() != count;
        }
        return changed;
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
