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

    @ModifyExpressionValue(method = {"drawGuiContainerForegroundLayer", "drawGuiContainerBackgroundLayer"}, at = @At(value = "FIELD", target = "Lmekanism/common/Tier$GasTankTier;storage:I", remap = false), remap = true)
    private int holdingCapacity(int storage) {
        return tileEntity.gasTank.getMaxGas();
    }

}
