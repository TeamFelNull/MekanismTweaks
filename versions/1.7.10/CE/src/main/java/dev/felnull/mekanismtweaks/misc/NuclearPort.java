package dev.felnull.mekanismtweaks.misc;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** A port of Mekanism CE's Fission Reactor or Supercritical Phase Shifter, one of whose ports has all that it holds. */
public interface NuclearPort extends UnlimitedSize {

    /** Of the one it is or was last of, or null. */
    RoomPlace nin$getPlace();

    /** A cell inside it, for one that does not take all of its box. */
    default int[] nin$getCell() {
        return null;
    }

    boolean nin$isFormed();

    /** Whether another port of the same can take what this one has. */
    boolean nin$hasSuccessor();

    boolean isController();

    void prepareForRemoval();

    void queueValidation();

    static NuclearPort at(World world, int x, int y, int z) {
        TileEntity tile = world.blockExists(x, y, z) ? world.getTileEntity(x, y, z) : null;
        return tile instanceof NuclearPort ? (NuclearPort) tile : null;
    }

}
