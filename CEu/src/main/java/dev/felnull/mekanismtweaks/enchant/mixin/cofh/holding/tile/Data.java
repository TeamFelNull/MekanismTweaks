package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import io.netty.buffer.ByteBuf;
import mekanism.api.IContentsListener;
import mekanism.api.TileNetworkList;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.transmitters.TransmissionType;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Every Holding tile inherits these, so its level comes before its own tier, tank and items.
 */
@Mixin(value = TileEntityBasicBlock.class, remap = false)
public class Data {

    @Inject(method = "readCustomNBT", at = @At("HEAD"))
    private void readHolding(NBTTagCompound nbtTags, CallbackInfo ci) {
        if (this instanceof Holding.Tile) ((Holding.Tile) this).nin$setHoldingLevel(nbtTags.getInteger(Holding.Tile.NBT_KEY));
    }

    @Inject(method = "writeCustomNBT", at = @At("TAIL"))
    private void writeHolding(NBTTagCompound nbtTags, CallbackInfo ci) {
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

@Mixin(value = TileEntityContainerBlock.class, remap = false)
abstract class DataSlots implements Holding.Slots {

    @Shadow public abstract List<IInventorySlot> getInventorySlots(@Nullable EnumFacing side);

    @Shadow protected abstract IInventorySlotHolder getInitialInventory(IContentsListener listener);

    @Shadow protected abstract IContentsListener contentsListener(TransmissionType type);

    @Shadow protected abstract void setInventorySlotHolder(IInventorySlotHolder slotHolder);

    @Override
    public void nin$remakeSlots() {
        List<IInventorySlot> slots = getInventorySlots(null);
        IInventorySlotHolder holder = getInitialInventory(contentsListener(TransmissionType.ITEM));
        List<IInventorySlot> resized = holder.getInventorySlots(null);
        for (int slot = 0; slot < Math.min(slots.size(), resized.size()); slot++) resized.get(slot).setStack(slots.get(slot).getStack());
        setInventorySlotHolder(holder);
    }

}

/** A tier upgrade that replaces the tile, as into another block: the new tile gets the level before the data, which its capacity limits. */
@Mixin(value = UpgradeUtils.class, remap = false)
class DataUpgrade {

    @WrapOperation(method = "replaceTileForUpgrade", at = @At(value = "INVOKE", target = "Lmekanism/common/util/UpgradeUtils;parseUpgradeData(Lnet/minecraft/tileentity/TileEntity;Lmekanism/common/upgrade/IUpgradeData;)Z"))
    private static boolean keepHolding(TileEntity upgradedTile, IUpgradeData upgradeData, Operation<Boolean> original, @Local(argsOnly = true) TileEntity sourceTile) {
        if (sourceTile instanceof Holding.Tile && upgradedTile instanceof Holding.Tile)
            ((Holding.Tile) upgradedTile).nin$setHoldingLevel(((Holding.Tile) sourceTile).nin$getHoldingLevel());
        return original.call(upgradedTile, upgradeData);
    }

}
