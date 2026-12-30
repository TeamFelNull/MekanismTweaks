package dev.felnull.mekanismtweaks.bugfix.mixin.machine;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.common.base.IBoundingBlock;
import mekanism.common.tile.TileEntityBoundingBlock;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nonnull;

@Mixin(value = TileEntityBoundingBlock.class, remap = false)
abstract class BoundingBlockSync extends TileEntity {

    @Nonnull
    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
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
