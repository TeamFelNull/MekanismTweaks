package dev.felnull.mekanismtweaks.misc;

import mekanism.api.ISalinationSolar;
import mekanism.common.tile.TileEntitySalinationTank;
import mekanism.common.tile.TileEntitySalinationController;
import net.minecraft.tileentity.TileEntity;

/** What Mekanism takes for a Salination Plant's blocks. */
public class EvaporationBlocks implements OpenTower.Blocks {

    private final TileEntitySalinationController controller;

    public EvaporationBlocks(TileEntitySalinationController controller) {
        this.controller = controller;
    }

    @Override
    public boolean isWall(int x, int y, int z) {
        TileEntity tile = controller.getWorldObj().getTileEntity(x, y, z);
        if (tile instanceof TileEntitySalinationController && tile != controller) {
            controller.controllerConflict = true;
            return false;
        }
        return tile instanceof TileEntitySalinationTank;
    }

    @Override
    public boolean isSolar(int x, int y, int z) {
        TileEntity tile = controller.getWorldObj().getTileEntity(x, y, z);
        return tile instanceof ISalinationSolar && !tile.isInvalid();
    }

    @Override
    public boolean isAir(int x, int y, int z) {
        return controller.getWorldObj().blockExists(x, y, z) && controller.getWorldObj().isAirBlock(x, y, z);
    }

}
