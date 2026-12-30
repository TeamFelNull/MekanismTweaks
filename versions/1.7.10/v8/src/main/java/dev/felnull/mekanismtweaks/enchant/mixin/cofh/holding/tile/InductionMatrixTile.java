package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.content.matrix.MatrixUpdateProtocol;
import mekanism.common.tile.TileEntityInductionCell;
import mekanism.common.tile.TileEntityInductionProvider;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityInductionCell.class, remap = false)
abstract class InductionCellTile extends TileEntity implements Holding.Tile {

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

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdingCapacity(double original) {
        return original * Holding.factor(this);
    }

}

@Mixin(value = TileEntityInductionProvider.class, remap = false)
class InductionProviderTile implements Holding.Tile {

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

}

/** The matrix adds up its cells' capacities and its providers' outputs from their tiers. */
@Mixin(value = MatrixUpdateProtocol.class, remap = false)
class InductionMatrixData {

    @ModifyExpressionValue(method = "onFormed", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$InductionCellTier;maxEnergy:D"))
    private double holdingCapacity(double maxEnergy, @Local TileEntity tile) {
        return maxEnergy * Holding.factor(tile);
    }

    @ModifyExpressionValue(method = "onFormed", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$InductionProviderTier;output:D"))
    private double holdingOutput(double output, @Local TileEntity tile) {
        return output * Holding.factor(tile);
    }

}
