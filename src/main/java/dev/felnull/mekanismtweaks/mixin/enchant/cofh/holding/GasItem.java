package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import mekanism.common.item.ItemBlockGasTank;
import mekanism.common.item.ItemFlamethrower;
import mekanism.common.item.ItemGaugeDropper;
import mekanism.common.item.ItemJetpack;
import mekanism.common.item.ItemScubaTank;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {ItemFlamethrower.class, ItemJetpack.class, ItemScubaTank.class, ItemGaugeDropper.class, ItemBlockGasTank.class}, remap = false)
public class GasItem {

    @ModifyReturnValue(method = "getMaxGas", at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(original, itemstack);
    }

}
