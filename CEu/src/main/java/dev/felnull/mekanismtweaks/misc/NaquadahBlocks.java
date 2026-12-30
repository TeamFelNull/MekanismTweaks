package dev.felnull.mekanismtweaks.misc;

import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorCasing;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorController;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorLaserFocusMatrix;
import dev.felnull.mekanismtweaks.bugfix.MultiblockContents;
import mekanism.api.Coord4D;
import mekanism.generators.common.tile.reactor.TileEntityReactorGlass;
import net.minecraft.tileentity.TileEntity;

import java.util.HashSet;
import java.util.Set;

public class NaquadahBlocks extends ReactorBlocks<TileEntityExtraReactorController> {

    public NaquadahBlocks(TileEntity block) {
        super(block, TileEntityExtraReactorController.class, ReactorShape.Base.NAQUADAH);
    }

    /** Looks at the reactor again, though it has in the tick. */
    public static void formAgain(TileEntityExtraReactorController controller) {
        if (controller.structure != null) controller.structure.didTick = false;
        controller.doUpdate();
    }

    /** Of those in the reactor's locations, the ones numbered for the contents of another, that has more of its blocks, forget it. */
    public void leaveOthers(TileEntityExtraReactorController controller, Set<Coord4D> locations) {
        if (controller.cachedID == null) return;
        Set<String> others = new HashSet<>();
        for (TileEntity tile : tiles) if (tile instanceof TileEntityExtraReactorCasing && !locations.contains(Coord4D.get(tile))) others.add(((TileEntityExtraReactorCasing) tile).cachedID);
        for (Coord4D location : locations) {
            TileEntity tile = location.getTileEntity(world);
            if (!(tile instanceof TileEntityExtraReactorCasing)) continue;
            TileEntityExtraReactorCasing casing = (TileEntityExtraReactorCasing) tile;
            if (casing.cachedID != null && !casing.cachedID.equals(controller.cachedID) && (isCut() || others.contains(casing.cachedID))) MultiblockContents.forget(casing);
        }
    }

    @Override
    protected SealedRoom.Kind kind(TileEntity tile) {
        if (tile instanceof TileEntityReactorGlass) ((TileEntityReactorGlass) tile).attempted = true;
        return tile == null ? SealedRoom.Kind.NONE : tile.getClass() == TileEntityExtraReactorCasing.class ? SealedRoom.Kind.FRAME :
                tile instanceof TileEntityExtraReactorController || tile instanceof TileEntityExtraReactorLaserFocusMatrix ? SealedRoom.Kind.FACE :
                tile instanceof TileEntityExtraReactorCasing || tile instanceof TileEntityReactorGlass ? SealedRoom.Kind.PART : SealedRoom.Kind.NONE;
    }

}
