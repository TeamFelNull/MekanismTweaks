package dev.felnull.mekanismtweaks.enchant.mixin.cofh;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = cofh.core.proxy.EventHandler.class, remap = false)
public class FlameLevelRecord {

    @WrapOperation(method = "handleArrowLooseEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/projectile/EntityArrow;setFire(I)V", remap = true))
    private void recordFlame(EntityArrow arrow, int seconds, Operation<Void> original, @Local(argsOnly = true) ArrowLooseEvent event) {
        original.call(arrow, seconds);
        EnchantmentEffect.addFlame(arrow, event.getBow());
    }

}
