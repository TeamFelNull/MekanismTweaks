package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.Ikistep;
import mekanism.common.CommonPlayerTickHandler;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CommonPlayerTickHandler.class, remap = false)
class FreeRunnersMitigatedFallDamage {

    /** Applies mitigation to the boots' cost per point of damage for both full and partial absorption. */
    @ModifyExpressionValue(method = "getFallAbsorptionEnergyInfo", at = @At(value = "INVOKE", target = "Lmekanism/common/config/options/FloatOption;val()F"))
    private float mitigateFall(float energyCost, @Local(argsOnly = true) EntityLivingBase base) {
        return energyCost * Ikistep.fallEnergyFactor(base);
    }

}
