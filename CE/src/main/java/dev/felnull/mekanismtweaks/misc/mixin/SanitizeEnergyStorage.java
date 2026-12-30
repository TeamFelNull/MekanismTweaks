package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.misc.EnergyStorage;
import mekanism.common.item.ItemEnergized;
import mekanism.common.item.ItemFreeRunners;
import mekanism.common.tier.EnergyCubeTier;
import mekanism.common.tier.InductionCellTier;
import mekanism.common.tier.InductionProviderTier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {ItemEnergized.class, ItemFreeRunners.class}, remap = false)
abstract class SanitizeEnergyStorageItem {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double sanitizeCapacity(double original) {
        return EnergyStorage.sanitize(original);
    }

}

/** The Energy Cubes, placed and as items, and their tooltips read these. */
@Mixin(value = EnergyCubeTier.class, remap = false)
abstract class SanitizeEnergyStorageCube {

    @ModifyReturnValue(method = {"getMaxEnergy", "getOutput"}, at = @At("RETURN"))
    private double sanitizeCapacity(double original) {
        return EnergyStorage.sanitize(original);
    }

}

@Mixin(value = InductionCellTier.class, remap = false)
abstract class SanitizeEnergyStorageCell {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double sanitizeCapacity(double original) {
        return EnergyStorage.sanitize(original);
    }

}

@Mixin(value = InductionProviderTier.class, remap = false)
abstract class SanitizeEnergyStorageProvider {

    @ModifyReturnValue(method = "getOutput", at = @At("RETURN"))
    private double sanitizeOutput(double original) {
        return EnergyStorage.sanitize(original);
    }

}
