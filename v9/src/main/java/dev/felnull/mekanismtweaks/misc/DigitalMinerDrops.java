package dev.felnull.mekanismtweaks.misc;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityShulkerBox;
import net.minecraft.world.World;
import net.minecraftforge.items.CapabilityItemHandler;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Receives the items a container drops as the Digital Miner replaces its block.
 */
public final class DigitalMinerDrops {

    private static final ThreadLocal<DigitalMinerDrops> active = new ThreadLocal<>();

    private final World world;
    private final int x, y, z;
    private final Deque<EntityItem> items = new ArrayDeque<>();

    public static DigitalMinerDrops forContainer(World world, int x, int y, int z, TileEntity tile) {
        if (tile == null || tile instanceof TileEntityShulkerBox) return null; // Mekanism collects the box with its contents.
        if (!(tile instanceof IInventory) && !tile.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null)) return null;
        return new DigitalMinerDrops(world, x, y, z);
    }

    private DigitalMinerDrops(World world, int x, int y, int z) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public boolean replace(BooleanSupplier operation) {
        DigitalMinerDrops previous = active.get();
        active.set(this);
        boolean replaced = false;
        try {
            replaced = operation.getAsBoolean();
            return replaced;
        } finally {
            if (previous == null) active.remove();
            else active.set(previous);
            if (!replaced) drop();
        }
    }

    public static boolean capture(World world, Entity entity) {
        if (!(entity instanceof EntityItem)) return false;
        DigitalMinerDrops drops = active.get();
        if (drops == null || world != drops.world
                || entity.posX < drops.x || entity.posX >= drops.x + 1.0
                || entity.posY < drops.y || entity.posY >= drops.y + 1.0
                || entity.posZ < drops.z || entity.posZ >= drops.z + 1.0) return false;
        drops.items.add((EntityItem) entity);
        return true;
    }

    public void store(Consumer<ItemStack> add) {
        EntityItem item;
        while ((item = items.pollFirst()) != null) {
            ItemStack stack = item.getItem();
            if (!item.isDead && !stack.isEmpty()) add.accept(stack);
        }
    }

    public void drop() {
        EntityItem item;
        while ((item = items.pollFirst()) != null) if (!item.isDead) world.spawnEntity(item);
    }

}
