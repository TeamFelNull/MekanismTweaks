package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.misc.MiningBlockUpdates.PlayerUpdates;
import net.minecraft.server.management.PlayerChunkMap;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraftforge.common.ForgeModContainer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerChunkMapEntry.class)
public class ChunkBlockUpdates implements PlayerUpdates {

    @Shadow private int changes;
    @Shadow private int changedSectionFilter;
    @Shadow private boolean sentToPlayers;
    @Shadow @Final private PlayerChunkMap playerChunkMap;

    @Unique private boolean nin$sectionPacket;

    @Override
    public void nin$markSections(int sections) {
        if (!sentToPlayers) return;
        if (changes == 0) playerChunkMap.entryChanged((PlayerChunkMapEntry) (Object) this);
        changedSectionFilter |= sections;
        changes = Math.max(changes, Math.max(2, ForgeModContainer.clumpingThreshold));
        nin$sectionPacket = true;
    }

    /** Once a section packet will be sent, its section mask is all further changes need to update. */
    @Inject(method = "blockChanged", at = @At(value = "FIELD", target = "Lnet/minecraft/server/management/PlayerChunkMapEntry;changedSectionFilter:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER), cancellable = true)
    private void keepOnlySections(int x, int y, int z, CallbackInfo ci) {
        if (!nin$sectionPacket && changes < Math.max(2, ForgeModContainer.clumpingThreshold)) return;
        nin$sectionPacket = true;
        ci.cancel();
    }

    /** Keep the chosen packet if the Forge threshold changes before the pending update is sent. */
    @ModifyExpressionValue(method = "update", at = @At(value = "FIELD", target = "Lnet/minecraftforge/common/ForgeModContainer;clumpingThreshold:I", opcode = Opcodes.GETSTATIC, remap = false))
    private int keepSectionPacket(int threshold) {
        return nin$sectionPacket ? Math.min(threshold, changes) : threshold;
    }

    @Inject(method = "update", at = @At(value = "FIELD", target = "Lnet/minecraft/server/management/PlayerChunkMapEntry;changes:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void clearSectionPacket(CallbackInfo ci) {
        nin$sectionPacket = false;
    }

}
