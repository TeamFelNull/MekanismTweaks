package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import io.netty.buffer.ByteBuf;
import mekanism.common.Upgrade;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.item.ItemUpgrade;
import mekanism.common.tile.TileEntityBoundingBlock;
import mekanism.common.tile.component.TileComponentUpgrade;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.ItemHandlerHelper;

/** Moves upgrades between a machine and its user: the client tells how many, by sneak-clicks and BulkInstallEight and BulkRemoveEight or the GUI, and the server moves them. */
public class Bulk {

    private static long lastHit = Long.MIN_VALUE; // The client's: the tick a left click on a machine was last handled, as holding it on hits every tick.
    private static long lastPress = Long.MIN_VALUE; // The client's: the tick of the last new click on a machine, and which.
    private static BlockPos lastPos;
    private static boolean lastInstall;
    public static boolean pressing; // The client's: whether the right click handled is a new press, not the button held on (BulkUpgradeClickPress).

    /** The upgrades of the machine at pos, through its bounding blocks, or null. */
    public static TileComponentUpgrade component(World world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityBoundingBlock) tile = ((TileEntityBoundingBlock) tile).getMainTile();
        return tile instanceof IUpgradeTile ? ((IUpgradeTile) tile).getComponent() : null;
    }

    /**
     * On the client, whether sneak-clicking pos with held installs (right) or removes (left) its upgrade there, or bare-handed removes the most installed,
     * instead of using or hitting the block: one or 8, and all on a new click soon after the last. Tells the server how many.
     */
    @SideOnly(Side.CLIENT)
    public static boolean click(EntityPlayer player, BlockPos pos, ItemStack held, boolean install, boolean pressed) {
        if (!player.isSneaking()) return false;
        Upgrade type = held.getItem() instanceof ItemUpgrade ? ((ItemUpgrade) held.getItem()).getUpgradeType(held) : null;
        if (type == null && (install || !held.isEmpty())) return false;
        TileComponentUpgrade component = component(player.world, pos);
        if (component == null || type != null && !component.supports(type)) return false;

        long now = player.world.getTotalWorldTime();
        if (!install && now - lastHit <= 1) { // Still the same left click, which removes no more.
            lastHit = now;
            return true;
        }
        if (!install) lastHit = now;

        boolean again = pressed && now - lastPress <= 4 && pos.equals(lastPos) && install == lastInstall;
        if (pressed) {
            lastPress = now;
            lastPos = pos;
            lastInstall = install;
        }
        int count = again ? Integer.MAX_VALUE : (install ? MekanismTweaks.bulkInstallEight : MekanismTweaks.bulkRemoveEight) ? 8 : 1;
        send(pos, type, install ? count : -count);
        return true;
    }

    /** Installs up to count of type from the player's hands into the machine at pos, or removes up to -count of them, or of its most installed if type is null, to the player. */
    private static void move(EntityPlayerMP player, BlockPos pos, Upgrade type, int count) {
        TileComponentUpgrade component = component(player.world, pos);
        if (component == null || player.getDistanceSq(pos) > 64) return;
        if (type == null) for (Upgrade upgrade : Upgrade.values()) if (component.getUpgrades(upgrade) > (type == null ? 0 : component.getUpgrades(type))) type = upgrade; // The server's count: the client's is updated only with the GUI.
        if (type == null || !component.supports(type)) return;

        if (count > 0) {
            for (EnumHand hand : EnumHand.values()) {
                ItemStack held = player.getHeldItem(hand);
                if (!(held.getItem() instanceof ItemUpgrade) || ((ItemUpgrade) held.getItem()).getUpgradeType(held) != type) continue;
                int amount = Math.min(count, Math.min(held.getCount(), type.getMax() - component.getUpgrades(type)));
                for (int i = 0; i < amount; i++) component.addUpgrade(type);
                held.shrink(amount);
                return;
            }
            return;
        }

        int amount = Math.min(-count, component.getUpgrades(type));
        for (int i = 0; i < amount; i++) component.removeUpgrade(type);
        for (int left = amount; left > 0; ) {
            ItemStack stack = type.getStack();
            stack.setCount(Math.min(left, stack.getMaxStackSize()));
            left -= stack.getCount();
            for (ItemStack slot : player.inventory.mainInventory) { // Onto its stacks first, as taking from a drawer.
                if (stack.isEmpty()) break;
                if (!ItemHandlerHelper.canItemStacksStack(slot, stack)) continue;
                int moved = Math.max(0, Math.min(stack.getCount(), slot.getMaxStackSize() - slot.getCount()));
                slot.grow(moved);
                stack.shrink(moved);
            }
            if (stack.isEmpty()) continue;
            if (player.getHeldItemMainhand().isEmpty()) player.setHeldItem(EnumHand.MAIN_HAND, stack); // Then the empty hand.
            else ItemHandlerHelper.giveItemToPlayer(player, stack); // Then anywhere, dropping what does not fit.
        }
    }

    /** Sends to the server how many upgrades of type, or of the most installed if null, to move, to install them if positive and remove them if negative. */
    @SideOnly(Side.CLIENT)
    public static void send(BlockPos pos, Upgrade type, int count) {
        MekanismTweaks.network.sendToServer(new Message(pos, type, count));
    }

    public static class Message implements IMessage, IMessageHandler<Message, IMessage> {

        private BlockPos pos;
        private int type;
        private int count;

        public Message() {
        }

        public Message(BlockPos pos, Upgrade type, int count) {
            this.pos = pos;
            this.type = type == null ? -1 : type.ordinal();
            this.count = count;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            pos = BlockPos.fromLong(buf.readLong());
            type = buf.readInt();
            count = buf.readInt();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeLong(pos.toLong());
            buf.writeInt(type);
            buf.writeInt(count);
        }

        @Override
        public IMessage onMessage(Message message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            if (message.type >= -1 && message.type < Upgrade.values().length)
                player.getServerWorld().addScheduledTask(() -> move(player, message.pos, message.type < 0 ? null : Upgrade.values()[message.type], message.count));
            return null;
        }

    }

}
