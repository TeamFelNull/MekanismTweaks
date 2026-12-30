package dev.felnull.mekanismtweaks.misc;

import mekanism.common.tile.machine.TileEntityDigitalMiner;
import net.minecraft.world.WorldServer;

public interface DigitalMinerPlan {

    WorldServer world();
    int startX();
    int startY();
    int startZ();
    int diameter();
    boolean nin$matches(TileEntityDigitalMiner miner);

    interface Search {
        void nin$usePlan(DigitalMinerPlan plan);
    }

}
