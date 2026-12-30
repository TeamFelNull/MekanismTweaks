package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.misc.DigitalMinerOverflow;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import io.netty.buffer.ByteBuf;
import mekanism.client.gui.GuiDigitalMiner;
import mekanism.common.block.BlockMachine;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.ArrayList;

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

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;canFunction(Lnet/minecraft/tileentity/TileEntity;)Z"))
    private boolean waitForOutput(boolean canFunction) {
        if (nin$overflow.isEmpty()) return canFunction;
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        if (!Temp.isInjecting.get()) nin$overflow.drain(miner);
        if (nin$overflow.isEmpty()) return canFunction;
        miner.setActive(false);
        return false;
    }

    @Inject(method = "readFromNBT", at = @At("RETURN"), remap = true)
    private void readOverflow(NBTTagCompound tag, CallbackInfo ci) {
        nin$overflow.read(tag);
    }

    @Inject(method = "writeToNBT", at = @At("RETURN"), remap = true)
    private void writeOverflow(NBTTagCompound tag, CallbackInfo ci) {
        nin$overflow.write(tag);
    }

    @Inject(method = "readSustainedData", at = @At("RETURN"))
    private void restoreOverflow(ItemStack stack, CallbackInfo ci) {
        if (stack.getItem() instanceof mekanism.common.item.ItemBlockMachine) nin$overflow.read(stack.getTagCompound());
    }

    @Inject(method = "getSmallPacket", at = @At("RETURN"))
    private void sendOverflow(ArrayList data, CallbackInfoReturnable<ArrayList> cir) {
        cir.getReturnValue().add(nin$OVERFLOW_PACKET);
        cir.getReturnValue().add(!nin$overflow.isEmpty());
    }

    @Inject(method = "handlePacketData", at = @At("RETURN"))
    private void receiveOverflow(ByteBuf data, CallbackInfo ci) {
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        if (miner.getWorldObj().isRemote && data.readableBytes() == 5 && data.getInt(data.readerIndex()) == nin$OVERFLOW_PACKET) {
            data.skipBytes(Integer.BYTES);
            nin$clientOverflow = data.readBoolean();
        }
    }

}

@Mixin(value = BlockMachine.class, remap = false)
class DigitalMinerOverflowItem {

    @Inject(method = "getPickBlock(Lnet/minecraft/util/MovingObjectPosition;Lnet/minecraft/world/World;IIILnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/item/ItemStack;", at = @At("RETURN"))
    private void saveOverflowInItem(MovingObjectPosition target, World world, int x, int y, int z, EntityPlayer player, CallbackInfoReturnable<ItemStack> cir) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof DigitalMinerOverflow.Holder) {
            ((DigitalMinerOverflow.Holder) tile).nin$getOverflow().writeToItem(cir.getReturnValue());
        }
    }

}

@Mixin(value = GuiDigitalMiner.class, remap = false)
class DigitalMinerOverflowGui {

    @ModifyArgs(method = "drawGuiContainerForegroundLayer", remap = true, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawString(Ljava/lang/String;III)I", ordinal = 2))
    private void showOverflow(Args args) {
        DigitalMinerOverflow.Holder miner = (DigitalMinerOverflow.Holder) ((GuiDigitalMiner) (Object) this).tileEntity;
        if (miner.nin$hasClientOverflow()) {
            args.set(0, I18n.format("mekanismtweaks.digitalMiner.outputFull"));
            args.set(3, 0xFF5555);
        }
    }

}
