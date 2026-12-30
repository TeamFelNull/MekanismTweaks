// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import dev.felnull.mekanismtweaks.misc.SPSShape;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import mekanism.api.Coord4D;
import mekanism.api.TileNetworkList;
import mekanism.api.gas.GasStack;
import mekanism.common.MekanismFluids;
import mekanism.common.PacketHandler;
import mekanism.common.content.sps.SPSUpdateProtocol;
import mekanism.common.content.sps.SynchronizedSPSData;
import mekanism.common.tile.TileEntitySuperchargedCoil;
import mekanism.common.tile.multiblock.TileEntitySPSCasing;
import mekanism.common.tile.multiblock.TileEntitySPSPort;
import net.minecraft.init.Blocks;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** The Supercritical Phase Shifter in any sealed room: where its light is, and what its size and Holding make it hold and take. */
public class SPSCheck extends Gear {

    private static final Map<Class<?>, IBlockState> states = new HashMap<>();
    private static PlacingWorld world;
    private static SynchronizedSPSData sps;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        world = placingWorld();
        registerBlocks();
        for (Block block : ForgeRegistries.BLOCKS)
            for (IBlockState state : block.getBlockState().getValidStates()) {
                TileEntity tile = block.hasTileEntity(state) ? block.createTileEntity(world, state) : null;
                if (tile != null) states.putIfAbsent(tile.getClass(), state);
            }

        MekanismTweaks.unlimitSPS = false;
        box(7, 7, 7);
        coil(new BlockPos(6, 3, 3), EnumFacing.WEST);
        check("Mekanism's forms", find());
        check("  holds " + tanks(), tanks().equals("2000 1000"));
        world.setBlockState(new BlockPos(3, 3, 3), Blocks.STONE.getDefaultState(), 3);
        check("  with a block inside, the same", find() && tanks().equals("2000 1000"));
        box(5, 5, 5);
        check("  not another size", !find());

        MekanismTweaks.unlimitSPS = true;
        box(7, 7, 7);
        coil(new BlockPos(6, 3, 3), EnumFacing.WEST);
        check("Its size holds the same, its light in the middle " + light(), find() && tanks().equals("2000 1000") && light().equals("3.0 3.0 3.0 1.0"));
        check("  its port takes 800 MRF", attach().getMaxEnergy() == 2E9);
        hold(new BlockPos(5, 3, 3), 1);
        find();
        check("  4 times with its coil at Holding I", attach().getMaxEnergy() == 8E9);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (pos.getY() == 0) hold(pos, 1);
        find();
        check("  a side at Holding I of six, x1.5: " + tanks(), tanks().equals("3000 1500"));
        put(new BlockPos(3, 3, 3), TileEntitySuperchargedCoil.class);
        check("  not with a coil at no port", !find());
        box(7, 7, 7);
        world.setBlockToAir(new BlockPos(0, 3, 3));
        check("  not with a hole", !find());

        box(3, 3, 4);
        check("3x3x4 with no coil", find());
        coil(new BlockPos(1, 1, 0), EnumFacing.SOUTH);
        check("  with one, its light in the other cell " + light() + ", holds " + tanks(), find() && light().startsWith("1.0 1.0 2.0") && tanks().equals("16 66"));
        coil(new BlockPos(1, 1, 3), EnumFacing.NORTH);
        check("  not with two and no room for it", !find());
        box(3, 3, 3);
        coil(new BlockPos(1, 1, 0), EnumFacing.SOUTH);
        check("  nor 3x3x3", !find());

        box(5, 5, 9);
        for (int z = 1; z < 5; z++) coil(new BlockPos(2, 4, z), EnumFacing.DOWN);
        check("5x5x9 with coils at one end, its light in the middle " + light(), light().equals("2.0 2.0 4.0 0.6") && sps.portToCoilMap.size() == 4);

        box(7, 7, 7);
        for (BlockPos pos : new BlockPos[]{new BlockPos(1, 1, 0), new BlockPos(0, 1, 1), new BlockPos(1, 0, 1)}) put(pos, TileEntitySPSPort.class);
        put(new BlockPos(1, 1, 1), TileEntitySuperchargedCoil.class);
        find();
        check("Three ports at one coil give it no more than it takes", attach().getMaxEnergy() == 2E9 && give() == 2E9);
        box(7, 7, 7);
        put(new BlockPos(1, 1, 1), TileEntitySPSPort.class);
        for (BlockPos pos : new BlockPos[]{new BlockPos(2, 1, 1), new BlockPos(1, 2, 1), new BlockPos(1, 1, 2)}) put(pos, TileEntitySuperchargedCoil.class);
        find();
        check("A port in a corner has three coils", attach().getMaxEnergy() == 6E9 && give() == 6E9 && sps.coilLevels.size() == 3);
        box(7, 7, 7);
        world.setBlockToAir(new BlockPos(3, 6, 3));
        BlockPos dent = new BlockPos(3, 5, 3);
        put(dent, TileEntitySPSPort.class);
        for (EnumFacing side : EnumFacing.VALUES) if (side != EnumFacing.UP) put(dent.offset(side), TileEntitySuperchargedCoil.class);
        hold(dent.down(), 1);
        check("  and in a dent five, one of Holding I " + light(), find() && Math.abs(attach().getMaxEnergy() / (16E9 * 0.512) - 1) < 1e-9 && Math.abs(give() / (16E9 * 0.512) - 1) < 1e-9 && sps.coilLevels.size() == 5);
        world.setBlockToAir(new BlockPos(2, 6, 3));
        check("  not of two open", !find());

