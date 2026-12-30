package dev.felnull.mekanismtweaks.misc;

import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorController;

/** The Naquadah Reactor's shape, and what it makes of it. */
public interface NaquadahReactorState extends ReactorShape.Owner {

    int nin$getMaxInjection();

    /** Finds the reactor, from any of its blocks. */
    interface Protocol {

        void nin$form(NaquadahBlocks blocks);

    }

    /** Of the fusion reactors', which knows nothing of Mekanism Extras'. */
    interface Glass {

        TileEntityExtraReactorController nin$getController();

        void nin$setController(TileEntityExtraReactorController controller);

    }

}
