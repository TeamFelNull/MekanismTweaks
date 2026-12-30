package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S21PacketChunkData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NetHandlerPlayClient.class)
class ChunkSectionRendering {

    @WrapOperation(method = "handleChunkData", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;markBlockRangeForRenderUpdate(IIIIII)V"))
    private void redrawReceivedSections(WorldClient world, int x1, int y1, int z1, int x2, int y2, int z2, Operation<Void> original,
                                       @Local(argsOnly = true) S21PacketChunkData packetIn) {
        if (packetIn.isFullChunk()) {
            original.call(world, x1, y1, z1, x2, y2, z2);
            return;
        }
        int sections = packetIn.getExtractedSize() & 0xFFFF;
        while (sections != 0) {
            int first = Integer.numberOfTrailingZeros(sections);
            int after = first + Integer.numberOfTrailingZeros(~(sections >>> first));
            original.call(world, x1, first << 4, z1, x2, (after << 4) - 1, z2);
            sections &= -1 << after;
        }
    }

}
