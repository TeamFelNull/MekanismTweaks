package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.common.tile.TileEntityChemicalInfuser;
import mekanism.common.tile.TileEntityChemicalWasher;
import mekanism.common.tile.TileEntityElectrolyticSeparator;
import mekanism.common.tile.TileEntityFactory;
import mekanism.common.tile.TileEntityRotaryCondensentrator;
import mekanism.common.util.UnitDisplayUtils;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mekanism cuts the decimals it shows, 2 for energy: 2.048 MRF shows as 2.04, a little short of 800 GRF as 799.99, and 200 n with a floating-point error under it as 199.99 n.
 */
@Mixin(value = UnitDisplayUtils.class, remap = false)
abstract class RoundEnergyDisplay {

    @Expression("? * ?")
    @ModifyExpressionValue(method = "roundDecimals(DI)D", at = @At("MIXINEXTRAS:EXPRESSION"))
    private static double roundToNearest(double scaled) {
        return Math.rint(scaled);
    }

    @ModifyConstant(method = "getDisplayShort(DLmekanism/common/util/UnitDisplayUtils$ElectricUnit;)Ljava/lang/String;", constant = @Constant(intValue = 2))
    private static int showThreeDecimals(int decimalPlaces) {
        return 3;
    }

}

/** Mekanism shows the energy a machine used as the difference of its stored energy, which a large store loses in rounding: the energy it draws instead. */
@Mixin(value = {TileEntityChemicalInfuser.class, TileEntityChemicalWasher.class, TileEntityElectrolyticSeparator.class, TileEntityRotaryCondensentrator.class}, remap = false)
abstract class DrawnEnergyUsage {

    @Unique private double nin$drawn; // This tick's.

    @Definition(id = "setEnergy", method = {"Lmekanism/common/tile/TileEntityChemicalInfuser;setEnergy(D)V", "Lmekanism/common/tile/TileEntityChemicalWasher;setEnergy(D)V", "Lmekanism/common/tile/TileEntityElectrolyticSeparator;setEnergy(D)V", "Lmekanism/common/tile/TileEntityRotaryCondensentrator;setEnergy(D)V"})
    @Definition(id = "getEnergy", method = {"Lmekanism/common/tile/TileEntityChemicalInfuser;getEnergy()D", "Lmekanism/common/tile/TileEntityChemicalWasher;getEnergy()D", "Lmekanism/common/tile/TileEntityElectrolyticSeparator;getEnergy()D", "Lmekanism/common/tile/TileEntityRotaryCondensentrator;getEnergy()D"})
    @Expression("this.setEnergy(this.getEnergy() - @(? * ?))")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double keepDrawnEnergy(double drawn) {
        nin$drawn = drawn;
        return drawn;
    }

    @Definition(id = "clientEnergyUsed", field = {"Lmekanism/common/tile/TileEntityChemicalInfuser;clientEnergyUsed:D", "Lmekanism/common/tile/TileEntityChemicalWasher;clientEnergyUsed:D", "Lmekanism/common/tile/TileEntityElectrolyticSeparator;clientEnergyUsed:D", "Lmekanism/common/tile/TileEntityRotaryCondensentrator;clientEnergyUsed:D"})
    @Expression("this.clientEnergyUsed = @(?)")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double drawnEnergy(double clientEnergyUsed) {
        return nin$drawn;
    }

}

/** As DrawnEnergyUsage, for the Factory, which draws a tick's energy for each process. */
@Mixin(value = TileEntityFactory.class, remap = false)
abstract class DrawnEnergyUsageFactory {

    @Unique private double nin$drawn; // This tick's.

    @Inject(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityFactory;electricityStored:D", opcode = Opcodes.PUTFIELD))
    private void countDrawnEnergy(CallbackInfo ci) {
        nin$drawn += ((TileEntityFactory) (Object) this).energyPerTick;
    }

    @Definition(id = "lastUsage", field = "Lmekanism/common/tile/TileEntityFactory;lastUsage:D")
    @Expression("this.lastUsage = @(?)")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double drawnEnergy(double lastUsage) {
        double drawn = nin$drawn;
        nin$drawn = 0;
        return drawn;
    }

}
