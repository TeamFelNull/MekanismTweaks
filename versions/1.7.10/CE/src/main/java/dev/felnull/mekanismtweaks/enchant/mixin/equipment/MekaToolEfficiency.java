package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaToolModuleHelper.class, remap = false)
class MekaToolEfficiency {

    /** The mining speed and the energy per block both follow this efficiency. */
    @ModifyReturnValue(method = "getEfficiency", at = @At("RETURN"))
    private static float multiplyEfficiency(float efficiency, ItemStack stack) {
        return efficiency * EnchantmentEffect.disassemblerEfficiencyMultiplier(stack);
    }

}
