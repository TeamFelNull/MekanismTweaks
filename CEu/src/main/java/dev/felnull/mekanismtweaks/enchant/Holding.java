package dev.felnull.mekanismtweaks.enchant;

import cofh.core.init.CoreEnchantments;
import dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.ItemCapabilityStack;
import dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.ItemInventoryStack;
import mekanism.api.IContentsListener;
import mekanism.common.capabilities.ItemCapabilityWrapper;
import mekanism.common.inventory.ItemStackMekanismInventory;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntSupplier;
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

    /** A capacity or a rate of a tank of CEu's item handler, under the item's Holding. */
    public static int holdingCapacity(int capacity, IContentsListener handler) {
        return (int) Math.min(Integer.MAX_VALUE, holdingCapacity((double) capacity, handler));
    }

    public static double holdingCapacity(double capacity, IContentsListener handler) {
        ItemStack stack = stackOf(handler);
        return stack == null ? capacity : EnchantmentEffect.holdingCapacity(capacity, stack);
    }

    public static void restoreHolding(ItemStack stack, TileEntity tile) {
        if (tile instanceof PlacedTile) ((PlacedTile) tile).nin$setHoldingLevel(stack);
    }

    /** The stack of CEu's item handler or item inventory, a container's or a slot's listener, or null for another listener or while the handler is being made. */
    public static ItemStack stackOf(IContentsListener handler) {
        if (handler instanceof ItemStackMekanismInventory) return ((ItemInventoryStack) handler).nin$getStack();
        if (!(handler instanceof ItemCapabilityWrapper.ItemCapability) || ((ItemCapabilityStack) handler).nin$getWrapper() == null) return null;
        return ((ItemCapabilityWrapper.ItemCapability) handler).getStack();
    }

    // The tile each kind of block makes, to tell whether its item takes Holding.
    private static final Map<Block, Map<Integer, Optional<TileEntity>>> placed = new HashMap<>();

    /** Whether the item places a block that keeps Holding, while its setting allows it. */
    public static boolean isPlacedTile(ItemStack stack) {
        if (!(stack.getItem() instanceof ItemBlock)) return false;
        Block block = ((ItemBlock) stack.getItem()).getBlock();
        if (!(block instanceof TileBlock)) return false;
        TileEntity tile = placed.computeIfAbsent(block, made -> new HashMap<>())
                .computeIfAbsent(stack.getItem().getMetadata(stack.getMetadata()), kind -> Optional.ofNullable(makeTile(block, kind))).orElse(null);
        return tile instanceof Tile && ((Tile) tile).nin$allowsHolding();
    }

    /** Null for a kind that the block has none of, as an ore dictionary wildcard, or that makes no tile. */
    private static TileEntity makeTile(Block block, int kind) {
        if (block.getBlockState().getValidStates().stream().noneMatch(state -> block.getMetaFromState(state) == kind)) return null;
        IBlockState state = block.getStateFromMeta(kind);
        return block.hasTileEntity(state) ? block.createTileEntity(null, state) : null;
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

        default boolean nin$allowsHolding() {
            return true;
        }

        int nin$getHoldingLevel();

        void nin$setHoldingLevel(int level);

        default void nin$setHoldingLevel(ItemStack stack) {
            nin$setHoldingLevel(EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, stack));
        }

    }

    /** Extra storage items whose native energy accessor has Holding support. */
    public interface StorageItem {
    }

    /** A storage block whose item uses a shared machine item class. */
    public interface StorageBlock {
    }

    /** An add-on's transmitter block that is not Mekanism's BlockTransmitter. */
    public interface TransmitterBlock {
    }

    /** A tile whose Holding level the shared placement (MekanismPlacementData.restoreCommon) puts in, and the block's or the add-on's shared drop takes back. */
    public interface PlacedTile extends Tile {
    }

    /** Storage that CEu sizes by the tier alone, told whose Holding level it takes: its tile's or its item's. */
    public interface Part {

        void nin$setHolding(IntSupplier level);

    }

    /** A tile whose slots CEu makes before the level comes, so the level makes them again. */
    public interface Slots {

        void nin$remakeSlots();

    }

    /** Slots shown a page at a time, which the one looking at them turns. */
    public interface Pages {

        int nin$getPages();

        int nin$getPage();

        void nin$setPage(int page);

        default void nin$turnPage(int by) {
            nin$setPage(Math.floorMod(nin$getPage() + by, nin$getPages()));
        }

        default <S extends BasicInventorySlot> S nin$onPage(int page, S slot) {
            slot.setEnabledSupplier(() -> nin$getPage() == page);
            return slot;
        }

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
