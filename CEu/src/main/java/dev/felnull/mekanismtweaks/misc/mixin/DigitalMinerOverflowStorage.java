package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.misc.DigitalMinerOverflow;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import io.netty.buffer.ByteBuf;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.TileNetworkList;
import mekanism.client.gui.machine.GuiDigitalMiner;
import mekanism.client.gui.warning.WarningTracker.WarningType;
import mekanism.common.block.BlockMachine;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import mekanism.common.util.InventoryUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
class DigitalMinerOverflowStorage implements DigitalMinerOverflow.Holder {

    @Unique private static final int nin$OVERFLOW_PACKET = 0x4D544F46;
    @Unique private final DigitalMinerOverflow nin$overflow = new DigitalMinerOverflow();
    @Unique private boolean nin$clientOverflow;

    @Override
    public DigitalMinerOverflow nin$getOverflow() {
        return nin$overflow;
    }

    @Override
    public boolean nin$hasClientOverflow() {
        return nin$clientOverflow;
    }

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;canFunction(Lnet/minecraft/tileentity/TileEntity;)Z"))
    private boolean waitForOutput(boolean canFunction) {
        if (nin$overflow.isEmpty()) return canFunction;
        if (!Temp.isInjecting.get()) nin$drainOverflow();
        return canFunction && nin$overflow.isEmpty();
    }

    @Override
    public void nin$drainOverflow() {
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        miner.runContainerTransaction(() -> {
            if (nin$overflow.drain(stack -> InventoryUtils.insertItem(miner.getMiningOutputSlots(), stack, Action.EXECUTE, AutomationType.INTERNAL))) miner.markDirty();
        });
    }

    @ModifyExpressionValue(method = "add", at = @At(value = "INVOKE", target = "Lmekanism/common/util/InventoryUtils;insertItem(Ljava/util/List;Lnet/minecraft/item/ItemStack;Lmekanism/api/Action;Lmekanism/api/AutomationType;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack keepRemainder(ItemStack remainder) {
        if (!remainder.isEmpty()) {
            nin$overflow.store(remainder);
            ((TileEntityDigitalMiner) (Object) this).markDirty();
        }
        return remainder;
    }

    @Inject(method = "readCustomNBT", at = @At("RETURN"))
    private void readOverflow(NBTTagCompound tag, CallbackInfo ci) {
        nin$overflow.read(tag);
    }

    @Inject(method = "writeCustomNBT", at = @At("RETURN"))
    private void writeOverflow(NBTTagCompound tag, CallbackInfo ci) {
        nin$overflow.write(tag);
    }

    @Inject(method = "readSustainedData", at = @At("RETURN"))
    private void restoreOverflow(ItemStack stack, CallbackInfo ci) {
        if (stack.getItem() instanceof mekanism.common.item.ItemBlockMachine) nin$overflow.read(stack.getTagCompound());
    }

    @Inject(method = "getSmallPacket", at = @At("RETURN"))
    private void sendOverflow(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        cir.getReturnValue().add(nin$OVERFLOW_PACKET);
        cir.getReturnValue().add(!nin$overflow.isEmpty());
    }

    @Inject(method = "handlePacketData", at = @At("RETURN"))
    private void receiveOverflow(ByteBuf data, CallbackInfo ci) {
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        if (miner.getWorld().isRemote && data.readableBytes() == 5 && data.getInt(data.readerIndex()) == nin$OVERFLOW_PACKET) {
            data.skipBytes(Integer.BYTES);
            nin$clientOverflow = data.readBoolean();
        }
    }

}

@Mixin(value = BlockMachine.class, remap = false)
class DigitalMinerOverflowItem {

    @Inject(method = "getDropItem", at = @At("RETURN"))
    private void saveOverflowInItem(IBlockState state, IBlockAccess world, BlockPos pos, CallbackInfoReturnable<ItemStack> cir) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof DigitalMinerOverflow.Holder) {
            ((DigitalMinerOverflow.Holder) tile).nin$getOverflow().writeToItem(cir.getReturnValue());
        }
    }

}

@Mixin(value = GuiDigitalMiner.class, remap = false)
class DigitalMinerOverflowGui {

    @Inject(method = "addGuiElements", at = @At("RETURN"))
    private void showOverflow(CallbackInfo ci) {
        GuiDigitalMiner gui = (GuiDigitalMiner) (Object) this;
        DigitalMinerOverflow.Holder miner = (DigitalMinerOverflow.Holder) gui.getTileEntity();
        gui.trackWarning(WarningType.NO_SPACE_IN_OUTPUT, miner::nin$hasClientOverflow);
    }

}
