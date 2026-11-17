package dev.felnull.mekanismtweaks.mixin.upgrade.machine.bugfix;

import mekanism.common.base.IBoundingBlock;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityBasicBlock.class, remap = false)
public abstract class BoundingOwnerSync extends TileEntity {

    @Inject(method = "invalidate", at = @At("HEAD"), remap = true)
    private void removeBoundingBlocksAfterServerUpdate(CallbackInfo ci) {
        if (!isInvalid() && world != null && world.isRemote && world.isBlockLoaded(pos)
                && world.isAirBlock(pos) && this instanceof IBoundingBlock)
            ((IBoundingBlock) this).onBreak();
    }

}
