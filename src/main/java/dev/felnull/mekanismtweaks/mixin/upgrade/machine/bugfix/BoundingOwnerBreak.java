package dev.felnull.mekanismtweaks.mixin.upgrade.machine.bugfix;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.common.tile.TileEntityBoundingBlock;
import mekanism.common.tile.TileEntityDigitalMiner;
import mekanism.common.tile.TileEntitySecurityDesk;
import mekanism.common.tile.TileEntitySeismicVibrator;
import mekanism.common.tile.TileEntitySolarNeutronActivator;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {TileEntityDigitalMiner.class, TileEntitySecurityDesk.class, TileEntitySeismicVibrator.class, TileEntitySolarNeutronActivator.class}, remap = false)
public abstract class BoundingOwnerBreak extends TileEntityBasicBlock {

    @WrapOperation(method = "onBreak", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockToAir(Lnet/minecraft/util/math/BlockPos;)Z", remap = true))
    private boolean removeLinkedBoundingBlock(World instance, BlockPos pos, Operation<Boolean> original) {
        if (!instance.isRemote) return original.call(instance, pos);
        if (!instance.isBlockLoaded(pos)) return false;
        TileEntity tile = instance.getTileEntity(pos);
        if (!(tile instanceof TileEntityBoundingBlock)) return false;
        TileEntityBoundingBlock bounding = (TileEntityBoundingBlock) tile;
        return bounding.receivedCoords && getPos().equals(bounding.getMainPos()) && original.call(instance, pos);
    }

}
