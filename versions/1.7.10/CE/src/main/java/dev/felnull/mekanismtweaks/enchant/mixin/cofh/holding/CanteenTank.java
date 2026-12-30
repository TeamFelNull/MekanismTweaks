package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.ultimate.common.item.ItemCanteen;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@RequiresMod("mekanismultimate")
@Mixin(value = ItemCanteen.class, remap = false)
public class CanteenTank {

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack container) {
        return EnchantmentEffect.holdingCapacity(original, container);
    }

    @ModifyExpressionValue(method = {"fill", "drain"}, at = @At(value = "INVOKE", target = "Lmekanism/ultimate/common/nutrition/UltimateNutrition;getCanteenTransferRate()I"))
    private int holdingRate(int original, @Local(argsOnly = true) ItemStack container) {
        return EnchantmentEffect.holdingCapacity(original, container);
    }

}