        box(31, 31, 31);
        coil(new BlockPos(15, 0, 15), EnumFacing.UP);
        long start = System.nanoTime();
        check("31x31x31, holds " + tanks(), find() && tanks().equals((int) (2000 * Math.pow(14.5 / 2.5, 3)) + " " + 1000 * 6 * 29 * 29 / 150));
        check("  its coil lets through as much more, " + attach().getMaxEnergy(), Math.abs(attach().getMaxEnergy() / (2E9 * Math.pow(14.5 / 2.5, 3)) - 1) < 1e-9);
        check("  is found in " + (System.nanoTime() - start) / 1000000 + " ms", System.nanoTime() - start < 1e9);

        run();
        packet();
        System.exit(fails == 0 ? 0 : 1);
    }

    /** All its ports are full, and give what they can in a tick. */
    private static double give() throws Exception {
        sps.tick(world);
        sps.inputTank.setGas(new GasStack(MekanismFluids.Polonium, 1));
        for (Coord4D location : sps.portToCoilMap.keySet()) {
            TileEntitySPSPort port = (TileEntitySPSPort) location.getTileEntity(world);
            port.setEnergy(port.getMaxEnergy());
            port.onUpdateServer();
        }
        return sps.receivedEnergy;
    }

    /** More room for antimatter than an int counts the polonium of. */
    private static void run() throws Exception {
        ((SPSShape.Owner) sps).nin$setShape(new SPSShape(15, 15, 15, 14.5, 5046, 256));
        attach();
        sps.inputTank.setGas(new GasStack(MekanismFluids.Polonium, 5000000));
        Coord4D port = sps.portToCoilMap.keySet().iterator().next();
        sps.addEnergy(port, 3E6 * SynchronizedSPSData.ENERGY_PER_INPUT);
        sps.tick(world);
        check("With room for " + sps.outputTank.getCapacity() + ", 3000000 polonium makes " + sps.outputTank.getStored(), sps.outputTank.getCapacity() > 2147483 && sps.outputTank.getStored() == 3000 && sps.inputTank.getStored() == 2000000);
    }

    private static void packet() throws Exception {
        TileNetworkList data = tile(new BlockPos(0, 0, 0)).getNetworkedData(new TileNetworkList());
        ByteBuf buffer = Unpooled.buffer();
        PacketHandler.encode(data.toArray(), buffer);
        check("It is sent, " + buffer.readableBytes() + " bytes", buffer.readableBytes() < 500);
        check("  a port faces its coil", sps.getPortInnerSide(sps.portToCoilMap.keySet().iterator().next()) == EnumFacing.UP);
        int sounds = 0;
        for (BlockPos pos : world.tiles.keySet()) if (sps.shouldPlaySoundAt(pos)) sounds++;
        check("  two of its walls sound", sounds == 2);
    }

    private static String tanks() {
        find();
        return sps == null ? null : sps.inputTank.getCapacity() + " " + sps.outputTank.getCapacity();
    }

    private static String light() {
        if (!find()) return null;
        SPSShape shape = ((SPSShape.Owner) sps).nin$getShape();
        return shape.getX() + " " + shape.getY() + " " + shape.getZ() + " " + shape.getScale();
    }

    /** Its first port, or null. */
    private static TileEntitySPSPort attach() {
        TileEntitySPSPort port = null;
        for (Coord4D location : sps.locations) {
            TileEntity tile = location.getTileEntity(world);
            if (tile instanceof TileEntitySPSCasing) ((TileEntitySPSCasing) tile).structure = sps;
            if (tile instanceof TileEntitySPSPort) port = (TileEntitySPSPort) tile;
        }
        sps.setFormed(true);
        return port;
    }

    /** As it is before its contents are put back in, for which there is no store here. */
    private static boolean find() {
        TileEntitySPSCasing casing = (TileEntitySPSCasing) world.getTileEntity(BlockPos.ORIGIN);
        MultiblockRooms.Protocol unlimited = ((MultiblockRooms.Wall) casing).nin$getProtocol();
        if (unlimited != null) {
            sps = null;
            for (MultiblockRooms.Room room : unlimited.nin$findRooms(new Coord4D(0, 0, 0, 0))) if (sps == null && unlimited.nin$isWhole(room)) sps = (SynchronizedSPSData) unlimited.nin$build(room, room.walls);
            return sps != null;
        }
        SPSUpdateProtocol protocol = new SPSUpdateProtocol(casing);
        protocol.doUpdate();
        sps = protocol.structureFound;
        return sps != null;
    }

    private static void box(int sizeX, int sizeY, int sizeZ) throws Exception {
        world = placingWorld();
        set(World.class, "rand", world, new Random(1));
        for (int x = 0; x < sizeX; x++) for (int y = 0; y < sizeY; y++) for (int z = 0; z < sizeZ; z++)
            if (x == 0 || y == 0 || z == 0 || x == sizeX - 1 || y == sizeY - 1 || z == sizeZ - 1) put(new BlockPos(x, y, z), TileEntitySPSCasing.class);
    }

    private static void coil(BlockPos port, EnumFacing inward) {
        put(port, TileEntitySPSPort.class);
        put(port.offset(inward), TileEntitySuperchargedCoil.class);
    }

    private static void put(BlockPos pos, Class<?> kind) {
        world.setBlockState(pos, states.get(kind), 3);
    }

    private static TileEntitySPSCasing tile(BlockPos pos) {
        return (TileEntitySPSCasing) world.getTileEntity(pos);
    }

    private static void hold(BlockPos pos, int level) {
        ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(level);
    }

}
