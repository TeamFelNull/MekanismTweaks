package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MinecraftUtil;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Entity.class, priority = 900) // Applied before the default 1000, so its handler takes the step height the others' make (Ikistep's).
public class StepUpFitting {

    /** Chooses a reachable landing using the intended move and the result of moving without a step. */
    @ModifyExpressionValue(method = "move", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;stepHeight:F", ordinal = 4)) // The rise; sneaking reads it three times before.
    private float stepToFitting(float stepHeight, @Local(ordinal = 0) AxisAlignedBB axisalignedbb, @Local(ordinal = 6) double d2, @Local(ordinal = 8) double d4,
                                @Local(ordinal = 9) double d14, @Local(ordinal = 11) double d7) {
        return MekanismTweaks.enableIkistep
                ? MinecraftUtil.fittingStep((Entity) (Object) this, axisalignedbb, d2, d4, stepHeight, d14 * d14 + d7 * d7, !MekanismTweaks.ikistepLowest)
                : stepHeight;
    }

}
