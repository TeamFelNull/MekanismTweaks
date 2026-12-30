// devtest: with Mixins


import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.BoxSearch;
import mekanism.common.Mekanism;
import mekanism.common.block.BlockBasic;
import mekanism.common.tank.SynchronizedTankData;
import mekanism.common.tank.TankUpdateProtocol;
import mekanism.common.tile.TileEntityDynamicTank;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Dynamic Tanks of any size, what Holding on their walls makes them hold, and those with walls between them that are of both. */
public class DynamicTankCheck extends Placed {

    private static PlacingWorld world;
    private static BlockState wall;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        Mekanism.BasicBlock = new BlockBasic().setBlockName("BasicBlock");
        Block.blockRegistry.addObject(3000, "devtest:basic", Mekanism.BasicBlock);
        MekanismTweaks.unlimitDynamicTank = true;
        open();
        Map<String, BlockState> states = states(world);
        wall = states.get("DynamicTank");

        try {
            two();
            twoAtOnce();
            corner();
            sizes();
            contents();
            crowd();
        } catch (Throwable e) {
            e.printStackTrace();
            check("It runs to its end", false);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void two() throws Exception {
        walls(0, 0, 0, 2, 2, 2);
        settle();
        fill(1, 1, 1, 1000);
        SynchronizedTankData first = at(1, 1, 1);
        walls(2, 0, 0, 4, 2, 2);
        settle();
        check("Two that share a wall both form", tanks() == 2 && at(1, 1, 1) != null && at(3, 1, 1) != null);
        check("  the first keeps the wall, and what is in it", first(new BlockPos(2, 1, 1)) == at(1, 1, 1) && first != null && holds(1, 1, 1) == 1000 && holds(3, 1, 1) == 0);
        fill(3, 1, 1, 70);

        for (int turn = 0; turn < 6; turn++) {
            reload(turn);
            settle();
            if (tanks() == 2 && holds(1, 1, 1) == 1000 && holds(3, 1, 1) == 70 && first(new BlockPos(2, 1, 1)) == at(1, 1, 1)) continue;
            check("  loaded in another order, " + turn + ": " + tanks() + " tanks, " + holds(1, 1, 1) + " and " + holds(3, 1, 1), false);
        }
        check("  and as they load in any order", true);

        Map<BlockPos, NBTTagCompound> chunk = new HashMap<>();
        for (Map.Entry<BlockPos, TileEntity> tile : world.tiles.entrySet()) if (tile.getKey().getX() < 3) chunk.put(tile.getKey(), save(tile.getValue()));
        read(chunk, -1);
        settle();
        check("  and as part of them is loaded again, " + holds(1, 1, 1) + " and " + holds(3, 1, 1), tanks() == 2 && holds(1, 1, 1) == 1000 && holds(3, 1, 1) == 70 && whole());

        put(0, 1, 1, null);
        settle();
        check("With a hole in the first, the other takes the wall, " + tanks() + " " + holds(3, 1, 1), tanks() == 1 && holds(3, 1, 1) == 70 && first(new BlockPos(2, 1, 1)) == at(3, 1, 1));
        put(0, 1, 1, wall);
        settle();
        check("  which it does not get back, but what was in it, " + holds(1, 1, 1), tanks() == 2 && holds(1, 1, 1) == 1000 && first(new BlockPos(2, 1, 1)) == at(3, 1, 1) && holds(3, 1, 1) == 70);
        put(2, 1, 1, null);
        settle();
        check("With a hole between, neither is there, but one of both, " + holds(1, 1, 1), tanks() == 1 && holds(1, 1, 1) == 1000); // Mekanism 7 has no way to add them up.
        clear();
    }

    private static void twoAtOnce() throws Exception {
        walls(0, 0, 0, 4, 2, 2);
        put(2, 1, 1, wall);
        settle();
        check("One block makes two, " + tanks(), tanks() == 2);
        put(2, 2, 1, null);
        settle();
        check("  and a hole in the wall's rim breaks both", tanks() == 0);
        clear();
    }

    /** The one in the middle has no wall that is not of another, too. */
    private static void crowd() throws Exception {
        lattice(3, new BlockPos(2, 3, 3));
        settleTo(26);
        check("Without the wall between the middle and one of 26 around, both are one, " + tanks(), tanks() == 26);
        put(2, 3, 3, wall);
        settleTo(27);
        check("  27 with it", tanks() == 27);
        for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) fill(x * 2 + 1, y * 2 + 1, z * 2 + 1, 1000 + x * 9 + y * 3 + z);
        boolean same = crowdHolds();
        check("  each with its own in it", same);
        for (int turn = 0; turn < 2; turn++) {
            reload(turn);
            settle();
            check("  loaded, " + tanks(), tanks() == 27 && crowdHolds());
        }
        put(2, 3, 3, null);
        settleTo(26);
        check("  without that wall 26, " + tanks(), tanks() == 26);
        put(2, 3, 3, wall);
        settleTo(27);
        check("  and with it again 27, " + tanks(), tanks() == 27);
        clear();
    }

