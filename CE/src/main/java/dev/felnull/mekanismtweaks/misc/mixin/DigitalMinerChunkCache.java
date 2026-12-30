package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.misc.MiningSections;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;
import net.minecraft.world.gen.ChunkProviderServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
public abstract class DigitalMinerChunkCache {

    /** CE builds a ChunkCache before starting its search thread. */
    @WrapOperation(method = "start", at = @At(value = "NEW", target = "net/minecraft/world/ChunkCache", remap = true))
    private ChunkCache cacheLoadedChunks(World world, BlockPos from, BlockPos to, int border, Operation<ChunkCache> original) {
        if (!(world.getChunkProvider() instanceof ChunkProviderServer) || MiningSections.loadedOnlyChunkCache.get() != null)
            return original.call(world, from, to, border);
        MiningSections.loadedOnlyChunkCache.set(true);
        try {
            return original.call(world, from, to, border);
        } finally {
            MiningSections.loadedOnlyChunkCache.remove();
        }
    }

}
