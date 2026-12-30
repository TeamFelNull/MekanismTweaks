package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.enchantment.EnchantmentArrowFire;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ItemBow.class)
class FlameLevelRecord {

    @WrapOperation(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/projectile/EntityArrow;setFire(I)V"))
    private void recordFlame(EntityArrow arrow, int seconds, Operation<Void> original, @Local(argsOnly = true) ItemStack stack) {
        original.call(arrow, seconds);
        EnchantmentEffect.addFlame(arrow, stack);
    }

}

@Mixin(EnchantmentArrowFire.class)
class FlameLevelMax {

    /** Flame II exists while each level adds burn duration, or higher as another mod allows. */
    @ModifyReturnValue(method = "getMaxLevel", at = @At("RETURN"))
    private int flameLevelMax(int original) {
        return MekanismTweaks.enableFlameLevels ? Math.max(original, 2) : original;
    }

    @ModifyReturnValue(method = "getMinEnchantability", at = @At("RETURN"))
    private int minEnchantability(int original, int enchantmentLevel) {
        return MekanismTweaks.enableFlameLevels ? original + (enchantmentLevel - 1) * 15 : original; // Vanilla's same range for every level would always give Flame II; 15 per level, between Punch II and Power V.
    }

    @ModifyReturnValue(method = "getMaxEnchantability", at = @At("RETURN"))
    private int maxEnchantability(int original, int enchantmentLevel) {
        return MekanismTweaks.enableFlameLevels ? original + (enchantmentLevel - 1) * 15 : original;
    }

}

@Mixin(EntityArrow.class)
class FlameLevelBurn {

    @ModifyArg(method = "onUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setFire(I)V"))
    private int extendFire(int seconds) {
        return EnchantmentEffect.flameDuration(seconds, (EntityArrow) (Object) this);
    }

}
