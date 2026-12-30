package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.felnull.mekanismtweaks.misc.EnergyStorage;
import mekanism.common.block.BlockEnergyCube;
import mekanism.common.content.matrix.MatrixUpdateProtocol;
import mekanism.common.item.ItemBlockBasic;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.item.ItemEnergized;
import mekanism.common.item.ItemFreeRunners;
import mekanism.common.tile.TileEntityEnergyCube;
import mekanism.common.tile.TileEntityInductionCell;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {ItemEnergized.class, ItemFreeRunners.class}, remap = false)
abstract class SanitizeEnergyStorageItem {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double sanitizeCapacity(double original) {
        return EnergyStorage.sanitize(original);
    }

}

/** Mekanism reads the tiers' values from their fields, which its config sets: where they are read. */
@Mixin(value = ItemBlockEnergyCube.class, remap = false)
abstract class SanitizeEnergyStorageCube {

    @ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$EnergyCubeTier;maxEnergy:D"))
    private double sanitizeCapacity(double maxEnergy) {
        return EnergyStorage.sanitize(maxEnergy);
    }

}

@Mixin(value = BlockEnergyCube.class, remap = false)
abstract class SanitizeEnergyStorageCharged {

    /** The charged Energy Cubes in the creative tab. */
    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "getSubBlocks", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$EnergyCubeTier;maxEnergy:D", remap = false), remap = true)
    private double sanitizeCapacity(double maxEnergy) {
        return EnergyStorage.sanitize(maxEnergy);
    }

}

@Mixin(value = TileEntityEnergyCube.class, remap = false)
abstract class SanitizeEnergyStorageCubeTile {

    @ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$EnergyCubeTier;maxEnergy:D"))
    private double sanitizeCapacity(double maxEnergy) {
        return EnergyStorage.sanitize(maxEnergy);
    }

    @ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$EnergyCubeTier;output:D"))
    private double sanitizeOutput(double output) {
        return EnergyStorage.sanitize(output);
    }

}

@Mixin(value = {MatrixUpdateProtocol.class, ItemBlockBasic.class}, remap = false)
abstract class SanitizeEnergyStorageMatrix {

    @ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$InductionCellTier;maxEnergy:D"))
    private double sanitizeCapacity(double maxEnergy) {
        return EnergyStorage.sanitize(maxEnergy);
    }

    @ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$InductionProviderTier;output:D"))
    private double sanitizeOutput(double output) {
        return EnergyStorage.sanitize(output);
    }

}

@Mixin(value = TileEntityInductionCell.class, remap = false)
abstract class SanitizeEnergyStorageCell {

    @ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$InductionCellTier;maxEnergy:D"))
    private double sanitizeCapacity(double maxEnergy) {
        return EnergyStorage.sanitize(maxEnergy);
    }

}
