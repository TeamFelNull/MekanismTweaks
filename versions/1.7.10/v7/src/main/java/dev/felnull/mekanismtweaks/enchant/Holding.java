package dev.felnull.mekanismtweaks.enchant;

import cofh.core.enchantment.CoFHEnchantment;
import net.minecraft.block.Block;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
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
        if (level > 0) stack.addEnchantment(CoFHEnchantment.holding, level);
    }

    // The tile each kind of block makes, to tell whether its item takes Holding.
    private static final Map<Block, Map<Integer, Optional<TileEntity>>> placed = new HashMap<>();

    /** Whether the item places a block that keeps Holding, while its setting allows it. */
    public static boolean isPlacedTile(ItemStack stack) {
        Block block = Block.getBlockFromItem(stack.getItem());
        if (!(block instanceof TileBlock)) return false;
        TileEntity tile = placed.computeIfAbsent(block, made -> new HashMap<>())
                .computeIfAbsent(stack.getItem().getMetadata(stack.getItemDamage()), kind -> Optional.ofNullable(makeTile(block, kind))).orElse(null);
        return tile instanceof Tile && ((Tile) tile).nin$allowsHolding();
    }

    /** Null for a kind that is no block's, as an ore dictionary wildcard, or that makes no tile. */
    private static TileEntity makeTile(Block block, int kind) {
        return kind < 0 || kind > 15 || !block.hasTileEntity(kind) ? null : block.createTileEntity(null, kind);
    }

    /** How many times over the placed block's Holding makes what it holds or does. */
    public static double factor(TileEntity tile) {
        return factor(tile, tile instanceof Tile && ((Tile) tile).nin$allowsHolding());
    }

    /** By one setting of a block that more than one allow Holding on. */
    public static double factor(TileEntity tile, boolean allowed) {
        return allowed && tile instanceof Tile ? EnchantmentEffect.holdingCapacity(1D, ((Tile) tile).nin$getHoldingLevel()) : 1;
    }

    /** A block of Mekanism's or an add-on's, some of whose kinds make tiles that keep Holding. */
    public interface TileBlock {
    }

    public interface Tile {

        String NBT_KEY = "Holding";

        int nin$getHoldingLevel();

        void nin$setHoldingLevel(int level);

        default boolean nin$allowsHolding() {
            return true;
        }

        default void nin$setHoldingLevel(ItemStack stack) {
            nin$setHoldingLevel(EnchantmentHelper.getEnchantmentLevel(CoFHEnchantment.holding.effectId, stack));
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

    /** Mekanism saves the slot of an item as a byte, and leaves out negative ones when it loads them. That of a slot past a byte is saved here instead. */
    public static void saveSlot(NBTTagCompound item, int slot) {
        if (slot <= Byte.MAX_VALUE) return;
        item.setByte("Slot", (byte) -1);
        item.setInteger("LargeSlot", slot);
    }

    public static NBTTagCompound loadSlot(NBTTagCompound item, IInventory inventory) {
        int slot = item.getInteger("LargeSlot");
        if (slot > Byte.MAX_VALUE && slot < inventory.getSizeInventory()) inventory.setInventorySlotContents(slot, ItemStack.loadItemStackFromNBT(item));
        return item;
    }

}
