package dev.felnull.mekanismtweaks.misc;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A port of Mekanism CE's Fission Reactor or Supercritical Phase Shifter, one of whose ports has all that it holds. */
public interface NuclearPort extends UnlimitedSize {

    /** Of the one it is or was last of, or null. */
    RoomPlace nin$getPlace();

    /** A cell inside it, for one that does not take all of its box. */
    default BlockPos nin$getCell() {
        return null;
    }

    boolean nin$isFormed();

    /** Whether another port of the same can take what this one has. */
    boolean nin$hasSuccessor();

    boolean isController();

    void prepareForRemoval();

    void queueValidation();

    static NuclearPort at(World world, BlockPos pos) {
        TileEntity tile = pos == null || !world.isBlockLoaded(pos) ? null : world.getTileEntity(pos);
        return tile instanceof NuclearPort ? (NuclearPort) tile : null;
    }

}
