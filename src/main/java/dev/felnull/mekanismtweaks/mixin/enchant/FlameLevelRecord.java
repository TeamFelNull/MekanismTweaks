package dev.felnull.mekanismtweaks.mixin.enchant;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemBow.class)
public class FlameLevelRecord {

    @WrapOperation(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/projectile/EntityArrow;setFire(I)V"))
    private void recordFlame(EntityArrow arrow, int seconds, Operation<Void> original, @Local(argsOnly = true) ItemStack stack) {
        original.call(arrow, seconds);
        EnchantmentEffect.addFlame(arrow, stack);
    }

}
