package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.common.multiblock.MultiblockManager;
import mekanism.common.tile.TileEntityMultiblock;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A wall that glass took the place of within the tick is still among those with its contents, and Mekanism crashes on the glass. */
@Mixin(value = MultiblockManager.class, remap = false)
class ReplacedMultiblockWall {

    @ModifyExpressionValue(method = "pullInventory", at = @At(value = "INVOKE", target = "Lmekanism/api/Coord4D;getTileEntity(Lnet/minecraft/world/IBlockAccess;)Lnet/minecraft/tileentity/TileEntity;"))
    private TileEntity skipReplaced(TileEntity tile) {
        return tile instanceof TileEntityMultiblock ? tile : null;
    }

}
