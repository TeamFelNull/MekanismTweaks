package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraChemicalInfuser;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraChemicalOxidizer;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraChemicalWasher;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraCrystallizer;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraDissolutionChamber;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraIsotopicCentrifuge;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraNutritionalLiquifier;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.UpgradeEffect;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.config.MekanismConfig;
import mekanism.common.config.options.IntOption;
import mekanism.common.tile.machine.TileEntityAmbientAccumulatorEnergy;
import mekanism.common.tile.machine.TileEntityChemicalInfuser;
import mekanism.common.tile.machine.TileEntityChemicalWasher;
import mekanism.common.tile.machine.TileEntityElectrolyticSeparator;
import mekanism.common.tile.machine.TileEntityIsotopicCentrifuge;
import mekanism.common.tile.machine.TileEntityRotaryCondensentrator;
import mekanism.multiblockmachine.common.tile.machine.TileEntityLargeChemicalInfuser;
import mekanism.multiblockmachine.common.tile.machine.TileEntityLargeChemicalWasher;
import mekanism.multiblockmachine.common.tile.machine.TileEntityLargeElectrolyticSeparator;
import mekceumoremachine.common.tile.machine.TierCrystallizer.TileEntityTierChemicalCrystallizer;
import mekceumoremachine.common.tile.machine.TierDissolution.TileEntityTierChemicalDissolutionChamber;
import mekceumoremachine.common.tile.machine.TierNutritional.TileEntityTierNutritionalLiquifier;
import mekceumoremachine.common.tile.machine.TierOxidizer.TileEntityTierChemicalOxidizer;
import mekceumoremachine.common.tile.machine.TileEntityTierAmbientAccumulator;
import mekceumoremachine.common.tile.machine.TileEntityTierChemicalInfuser;
import mekceumoremachine.common.tile.machine.TileEntityTierChemicalWasher;
import mekceumoremachine.common.tile.machine.TileEntityTierElectrolyticSeparator;
import mekceumoremachine.common.tile.machine.TileEntityTierIsotopicCentrifuge;
import mekceumoremachine.common.tile.machine.TileEntityTierRotaryCondensentrator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = IntOption.class, remap = false)
public abstract class MaxOperationsExpScaled {

    /** CEu's machines and add-ons (MoreMachine) read the limit from mekce/Maximumspeedmultiplierforsomemachines. */
    @ModifyReturnValue(method = "val", at = @At("RETURN"))
    private int limitOperations(int original) {
        return (Object) this == MekanismConfig.current().mekce.MAXspeedmachines ? MekanismTweaks.maxOperationsExpScaled : original;
    }

}

/** Mekanism cuts the operations to what the tanks and the energy allow, as the recipe does itself. */
@Mixin(value = {TileEntityAmbientAccumulatorEnergy.class, TileEntityIsotopicCentrifuge.class}, remap = false)
class ExpScaledOperations {

    @ModifyReturnValue(method = "getUpgradedUsage", at = @At("RETURN"))
    private int operationsOfSpeed(int possibleProcess) {
        return UpgradeEffect.expScaledOperations((IUpgradeTile) this, 1);
    }

}

@RequiresMod("mekceumoremachine")
@Mixin(value = TileEntityTierAmbientAccumulator.class, remap = false)
class ExpScaledOperationsTier {

    @ModifyReturnValue(method = "getUpgradedUsage", at = @At("RETURN"))
    private int operationsOfSpeed(int possibleProcess) {
        return UpgradeEffect.expScaledOperations((IUpgradeTile) this, ((TileEntityTierAmbientAccumulator) (Object) this).tier.processes);
    }

}

@Mixin({TileEntityAmbientAccumulatorEnergy.class, TileEntityChemicalInfuser.class, TileEntityChemicalWasher.class, TileEntityElectrolyticSeparator.class, TileEntityIsotopicCentrifuge.class, TileEntityRotaryCondensentrator.class, TileEntityLargeChemicalInfuser.class, TileEntityLargeChemicalWasher.class, TileEntityLargeElectrolyticSeparator.class})
class ExpScaledMachine implements IExcessOperations.ExpScaled {
}

@RequiresMod("mekceumoremachine")
@Mixin({TileEntityTierChemicalCrystallizer.class, TileEntityTierChemicalDissolutionChamber.class, TileEntityTierNutritionalLiquifier.class, TileEntityTierChemicalOxidizer.class, TileEntityTierAmbientAccumulator.class, TileEntityTierChemicalInfuser.class, TileEntityTierChemicalWasher.class, TileEntityTierElectrolyticSeparator.class, TileEntityTierIsotopicCentrifuge.class, TileEntityTierRotaryCondensentrator.class})
class ExpScaledMachineTier implements IExcessOperations.ExpScaled {
}

@RequiresMod("mekanism_extras")
@Mixin({TileEntityExtraChemicalInfuser.class, TileEntityExtraChemicalOxidizer.class, TileEntityExtraChemicalWasher.class, TileEntityExtraCrystallizer.class, TileEntityExtraDissolutionChamber.class, TileEntityExtraIsotopicCentrifuge.class, TileEntityExtraNutritionalLiquifier.class})
class ExpScaledMachineExtra implements IExcessOperations.ExpScaled {
}
