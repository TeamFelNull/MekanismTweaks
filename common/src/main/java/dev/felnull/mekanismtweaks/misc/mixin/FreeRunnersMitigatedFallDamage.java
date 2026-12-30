package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.Ikistep;
import mekanism.common.item.ItemFreeRunners;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemFreeRunners.class, remap = false)
public class FreeRunnersMitigatedFallDamage {

    /** A fall uses energy for the damage left after mitigation, not for the damage before it as Mekanism does. */
    @ModifyExpressionValue(method = "onEntityAttacked", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/event/entity/living/LivingAttackEvent;getAmount()F"))
    private float mitigateFall(float amount, @Local(argsOnly = true) LivingAttackEvent event) {
        return amount * Ikistep.fallEnergyFactor(event.getEntityLiving());
    }

}
