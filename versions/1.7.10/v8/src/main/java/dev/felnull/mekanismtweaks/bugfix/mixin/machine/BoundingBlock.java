package dev.felnull.mekanismtweaks.bugfix.mixin.machine;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.api.Coord4D;
import mekanism.common.base.IBoundingBlock;
import mekanism.common.tile.*;
import mekanism.common.tile.TileEntityBoundingBlock;
import mekanism.common.util.MekanismUtils;
import net.minecraft.block.Block;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The main block's position also in the tile's packet the game sends with a changed chunk section, as when a fast
 * Digital Miner breaks many blocks: Mekanism 9 sends it only when the client's tile asks, which a resent section skips,
 * and the bounding blocks are left as plain ones.
 */
@Mixin(value = TileEntityBoundingBlock.class, remap = false)
abstract class BoundingBlockSync extends TileEntity {

    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound nbt = new NBTTagCompound();
        writeToNBT(nbt);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, nbt);
    }

    @Override
    public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity pkt) {
        readFromNBT(pkt.getNbtCompound());
    }

}

@Mixin(value = MekanismUtils.class, remap = false)
class BoundingBlockPlace {

    @Inject(method = {"makeBoundingBlock", "makeAdvancedBoundingBlock"}, at = @At("TAIL"))
    private static void setClientBoundingLocation(World world, Coord4D boundingLocation, Coord4D orig, CallbackInfo ci) {
        if (world.isRemote) {
            TileEntity tile = boundingLocation.getTileEntity(world);
            if (tile instanceof TileEntityBoundingBlock) {
                TileEntityBoundingBlock bounding = (TileEntityBoundingBlock) tile;
                bounding.mainX = orig.xCoord;
                bounding.mainY = orig.yCoord;
                bounding.mainZ = orig.zCoord;
                bounding.receivedCoords = true;
            }
        }
    }

}

@Mixin(PlayerControllerMP.class)
class BoundingBlockBreak {

    @WrapOperation(method = "onPlayerDestroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;removedByPlayer(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;III)Z", remap = false))
    private boolean waitForBoundingBlockRemoval(Block instance, World world, EntityPlayer player, int x, int y, int z, Operation<Boolean> original) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof TileEntityBoundingBlock) {
            TileEntityBoundingBlock bounding = (TileEntityBoundingBlock) tile;
            tile = world.getTileEntity(bounding.mainX, bounding.mainY, bounding.mainZ);
        }
        if (tile instanceof IBoundingBlock) return true;
        return original.call(instance, world, player, x, y, z);
    }

}

/** Mekanism 8's TileEntityBasicBlock leaves invalidate to TileEntity. */
@Mixin(TileEntity.class)
abstract class BoundingOwnerSync {

    @Shadow protected World worldObj;
    @Shadow public int xCoord;
    @Shadow public int yCoord;
    @Shadow public int zCoord;

    @Shadow public abstract boolean isInvalid();

    @Inject(method = "invalidate", at = @At("HEAD"))
    private void removeBoundingBlocksAfterServerUpdate(CallbackInfo ci) {
        if (!isInvalid() && worldObj != null && worldObj.isRemote && worldObj.blockExists(xCoord, yCoord, zCoord)
                && worldObj.isAirBlock(xCoord, yCoord, zCoord) && (Object) this instanceof IBoundingBlock)
            ((IBoundingBlock) this).onBreak();
    }

}

@Mixin(value = {TileEntityDigitalMiner.class, TileEntitySolarNeutronActivator.class}, remap = false) // Mekanism 8's Seismic Vibrator is one block.
abstract class BoundingOwnerBreak extends TileEntity {

    @WrapOperation(method = "onBreak", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockToAir(III)Z", remap = true))
    private boolean removeLinkedBoundingBlock(World instance, int x, int y, int z, Operation<Boolean> original) {
        if (!instance.isRemote) return original.call(instance, x, y, z);
        if (!instance.blockExists(x, y, z)) return false;
        TileEntity tile = instance.getTileEntity(x, y, z);
        if (!(tile instanceof TileEntityBoundingBlock)) return false;
        TileEntityBoundingBlock bounding = (TileEntityBoundingBlock) tile;
        return bounding.receivedCoords && bounding.mainX == xCoord && bounding.mainY == yCoord && bounding.mainZ == zCoord && original.call(instance, x, y, z);
    }

}
