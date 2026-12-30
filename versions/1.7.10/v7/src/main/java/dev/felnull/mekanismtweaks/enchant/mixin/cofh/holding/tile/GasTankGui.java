package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.client.gui.GuiGasTank;
import mekanism.common.tile.TileEntityGasTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GuiGasTank.class, remap = false)
public class GasTankGui {

    @Shadow public TileEntityGasTank tileEntity;

    @ModifyExpressionValue(method = "drawGuiContainerForegroundLayer", at = @At(value = "CONSTANT", args = "intValue=96000"), remap = true) // Mekanism 8 inlines TileEntityGasTank.MAX_GAS.
    private int holdingCapacity(int capacity) {
        return tileEntity.gasTank.getMaxGas();
    }

    @ModifyExpressionValue(method = "drawGuiContainerBackgroundLayer", at = @At(value = "CONSTANT", args = "doubleValue=96000.0D"), remap = true)
    private double holdingScale(double capacity) {
        return tileEntity.gasTank.getMaxGas();
    }

}
