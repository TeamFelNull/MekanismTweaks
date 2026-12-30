package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.ItemGaugeDropper;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemGaugeDropper.class, remap = false)
public class GaugeDropper {

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack container) {
        return EnchantmentEffect.holdingCapacity(original, container);
    }

    @ModifyExpressionValue(method = "fill", at = @At(value = "FIELD", target = "Lmekanism/common/item/ItemGaugeDropper;CAPACITY:I"))
    private int holdingFillCapacity(int CAPACITY, @Local(argsOnly = true) ItemStack container) {
        return EnchantmentEffect.holdingCapacity(CAPACITY, container);
    }

    @ModifyExpressionValue(method = "getDurabilityForDisplay", at = @At(value = "FIELD", target = "Lmekanism/common/item/ItemGaugeDropper;CAPACITY:I"))
    private int holdingDisplayCapacity(int CAPACITY, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(CAPACITY, stack);
    }

}
