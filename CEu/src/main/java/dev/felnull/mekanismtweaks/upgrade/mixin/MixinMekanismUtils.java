package dev.felnull.mekanismtweaks.upgrade.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.UpgradeEffect;
import mekanism.common.Upgrade;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.tile.machine.TileEntityDimensionalStabilizer;
import mekanism.common.tile.prefab.TileEntityOperationalMachine;
import mekanism.common.util.MekanismUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = MekanismUtils.class, remap = false)
public class MixinMekanismUtils {

    @WrapMethod(method = "fractionUpgrades")
    private static float fraction(IUpgradeTile mgmt, Upgrade type, Operation<Float> original) {
        return UpgradeEffect.fraction(mgmt, type);
    }

    @WrapMethod(method = "getTicks")
    private static int speed(IUpgradeTile mgmt, int def, Operation<Integer> original) {
        return nin$operatesEveryTick(mgmt) ? def : UpgradeEffect.speed(mgmt, def);
    }

    @WrapMethod(method = "getEnergyPerTick")
    private static double energy(IUpgradeTile mgmt, double def, Operation<Double> original) {
        return nin$operatesEveryTick(mgmt) ? UpgradeEffect.energyExpScaled(mgmt, def) : UpgradeEffect.energy(mgmt, def);
    }

    /** Those doing 2^Speed operations each tick from the first have no ticks to take fewer of, nor the energy that costs. */
    @Unique
    private static boolean nin$operatesEveryTick(IUpgradeTile tile) {
        return tile instanceof IExcessOperations.ExpScaled && tile instanceof TileEntityOperationalMachine && ((TileEntityOperationalMachine) tile).BASE_TICKS_REQUIRED == 1;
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

    @WrapMethod(method = "getGasPerTickMeanMultiplier")
    private static double gasMultiplier(IUpgradeTile tile, Operation<Double> original) {
        return tile.supportsUpgrades() ? UpgradeEffect.gas(tile, 1) : 1;
    }

    /** Gas of an operation, by the ticks it takes; excess operations take none, as in Temp.injectProgress. */
    @WrapMethod(method = "getBaseUsage")
    private static long gasPerOperation(IUpgradeTile tile, int def, Operation<Long> original) {
        return tile.supportsUpgrades() ? Math.round(UpgradeEffect.gas(tile, 1) * Math.max(1, UpgradeEffect.speed(tile, def))) : def;
    }

}

@Mixin(value = TileEntityDimensionalStabilizer.class, remap = false)
abstract class DimensionalStabilizerEnergy implements UpgradeEffect.EnergyUpgradeDoesNotReduceUsage {
}
