package dev.felnull.mekanismtweaks.misc.mixin;

import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.IBlockStatePalette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockStateContainer.class)
public interface MiningSectionPalette {

    @Accessor("palette")
    IBlockStatePalette nin$getPalette();

}

@Mixin(BlockStateContainer.class)
class MiningSectionPaletteChanges {

    @Inject(method = "set(IIILnet/minecraft/block/state/IBlockState;)V", at = @At("RETURN"))
    private void paletteChanged(int x, int y, int z, IBlockState state, CallbackInfo ci) {
        Harvest.paletteChanged(this);
    }

}
