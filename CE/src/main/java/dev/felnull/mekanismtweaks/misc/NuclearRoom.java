package dev.felnull.mekanismtweaks.misc;

import mekanism.nuclear.common.tile.TileEntityFissionReactorLogicAdapter;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collection;

/** A room for Mekanism CE's Fission Reactor or Supercritical Phase Shifter, whose walls may be another's too. Ports are of one alone, as their contents. */
public class NuclearRoom {

    public final RoomPlace place;
    private final World world;
    private final SealedRoom sealed;

    /** All of the box when there is no sealed room. */
    public NuclearRoom(World world, RoomPlace place, SealedRoom sealed) {
        this.world = world;
        this.place = place;
        this.sealed = sealed;
    }

    /** Whether the wall is of another beside it, or of one that fell apart there and leaves its contents to no other port. */
    public boolean isOthers(BlockPos wall) {
        TileEntity tile = world.getTileEntity(wall);
        if (tile instanceof TileEntityFissionReactorLogicAdapter) {
            NuclearPort controller = NuclearPort.at(world, ((TileEntityFissionReactorLogicAdapter) tile).getControllerPos());
            return controller != null && controller.nin$isFormed() && !wasIn(controller);
        }
        return tile instanceof NuclearPort && !wasIn((NuclearPort) tile) && (((NuclearPort) tile).nin$isFormed() || ((NuclearPort) tile).isController() && !((NuclearPort) tile).nin$hasSuccessor());
    }

    /** What another beside it had in the ports it takes goes to those left there. */
    public void take(Collection<BlockPos> ports) {
        for (BlockPos pos : ports) {
            NuclearPort port = NuclearPort.at(world, pos);
            if (port != null && port.isController() && !wasIn(port)) port.prepareForRemoval();
        }
    }

    /** Whether the port's was here, of whatever size, or it has had none. */
    private boolean wasIn(NuclearPort port) {
        RoomPlace other = port.nin$getPlace();
        BlockPos cell = port.nin$getCell();
        return other == null || other.equals(place) || (sealed == null || cell == null ? other.overlaps(place) : sealed.contains(cell.getX(), cell.getY(), cell.getZ()));
    }

    /** Those beside a place that fell apart look again at the walls they can take. */
    public static void passOn(World world, RoomPlace place, Collection<? extends TileEntity> ports) {
        for (TileEntity tile : new ArrayList<>(ports)) {
            NuclearPort port = (NuclearPort) tile;
            RoomPlace other = tile.getWorld() == world && port.nin$isFormed() && port.isController() ? port.nin$getPlace() : null;
            if (other != null && !other.equals(place) && other.meet(place) != null) port.queueValidation();
        }
    }

}
