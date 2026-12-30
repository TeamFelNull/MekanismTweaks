package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.item.ItemBlockBasic;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.item.ItemEnergized;
import mekanism.common.item.ItemFreeRunners;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {ItemEnergized.class, ItemFreeRunners.class, ItemBlockEnergyCube.class}, remap = false)
public class EnergyItem {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdingCapacity(double original, ItemStack itemStack) {
        return EnchantmentEffect.holdingCapacity(original, itemStack);
    }

}

/** Of these, only some kinds of blocks keep Holding. */
@Mixin(value = {ItemBlockBasic.class, ItemBlockMachine.class}, remap = false)
class PlacedEnergyItem {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdingCapacity(double original, ItemStack itemStack) {
        return Holding.isPlacedTile(itemStack) ? EnchantmentEffect.holdingCapacity(original, itemStack) : original;
    }

}
