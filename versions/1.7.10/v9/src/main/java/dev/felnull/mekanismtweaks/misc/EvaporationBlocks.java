package dev.felnull.mekanismtweaks.misc;

import mekanism.api.IEvaporationSolar;
import mekanism.common.tile.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.TileEntityThermalEvaporationController;
import net.minecraft.tileentity.TileEntity;

/** What Mekanism takes for a Thermal Evaporation Plant's blocks. */
public class EvaporationBlocks implements OpenTower.Blocks {

    private final TileEntityThermalEvaporationController controller;

    public EvaporationBlocks(TileEntityThermalEvaporationController controller) {
        this.controller = controller;
    }

    @Override
    public boolean isWall(int x, int y, int z) {
        TileEntity tile = controller.getWorldObj().getTileEntity(x, y, z);
        if (tile instanceof TileEntityThermalEvaporationController && tile != controller) {
            controller.controllerConflict = true;
            return false;
        }
        return tile instanceof TileEntityThermalEvaporationBlock;
    }

    @Override
    public boolean isSolar(int x, int y, int z) {
        TileEntity tile = controller.getWorldObj().getTileEntity(x, y, z);
        return tile instanceof IEvaporationSolar && !tile.isInvalid();
    }

    @Override
    public boolean isAir(int x, int y, int z) {
        return controller.getWorldObj().blockExists(x, y, z) && controller.getWorldObj().isAirBlock(x, y, z);
    }

}
