package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.api.gas.Gas;
import mekanism.client.gui.element.GuiFluidGauge;
import mekanism.client.gui.element.GuiGasGauge;
import mekanism.client.gui.element.GuiGauge;
import net.minecraftforge.fluids.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Mekanism's gauges multiply what is in the tank as an integer, which comes to a negative level from some 40,000 buckets. */
@Mixin(value = GuiFluidGauge.class, remap = false)
abstract class LargeTankGauges extends GuiGauge<Fluid> {

    @Shadow GuiFluidGauge.IFluidInfoHandler infoHandler;

    LargeTankGauges() {
        super(null, null, null, 0, 0);
    }

    @Expression("? * ? / ?")
    @ModifyExpressionValue(method = "getScaledLevel", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int scaleLarge(int level) {
        return (int) ((long) infoHandler.getTank().getFluidAmount() * (height - 2) / infoHandler.getTank().getCapacity());
    }

}

@Mixin(value = GuiGasGauge.class, remap = false)
abstract class LargeGasTankGauges extends GuiGauge<Gas> {

    @Shadow GuiGasGauge.IGasInfoHandler infoHandler;

    LargeGasTankGauges() {
        super(null, null, null, 0, 0);
    }

    @Expression("? * ? / ?")
    @ModifyExpressionValue(method = "getScaledLevel", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int scaleLarge(int level) {
        return (int) ((long) infoHandler.getTank().getStored() * (height - 2) / infoHandler.getTank().getMaxGas());
    }

}
