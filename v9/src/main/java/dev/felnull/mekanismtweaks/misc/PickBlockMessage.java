package dev.felnull.mekanismtweaks.misc;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Asks the server for the item of a Mekanism block picked in creative mode, made with its contents, which the client does not know. */
public class PickBlockMessage implements IMessage {

    private BlockPos pos;
    private int slot; // The hotbar slot the client put its item in, which the server may not have been told yet.

    public PickBlockMessage() {
    }

    public PickBlockMessage(BlockPos pos, int slot) {
        this.pos = pos;
        this.slot = slot;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        pos = BlockPos.fromLong(buf.readLong());
        slot = buf.readByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(pos.toLong());
        buf.writeByte(slot);
    }

    public static boolean isMekanism(Block block) {
        ResourceLocation name = block.getRegistryName();
        return name != null && name.getNamespace().startsWith("mekanism");
    }

    public static class Handler implements IMessageHandler<PickBlockMessage, IMessage> {

        @Override
        public IMessage onMessage(PickBlockMessage message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> pick(player, message.pos, message.slot));
            return null;
        }

        /** Puts the item made here in the slot where the client has just put the one it made, as long as it is the same item. */
        private static void pick(EntityPlayerMP player, BlockPos pos, int slot) {
            World world = player.world;
            if (!player.capabilities.isCreativeMode || !world.isBlockLoaded(pos) || player.getDistanceSq(pos) > 64 || !InventoryPlayer.isHotbar(slot)) return;
            IBlockState state = world.getBlockState(pos);
            if (!isMekanism(state.getBlock())) return;
            ItemStack stack = state.getBlock().getPickBlock(state, new RayTraceResult(new Vec3d(pos), EnumFacing.UP, pos), world, pos, player);
            ItemStack held = player.inventory.getStackInSlot(slot);
            if (stack.isEmpty() || held.getItem() != stack.getItem() || held.getMetadata() != stack.getMetadata()) return;
            player.inventory.setInventorySlotContents(slot, stack);
        }

    }

}
