package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.gauge.GuiGasGauge;
import mekanism.client.gui.element.gauge.GuiTankGauge;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.tile.TileEntityBoilerCasing;
import mekanism.common.tile.TileEntityMultiblock;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Mekanism's gauges multiply what is in the tank as an integer, which comes to a negative level from some 40,000 buckets. */
@Mixin(value = GuiFluidGauge.class, remap = false)
abstract class LargeTankGauges extends GuiTankGauge<FluidStack, FluidTank> {

    LargeTankGauges() {
        super(null, null, null, 0, 0, null);
    }

    @Expression("? * ? / ?")
    @ModifyExpressionValue(method = "getScaledLevel", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int scaleLarge(int level) {
        return (int) ((long) infoHandler.getTank().getFluidAmount() * (height - 2) / infoHandler.getTank().getCapacity());
    }

}

@Mixin(value = GuiGasGauge.class, remap = false)
abstract class LargeGasTankGauges extends GuiTankGauge<GasStack, GasTank> {

    LargeGasTankGauges() {
        super(null, null, null, 0, 0, null);
    }

    @Expression("? * ? / ?")
    @ModifyExpressionValue(method = "getScaledLevel", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int scaleLarge(int level) {
        return (int) ((long) infoHandler.getTank().getStored() * (height - 2) / infoHandler.getTank().getMaxGas());
    }

}

@Mixin(value = TileEntityBoilerCasing.class, remap = false)
abstract class LargeBoilerGauges extends TileEntityMultiblock<SynchronizedBoilerData> {

    @Shadow public int clientWaterCapacity, clientSteamCapacity;

    LargeBoilerGauges() {
        super(null);
    }

    @Expression("? * ? / ?")
    @ModifyExpressionValue(method = "getScaledWaterLevel", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int scaleLargeWater(int level, int i) {
        return (int) ((long) structure.waterStored.amount * i / clientWaterCapacity);
    }

    @Expression("? * ? / ?")
    @ModifyExpressionValue(method = "getScaledSteamLevel", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int scaleLargeSteam(int level, int i) {
        return (int) ((long) structure.steamStored.amount * i / clientSteamCapacity);
    }

}
