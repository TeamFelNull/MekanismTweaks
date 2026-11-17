package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import mekanism.common.item.ItemSeismicReader;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemSeismicReader.class, remap = false)
public class SeismicReader {

    @WrapWithCondition(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemSeismicReader;setEnergy(Lnet/minecraft/item/ItemStack;D)V", remap = false), remap = true)
    private boolean saveEnergy(ItemSeismicReader instance, ItemStack itemStack, double amount) {
        return !EnchantmentEffect.negateDamage(itemStack);
    }

}
