package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.client.gui.GuiGasTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GuiGasTank.class, remap = false)
public class GasTankGui {

    @ModifyExpressionValue(method = "drawGuiContainerForegroundLayer", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/GasTankTier;getStorage()I", remap = false), remap = true)
    private int holdingCapacityText(int original) {
        return ((GuiGasTank) (Object) this).getTileEntity().gasTank.getMaxGas();
    }

    @ModifyExpressionValue(method = "drawGuiContainerBackgroundLayer(II)V", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/GasTankTier;getStorage()I"))
    private int holdingCapacityGauge(int original) {
        return ((GuiGasTank) (Object) this).getTileEntity().gasTank.getMaxGas();
    }

}
