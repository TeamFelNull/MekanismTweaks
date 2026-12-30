package dev.felnull.mekanismtweaks.bugfix.mixin.machine;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.api.Coord4D;
import mekanism.common.base.IBoundingBlock;
import mekanism.common.tile.*;
import mekanism.common.tile.TileEntityBoundingBlock;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import mekanism.common.util.MekanismUtils;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nonnull;

@Mixin(value = TileEntityBoundingBlock.class, remap = false)
abstract class BoundingBlockSync extends TileEntity {

    @Shadow private BlockPos mainPos;

    @Inject(method = "setMainLocation", at = @At("HEAD"))
    private void setClientMainLocation(BlockPos pos, CallbackInfo ci) {
        if (world.isRemote) mainPos = pos;
    }

    @Nonnull
    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

}

@Mixin(value = MekanismUtils.class, remap = false)
class BoundingBlockPlace {

    @Inject(method = {"makeBoundingBlock", "makeAdvancedBoundingBlock"}, at = @At("TAIL"))
    private static void setClientBoundingLocation(World world, BlockPos boundingLocation, Coord4D orig, CallbackInfo ci) {
        if (world.isRemote) {
            TileEntity tile = world.getTileEntity(boundingLocation);
            if (tile instanceof TileEntityBoundingBlock)
                ((TileEntityBoundingBlock) tile).setMainLocation(orig.getPos());
        }
    }

}

@Mixin(PlayerControllerMP.class)
class BoundingBlockBreak {

    @WrapOperation(method = "onPlayerDestroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;removedByPlayer(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;Z)Z", remap = false))
    private boolean waitForBoundingBlockRemoval(Block instance, IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest, Operation<Boolean> original) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityBoundingBlock) tile = ((TileEntityBoundingBlock) tile).getMainTile();
        if (tile instanceof IBoundingBlock) return true;
        return original.call(instance, state, world, pos, player, willHarvest);
    }

}

@Mixin(value = TileEntityBasicBlock.class, remap = false)
abstract class BoundingOwnerSync extends TileEntity {

    @Inject(method = "invalidate", at = @At("HEAD"), remap = true)
    private void removeBoundingBlocksAfterServerUpdate(CallbackInfo ci) {
        if (!isInvalid() && world != null && world.isRemote && world.isBlockLoaded(pos)
                && world.isAirBlock(pos) && this instanceof IBoundingBlock)
            ((IBoundingBlock) this).onBreak();
    }

}

@Mixin(value = {TileEntityDigitalMiner.class, TileEntitySecurityDesk.class, TileEntitySeismicVibrator.class, TileEntitySolarNeutronActivator.class}, remap = false)
abstract class BoundingOwnerBreak extends TileEntityBasicBlock {

    @WrapOperation(method = "onBreak", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockToAir(Lnet/minecraft/util/math/BlockPos;)Z", remap = true))
    private boolean removeLinkedBoundingBlock(World instance, BlockPos pos, Operation<Boolean> original) {
        if (!instance.isRemote) return original.call(instance, pos);
        if (!instance.isBlockLoaded(pos)) return false;
        TileEntity tile = instance.getTileEntity(pos);
        if (!(tile instanceof TileEntityBoundingBlock)) return false;
        TileEntityBoundingBlock bounding = (TileEntityBoundingBlock) tile;
        return bounding.receivedCoords && getPos().equals(bounding.getMainPos()) && original.call(instance, pos);
    }

}
