package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MinecraftUtil;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Entity.class, priority = 900) // Applied before the default 1000, so its handler takes the step height the others' make (Ikistep's).
public class StepUpFitting {

    /** Chooses a reachable landing using the intended move and the result of moving without a step. */
    @ModifyExpressionValue(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;stepHeight:F", ordinal = 1))
    private float stepToFitting(float stepHeight, @Local(ordinal = 0) AxisAlignedBB axisalignedbb, @Local(ordinal = 6) double d6, @Local(ordinal = 8) double d8,
                                @Local(ordinal = 11) double d12, @Local(ordinal = 10) double d11, @Share("fittedStep") LocalFloatRef fittedStep) {
        if (!MekanismTweaks.enableIkistep) return stepHeight;
        float rise = MinecraftUtil.fittingStep((Entity) (Object) this, axisalignedbb, d6, d8, stepHeight, d12 * d12 + d11 * d11, !MekanismTweaks.ikistepLowest);
        fittedStep.set(rise);
        return rise;
    }

    @ModifyExpressionValue(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;stepHeight:F", ordinal = 2))
    private float useFittedStep(float stepHeight, @Share("fittedStep") LocalFloatRef fittedStep) {
        return MekanismTweaks.enableIkistep ? fittedStep.get() : stepHeight;
    }

}
