package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "mekanism.common.tile.multiblock.TileEntityInductionCell",
        "mekanism.common.tile.multiblock.TileEntityInductionProvider",
        "com.jerry.mekextras.common.tile.multiblock.TileEntityExtraInductionCell",
        "com.jerry.mekextras.common.tile.multiblock.TileEntityExtraInductionProvider"
}, remap = false)
class InductionMatrixTile implements Holding.PlacedTile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingInductionMatrix;
    }

    @ModifyReturnValue(method = {"getMaxEnergy", "getTransferCapacity"}, at = @At("RETURN"))
    private double holdingCapacity(double original) {
        return original * Holding.factor((TileEntity) (Object) this);
    }

}
