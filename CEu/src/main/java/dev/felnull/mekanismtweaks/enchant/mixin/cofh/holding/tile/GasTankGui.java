package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.client.gui.GuiGasTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GuiGasTank.class, remap = false)
public class GasTankGui {

    @ModifyExpressionValue(method = "getCapacityDisplay", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/GasTankTier;getStorage()I"))
    private int holdingCapacityText(int original) {
        return ((GuiGasTank) (Object) this).getTileEntity().gasTank.getCapacity();
    }

}
