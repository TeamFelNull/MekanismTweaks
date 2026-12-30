package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.content.gear.mekasuit.ModuleChargeDistributionUnit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Charging the wearer's other items moves the MekaSuit's energy rather than spending it, so Unbreaking keeps out. */
@Mixin(value = ModuleChargeDistributionUnit.class, remap = false)
class ModularGearCharge {

    @WrapOperation(method = "charge", at = @At(value = "INVOKE", target = "Lmekanism/api/energy/IEnergyContainer;extract(DLmekanism/api/Action;Lmekanism/api/AutomationType;)D"))
    private double moveEnergy(IEnergyContainer instance, double amount, Action action, AutomationType automationType, Operation<Double> original) {
        double extracted = original.call(instance, amount, Action.SIMULATE, automationType);
        instance.setEnergy(instance.getEnergy() - extracted);
        return extracted;
    }

}
