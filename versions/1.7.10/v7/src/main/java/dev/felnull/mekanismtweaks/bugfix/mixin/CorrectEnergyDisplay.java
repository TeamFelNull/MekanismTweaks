package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.common.EnergyDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Mekanism cuts the decimals it shows, 2 for energy: 2.048 MRF shows as 2.04, a little short of 800 GRF as 799.99, and 200 n with a floating-point error under it as 199.99 n.
 */
@Mixin(value = EnergyDisplay.class, remap = false)
abstract class RoundEnergyDisplay {

    @Expression("? * ?")
    @ModifyExpressionValue(method = "roundDecimals(DI)D", at = @At("MIXINEXTRAS:EXPRESSION"))
    private static double roundToNearest(double scaled) {
        return Math.rint(scaled);
    }

    @ModifyConstant(method = "getDisplayShort(DLmekanism/common/EnergyDisplay$ElectricUnit;)Ljava/lang/String;", constant = @Constant(intValue = 2))
    private static int showThreeDecimals(int decimalPlaces) {
        return 3;
    }

}
