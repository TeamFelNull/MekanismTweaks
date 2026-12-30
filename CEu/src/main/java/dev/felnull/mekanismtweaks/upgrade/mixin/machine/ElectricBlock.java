package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import mekanism.common.Upgrade;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import mekanism.common.tile.prefab.TileEntityElectricBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = TileEntityElectricBlock.class, remap = false)
public abstract class ElectricBlock extends TileEntityContainerBlock {

    @Shadow public abstract void setEnergy(double energy);

    @Shadow public abstract double getMaxEnergy();

    @Shadow public abstract double getEnergy();

    public ElectricBlock(String name) {
        super(name);
    }

    /** SpeedUpgrades decay the effects of the EnergyUpgrades, which Mekanism recalculates only for the latter. */
    @Override
    public void recalculateUpgradables(Upgrade upgradeType) {
        super.recalculateUpgradables(upgradeType);
        if (upgradeType == Upgrade.SPEED) {
            recalculateUpgradables(Upgrade.ENERGY);
            setEnergy(Math.min(getMaxEnergy(), getEnergy()));
        }
    }

}
