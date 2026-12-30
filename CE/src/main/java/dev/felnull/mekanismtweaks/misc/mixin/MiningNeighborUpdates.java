package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.MiningBlockUpdates;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.PlayerChunkMap;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.ServerWorldEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(World.class)
class MiningNeighborUpdates {

    @WrapWithCondition(method = "markAndNotifyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;notifyNeighborsRespectDebug(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;Z)V", remap = true), remap = false)
    private boolean notifyImmediately(World world, BlockPos pos, Block block, boolean observers, @Local(argsOnly = true, ordinal = 1) IBlockState newState) {
        return newState.getBlock() != Blocks.AIR || !observers || !MiningBlockUpdates.defer(world, pos, block);
    }

    @Inject(method = "notifyNeighborsOfStateChange", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;neighborChanged(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;)V", ordinal = 0), cancellable = true)
    private void skipEmptyInterior(BlockPos pos, Block block, boolean observers, CallbackInfo ci) {
        if (MiningBlockUpdates.emptyInterior((World) (Object) this, pos)) ci.cancel();
    }

}

@Mixin(PlayerInteractionManager.class)
class MiningPlayerUpdates {

    @Shadow public World world;

    @WrapMethod(method = "tryHarvestBlock")
    private boolean rememberMiningTarget(BlockPos pos, Operation<Boolean> original) {
        return MiningBlockUpdates.remove(world, pos, () -> original.call(pos));
    }

}

@Mixin(ServerWorldEventHandler.class)
class MiningClientUpdates {

    @WrapWithCondition(method = "notifyBlockUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/management/PlayerChunkMap;markBlockForUpdate(Lnet/minecraft/util/math/BlockPos;)V"))
    private boolean sendImmediately(PlayerChunkMap map, BlockPos pos,
                                    @Local(argsOnly = true, ordinal = 0) IBlockState oldState, @Local(argsOnly = true, ordinal = 1) IBlockState newState) {
        return newState.getBlock() != Blocks.AIR || oldState == newState || !MiningBlockUpdates.deferPlayerUpdate(map, pos, oldState.getBlock());
    }

}

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
class AtomicDisassemblerNeighborUpdates {

    @WrapMethod(method = "onBlockStartBreak")
    private boolean batchVeinUpdates(ItemStack stack, BlockPos pos, EntityPlayer player, Operation<Boolean> original) {
        return MiningBlockUpdates.during(player.world, () -> original.call(stack, pos, player));
    }

}

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
class DigitalMinerNeighborUpdates {

    @WrapMethod(method = "onUpdate")
    private void batchMinerUpdates(Operation<Void> original) {
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        if (miner.getWorld().isRemote || miner.oresToMine.isEmpty()) original.call();
        else MiningBlockUpdates.during(miner.getWorld(), original::call);
    }

    @WrapOperation(method = "setReplace", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockToAir(Lnet/minecraft/util/math/BlockPos;)Z", ordinal = 1, remap = true))
    private boolean rememberMinerTarget(World world, BlockPos pos, Operation<Boolean> original) {
        return MiningBlockUpdates.remove(world, pos, () -> original.call(world, pos));
    }

}
