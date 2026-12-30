package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraChemicalOxidizer;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraCrystallizer;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraDissolutionChamber;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraNutritionalLiquifier;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraOrganicFarm;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** As TierMachine, for Extras Legacy copies MoreMachine's machines with lanes. */
@RequiresMod("mekanism_extras")
@Mixin(value = {TileEntityExtraCrystallizer.class, TileEntityExtraDissolutionChamber.class, TileEntityExtraNutritionalLiquifier.class, TileEntityExtraChemicalOxidizer.class, TileEntityExtraOrganicFarm.class}, remap = false)
public abstract class ExtraTierMachine {

    @ModifyExpressionValue(method = "getScaledProgress(I)D", at = @At(value = "FIELD", target = "ticksRequired:I", opcode = Opcodes.GETFIELD))
    private int showExcessProgress(int ticksRequired) {
        return ticksRequired > 0 ? ticksRequired : 20;
    }

}
