package dev.felnull.mekanismtweaks.mixin.enchant;

import dev.felnull.mekanismtweaks.EnchantmentEffect;
import net.minecraft.entity.projectile.EntityArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(EntityArrow.class)
public class FlameLevelBurn {

    @ModifyArg(method = "onHit", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setFire(I)V"))
    private int fireSeconds(int seconds) {
        return EnchantmentEffect.flameDuration(seconds, (EntityArrow) (Object) this);
    }

}
