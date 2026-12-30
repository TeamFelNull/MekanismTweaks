package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest.Part;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerInteractionManager.class)
class PlayerHarvestProfile {

    @WrapMethod(method = "tryHarvestBlock")
    private boolean recordInteraction(BlockPos pos, Operation<Boolean> original) {
        long started = Harvest.startPart();
        try {
            return original.call(pos);
        } finally {
            Harvest.finishPart(Part.INTERACTION, started);
        }
    }

    @WrapOperation(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/common/ForgeHooks;onBlockBreakEvent(Lnet/minecraft/world/World;Lnet/minecraft/world/GameType;Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/util/math/BlockPos;)I", remap = false))
    private int recordBreakEvent(World world, GameType mode, EntityPlayerMP player, BlockPos pos, Operation<Integer> original) {
        long started = Harvest.startPart();
        try {
            return original.call(world, mode, player, pos);
        } finally {
            Harvest.finishPart(Part.BREAK_EVENT, started);
        }
    }

    @WrapMethod(method = "removeBlock(Lnet/minecraft/util/math/BlockPos;Z)Z", remap = false)
    private boolean recordRemoval(BlockPos pos, boolean canHarvest, Operation<Boolean> original) {
        long started = Harvest.startPart();
        try {
            return original.call(pos, canHarvest);
        } finally {
            Harvest.finishPart(Part.REMOVE, started);
        }
    }

    @WrapOperation(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;harvestBlock(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/tileentity/TileEntity;Lnet/minecraft/item/ItemStack;)V"))
    private void recordDrops(Block block, World world, EntityPlayer player, BlockPos pos, IBlockState state, TileEntity tile, ItemStack tool, Operation<Void> original) {
        long started = Harvest.startPart();
        try {
            original.call(block, world, player, pos, state, tile, tool);
        } finally {
            Harvest.finishPart(Part.DROPS, started);
        }
    }

    @WrapOperation(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;dropXpOnBlockBreak(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;I)V"))
    private void recordExperience(Block block, World world, BlockPos pos, int xp, Operation<Void> original) {
        long started = Harvest.startPart();
        try {
            original.call(block, world, pos, xp);
        } finally {
            Harvest.finishPart(Part.EXPERIENCE, started);
        }
    }

}

@Mixin(World.class)
class WorldBlockRemovalProfile {

    @WrapOperation(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/Chunk;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState recordChunkWrite(Chunk chunk, BlockPos pos, IBlockState state, Operation<IBlockState> original) {
        long started = Harvest.startPart();
        try {
            return original.call(chunk, pos, state);
        } finally {
            Harvest.finishPart(Part.CHUNK_WRITE, started);
        }
    }

    @WrapOperation(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;checkLight(Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean recordLight(World world, BlockPos pos, Operation<Boolean> original) {
        long started = Harvest.startPart();
        try {
            return original.call(world, pos);
        } finally {
            Harvest.finishPart(Part.LIGHT, started);
        }
    }

    @WrapMethod(method = "markAndNotifyBlock", remap = false)
    private void recordNotifications(BlockPos pos, Chunk chunk, IBlockState oldState, IBlockState newState, int flags, Operation<Void> original) {
        long started = Harvest.startPart();
        try {
            original.call(pos, chunk, oldState, newState, flags);
        } finally {
            Harvest.finishPart(Part.NOTIFY, started);
        }
    }

    @WrapMethod(method = "notifyBlockUpdate")
    private void recordClientUpdate(BlockPos pos, IBlockState oldState, IBlockState newState, int flags, Operation<Void> original) {
        long started = Harvest.startPart();
        try {
            original.call(pos, oldState, newState, flags);
        } finally {
            Harvest.finishPart(Part.CLIENT_UPDATE, started);
        }
    }

    @WrapMethod(method = "notifyNeighborsRespectDebug")
    private void recordNeighbors(BlockPos pos, Block block, boolean notifyObservers, Operation<Void> original) {
        long started = Harvest.startPart();
        try {
            original.call(pos, block, notifyObservers);
        } finally {
            Harvest.finishPart(Part.NEIGHBOR_UPDATE, started);
        }
    }

}

@Mixin(Chunk.class)
class ChunkLightingProfile {

    @WrapOperation(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/Chunk;generateSkylightMap()V"))
    private void recordSkylightMap(Chunk chunk, Operation<Void> original) {
        long started = Harvest.startPart();
        try {
            original.call(chunk);
        } finally {
            Harvest.finishPart(Part.SKY_LIGHT, started);
        }
    }

    @WrapOperation(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/Chunk;relightBlock(III)V"))
    private void recordRelight(Chunk chunk, int x, int y, int z, Operation<Void> original) {
        long started = Harvest.startPart();
        try {
            original.call(chunk, x, y, z);
        } finally {
            Harvest.finishPart(Part.SKY_LIGHT, started);
        }
    }

    @WrapOperation(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/Chunk;propagateSkylightOcclusion(II)V"))
    private void recordSkylightOcclusion(Chunk chunk, int x, int z, Operation<Void> original) {
        long started = Harvest.startPart();
        try {
            original.call(chunk, x, z);
        } finally {
            Harvest.finishPart(Part.SKY_LIGHT, started);
        }
    }

}
