package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.content.matrix.SynchronizedMatrixData;
import mekanism.common.tile.TileEntityInductionCell;
import mekanism.common.tile.TileEntityInductionProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityInductionCell.class, remap = false)
class InductionCellTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdingCapacity(double original) {
        return EnchantmentEffect.holdingCapacity(original, nin$holding);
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

}

/** The matrix adds up its cells' capacities and its providers' outputs from their tiers. */
@Mixin(value = SynchronizedMatrixData.class, remap = false)
class InductionMatrixData {

    @ModifyExpressionValue(method = "addCell", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/InductionCellTier;getMaxEnergy()D"))
    private double holdingCapacity(double original, @Local(argsOnly = true) TileEntityInductionCell cell) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) cell).nin$getHoldingLevel());
    }

    @ModifyExpressionValue(method = "addProvider", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/InductionProviderTier;getOutput()D"))
    private double holdingOutput(double original, @Local(argsOnly = true) TileEntityInductionProvider provider) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) provider).nin$getHoldingLevel());
    }

}
