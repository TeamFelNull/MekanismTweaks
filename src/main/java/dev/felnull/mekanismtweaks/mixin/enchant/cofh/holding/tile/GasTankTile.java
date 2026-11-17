package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.IHoldingTile;
import mekanism.api.gas.GasTank;
import mekanism.common.tier.GasTankTier;
import mekanism.common.tile.TileEntityGasTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = TileEntityGasTank.class, remap = false)
public class GasTankTile implements IHoldingTile {

    @Shadow
    public GasTankTier tier;

    @Shadow
    public GasTank gasTank;

    @Unique
    private int mekanismTweaks$holding;

    @Override
    public int getHoldingLevel() {
        return mekanismTweaks$holding;
    }

    @Override
    public void setHoldingLevel(int level) {
        mekanismTweaks$holding = level;
        gasTank.setMaxGas(mekanismTweaks$capacity(tier.getStorage()));
    }

    @Unique
    private int mekanismTweaks$capacity(int storage) {
        return EnchantmentEffect.holdingCapacity(storage, mekanismTweaks$holding);
    }

    @ModifyArg(method = {"upgrade", "handlePacketData"}, at = @At(value = "INVOKE", target = "Lmekanism/api/gas/GasTank;setMaxGas(I)V"))
    private int holdingCapacity(int capacity) {
        return mekanismTweaks$capacity(capacity);
    }

}
