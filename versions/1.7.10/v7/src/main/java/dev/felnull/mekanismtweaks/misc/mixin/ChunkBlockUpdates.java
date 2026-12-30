package dev.felnull.mekanismtweaks.misc.mixin;

import net.minecraftforge.common.ForgeModContainer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;
import java.util.BitSet;

@Mixin(targets = "net.minecraft.server.management.PlayerManager$PlayerInstance")
public class ChunkBlockUpdates {

    @Shadow private int numberOfTilesToUpdate;
    @Shadow private short[] locationOfBlockChange;

    @Unique private BitSet nin$changedPositions;

    /** The legacy section packet still needs the changed positions for tile updates. */
    @Inject(method = "flagChunkForUpdate", at = @At(value = "FIELD", target = "Lnet/minecraft/server/management/PlayerManager$PlayerInstance;flagsYAreasToUpdate:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER), cancellable = true)
    private void rememberBulkPosition(int x, int y, int z, CallbackInfo ci) {
        if (nin$changedPositions == null) {
            if (numberOfTilesToUpdate < ForgeModContainer.clumpingThreshold) return;
            nin$changedPositions = new BitSet();
            for (int i = 0; i < numberOfTilesToUpdate; i++) nin$changedPositions.set(Short.toUnsignedInt(locationOfBlockChange[i]));
        }
        int position = Short.toUnsignedInt((short) ((x << 12) | (z << 8) | y));
        if (!nin$changedPositions.get(position)) {
            if (numberOfTilesToUpdate == locationOfBlockChange.length)
                locationOfBlockChange = Arrays.copyOf(locationOfBlockChange, numberOfTilesToUpdate * 2);
            nin$changedPositions.set(position);
            locationOfBlockChange[numberOfTilesToUpdate++] = (short) position;
        }
        ci.cancel();
    }

    @Inject(method = "sendChunkUpdate", at = @At(value = "FIELD", target = "Lnet/minecraft/server/management/PlayerManager$PlayerInstance;numberOfTilesToUpdate:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void clearBulkPositions(CallbackInfo ci) {
        nin$changedPositions = null;
    }

}
