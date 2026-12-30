package dev.felnull.mekanismtweaks.bugfix.mixin.machine;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mekanism.common.util.PoissonSampler;
import mekanism.common.util.StatUtils;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = PoissonSampler.class, remap = false)
public class PoissonApproximationSampler {

    /** CEu's cached table has inversePoisson's approximation and overflow, so it samples by PoissonApproximation instead. */
    @WrapMethod(method = "sample")
    private int approximate(double mean, Operation<Integer> original) {
        return StatUtils.inversePoisson(mean);
    }

}
