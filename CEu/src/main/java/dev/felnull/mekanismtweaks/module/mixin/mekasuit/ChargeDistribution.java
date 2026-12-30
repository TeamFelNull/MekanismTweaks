package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.gear.IModule;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.mekasuit.ModuleChargeDistributionUnit;
import mekanism.common.content.gear.shared.ModuleEnergyUnit;
import mekanism.common.MekanismModules;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Energy Units and Holding speed up the inventory's charge as they do the MekaSuit's own. */
@Mixin(value = ModuleChargeDistributionUnit.class, remap = false)
class ChargeDistribution {

    @ModifyExpressionValue(method = "chargeInventory", at = @At(value = "INVOKE", target = "Lmekanism/common/config/options/DoubleOption;val()D"))
    private double scaleChargeRate(double rate, IModule<ModuleChargeDistributionUnit> module) {
        ItemStack stack = module.getContainer();
        IModule<ModuleEnergyUnit> units = ((IModuleContainerItem) stack.getItem()).getModule(stack, MekanismModules.ENERGY_UNIT);
        return EnchantmentEffect.holdingCapacity(units == null ? rate : units.getCustomInstance().getChargeRate(units, rate), stack);
    }

}
