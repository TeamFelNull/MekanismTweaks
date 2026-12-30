package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.jerry.mekextras.common.tile.TileEntityExtraChemicalTank;
import com.jerry.mekextras.common.tile.TileEntityExtraFluidTank;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Extras' tanks read the tier's capacity and output wherever they need them, also in their tanks' suppliers. */
@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraFluidTank.class, remap = false)
class ExtraTankTile implements Holding.PlacedTile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @ModifyExpressionValue(method = "*", at = {@At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/FTTier;getStorage()I"),
            @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/FTTier;getOutput()I")})
    private int holdingTier(int original) {
        return EnchantmentEffect.holdingCapacity(original, nin$holding);
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraChemicalTank.class, remap = false)
class ExtraChemicalTankTile implements Holding.PlacedTile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @ModifyExpressionValue(method = "*", at = {@At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/CTTier;getStorage()J"),
            @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/CTTier;getOutput()J")})
    private long holdingTier(long original) {
        return (long) EnchantmentEffect.holdingCapacity((double) original, nin$holding);
    }

}
