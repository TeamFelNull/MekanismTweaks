package dev.felnull.mekanismtweaks.bugfix;

import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.tile.multiblock.TileEntityMultiblock;

public class MultiblockContents {

    /** Makes the casing as good as new, with no reference to what a structure of it had. */
    public static <T extends SynchronizedData<T>> void forget(TileEntityMultiblock<T> casing) {
        casing.cachedID = null;
        casing.cacheFormat = 0;
        casing.cachedData = casing.getNewCache();
        casing.cachedDataTimestamp = Long.MIN_VALUE;
        casing.markDirty();
    }

}
