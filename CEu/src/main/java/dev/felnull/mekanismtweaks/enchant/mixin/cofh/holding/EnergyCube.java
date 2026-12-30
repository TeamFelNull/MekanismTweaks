package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.IContentsListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.DoubleSupplier;

@Mixin(targets = "mekanism.common.capabilities.energy.item.RateLimitEnergyHandler$EnergyCubeRateLimitEnergyContainer", remap = false)
abstract class EnergyCubeItemStorage {

    /** The cube's item container reads the tier directly, including its independent transfer rate. */
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/energy/item/RateLimitEnergyHandler$RateLimitEnergyContainer;<init>(Ljava/util/function/DoubleSupplier;Ljava/util/function/DoubleSupplier;Ljava/util/function/Predicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)V"), index = 0)
    private static DoubleSupplier holdingRate(DoubleSupplier rate, @Local(argsOnly = true) IContentsListener listener) {
        return () -> Holding.holdingCapacity(rate.getAsDouble(), listener);
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/energy/item/RateLimitEnergyHandler$RateLimitEnergyContainer;<init>(Ljava/util/function/DoubleSupplier;Ljava/util/function/DoubleSupplier;Ljava/util/function/Predicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)V"), index = 1)
    private static DoubleSupplier holdingCapacity(DoubleSupplier capacity, @Local(argsOnly = true) IContentsListener listener) {
        return () -> Holding.holdingCapacity(capacity.getAsDouble(), listener);
    }

}
