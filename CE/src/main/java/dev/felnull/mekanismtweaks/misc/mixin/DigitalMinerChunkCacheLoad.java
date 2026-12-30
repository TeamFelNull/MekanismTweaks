package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.misc.MiningSections;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkCache.class)
public abstract class DigitalMinerChunkCacheLoad {

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getChunk(II)Lnet/minecraft/world/chunk/Chunk;"))
    private Chunk readLoadedChunk(World world, int x, int z, Operation<Chunk> original) {
        if (MiningSections.loadedOnlyChunkCache.get() == null) return original.call(world, x, z);
        Chunk chunk = MiningSections.getLoadedChunk(world, x, z);
        return chunk == null ? new EmptyChunk(world, x, z) : chunk;
    }

}
