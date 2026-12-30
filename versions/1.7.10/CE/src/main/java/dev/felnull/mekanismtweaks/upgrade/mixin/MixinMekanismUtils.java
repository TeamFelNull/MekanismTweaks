package dev.felnull.mekanismtweaks.upgrade.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.upgrade.UpgradeEffect;
import mekanism.common.Upgrade;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.util.MekanismUtils;
import mekanism.ultimate.common.tile.TileEntityDimensionalStabilizer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = MekanismUtils.class, remap = false)
public class MixinMekanismUtils {

    @WrapMethod(method = "fractionUpgrades")
    private static float fraction(IUpgradeTile mgmt, Upgrade type, Operation<Float> original) {
        return UpgradeEffect.fraction(mgmt, type);
    }

    @WrapMethod(method = "getTicks")
    private static int speed(IUpgradeTile mgmt, int def, Operation<Integer> original) {
        return UpgradeEffect.speed(mgmt, def);
    }

    @WrapMethod(method = "getEnergyPerTick")
    private static double energy(IUpgradeTile mgmt, double def, Operation<Double> original) {
        return UpgradeEffect.energy(mgmt, def);
    }

    @WrapMethod(method = "getBaseEnergyPerTick")
    private static double energyWithoutSpeed(IUpgradeTile mgmt, double def, Operation<Double> original) {
        return UpgradeEffect.energyExpScaled(mgmt, def);
    }

    @WrapMethod(method = "getMaxEnergy(Lmekanism/common/base/IUpgradeTile;D)D")
    private static double energyBuffer(IUpgradeTile mgmt, double def, Operation<Double> original) {
        return UpgradeEffect.energyBuffer(mgmt, def);
    }

    @WrapMethod(method = "getSecondaryEnergyPerTickMean")
    private static double gas(IUpgradeTile mgmt, int def, Operation<Double> original) {
        return UpgradeEffect.gas(mgmt, def);
    }

}

@Mixin(value = TileEntityDimensionalStabilizer.class, remap = false)
abstract class DimensionalStabilizerEnergy implements UpgradeEffect.EnergyUpgradeDoesNotReduceUsage {
}
