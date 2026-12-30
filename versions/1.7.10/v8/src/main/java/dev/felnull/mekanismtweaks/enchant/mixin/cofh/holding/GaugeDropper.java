package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.ItemGaugeDropper;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mekanism 8 shows the amount by the item damage from getCapacity, without getDurabilityForDisplay. */
@Mixin(value = ItemGaugeDropper.class, remap = false)
public class GaugeDropper {

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack container) {
        return EnchantmentEffect.holdingCapacity(original, container);
    }

    @ModifyExpressionValue(method = "fill", at = @At(value = "CONSTANT", args = "intValue=14000")) // Mekanism 8 fills up to TileEntityPortableTank.MAX_FLUID, inlined.
    private int holdingFillCapacity(int capacity, @Local(argsOnly = true) ItemStack container) {
        return EnchantmentEffect.holdingCapacity(capacity, container);
    }

}
