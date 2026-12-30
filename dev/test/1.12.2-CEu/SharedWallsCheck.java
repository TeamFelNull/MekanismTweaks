// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.Mekanism;
import mekanism.common.MekanismBlocks;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.multiblock.MultiblockManager;
import mekanism.common.multiblock.persistence.MultiblockPersistenceSession;
import mekanism.common.tile.TileEntityStructuralGlass;
import mekanism.common.tile.TileEntitySuperchargedCoil;
import mekanism.common.tile.multiblock.TileEntityDynamicTank;
import mekanism.common.tile.multiblock.TileEntityMultiblock;
import mekanism.common.tile.multiblock.TileEntitySPSCasing;
import mekanism.common.tile.multiblock.TileEntitySPSPort;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.world.storage.MapStorage;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Dynamic Tanks with walls between them that are of both. */
public class SharedWallsCheck extends Gear {

    private static PlacingWorld world;
    private static final Map<Class<?>, IBlockState> states = new HashMap<>();
    private static IBlockState wall, glass;
    private static File directory;

    public static void main(String[] args) throws Exception {
        setUp();
        registerBlocks();
        MekanismTweaks.unlimitDynamicTank = MekanismTweaks.unlimitSPS = true;
        directory = Files.createTempDirectory(new File(".").toPath(), "world").toFile();
        open();
        for (IBlockState state : MekanismBlocks.BasicBlock.getBlockState().getValidStates()) {
            TileEntity tile = MekanismBlocks.BasicBlock.createTileEntity(world, state);
            if (tile != null) states.putIfAbsent(tile.getClass(), state);
        }
        for (Block block : ForgeRegistries.BLOCKS) for (IBlockState state : block.getBlockState().getValidStates()) {
            TileEntity tile = block.hasTileEntity(state) ? block.createTileEntity(world, state) : null;
            if (tile != null) states.putIfAbsent(tile.getClass(), state);
        }
        wall = states.get(TileEntityDynamicTank.class);
        glass = states.get(TileEntityStructuralGlass.class);

        try {
            two();
            twoAtOnce();
            corner();
            glass();
            supercritical(4);
            crowd();
            MekanismTweaks.unlimitDynamicTank = MekanismTweaks.unlimitSPS = false;
            System.out.println("Limited:");
            two();
            supercritical(6);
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
        for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++) put(4, y, z, glass);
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

    /** Of any shape, and each needs a port of its own at its coil. */
    private static void supercritical(int end) throws Exception {
        int middle = end / 2;
        IBlockState tank = wall;
        wall = states.get(TileEntitySPSCasing.class);
        IBlockState port = states.get(TileEntitySPSPort.class), coil = states.get(TileEntitySuperchargedCoil.class);
        walls(0, 0, 0, end, end, end);
        put(0, middle, middle, port);
        put(1, middle, middle, coil);
        settle();
        put(end, middle, middle, port);
        walls(end, 0, 0, end * 2, end, end);
        settle();
        check("Two SPS, " + tanks(), tanks() == 2);
        put(end + 1, middle, middle, coil);
        settle();
        check("  the second not by a port of the first, " + tanks(), tanks() == 1);
        put(end * 2, middle, middle, port);
        put(end + 1, middle, middle, null);
        put(end * 2 - 1, middle, middle, coil);
        settle();
        check("  but by its own, " + tanks(), tanks() == 2);
        for (int turn = 0; turn < 3; turn++) {
            Object first = ((TileEntityMultiblock<?>) world.getTileEntity(new BlockPos(end, middle, middle))).cachedID;
            reload(turn);
            settle();
            check("  loaded, " + tanks(), tanks() == 2 && first.equals(((TileEntityMultiblock<?>) world.getTileEntity(new BlockPos(end, middle, middle))).cachedID) && first.equals(((TileEntityMultiblock<?>) world.getTileEntity(new BlockPos(0, 0, 0))).cachedID));
        }
        put(0, middle, middle - 1, null);
        settle();
        TileEntityMultiblock<?> taken = (TileEntityMultiblock<?>) world.getTileEntity(new BlockPos(end, middle, middle));
        check("  the port is the second's with a hole in the first", tanks() == 1 && taken.structure != null && taken.structure == ((TileEntityMultiblock<?>) world.getTileEntity(new BlockPos(end * 2, middle, middle))).structure);
        clear();
        wall = tank;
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

    /** Until the store on the disk has given all of them their contents. */
    private static void settle() throws Exception {
        settle(150);
    }

    /** CEu moves the contents of one at a time. */
    private static void settleTo(int tanks) throws Exception {
        for (int i = 0; i < 40 && tanks() != tanks; i++) settle(50);
        settle(50);
    }

    private static void settle(int ticks) throws Exception {
        for (int i = 0; i < ticks; i++) {
            world.time++;
            List<TileEntity> tiles = new ArrayList<>(world.tiles.values());
            for (TileEntity tile : tiles) if (tile instanceof TileEntityMultiblock) {
                ((TileEntityMultiblock<?>) tile).ticker++;
                ((TileEntityMultiblock<?>) tile).onUpdateServer();
            }
            MultiblockManager.tick(world);
            for (int wait = 0; wait < 200; wait++) {
                MultiblockPersistenceSession tanks = Mekanism.tankManager.persistence(world), sps = Mekanism.spsManager.persistence(world);
                if (tanks != null && !tanks.busy() && sps != null && !sps.busy()) break;
                Thread.sleep(1);
            }
        }
    }

    /** The blocks as they are read again, looking for their tanks in another order. */
    private static void reload(int seed) throws Exception {
        MultiblockManager.save(world);
        Map<BlockPos, NBTTagCompound> saved = new HashMap<>();
        for (Map.Entry<BlockPos, TileEntity> tile : world.tiles.entrySet()) {
            saved.put(tile.getKey(), new NBTTagCompound());
            if (tile.getValue() instanceof TileEntityMultiblock) ((TileEntityMultiblock<?>) tile.getValue()).writeCustomNBT(saved.get(tile.getKey()));
        }
        PlacingWorld before = world;
        MultiblockManager.unload(before);
        for (int i = 0; i < 60; i++) {
            MultiblockManager.tick(before);
            Thread.sleep(1);
        }
        open();
        world.states.putAll(before.states);
        List<BlockPos> order = new ArrayList<>(saved.keySet());
        Collections.shuffle(order, new Random(seed));
        world.tiles = new java.util.LinkedHashMap<>();
        for (BlockPos pos : order) {
            TileEntity tile = world.getBlockState(pos).getBlock().createTileEntity(world, world.getBlockState(pos));
            world.setTileEntity(pos, tile);
            if (tile instanceof TileEntityMultiblock) ((TileEntityMultiblock<?>) tile).readCustomNBT(saved.get(pos));
        }
    }

    private static void open() throws Exception {
        world = placingWorld();
        ISaveHandler files = (ISaveHandler) Proxy.newProxyInstance(SharedWallsCheck.class.getClassLoader(), new Class<?>[]{ISaveHandler.class}, (proxy, method, args) -> method.getReturnType() == File.class ? new File(directory, args == null ? "world" : args[0] + ".dat") : null);
        set(World.class, "perWorldStorage", world, new MapStorage(files));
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
    }

    private static void clear() throws Exception {
        for (BlockPos pos : new HashSet<>(world.tiles.keySet())) world.setBlockToAir(pos);
        settle();
        world = null;
        directory = Files.createTempDirectory(new File(".").toPath(), "world").toFile();
        open();
    }

}
