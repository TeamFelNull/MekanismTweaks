package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import mekanism.common.item.ItemConfigurator;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemConfigurator.class, remap = false)
public class Configurator {

    @WrapWithCondition(method = "onItemUseFirst", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemConfigurator;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private boolean saveEnergy(ItemConfigurator instance, ItemStack itemStack, double amount) {
        return !EnchantmentEffect.negateDamage(itemStack);
    }

}
