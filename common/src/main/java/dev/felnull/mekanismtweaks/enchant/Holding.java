package dev.felnull.mekanismtweaks.enchant;

import cofh.core.init.CoreEnchantments;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public class Holding {

    // How many times over the Holding storage block being updated fills and empties its slots' items through Mekanism's item interfaces; 1 elsewhere.
    public static final ThreadLocal<Integer> slotSpeed = ThreadLocal.withInitial(() -> 1);

    /** Moves energy or gas between a storage block and its slot's item at the block's Holding speed. */
    public static <T> T atSlotSpeed(int level, Supplier<T> transfer) {
        slotSpeed.set(EnchantmentEffect.holdingCapacity(1, level));
        try {
            return transfer.get();
        } finally {
            slotSpeed.remove();
        }
    }

    /** Puts the placed block's Holding on the item it drops. */
    public static void dropHolding(TileEntity tile, ItemStack stack) {
        int level = tile instanceof Tile ? ((Tile) tile).nin$getHoldingLevel() : 0;
        if (level > 0) stack.addEnchantment(CoreEnchantments.holding, level);
    }

    public interface Tile {

        String NBT_KEY = "Holding";

        int nin$getHoldingLevel();

        void nin$setHoldingLevel(int level);

        default void nin$setHoldingLevel(ItemStack stack) {
            nin$setHoldingLevel(EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, stack));
        }

    }

    /** Slots shown a page at a time, which the one looking at them turns. */
    public interface Pages {

        int nin$getPages();

        int nin$getPage();

        void nin$setPage(int page);

        default void nin$turnPage(int by) {
            nin$setPage(Math.floorMod(nin$getPage() + by, nin$getPages()));
        }

        default <S extends Slot> S nin$onPage(int page, S slot) {
            ((PageSlot) slot).nin$setShown(() -> nin$getPage() == page);
            return slot;
        }

    }

    /** A container's slot, which can be told when it shows. */
    public interface PageSlot {

        void nin$setShown(BooleanSupplier shown);

    }

    /** The slots, longer or shorter, with the items there is room for. */
    public static NonNullList<ItemStack> resize(NonNullList<ItemStack> slots, int size) {
        if (slots.size() == size) return slots;
        NonNullList<ItemStack> resized = NonNullList.withSize(size, ItemStack.EMPTY);
        for (int slot = 0; slot < Math.min(size, slots.size()); slot++) resized.set(slot, slots.get(slot));
        return resized;
    }

    /** Mekanism saves the slot of an item as a byte, and leaves out negative ones when it loads them. That of a slot past a byte is saved here instead. */
    public static void saveSlot(NBTTagCompound item, int slot) {
        if (slot <= Byte.MAX_VALUE) return;
        item.setByte("Slot", (byte) -1);
        item.setInteger("LargeSlot", slot);
    }

    public static NBTTagCompound loadSlot(NBTTagCompound item, IInventory inventory) {
        int slot = item.getInteger("LargeSlot");
        if (slot > Byte.MAX_VALUE && slot < inventory.getSizeInventory()) inventory.setInventorySlotContents(slot, new ItemStack(item));
        return item;
    }

    /** The stack can receive its enchantments after Forge creates this handler. */
    public static final class FluidHandler extends FluidHandlerItemStack {

        private final int baseCapacity;

        public FluidHandler(ItemStack container, int capacity) {
            super(container, capacity);
            baseCapacity = capacity;
        }

        private void updateCapacity() {
            capacity = EnchantmentEffect.holdingCapacity(baseCapacity, container);
        }

        @Override
        public IFluidTankProperties[] getTankProperties() {
            updateCapacity();
            return super.getTankProperties();
        }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            updateCapacity();
            return super.fill(resource, doFill);
        }

    }

}
