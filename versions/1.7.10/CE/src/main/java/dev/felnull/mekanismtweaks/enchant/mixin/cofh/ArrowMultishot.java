package dev.felnull.mekanismtweaks.enchant.mixin.cofh;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityArrow.class)
public class ArrowMultishot {

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z"))
    private boolean hitThroughInvulnerability(Entity instance, DamageSource source, float amount, Operation<Boolean> original) {
        EnchantmentEffect.ignoreMultishotInvulnerability((EntityArrow) (Object) this, instance);
        return original.call(instance, source, amount);
    }

}
