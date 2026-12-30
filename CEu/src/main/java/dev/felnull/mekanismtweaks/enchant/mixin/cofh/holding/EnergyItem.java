package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemBlockBasic;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.item.ItemEnergized;
import mekanism.common.item.ItemFreeRunners;
import mekanism.common.item.ItemMekaFishingRod;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitArmor;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {ItemEnergized.class, ItemFreeRunners.class, ItemBlockEnergyCube.class, ItemBlockBasic.class, ItemMekaTool.class, ItemMekaSuitArmor.class, ItemMekaFishingRod.class}, remap = false)
public class EnergyItem {

    @ModifyReturnValue(method = "getEnergyCapacity", at = @At("RETURN"))
    private double holdingCapacity(double original, ItemStack itemStack) {
        return EnchantmentEffect.holdingCapacity(original, itemStack);
    }

}

/** The charge rate of these items is set separately from their capacity. */
@Mixin(value = {ItemAtomicDisassembler.class, ItemMekaTool.class, ItemMekaSuitArmor.class, ItemMekaFishingRod.class}, remap = false)
class EnergyItemRate {

    @ModifyReturnValue(method = "getEnergyTransfer", at = @At("RETURN"))
    private double holdingRate(double original, ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(original, stack);
    }

}