    private static void corner() throws Exception {
        lattice(2, new BlockPos(2, 2, 2));
        settleTo(0);
        check("Eight around a corner that is not there, " + tanks(), tanks() == 0);
        put(2, 2, 2, wall);
        settleTo(8);
        check("  all form with it, " + tanks(), tanks() == 8);
        clear();
    }

    private static void sizes() throws Exception {
        for (int[] size : new int[][]{{3, 3, 3}, {4, 7, 5}, {18, 18, 18}, {19, 3, 3}, {31, 22, 26}}) {
            walls(0, 0, 0, size[0] - 1, size[1] - 1, size[2] - 1);
            settle();
            SynchronizedTankData tank = at(1, 1, 1);
            check(size[0] + "x" + size[1] + "x" + size[2] + " forms", tanks() == 1 && whole() && tank.volLength == size[0] && tank.volHeight == size[1] && tank.volWidth == size[2] && MultiblockHolding.tank(tank) == size[0] * size[1] * size[2] * TankUpdateProtocol.FLUID_PER_TANK);
            clear();
        }
        MekanismTweaks.unlimitDynamicTank = false;
        walls(0, 0, 0, 19, 19, 19);
        ((TileEntityDynamicTank) world.getTileEntity(BlockPos.ORIGIN)).update();
        check("  20x20x20 not with the limit", tanks() == 0);
        clear();
        MekanismTweaks.unlimitDynamicTank = true;

        walls(0, 0, 0, 4, 4, 4);
        for (BlockPos pos : new HashSet<>(world.tiles.keySet())) if (pos.getX() == 0) ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(2);
        put(4, 4, 4, null);
        settle();
        put(4, 4, 4, wall);
        settle();
        int plain = 125 * TankUpdateProtocol.FLUID_PER_TANK;
        check("One side at Holding II of six, x3.5: " + MultiblockHolding.tank(at(1, 1, 1)), MultiblockHolding.tank(at(1, 1, 1)) == plain * 3.5);
        fill(1, 1, 1, plain * 3);
        reload(1);
        settle();
        check("  keeps it as it loads, " + holds(1, 1, 1), holds(1, 1, 1) == plain * 3);
        clear();

        walls(0, 0, 0, 39, 39, 39);
        settle(1);
        put(39, 39, 20, null);
        long start = System.nanoTime();
        BoxSearch.together = true;
        for (TileEntity tile : new ArrayList<>(world.tiles.values())) ((TileEntityDynamicTank) tile).update();
        BoxSearch.together = false;
        long ms = (System.nanoTime() - start) / 1000000;
        check("40x40x40 with a wall gone, all its " + world.tiles.size() + " blocks look in " + ms + " ms", tanks() == 0 && ms < 2000);
        clear();
    }

    private static void contents() throws Exception {
        walls(0, 0, 0, 4, 2, 2);
        settle();
        fill(1, 1, 1, 100000);
        settle();
        put(2, 1, 1, wall);
        settle();
        int first = holds(1, 1, 1), second = holds(3, 1, 1);
        check("With a wall in the middle, one is " + first + " and the other " + second, tanks() == 2 && first + second == 100000 && first * second == 0);
        fill(first == 0 ? 1 : 3, 1, 1, 5000);
        settle();
        put(2, 1, 1, null);
        settle();
        check("  and without it again one of them is in one, " + holds(1, 1, 1), tanks() == 1 && (holds(1, 1, 1) == 100000 || holds(1, 1, 1) == 5000));
        clear();
    }

