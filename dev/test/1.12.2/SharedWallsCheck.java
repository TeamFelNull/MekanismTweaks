// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.multiblock.MultiblockManager;
import mekanism.common.tile.TileEntityStructuralGlass;
import mekanism.common.tile.TileEntityDynamicTank;
import mekanism.common.tile.TileEntityMultiblock;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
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

/** Dynamic Tanks with walls between them that are of both. */
public class SharedWallsCheck extends Placed {

    private static PlacingWorld world;
    private static IBlockState wall, glass;

    public static void main(String[] args) throws Exception {
        setUp();
        registerBlocks();
        MekanismTweaks.unlimitDynamicTank = true;
        open();
        Map<String, IBlockState> states = states(world);
        wall = states.get("DynamicTank");
        glass = states.get("StructuralGlass");

        try {
            two();
            twoAtOnce();
            corner();
            glass();
            contents();
            crowd();
            MekanismTweaks.unlimitDynamicTank = false;
            System.out.println("Limited:");
            two();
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
        for (Map.Entry<BlockPos, TileEntity> tile : world.tiles.entrySet()) if (tile.getKey().getX() < 3) chunk.put(tile.getKey(), tile.getValue().writeToNBT(new NBTTagCompound()));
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
        check("With a hole between, neither is there, but one of both, " + holds(1, 1, 1), tanks() == 1 && holds(1, 1, 1) == 1070);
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

    private static void glass() throws Exception {
        walls(0, 0, 0, 4, 4, 4);
        for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++) {
            put(4, y, z, glass);
            settle(1); // A tank looks once in a tick.
        }
        walls(4, 0, 0, 8, 4, 4);
        settle();
        check("Glass between, " + tanks(), tanks() == 2);
        fill(1, 1, 1, 300);
        put(4, 2, 2, null);
        settle();
        check("  broken in the middle, neither", tanks() == 0);
        put(4, 2, 2, glass);
        settle();
        check("  and two with it again, " + tanks(), tanks() == 2 && holds(1, 1, 1) + holds(6, 1, 1) == 300);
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
        check("  and without it again both are in one, " + holds(1, 1, 1), tanks() == 1 && holds(1, 1, 1) == 105000);
        clear();
    }

    private static boolean crowdHolds() {
        boolean same = true;
        for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) same &= holds(x * 2 + 1, y * 2 + 1, z * 2 + 1) == 1000 + x * 9 + y * 3 + z;
        return same;
    }

    /** Rooms of one block, but for one of their walls. */
    private static void lattice(int rooms, BlockPos but) {
        for (int x = 0; x <= rooms * 2; x++) for (int y = 0; y <= rooms * 2; y++) for (int z = 0; z <= rooms * 2; z++)
            if ((x % 2 == 0 || y % 2 == 0 || z % 2 == 0) && !but.equals(new BlockPos(x, y, z))) put(x, y, z, wall);
    }

    private static void walls(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        for (int x = fromX; x <= toX; x++) for (int y = fromY; y <= toY; y++) for (int z = fromZ; z <= toZ; z++)
            if ((x == fromX || x == toX || y == fromY || y == toY || z == fromZ || z == toZ) && world.getTileEntity(new BlockPos(x, y, z)) == null) put(x, y, z, wall);
    }

    /** With the updates it gives. */
    private static void put(int x, int y, int z, IBlockState state) {
        BlockPos pos = new BlockPos(x, y, z);
        if (state == null) world.setBlockToAir(pos);
        else world.setBlockState(pos, state, 3);
        update(pos);
        for (EnumFacing side : EnumFacing.VALUES) update(pos.offset(side));
    }

    private static void update(BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityMultiblock) ((TileEntityMultiblock<?>) tile).doUpdate();
        if (tile instanceof TileEntityStructuralGlass) ((TileEntityStructuralGlass) tile).doUpdate();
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
            for (TileEntity tile : new ArrayList<>(world.tiles.values())) if (tile instanceof TileEntityMultiblock) {
                ((TileEntityMultiblock<?>) tile).onUpdate();
                ((TileEntityMultiblock<?>) tile).ticker++;
            }
            MultiblockManager.tick(world);
        }
    }

    /** The blocks as they are read again, looking for their tanks in another order. */
    private static void reload(int seed) throws Exception {
        Map<BlockPos, NBTTagCompound> saved = new HashMap<>();
        for (Map.Entry<BlockPos, TileEntity> tile : world.tiles.entrySet()) saved.put(tile.getKey(), tile.getValue().writeToNBT(new NBTTagCompound()));
        PlacingWorld before = world;
        MultiblockManager.reset();
        open();
        world.states.putAll(before.states);
        read(saved, seed);
    }

    private static void read(Map<BlockPos, NBTTagCompound> saved, int seed) throws Exception {
        List<BlockPos> order = new ArrayList<>(saved.keySet());
        Collections.shuffle(order, new Random(seed));
        if (seed >= 0) world.tiles = new java.util.LinkedHashMap<>();
        for (BlockPos pos : order) {
            TileEntity tile = world.getBlockState(pos).getBlock().createTileEntity(world, world.getBlockState(pos));
            world.setTileEntity(pos, tile);
            tile.readFromNBT(saved.get(pos));
        }
    }

    private static void open() throws Exception {
        world = placingWorld();
    }

    private static boolean whole() {
        for (TileEntity tile : world.tiles.values()) if (tile instanceof TileEntityMultiblock && ((TileEntityMultiblock<?>) tile).structure == null) return false;
        return true;
    }

    private static int tanks() {
        Set<Object> tanks = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (TileEntity tile : world.tiles.values()) if (tile instanceof TileEntityMultiblock && ((TileEntityMultiblock<?>) tile).structure != null) tanks.add(((TileEntityMultiblock<?>) tile).structure);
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
            if (tank != null && tank.minLocation.x < x && tank.maxLocation.x > x && tank.minLocation.y < y && tank.maxLocation.y > y && tank.minLocation.z < z && tank.maxLocation.z > z) return tank;
        }
        return null;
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
        MultiblockManager.reset();
        open();
    }

}
