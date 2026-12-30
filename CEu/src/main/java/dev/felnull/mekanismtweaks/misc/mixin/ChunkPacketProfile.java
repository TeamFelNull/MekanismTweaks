package dev.felnull.mekanismtweaks.misc.mixin;

import com.google.common.util.concurrent.ListenableFuture;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.misc.ChunkRenderProfile;
import dev.felnull.mekanismtweaks.misc.ChunkRenderProfile.Sample;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.network.play.server.SPacketChunkData;
import net.minecraft.network.play.server.SPacketMultiBlockChange;
import net.minecraft.util.BlockRenderLayer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(NetHandlerPlayClient.class)
class ChunkPacketProfile {

    @WrapMethod(method = "handleChunkData")
    private void sectionPacket(SPacketChunkData packetIn, Operation<Void> original) {
        if (ChunkRenderProfile.ENABLED && !packetIn.isFullChunk() && Minecraft.getMinecraft().isCallingFromMinecraftThread()) {
            long started = System.nanoTime();
            Sample sample = ChunkRenderProfile.packet(started);
            original.call(packetIn);
            if (sample != null) sample.sectionPacket(Integer.bitCount(packetIn.getExtractedSize()), started);
        } else original.call(packetIn);
    }

    @WrapMethod(method = "handleMultiBlockChange")
    private void multiPacket(SPacketMultiBlockChange packetIn, Operation<Void> original) {
        if (ChunkRenderProfile.ENABLED && Minecraft.getMinecraft().isCallingFromMinecraftThread()) {
            long started = System.nanoTime();
            Sample sample = ChunkRenderProfile.packet(started);
            original.call(packetIn);
            if (sample != null) sample.multiPacket(packetIn.getChangedBlocks().length, started);
        } else original.call(packetIn);
    }

}

@Mixin(RenderChunk.class)
class ChunkMeshProfile {

    @WrapMethod(method = "rebuildChunk")
    private void rebuild(float x, float y, float z, ChunkCompileTaskGenerator generator, Operation<Void> original) {
        Sample sample = ChunkRenderProfile.active();
        long started = sample == null ? 0L : System.nanoTime();
        original.call(x, y, z, generator);
        if (sample != null) sample.mesh(Minecraft.getMinecraft().isCallingFromMinecraftThread(), started);
    }

}

@Mixin(ChunkRenderDispatcher.class)
class ChunkUploadProfile {

    @WrapMethod(method = "uploadChunk")
    private ListenableFuture<Object> upload(BlockRenderLayer p_188245_1_, BufferBuilder p_188245_2_, RenderChunk p_188245_3_, CompiledChunk p_188245_4_, double p_188245_5_, Operation<ListenableFuture<Object>> original) {
        Sample sample = ChunkRenderProfile.active();
        if (sample == null || !Minecraft.getMinecraft().isCallingFromMinecraftThread()) {
            return original.call(p_188245_1_, p_188245_2_, p_188245_3_, p_188245_4_, p_188245_5_);
        }
        long started = System.nanoTime();
        ListenableFuture<Object> result = original.call(p_188245_1_, p_188245_2_, p_188245_3_, p_188245_4_, p_188245_5_);
        sample.upload(started);
        return result;
    }

}

@Mixin(Minecraft.class)
class ChunkFrameProfile {

    @WrapMethod(method = "runGameLoop")
    private void frame(Operation<Void> original) {
        long started = ChunkRenderProfile.ENABLED ? System.nanoTime() : 0L;
        original.call();
        if (started != 0L) ChunkRenderProfile.frame(started);
    }

}
