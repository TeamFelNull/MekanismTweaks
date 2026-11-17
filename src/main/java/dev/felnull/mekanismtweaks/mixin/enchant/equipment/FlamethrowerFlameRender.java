package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.IFlameProjectile;
import mekanism.client.render.entity.RenderFlame;
import mekanism.common.entity.EntityFlame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RenderFlame.class, remap = false)
public class FlamethrowerFlameRender {

    /**
     * The flame fades over its lifespan.
     */
    @ModifyExpressionValue(method = "doRender(Lmekanism/common/entity/EntityFlame;DDDFF)V", at = @At(value = "CONSTANT", args = "floatValue=80.0F"))
    private float flameLifespan(float lifespan, @Local(argsOnly = true) EntityFlame entity) {
        return EnchantmentEffect.flameDuration((int) lifespan, ((IFlameProjectile) entity).getFlameLevel());
    }

}
