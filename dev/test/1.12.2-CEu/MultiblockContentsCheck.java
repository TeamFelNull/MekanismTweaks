// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.Mekanism;
import mekanism.common.MekanismBlocks;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.multiblock.MultiblockManager;
import mekanism.common.tile.multiblock.TileEntityDynamicTank;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.world.storage.MapStorage;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.file.Files;

/** What is in a Dynamic Tank as it is split, taken down and built again, in CEu's own store on the disk. */
public class MultiblockContentsCheck extends Gear {

    private static PlacingWorld world;
    private static IBlockState wall;
    private static File directory;

    public static void main(String[] args) throws Exception {
        setUp();
        registerBlocks();
        MekanismTweaks.unlimitDynamicTank = true;
        directory = Files.createTempDirectory(new File(".").toPath(), "world").toFile();
        open();
        for (IBlockState state : MekanismBlocks.BasicBlock.getBlockState().getValidStates()) {
            TileEntity tile = MekanismBlocks.BasicBlock.createTileEntity(world, state);
            if (tile != null && tile.getClass() == TileEntityDynamicTank.class) wall = state;
        }

        try {
            tanks();
        } catch (Throwable e) {
            e.printStackTrace();
            check("It runs to its end", false);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void tanks() throws Exception {
        box(0, 5, 3);
        check("A new one is empty", form(0) == 0);
        tank(0).structure.fluidStored = new FluidStack(FluidRegistry.WATER, 100000);
        turn();

        change(new BlockPos(2, 1, 1), true);
        check("With a wall in the middle, one is " + form(0) + " and the other " + form(4), form(0) + form(4) == 100000 && form(0) * form(4) == 0);
        check("  of its own", tank(0).structure != tank(4).structure && tank(0).structure.volLength == 3 && tank(4).structure.volLength == 3);
        TileEntityDynamicTank empty = form(0) == 0 ? tank(0) : tank(4);
        empty.structure.fluidStored = new FluidStack(FluidRegistry.WATER, 5000);
        turn();
        change(new BlockPos(2, 1, 1), false);
        check("  and without it again both are in one, " + form(0), form(0) == 105000 && tank(0).structure == tank(4).structure);
        clear(0, 5);
        box(4, 3, 3);
        check("  which is gone with it", form(4) == 0);

        tank(4).structure.fluidStored = new FluidStack(FluidRegistry.WATER, 90000);
        turn();
        clear(4, 3);
        box(4, 3, 3);
        check("Taken down and built again, it is there", form(4) == 90000);
        clear(4, 3);
        box(4, 4, 4);
        check("  and larger", form(4) == 90000);
        tank(4).structure.fluidStored.amount = tank(4).structure.getFluidCapacity();
        turn();
        clear(4, 4);
        box(4, 3, 3);
        int smaller = form(4);
        check("  a smaller, which it does not fit, is new, " + smaller, smaller == 0);
        clear(4, 3);
        box(4, 3, 3);
        check("  and forms again", form(4) == 0);

        clear(4, 3);
        box(0, 3, 3);
        check("New blocks at a corner another tank had take what is still kept for it", form(0) == 105000);
        tank(0).structure.fluidStored = new FluidStack(FluidRegistry.WATER, 5000);
        turn();
        MultiblockManager.save(world);
        MultiblockManager.unload(world);
        PlacingWorld before = world;
        for (int i = 0; i < 100; i++) {
            MultiblockManager.tick(before);
            Thread.sleep(2);
        }
        open();
        box(0, 3, 3);
        check("Read from the disk, it is there", form(0) == 5000);
    }

    private static void open() throws Exception {
        world = placingWorld();
        ISaveHandler files = (ISaveHandler) Proxy.newProxyInstance(MultiblockContentsCheck.class.getClassLoader(), new Class<?>[]{ISaveHandler.class}, (proxy, method, args) -> method.getReturnType() == File.class ? new File(directory, args == null ? "world" : args[0] + ".dat") : null);
        set(World.class, "perWorldStorage", world, new MapStorage(files));
    }

    /** What it holds as it forms, or -1. */
    private static int form(int x) throws Exception {
        for (int i = 0; i < 300; i++) {
            TileEntityDynamicTank tank = tank(x);
            if (tank.structure != null) return tank.structure.fluidStored == null ? 0 : tank.structure.fluidStored.amount;
            tank.doUpdate();
            turn();
        }
        return -1;
    }

    private static void turn() throws Exception {
        world.time++;
        for (TileEntity tile : world.tiles.values()) {
            SynchronizedTankData structure = ((TileEntityDynamicTank) tile).structure;
            if (structure != null) {
                structure.didTick = false;
                ((TileEntityDynamicTank) tile).syncCachedDataFromStructure();
            }
        }
        MultiblockManager.tick(world);
        Thread.sleep(2);
    }

    private static TileEntityDynamicTank tank(int x) {
        return (TileEntityDynamicTank) world.getTileEntity(new BlockPos(x, 0, 0));
    }

    /** With the update of the blocks around. */
    private static void change(BlockPos pos, boolean isWall) {
        if (isWall) world.setBlockState(pos, wall, 3);
        else world.setBlockToAir(pos);
        if (isWall) ((TileEntityDynamicTank) world.getTileEntity(pos)).doUpdate();
        for (EnumFacing side : EnumFacing.VALUES) if (world.getTileEntity(pos.offset(side)) instanceof TileEntityDynamicTank) ((TileEntityDynamicTank) world.getTileEntity(pos.offset(side))).doUpdate();
    }

    /** Leaves the walls that are there. */
    private static void box(int from, int length, int size) {
        for (int x = 0; x < length; x++) for (int y = 0; y < size; y++) for (int z = 0; z < size; z++) {
            BlockPos pos = new BlockPos(from + x, y, z);
            if ((x == 0 || y == 0 || z == 0 || x == length - 1 || y == size - 1 || z == size - 1) && world.getTileEntity(pos) == null) world.setBlockState(pos, wall, 3);
        }
    }

    private static void clear(int from, int size) {
        for (int x = 0; x < size; x++) for (int y = 0; y < size; y++) for (int z = 0; z < size; z++) world.setBlockToAir(new BlockPos(from + x, y, z));
    }

}
