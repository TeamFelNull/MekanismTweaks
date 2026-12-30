package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekceumoremachine.common.tile.machine.TierCrystallizer.TileEntityTierChemicalCrystallizer;
import mekceumoremachine.common.tile.machine.TierDissolution.TileEntityTierChemicalDissolutionChamber;
import mekceumoremachine.common.tile.machine.TierNutritional.TileEntityTierNutritionalLiquifier;
import mekceumoremachine.common.tile.machine.TierOrganicFarm.TileEntityTierOrganicFarm;
import mekceumoremachine.common.tile.machine.TierOxidizer.TileEntityTierChemicalOxidizer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** MoreMachine's machines with lanes, which do a batch of 2 to the SpeedUpgrades a tick besides taking fewer ticks: ExcessOperations adds batches. */
@RequiresMod("mekceumoremachine")
@Mixin(value = {TileEntityTierChemicalCrystallizer.class, TileEntityTierChemicalDissolutionChamber.class, TileEntityTierNutritionalLiquifier.class, TileEntityTierChemicalOxidizer.class, TileEntityTierOrganicFarm.class}, remap = false)
public abstract class TierMachine {

    /** Shows excess progress too, which ExcessOperations keeps under 20. */
    @ModifyExpressionValue(method = "getScaledProgress(I)D", at = @At(value = "FIELD", target = "ticksRequired:I", opcode = Opcodes.GETFIELD))
    private int showExcessProgress(int ticksRequired) {
        return ticksRequired > 0 ? ticksRequired : 20;
    }

}
