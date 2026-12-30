package dev.felnull.mekanismtweaks.misc;

import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import mekanism.generators.common.tile.reactor.TileEntityReactorLaserFocusMatrix;
import net.minecraft.tileentity.TileEntity;

public class FusionBlocks extends ReactorBlocks<TileEntityReactorController> {

    public FusionBlocks(TileEntityReactorBlock block) {
        super(block, TileEntityReactorController.class, ReactorShape.Base.FUSION);
    }

    /** With what lasers aim at only in the middles of its four sides. */
    @Override
    protected boolean isMekanisms(SealedRoom room, TileEntityReactorController controller) {
        if (!super.isMekanisms(room, controller)) return false;
        int[] middle = {(room.min[0] + room.max[0]) / 2, (room.min[1] + room.max[1]) / 2, (room.min[2] + room.max[2]) / 2};
        for (int[] wall : room.walls)
            if (WorldBlocks.tile(world, wall[0], wall[1], wall[2]) instanceof TileEntityReactorLaserFocusMatrix && !(wall[1] == middle[1] && (wall[0] == middle[0] || wall[2] == middle[2]))) return false;
        return true;
    }

    @Override
    protected SealedRoom.Kind kind(TileEntity tile) {
        if (!(tile instanceof TileEntityReactorBlock)) return SealedRoom.Kind.NONE;
        ((TileEntityReactorBlock) tile).attempted = true;
        return ((TileEntityReactorBlock) tile).isFrame() ? SealedRoom.Kind.FRAME :
                tile instanceof TileEntityReactorController || tile instanceof TileEntityReactorLaserFocusMatrix ? SealedRoom.Kind.FACE : SealedRoom.Kind.PART;
    }

}