    private static boolean crowdHolds() {
        boolean same = true;
        for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) same &= holds(x * 2 + 1, y * 2 + 1, z * 2 + 1) == 1000 + x * 9 + y * 3 + z;
        return same;
    }

    /** Rooms of one block, but for one of their walls. */
    private static void lattice(int rooms, BlockPos but) throws Exception {
        for (int x = 0; x <= rooms * 2; x++) for (int y = 0; y <= rooms * 2; y++) for (int z = 0; z <= rooms * 2; z++)
            if ((x % 2 == 0 || y % 2 == 0 || z % 2 == 0) && !but.equals(new BlockPos(x, y, z))) put(x, y, z, wall);
    }

    private static void walls(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) throws Exception {
        for (int x = fromX; x <= toX; x++) for (int y = fromY; y <= toY; y++) for (int z = fromZ; z <= toZ; z++)
            if ((x == fromX || x == toX || y == fromY || y == toY || z == fromZ || z == toZ) && world.getTileEntity(new BlockPos(x, y, z)) == null) put(x, y, z, wall);
    }

    /** With the updates it gives. */
    private static void put(int x, int y, int z, BlockState state) throws Exception {
        BlockPos pos = new BlockPos(x, y, z);
        if (state == null) world.setBlockToAir(pos);
        else world.setBlockState(pos, state);
        update(pos);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) update(pos.offset(side));
    }

    private static void update(BlockPos pos) throws Exception {
        TileEntity tile = world.getTileEntity(pos);
        if (tile != null) ((TileEntityDynamicTank) tile).update();
    }

    private static void settle() {
        settle(10);
    }

    private static void settleTo(int tanks) {
        settle(20);
    }

    private static void settle(int ticks) {
        for (int i = 0; i < ticks; i++) {
            world.time++;
            for (TileEntity tile : new ArrayList<>(world.tiles.values())) if (tile instanceof TileEntityDynamicTank) tile.updateEntity();
        }
    }

    /** The blocks as they are read again, looking for their tanks in another order. */
    private static void reload(int seed) throws Exception {
        Map<BlockPos, NBTTagCompound> saved = new HashMap<>();
        for (Map.Entry<BlockPos, TileEntity> tile : world.tiles.entrySet()) saved.put(tile.getKey(), save(tile.getValue()));
        PlacingWorld before = world;
        Mekanism.dynamicInventories.clear();
        open();
        world.states.putAll(before.states);
        read(saved, seed);
    }

    private static void read(Map<BlockPos, NBTTagCompound> saved, int seed) throws Exception {
        List<BlockPos> order = new ArrayList<>(saved.keySet());
        Collections.shuffle(order, new Random(seed));
        if (seed >= 0) world.tiles = new java.util.LinkedHashMap<>();
        for (BlockPos pos : order) {
            TileEntity tile = world.getBlockState(pos).block.createTileEntity(world, world.getBlockState(pos).meta);
            world.setTileEntity(pos, tile);
            tile.readFromNBT(saved.get(pos));
        }
    }

    private static void open() throws Exception {
        world = placingWorld();
    }

    private static boolean whole() {
        for (TileEntity tile : world.tiles.values()) if (tile instanceof TileEntityDynamicTank && ((TileEntityDynamicTank) tile).structure == null) return false;
        return true;
    }

    private static int tanks() {
        Set<Object> tanks = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (TileEntity tile : world.tiles.values()) if (tile instanceof TileEntityDynamicTank && ((TileEntityDynamicTank) tile).structure != null) tanks.add(((TileEntityDynamicTank) tile).structure);
        return tanks.size();
    }

    private static SynchronizedTankData first(BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileEntityDynamicTank ? ((TileEntityDynamicTank) tile).structure : null;
    }

    /** The one around the cell. */
    private static SynchronizedTankData at(int x, int y, int z) {
        for (TileEntity tile : world.tiles.values()) {
            SynchronizedTankData tank = tile instanceof TileEntityDynamicTank ? ((TileEntityDynamicTank) tile).structure : null;
            if (tank != null && inside(x - tank.renderLocation.xCoord, tank.volLength) && inside(y - tank.renderLocation.yCoord + 1, tank.volHeight) && inside(z - tank.renderLocation.zCoord, tank.volWidth)) return tank;
        }
        return null;
    }

    private static boolean inside(int from, int length) {
        return from > 0 && from < length - 1;
    }

    private static int holds(int x, int y, int z) {
        SynchronizedTankData tank = at(x, y, z);
        return tank == null ? -1 : tank.fluidStored == null ? 0 : tank.fluidStored.amount;
    }

    private static void fill(int x, int y, int z, int amount) {
        SynchronizedTankData tank = at(x, y, z);
        if (tank != null) tank.fluidStored = new FluidStack(FluidRegistry.WATER, amount);
        settle(1);
    }

    private static void clear() throws Exception {
        for (BlockPos pos : new HashSet<>(world.tiles.keySet())) world.setBlockToAir(pos);
        Mekanism.dynamicInventories.clear();
        open();
    }

}
