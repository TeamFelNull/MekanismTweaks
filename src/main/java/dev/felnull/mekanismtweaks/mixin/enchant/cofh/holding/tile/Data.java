package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import dev.felnull.mekanismtweaks.IHoldingTile;
import io.netty.buffer.ByteBuf;
import mekanism.api.TileNetworkList;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every Holding tile inherits these, so its level comes before its own tier, tank and items.
 */
@Mixin(value = TileEntityBasicBlock.class, remap = false)
public class Data {

    @Inject(method = "readFromNBT", at = @At("HEAD"), remap = true)
    private void readHolding(NBTTagCompound nbtTags, CallbackInfo ci) {
        if (this instanceof IHoldingTile) ((IHoldingTile) this).setHoldingLevel(nbtTags.getInteger(IHoldingTile.NBT_KEY));
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"), remap = true)
    private void writeHolding(NBTTagCompound nbtTags, CallbackInfoReturnable<NBTTagCompound> cir) {
        if (this instanceof IHoldingTile) nbtTags.setInteger(IHoldingTile.NBT_KEY, ((IHoldingTile) this).getHoldingLevel());
    }

    @Inject(method = "getNetworkedData", at = @At("RETURN"))
    private void sendHolding(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        if (this instanceof IHoldingTile) data.add(((IHoldingTile) this).getHoldingLevel());
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveHolding(ByteBuf dataStream, CallbackInfo ci) {
        if (this instanceof IHoldingTile && ((TileEntityBasicBlock) (Object) this).getWorld().isRemote) ((IHoldingTile) this).setHoldingLevel(dataStream.readInt());
    }

}
