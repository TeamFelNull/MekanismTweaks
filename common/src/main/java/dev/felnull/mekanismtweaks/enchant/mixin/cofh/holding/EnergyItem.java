package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.ItemBlockBasic;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.item.ItemEnergized;
import mekanism.common.item.ItemFreeRunners;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {ItemEnergized.class, ItemFreeRunners.class, ItemBlockEnergyCube.class, ItemBlockBasic.class}, remap = false)
public class EnergyItem {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdingCapacity(double original, ItemStack itemStack) {
        return EnchantmentEffect.holdingCapacity(original, itemStack);
    }

}
