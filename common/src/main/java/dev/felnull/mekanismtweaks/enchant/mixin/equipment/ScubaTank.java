package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.gas.GasStack;
import mekanism.common.item.ItemScubaTank;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemScubaTank.class, remap = false)
public class ScubaTank {

    @WrapWithCondition(method = "useGas(Lnet/minecraft/item/ItemStack;I)Lmekanism/api/gas/GasStack;", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemScubaTank;setGas(Lnet/minecraft/item/ItemStack;Lmekanism/api/gas/GasStack;)V"))
    private boolean saveOxygen(ItemScubaTank instance, ItemStack itemstack, GasStack stack) {
        return !EnchantmentEffect.negateDamage(itemstack);
    }

}
