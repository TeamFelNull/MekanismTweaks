package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.ItemFreeRunners;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemFreeRunners.class, remap = false)
public class FreeRunners {

    @WrapWithCondition(method = "onEntityAttacked", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemFreeRunners;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private boolean saveEnergy(ItemFreeRunners instance, ItemStack itemStack, double amount) {
        return !EnchantmentEffect.negateDamage(itemStack);
    }

}
