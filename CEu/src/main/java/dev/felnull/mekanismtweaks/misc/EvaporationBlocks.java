package dev.felnull.mekanismtweaks.misc;

import mekanism.common.capabilities.Capabilities;
import mekanism.common.config.MekanismConfig;
import mekanism.common.tile.TileEntityStructuralGlass;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationController;
import mekanism.common.util.CapabilityUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/** What Mekanism takes for a Thermal Evaporation Plant's blocks. */
public class EvaporationBlocks implements OpenTower.Blocks {

    private final TileEntityThermalEvaporationController controller;

    public EvaporationBlocks(TileEntityThermalEvaporationController controller) {
        this.controller = controller;
    }

    @Override
    public boolean isWall(int x, int y, int z) {
        TileEntity tile = MekanismUtils.getTileEntity(controller.getWorld(), new BlockPos(x, y, z));
        if (tile instanceof TileEntityThermalEvaporationController && tile != controller) {
            controller.controllerConflict = true;
            return false;
        }
        return tile instanceof TileEntityThermalEvaporationBlock || tile instanceof TileEntityStructuralGlass && MekanismConfig.current().mekce.EnableGlassInThermal.val();
    }

    @Override
    public boolean isSolar(int x, int y, int z) {
        TileEntity tile = MekanismUtils.getTileEntity(controller.getWorld(), new BlockPos(x, y, z));
        return tile != null && !tile.isInvalid() && CapabilityUtils.hasCapability(tile, Capabilities.EVAPORATION_SOLAR_CAPABILITY, EnumFacing.DOWN);
    }

    @Override
    public boolean isAir(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return controller.getWorld().isBlockLoaded(pos) && controller.getWorld().isAirBlock(pos);
    }

}
