package dev.felnull.mekanismtweaks.mixin.upgrade.machine.bugfix;

import mekanism.common.tile.TileEntityBoundingBlock;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nonnull;

@Mixin(value = TileEntityBoundingBlock.class, remap = false)
public abstract class BoundingBlockSync extends TileEntity {

    @Shadow private BlockPos mainPos;

    @Inject(method = "setMainLocation", at = @At("HEAD"))
    private void setClientMainLocation(BlockPos pos, CallbackInfo ci) {
        if (world.isRemote) mainPos = pos;
    }

    @Nonnull
    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

}
