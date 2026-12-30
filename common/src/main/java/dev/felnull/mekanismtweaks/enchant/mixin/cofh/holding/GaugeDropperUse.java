package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.base.ITankManager;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ITankManager.DropperHandler.class, remap = false)
public class GaugeDropperUse {

    /** Mekanism fills the dropper from a tank up to its base capacity. */
    @ModifyExpressionValue(method = "useDropper", at = @At(value = "FIELD", target = "Lmekanism/common/item/ItemGaugeDropper;CAPACITY:I"))
    private static int holdingCapacity(int CAPACITY, @Local ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(CAPACITY, stack);
    }

}
