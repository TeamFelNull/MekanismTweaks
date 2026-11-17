package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import mekanism.common.item.ItemNetworkReader;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemNetworkReader.class, remap = false)
public class NetworkReader {

    @WrapWithCondition(method = "onItemUseFirst", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemNetworkReader;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private boolean saveEnergy(ItemNetworkReader instance, ItemStack itemStack, double amount) {
        return !EnchantmentEffect.negateDamage(itemStack);
    }

}
