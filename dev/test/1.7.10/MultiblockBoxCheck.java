// devtest: not 1.7.10-v7
// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.BoxSearch;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.tile.TileEntityDynamicTank;
import net.minecraft.tileentity.TileEntity;

import java.util.HashMap;
import java.util.concurrent.FutureTask;

/** The multiblocks of a box of walls, found at any size, and what Holding on their blocks makes them hold and do. */
public class MultiblockBoxCheck extends Boxes {

    public static void main(String[] args) throws Exception {
        setUpBoxes();
        MekanismTweaks.unlimitDynamicTank = MekanismTweaks.unlimitInductionMatrix = true;
        size();
        tank();
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void size() throws Exception {
        for (int[] size : new int[][]{{3, 3, 3}, {4, 7, 5}, {18, 18, 18}, {19, 3, 3}, {31, 22, 26}}) {
            box("DynamicTank", size[0], size[1], size[2]);
            int found = 0, walls = 0;
            for (BlockPos pos : world.tiles.keySet()) {
                if (walls++ % 7 != 0) continue;
                SynchronizedData<?> tank = find(pos);
                if (tank == null || tank.volLength != size[0] || tank.volHeight != size[1] || tank.volWidth != size[2]) continue;
                found++;
            }
            check(size[0] + "x" + size[1] + "x" + size[2] + " is found from " + found + " of " + (walls + 6) / 7 + " walls", found == (walls + 6) / 7);
        }

        box("DynamicTank", 20, 20, 20);
        MekanismTweaks.unlimitDynamicTank = false;
        check("  not with the limit", findAsMekanism() == null);
        box("DynamicTank", 18, 18, 18);
        check("  and 18 is", findAsMekanism() != null);
        MekanismTweaks.unlimitDynamicTank = true;

        box("InductionCasing", 25, 25, 25);
        check("An Induction Matrix of 25", find(new BlockPos(24, 24, 24)) != null);

        box("DynamicTank", 40, 40, 40);
        long start = System.nanoTime();
        boolean large = find(new BlockPos(39, 20, 20)) != null;
        check("40 is found in " + (System.nanoTime() - start) / 1000000 + " ms", large);
        world.setBlockToAir(new BlockPos(39, 39, 20));
        start = System.nanoTime();
        BoxSearch.together = true;
        int found = 0;
        for (TileEntity tile : new HashMap<>(world.tiles).values()) ((TileEntityDynamicTank) tile).update();
        for (TileEntity tile : world.tiles.values()) if (((MultiblockRooms.Wall) tile).nin$getRoom() != null) found++;
        BoxSearch.together = false;
        long ms = (System.nanoTime() - start) / 1000000;
        check("  with a wall gone, all its " + world.tiles.size() + " blocks look as they load in " + ms + " ms", found == 0 && ms < 2000);
    }

    /** Mekanism's own search calls itself up to 2048 deep, which the usual stack does not always hold. */
    private static Object findAsMekanism() throws Exception {
        FutureTask<Object> search = new FutureTask<>(() -> find(BlockPos.ORIGIN));
        new Thread(null, search, "Search", 1 << 26).start();
        return search.get();
    }

    private static void tank() throws Exception {
        box("DynamicTank", 5, 5, 5);
        SynchronizedTankData tank = (SynchronizedTankData) find(BlockPos.ORIGIN);
        int plain = MultiblockHolding.tank(tank);
        check("Dynamic Tank 5x5x5 holds " + plain, plain == 125 * TankUpdateProtocol.FLUID_PER_TANK);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (pos.getX() == 0) hold(pos, 2);
        tank = (SynchronizedTankData) find(BlockPos.ORIGIN);
        check("  one side at Holding II of six, " + MultiblockHolding.tank(tank) + ", x3.5", MultiblockHolding.tank(tank) == plain * 3.5);
        world.setBlockState(new BlockPos(0, 2, 2), states.getOrDefault("StructuralGlass", states.get("DynamicValve")));
        hold(new BlockPos(0, 2, 2), 2);
        tank = (SynchronizedTankData) find(BlockPos.ORIGIN);
        check("  the same with glass or a valve in it", MultiblockHolding.tank(tank) == plain * 3.5);
        MekanismTweaks.allowHoldingMultiblockHousing = false;
        check("  not with the setting off", MultiblockHolding.tank((SynchronizedTankData) find(BlockPos.ORIGIN)) == plain);
        MekanismTweaks.allowHoldingMultiblockHousing = true;
        box("DynamicTank", 40, 40, 40);
        check("  40x40x40 holds " + MultiblockHolding.tank((SynchronizedTankData) find(BlockPos.ORIGIN)), MultiblockHolding.tank((SynchronizedTankData) find(BlockPos.ORIGIN)) == (int) Math.min(Integer.MAX_VALUE, 64000L * TankUpdateProtocol.FLUID_PER_TANK));
    }

}
