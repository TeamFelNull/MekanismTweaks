package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.generators.common.item.ItemHohlraum;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@RequiresMod("mekanismgenerators")
@Mixin(value = ItemHohlraum.class, remap = false)
class HohlraumTank {

    @ModifyReturnValue(method = {"getMaxGas", "getRate"}, at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(original, itemstack);
    }

}
