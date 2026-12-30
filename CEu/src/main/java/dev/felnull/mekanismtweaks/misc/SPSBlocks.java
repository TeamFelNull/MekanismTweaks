package dev.felnull.mekanismtweaks.misc;

import mekanism.api.Coord4D;
import mekanism.common.tile.TileEntityStructuralGlass;
import mekanism.common.tile.multiblock.TileEntitySPSCasing;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public class SPSBlocks extends RoomBlocks {

    public SPSBlocks(World world, Coord4D pos) {
        super(world, pos);
    }

    @Override
    protected SealedRoom.Kind kind(TileEntity tile) {
        return tile == null ? SealedRoom.Kind.NONE : tile.getClass() == TileEntitySPSCasing.class ? SealedRoom.Kind.FRAME :
                tile instanceof TileEntitySPSCasing || tile instanceof TileEntityStructuralGlass ? SealedRoom.Kind.PART : SealedRoom.Kind.NONE;
    }

}
