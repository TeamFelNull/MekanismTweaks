package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.*;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {ItemFlamethrower.class, ItemJetpack.class, ItemScubaTank.class, ItemGaugeDropper.class, ItemBlockGasTank.class}, remap = false)
public class GasItem {

    @ModifyReturnValue(method = "getMaxGas", at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(original, itemstack);
    }

    @ModifyReturnValue(method = "getRate", at = @At("RETURN"))
    private int holdingRate(int original, ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(original, itemstack);
    }

}
