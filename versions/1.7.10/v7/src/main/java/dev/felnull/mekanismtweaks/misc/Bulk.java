package dev.felnull.mekanismtweaks.misc;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import io.netty.buffer.ByteBuf;
import mekanism.common.IUpgradeManagement;
import mekanism.common.Mekanism;
import mekanism.common.tile.TileEntityBoundingBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** Moves upgrades between a machine and its user: the client tells how many, by sneak-clicks and BulkInstallEight and BulkRemoveEight or the GUI, and the server moves them. */
public class Bulk {

    private static long lastHit = Long.MIN_VALUE; // The client's: the tick a left click on a machine was last handled, as holding it on hits every tick.
    private static long lastPress = Long.MIN_VALUE; // The client's: the tick of the last new click on a machine, and which.
    private static int lastX, lastY, lastZ;
    private static boolean lastInstall;
    public static boolean pressing; // The client's: whether the right click handled is a new press, not the button held on (BulkUpgradeClickPress).

    /** The machine at x, y, z taking Mekanism 7's upgrades, through its bounding blocks, or null. */
    public static IUpgradeManagement machine(World world, int x, int y, int z) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof TileEntityBoundingBlock) {
            TileEntityBoundingBlock bounding = (TileEntityBoundingBlock) tile;
            tile = world.getTileEntity(bounding.mainX, bounding.mainY, bounding.mainZ);
        }
        return tile instanceof IUpgradeManagement && ((IUpgradeManagement) tile).supportsUpgrades() ? (IUpgradeManagement) tile : null;
    }

    // Mekanism 7's upgrades as its removal message numbers them: 0 speed, 1 energy, -1 none.
    private static int type(ItemStack stack) {
        Item item = stack == null ? null : stack.getItem();
        return item == null ? -1 : item == Mekanism.SpeedUpgrade ? 0 : item == Mekanism.EnergyUpgrade ? 1 : -1;
    }

    private static int installed(IUpgradeManagement machine, int type) {
        return type == 0 ? machine.getSpeedMultiplier() : machine.getEnergyMultiplier();
    }

    private static void install(IUpgradeManagement machine, int type, int count) {
        if (type == 0) machine.setSpeedMultiplier(count);
        else machine.setEnergyMultiplier(count);
    }

    public static int max(int type) {
        return !MekanismTweaks.enableExtendedUpgrade ? 8 : type == 0 ? MekanismTweaks.maxSpeed : MekanismTweaks.maxEnergy; // Mekanism 7's 8 while the upgrade category is off.
    }

    /**
     * On the client, whether sneak-clicking x, y, z with held installs (right) or removes (left) its upgrade there, or bare-handed removes the most installed,
     * instead of using or hitting the block: one or 8, and all on a new click soon after the last. Tells the server how many.
     */
    @SideOnly(Side.CLIENT)
    public static boolean click(EntityPlayer player, int x, int y, int z, ItemStack held, boolean install, boolean pressed) {
        if (!player.isSneaking()) return false;
        int type = type(held);
        if (type < 0 && (install || held != null)) return false;
        if (machine(player.worldObj, x, y, z) == null) return false;

        long now = player.worldObj.getTotalWorldTime();
        if (!install && now - lastHit <= 1) { // Still the same left click, which removes no more.
            lastHit = now;
            return true;
        }
        if (!install) lastHit = now;

        boolean again = pressed && now - lastPress <= 4 && x == lastX && y == lastY && z == lastZ && install == lastInstall;
        if (pressed) {
            lastPress = now;
            lastX = x;
            lastY = y;
            lastZ = z;
            lastInstall = install;
        }
        int count = again ? Integer.MAX_VALUE : (install ? MekanismTweaks.bulkInstallEight : MekanismTweaks.bulkRemoveEight) ? 8 : 1;
        send(x, y, z, type, install ? count : -count);
        return true;
    }

    /** Installs up to count of type from the player's hand into the machine at x, y, z, or removes up to -count of them, or of its most installed if type is -1, to the player. */
    private static void move(EntityPlayerMP player, int x, int y, int z, int type, int count) {
        IUpgradeManagement machine = machine(player.worldObj, x, y, z);
        if (machine == null || player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > 64) return;
        if (type < 0) for (int upgrade = 0; upgrade < 2; upgrade++) if (installed(machine, upgrade) > (type < 0 ? 0 : installed(machine, type))) type = upgrade; // The server's count: the client's is updated only with the GUI.
        if (type < 0) return;

        if (count > 0) {
            ItemStack held = player.getCurrentEquippedItem();
            if (type(held) != type) return;
            int amount = Math.min(count, Math.min(held.stackSize, max(type) - installed(machine, type)));
            if (amount <= 0) return;
            install(machine, type, installed(machine, type) + amount);
            held.stackSize -= amount;
            if (held.stackSize <= 0) player.destroyCurrentEquippedItem();
            return;
        }

        int amount = Math.min(-count, installed(machine, type));
        install(machine, type, installed(machine, type) - amount);
        for (int left = amount; left > 0; ) {
            ItemStack stack = new ItemStack(type == 0 ? Mekanism.SpeedUpgrade : Mekanism.EnergyUpgrade);
            stack.stackSize = Math.min(left, stack.getMaxStackSize());
            left -= stack.stackSize;
            for (ItemStack slot : player.inventory.mainInventory) { // Onto its stacks first, as taking from a drawer.
                if (stack.stackSize <= 0) break;
                if (slot == null || !slot.isItemEqual(stack) || !ItemStack.areItemStackTagsEqual(slot, stack)) continue;
                int moved = Math.max(0, Math.min(stack.stackSize, slot.getMaxStackSize() - slot.stackSize));
                slot.stackSize += moved;
                stack.stackSize -= moved;
            }
            if (stack.stackSize <= 0) continue;
            if (player.getCurrentEquippedItem() == null) player.inventory.setInventorySlotContents(player.inventory.currentItem, stack); // Then the empty hand.
            else if (!player.inventory.addItemStackToInventory(stack)) player.dropPlayerItemWithRandomChoice(stack, false); // Then anywhere, dropping what does not fit.
        }
        player.inventoryContainer.detectAndSendChanges();
    }

    /** Sends to the server how many upgrades of type, or of the most installed if -1, to move, to install them if positive and remove them if negative. */
    @SideOnly(Side.CLIENT)
    public static void send(int x, int y, int z, int type, int count) {
        MekanismTweaks.network.sendToServer(new Message(x, y, z, type, count));
    }

    public static class Message implements IMessage, IMessageHandler<Message, IMessage> {

        private int x, y, z;
        private int type;
        private int count;

        public Message() {
        }

        public Message(int x, int y, int z, int type, int count) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.type = type;
            this.count = count;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            x = buf.readInt();
            y = buf.readInt();
            z = buf.readInt();
            type = buf.readInt();
            count = buf.readInt();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(x);
            buf.writeInt(y);
            buf.writeInt(z);
            buf.writeInt(type);
            buf.writeInt(count);
        }

        /** FML 1.7.10 handles messages on the server thread. */
        @Override
        public IMessage onMessage(Message message, MessageContext context) {
            if (message.type >= -1 && message.type <= 1) move(context.getServerHandler().playerEntity, message.x, message.y, message.z, message.type, message.count);
            return null;
        }

    }

}
