package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import dev.felnull.mekanismtweaks.enchant.Holding;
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
        if (this instanceof Holding.Tile) ((Holding.Tile) this).nin$setHoldingLevel(nbtTags.getInteger(Holding.Tile.NBT_KEY));
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"), remap = true)
    private void writeHolding(NBTTagCompound nbtTags, CallbackInfoReturnable<NBTTagCompound> cir) {
        if (this instanceof Holding.Tile) nbtTags.setInteger(Holding.Tile.NBT_KEY, ((Holding.Tile) this).nin$getHoldingLevel());
    }

    @Inject(method = "getNetworkedData", at = @At("RETURN"))
    private void sendHolding(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        if (this instanceof Holding.Tile) data.add(((Holding.Tile) this).nin$getHoldingLevel());
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveHolding(ByteBuf dataStream, CallbackInfo ci) {
        if (this instanceof Holding.Tile && ((TileEntityBasicBlock) (Object) this).getWorld().isRemote) ((Holding.Tile) this).nin$setHoldingLevel(dataStream.readInt());
    }

}
