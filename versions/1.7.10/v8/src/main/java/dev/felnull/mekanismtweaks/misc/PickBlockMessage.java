package dev.felnull.mekanismtweaks.misc;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/** Asks the server for the item of a Mekanism block picked in creative mode, made with its contents, which the client does not know. */
public class PickBlockMessage implements IMessage {

    private int x;
    private int y;
    private int z;
    private int slot; // The hotbar slot the client put its item in, which the server may not have been told yet.

    public PickBlockMessage() {
    }

    public PickBlockMessage(int x, int y, int z, int slot) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.slot = slot;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        slot = buf.readByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeByte(slot);
    }

    public static boolean isMekanism(Block block) {
        String name = Block.blockRegistry.getNameForObject(block);
        return name != null && name.startsWith("Mekanism");
    }

    public static class Handler implements IMessageHandler<PickBlockMessage, IMessage> {

        /** Puts the item made here in the slot where the client has just put the one it made, as long as it is the same item; FML 1.7.10 handles messages on the server thread. */
        @Override
        public IMessage onMessage(PickBlockMessage message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().playerEntity;
            World world = player.worldObj;
            int x = message.x, y = message.y, z = message.z, slot = message.slot;
            if (!player.capabilities.isCreativeMode || !world.blockExists(x, y, z) || player.getDistanceSq(x, y, z) > 64 || slot < 0 || slot >= 9) return null;
            Block block = world.getBlock(x, y, z);
            if (!isMekanism(block)) return null;
            ItemStack stack = block.getPickBlock(new MovingObjectPosition(x, y, z, 1, Vec3.createVectorHelper(x, y, z)), world, x, y, z, player);
            ItemStack held = player.inventory.getStackInSlot(slot);
            if (stack == null || held == null || held.getItem() != stack.getItem() || held.getItemDamage() != stack.getItemDamage()) return null;
            player.inventory.setInventorySlotContents(slot, stack);
            return null;
        }

    }

}
