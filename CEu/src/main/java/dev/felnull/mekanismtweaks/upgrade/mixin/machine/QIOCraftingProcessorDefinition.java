package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** QIO Processing's crafting processors also bound the upgrades they use and take by their definition: MaxSpeed and MaxEnergy, and no limit to QIO Stacking Upgrades as EnumUpgrade. */
@Mixin(value = mekanism.qioprocessing.api.processor.QIOCraftingProcessorDefinition.class, remap = false)
public abstract class QIOCraftingProcessorDefinition {

    @ModifyReturnValue(method = "getStackingUpgradeLimit", at = @At("RETURN"))
    private int unlimitStacking(int original) {
        return Integer.MAX_VALUE;
    }

    @ModifyReturnValue(method = "getSpeedUpgradeLimit", at = @At("RETURN"))
    private int limitSpeed(int original) {
        return MekanismTweaks.maxSpeed;
    }

    @ModifyReturnValue(method = "getEnergyUpgradeLimit", at = @At("RETURN"))
    private int limitEnergy(int original) {
        return MekanismTweaks.maxEnergy;
    }

}
