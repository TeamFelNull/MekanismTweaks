package dev.felnull.mekanismtweaks.mixin.upgrade.machine.bugfix;

import mekanism.api.Coord4D;
import mekanism.common.tile.TileEntityBoundingBlock;
import mekanism.common.util.MekanismUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MekanismUtils.class, remap = false)
public class BoundingBlockPlace {

    @Inject(method = {"makeBoundingBlock", "makeAdvancedBoundingBlock"}, at = @At("TAIL"))
    private static void setClientBoundingLocation(World world, BlockPos boundingLocation, Coord4D orig, CallbackInfo ci) {
        if (world.isRemote) {
            TileEntity tile = world.getTileEntity(boundingLocation);
            if (tile instanceof TileEntityBoundingBlock)
                ((TileEntityBoundingBlock) tile).setMainLocation(orig.getPos());
        }
    }

}
