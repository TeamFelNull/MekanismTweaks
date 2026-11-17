package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.IHoldingTile;
import mekanism.common.tile.TileEntityEnergyCube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityEnergyCube.class, remap = false)
public class EnergyCubeTile implements IHoldingTile {

    @Unique
    private int mekanismTweaks$holding;

    @Override
    public int getHoldingLevel() {
        return mekanismTweaks$holding;
    }

    @Override
    public void setHoldingLevel(int level) {
        mekanismTweaks$holding = level;
    }

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdingCapacity(double original) {
        return EnchantmentEffect.holdingCapacity(original, mekanismTweaks$holding);
    }

}
