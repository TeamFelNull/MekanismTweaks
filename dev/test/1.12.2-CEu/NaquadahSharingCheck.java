// devtest: with Mixins

import com.jerry.mekextras.common.registries.ExtraBlocks;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorCasing;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorController;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.multiblock.MultiblockManager;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.world.storage.MapStorage;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Locale;

/** Two Naquadah Reactors with a wall between that is of both, and what is in each as they fall apart and form, in CEu's own store on the disk. */
public class NaquadahSharingCheck extends Gear {

    private static final BlockPos FIRST = new BlockPos(1, 2, 1), SECOND = new BlockPos(3, 2, 1), BETWEEN = new BlockPos(2, 1, 1);
    private static PlacingWorld world;
    private static File directory;

    public static void main(String[] args) throws Exception {
        setUp();
        registerBlocks();
        MekanismTweaks.unlimitFusionReactor = true;
        for (Block block : new Block[]{ExtraBlocks.NAQUADAH_REACTOR_CASING, ExtraBlocks.NAQUADAH_REACTOR_CONTROLLER}) {
            Class<? extends TileEntity> tile = block.createTileEntity(null, block.getDefaultState()).getClass();
            if (TileEntity.getKey(tile) == null) TileEntity.register("devtest:" + tile.getSimpleName().toLowerCase(Locale.ROOT), tile);
        }
        directory = Files.createTempDirectory(new File(".").toPath(), "world").toFile();
        open();
        box(0);
        put(FIRST, ExtraBlocks.NAQUADAH_REACTOR_CONTROLLER);
        settle(FIRST);
        energy(FIRST, 1000);
        box(2);
        put(SECOND, ExtraBlocks.NAQUADAH_REACTOR_CONTROLLER);
        settle(SECOND);
        check("Two share a wall, " + state(), state().equals("1000.0 0.0"));
        energy(SECOND, 200);
        settle(SECOND);
        check("  each with its own, " + state(), state().equals("1000.0 200.0"));
        check("  which is the first's", casing(BETWEEN).structure == casing(FIRST).structure);

        world.setBlockToAir(BETWEEN);
        beside(BETWEEN);
        check("  broken, both fall apart, " + state(), state().equals("- -"));
        put(BETWEEN, ExtraBlocks.NAQUADAH_REACTOR_CASING);
        settle(BETWEEN);
        check("  put back, both have theirs, " + state(), state().equals("1000.0 200.0"));

        BlockPos hole = new BlockPos(0, 1, 1);
        world.setBlockToAir(hole);
        beside(hole);
        settle(SECOND);
        check("  one falls apart, the other takes the wall, " + state(), state().equals("- 200.0") && casing(BETWEEN).structure == casing(SECOND).structure);
        put(hole, ExtraBlocks.NAQUADAH_REACTOR_CASING);
        settle(hole);
        check("  and forms again without it, " + state(), state().equals("1000.0 200.0") && casing(BETWEEN).structure == casing(SECOND).structure);

        load();
        settle(SECOND);
        settle(FIRST);
        check("  loaded, the second first, " + state(), state().equals("1000.0 200.0"));
        load();
        settle(FIRST);
        settle(SECOND);
        check("  loaded, the first first, " + state(), state().equals("1000.0 200.0"));
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void open() throws Exception {
        world = placingWorld();
        ISaveHandler files = (ISaveHandler) Proxy.newProxyInstance(NaquadahSharingCheck.class.getClassLoader(), new Class<?>[]{ISaveHandler.class}, (proxy, method, args) -> method.getReturnType() == File.class ? new File(directory, args == null ? "world" : args[0] + ".dat") : null);
        set(World.class, "perWorldStorage", world, new MapStorage(files));
    }

    /** The blocks as they come out of what they are saved as. */
    private static void load() throws Exception {
        PlacingWorld before = world;
        MultiblockManager.save(before);
        MultiblockManager.unload(before);
        for (int i = 0; i < 100; i++) {
            MultiblockManager.tick(before);
            Thread.sleep(2);
        }
        open();
        for (BlockPos pos : new ArrayList<>(before.tiles.keySet())) {
            world.setBlockState(pos, before.getBlockState(pos), 3);
            world.getTileEntity(pos).readFromNBT(before.getTileEntity(pos).writeToNBT(new NBTTagCompound()));
        }
    }

    /** Until all there is to write is, looking again as the tiles do. */
    private static void settle(BlockPos pos) throws Exception {
        for (int i = 0; i < 100; i++) {
            casing(pos).doUpdate();
            turn();
        }
    }

    private static void beside(BlockPos pos) throws Exception {
        for (EnumFacing side : EnumFacing.VALUES) {
            TileEntity tile = world.getTileEntity(pos.offset(side));
            if (tile instanceof TileEntityExtraReactorCasing) ((TileEntityExtraReactorCasing) tile).doUpdate();
        }
        turn();
    }

    private static void turn() throws Exception {
        world.time++;
        for (TileEntity tile : world.tiles.values()) {
            TileEntityExtraReactorCasing casing = (TileEntityExtraReactorCasing) tile;
            if (casing.structure == null) continue;
            casing.structure.didTick = false;
            casing.syncCachedDataFromStructure();
        }
        MultiblockManager.tick(world);
        Thread.sleep(2);
    }

    private static String state() {
        return state(FIRST) + " " + state(SECOND);
    }

    private static String state(BlockPos pos) {
        return casing(pos).structure == null ? "-" : "" + casing(pos).structure.getEnergy();
    }

    private static void energy(BlockPos pos, double energy) throws Exception {
        if (casing(pos).structure != null) casing(pos).structure.setEnergy(energy);
        turn();
    }

    private static TileEntityExtraReactorCasing casing(BlockPos pos) {
        return (TileEntityExtraReactorCasing) world.getTileEntity(pos);
    }

    private static void put(BlockPos pos, Block block) {
        world.setBlockState(pos, block.getDefaultState(), 3);
    }

    /** 3x3x3 from the x, but for the walls that are there. */
    private static void box(int from) {
        for (int x = from; x < from + 3; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) {
            BlockPos pos = new BlockPos(x, y, z);
            if ((x != from + 1 || y != 1 || z != 1) && world.getTileEntity(pos) == null) put(pos, ExtraBlocks.NAQUADAH_REACTOR_CASING);
        }
    }

}
