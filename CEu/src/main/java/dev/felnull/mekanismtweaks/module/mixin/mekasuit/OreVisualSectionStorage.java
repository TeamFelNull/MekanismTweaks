package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import dev.felnull.mekanismtweaks.RequiresMod;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@RequiresMod("moremekasuitmodules")
@Mixin(ExtendedBlockStorage.class)
class OreVisualSectionStorage implements OreVisualScan.Storage {

    @Unique private OreEntry[] nin$ores;

    @Override
    public OreEntry[] nin$ores() {
        return nin$ores;
    }

    @Override
    public void nin$ores(OreEntry[] ores) {
        nin$ores = ores;
    }

    @Inject(method = "set", at = @At("HEAD"))
    private void lookAgain(int x, int y, int z, IBlockState state, CallbackInfo ci) {
        nin$ores = null;
    }

}
