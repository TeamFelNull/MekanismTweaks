package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.mekasuit.api.gear.ModuleTarget;
import mekanism.mekasuit.common.content.gear.MekaSuitChargeDistributionHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitEnergyHelper;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;

/** Energy Units and Holding speed up the inventory's charge as they do the MekaSuit's own. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitChargeDistributionHelper.class, remap = false)
class ChargeDistribution {

    @ModifyArg(method = "chargeInventory", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(DD)D"), index = 0)
    private static double scaleChargeRate(double rate, @Local(argsOnly = true) ItemStack sourceStack) {
        return EnchantmentEffect.holdingCapacity(MekaSuitEnergyHelper.getScaledValue(sourceStack, ModuleTarget.BODYARMOR, (long) rate), sourceStack);
    }

}
