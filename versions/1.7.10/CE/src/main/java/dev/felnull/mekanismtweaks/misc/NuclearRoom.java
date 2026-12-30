package dev.felnull.mekanismtweaks.misc;

import mekanism.nuclear.common.content.fission.FissionReactorPosition;
import mekanism.nuclear.common.tile.TileEntityFissionReactorLogicAdapter;
import net.minecraft.tileentity.TileEntity;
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
    public boolean isOthers(int x, int y, int z) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof TileEntityFissionReactorLogicAdapter) {
            FissionReactorPosition pos = ((TileEntityFissionReactorLogicAdapter) tile).getControllerPos();
            NuclearPort controller = pos == null ? null : NuclearPort.at(world, pos.getX(), pos.getY(), pos.getZ());
            return controller != null && controller.nin$isFormed() && !wasIn(controller);
        }
        return tile instanceof NuclearPort && !wasIn((NuclearPort) tile) && (((NuclearPort) tile).nin$isFormed() || ((NuclearPort) tile).isController() && !((NuclearPort) tile).nin$hasSuccessor());
    }

    /** What another beside it had in the port it takes goes to those left there. */
    public void take(int x, int y, int z) {
        NuclearPort port = NuclearPort.at(world, x, y, z);
        if (port != null && port.isController() && !wasIn(port)) port.prepareForRemoval();
    }

    /** Whether the port's was here, of whatever size, or it has had none. */
    private boolean wasIn(NuclearPort port) {
        RoomPlace other = port.nin$getPlace();
        int[] cell = port.nin$getCell();
        return other == null || other.equals(place) || (sealed == null || cell == null ? other.overlaps(place) : sealed.contains(cell[0], cell[1], cell[2]));
    }

    /** Those beside a place that fell apart look again at the walls they can take. */
    public static void passOn(World world, RoomPlace place, Collection<? extends TileEntity> ports) {
        for (TileEntity tile : new ArrayList<>(ports)) {
            NuclearPort port = (NuclearPort) tile;
            RoomPlace other = tile.getWorldObj() == world && port.nin$isFormed() && port.isController() ? port.nin$getPlace() : null;
            if (other != null && !other.equals(place) && other.meet(place) != null) port.queueValidation();
        }
    }

}
