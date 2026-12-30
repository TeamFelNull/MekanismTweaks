// devtest: with Mixins
// devtest: without enchant | misc | enchant misc

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import mekanism.api.Coord4D;
import mekanism.api.lasers.ILaserReceptor;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.content.sps.SPSUpdateProtocol;
import mekanism.common.content.sps.SynchronizedSPSData;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.tile.multiblock.TileEntityDynamicTank;
import mekanism.common.tile.multiblock.TileEntitySPSCasing;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.content.turbine.TurbineUpdateProtocol;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import mekanism.generators.common.tile.reactor.TileEntityReactorPort;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The multiblocks with every setting on, but without the Mixins of Holding, of sizes and shapes, or of both. */
public class MultiblockCategoriesCheck extends Gear {

    private static final Map<String, IBlockState> states = new HashMap<>();
    private static PlacingWorld world;
    private static boolean hasHolding, hasSizes;

    public static void main(String[] args) throws Exception {
        setUp();
        for (Field setting : MekanismTweaks.class.getFields()) if (setting.getName().matches("(unlimit|allowHolding)[A-Z].*")) setting.setBoolean(null, true);
        world = placingWorld();
        registerBlocks();
        for (Block block : ForgeRegistries.BLOCKS)
            for (IBlockState state : block.getBlockState().getValidStates()) {
                TileEntity tile = block.hasTileEntity(state) ? block.createTileEntity(world, state) : null;
                if (tile != null) states.putIfAbsent(tile.getClass().getSimpleName().replaceFirst("^TileEntity", ""), state);
            }
        box("DynamicTank", 3, 3, 3);
        hasHolding = world.getTileEntity(BlockPos.ORIGIN) instanceof Holding.Tile;
        hasSizes = protocol(BlockPos.ORIGIN).nin$isUnlimited();
        check("Holding " + hasHolding + ", sizes " + hasSizes, true);

        try {
            tank();
            search();
            turbine();
            fusion();
            supercritical();
            limited();
        } catch (Throwable e) {
            e.printStackTrace();
            check("It runs to its end", false);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void tank() {
        box("DynamicTank", 5, 5, 5);
        int plain = ((SynchronizedTankData) find(BlockPos.ORIGIN)).getFluidCapacity();
        check("A tank of 5 holds Mekanism's " + plain, plain == 125 * TankUpdateProtocol.FLUID_PER_TANK);
        hold(1);
        int held = ((SynchronizedTankData) find(BlockPos.ORIGIN)).getFluidCapacity();
        check("  with Holding I " + held, held == (hasHolding ? 4 : 1) * plain);
        box("DynamicTank", 18, 18, 18);
        check("18 forms", find(BlockPos.ORIGIN) != null);
        box("DynamicTank", 19, 5, 5);
        check("  19 by its setting", find(BlockPos.ORIGIN) != null == hasSizes);
    }

    /** Boxes with some of their blocks replaced or missing are found as Mekanism's own search finds them. */
    private static void search() throws Exception {
        MekanismTweaks.unlimitDynamicTank = false;
        Random random = new Random(1);
        int formed = 0, same = 0, all = 400;
        for (int i = 0; i < all; i++) {
            int[] size = new int[3];
            for (int axis = 0; axis < 3; axis++) size[axis] = 2 + random.nextInt(5);
            if (i % 40 == 0) size[random.nextInt(3)] = 17 + random.nextInt(4);
            box("DynamicTank", size[0], size[1], size[2]);
            for (int change = random.nextInt(4); change > 0; change--) {
                String[] parts = {"StructuralGlass", "DynamicValve", "DynamicTank", "StructuralGlass", "DynamicValve", "InductionCasing", null};
                BlockPos pos = new BlockPos(random.nextInt(size[0]), random.nextInt(size[1]), random.nextInt(size[2]));
                String part = parts[random.nextInt(parts.length)];
                if (part == null) world.setBlockToAir(pos);
                else if (world.getTileEntity(pos) != null || random.nextInt(4) == 0) world.setBlockState(pos, states.get(part), 3);
            }
            List<BlockPos> walls = new ArrayList<>();
            for (Map.Entry<BlockPos, TileEntity> tile : world.tiles.entrySet()) if (tile.getValue() instanceof TileEntityDynamicTank) walls.add(tile.getKey());
            BlockPos wall = walls.get(random.nextInt(walls.size()));
            SynchronizedData<?> found = find(wall), mekanisms = findAsMekanism(wall);
            if (mekanisms != null) formed++;
            if (found == null ? mekanisms == null : mekanisms != null && found.volume == mekanisms.volume && found.minLocation.equals(mekanisms.minLocation) && found.maxLocation.equals(mekanisms.maxLocation) && found.locations.equals(mekanisms.locations)) same++;
            else System.out.println("     differs: " + size[0] + "x" + size[1] + "x" + size[2] + " from " + wall + ", " + found + " and " + mekanisms);
        }
        check("Of " + all + " boxes, " + formed + " of which form, " + same + " are found as by Mekanism", same == all && formed > 50 && formed < all - 50);
        MekanismTweaks.unlimitDynamicTank = true;
    }

    private static SynchronizedData<?> findAsMekanism(BlockPos wall) {
        TankUpdateProtocol protocol = new TankUpdateProtocol((TileEntityDynamicTank) world.getTileEntity(wall));
        Deque<Coord4D> queue = new ArrayDeque<>();
        queue.add(new Coord4D(wall, world));
        while (!queue.isEmpty()) {
            Coord4D next = queue.removeFirst();
            if (!protocol.iteratedNodes.contains(next)) protocol.loopThrough(next, queue);
        }
        return protocol.structureFound;
    }

    private static void turbine() {
        box("TurbineCasing", 7, 9, 7);
        for (int y = 1; y < 5; y++) {
            put(3, y, 3, "TurbineRotor");
            ((TileEntityTurbineRotor) world.getTileEntity(new BlockPos(3, y, 3))).blades = 2;
        }
        put(3, 5, 3, "RotationalComplex");
        for (int x = 1; x < 6; x++) for (int z = 1; z < 6; z++) if (x != 3 || z != 3) put(x, 5, z, "PressureDisperser");
        put(3, 6, 3, "ElectromagneticCoil");
        put(1, 6, 1, "SaturatingCondenser");
        put(3, 8, 3, "TurbineVent");
        SynchronizedTurbineData plain = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        check("A turbine holds " + plain.getFluidCapacity() + ", with " + plain.blades + " blades", plain.getFluidCapacity() == 196 * TurbineUpdateProtocol.FLUID_PER_TANK && plain.blades == 8);
        hold(1);
        SynchronizedTurbineData held = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        check("  with Holding I " + (held == null ? "its longer blades do not fit" : held.getFluidCapacity()), hasHolding ? held == null : held.getFluidCapacity() == plain.getFluidCapacity());
        for (int y = 1; y < 5; y++) hold(new BlockPos(3, y, 3), y == 1 ? 1 : 0);
        held = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        check("    in the lowest rotor only, " + held.blades + " blades, " + held.coils + " coils", held.blades == (hasHolding && !hasSizes ? 14 : 8) && held.coils == (hasHolding ? 4 : 1));
    }

    private static void fusion() {
        TileEntityReactorController controller = reactor(2);
        check("Mekanism's Fusion Reactor forms", controller.isFormed());
        double energy = controller.getMaxEnergy();
        int fuel = controller.fuelTank.getCapacity(), water = controller.waterTank.getCapacity();
        hold(1);
        controller.formMultiblock(true);
        check("  with Holding I " + controller.getMaxEnergy() + ", " + controller.fuelTank.getCapacity() + ", " + controller.waterTank.getCapacity(),
                controller.getMaxEnergy() == (hasHolding ? 4 : 1) * energy && controller.fuelTank.getCapacity() == (hasHolding ? 4 : 1) * fuel && controller.waterTank.getCapacity() >= water);
        check("  one of 3 by its setting", reactor(1).isFormed() == hasSizes);
    }

    private static TileEntityReactorController reactor(int half) {
        world.states.clear();
        world.tiles.clear();
        for (int x = -half; x <= half; x++) for (int y = -half; y <= half; y++) for (int z = -half; z <= half; z++) if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) == half) put(x, y, z, "ReactorFrame");
        put(0, half, 0, "ReactorController");
        TileEntityReactorController controller = (TileEntityReactorController) world.getTileEntity(new BlockPos(0, half, 0));
        controller.setReactor(new FusionReactor(controller));
        controller.formMultiblock(true);
        return controller;
    }

    private static void supercritical() throws Exception {
        box("SPSCasing", 7, 7, 7);
        put(6, 3, 3, "SPSPort");
        put(5, 3, 3, "SuperchargedCoil");
        SynchronizedSPSData sps = findSPS();
        check("Mekanism's Supercritical Phase Shifter holds " + sps.outputTank.getMaxGas(), sps.outputTank.getMaxGas() == SynchronizedSPSData.OUTPUT_CAPACITY && sps.portToCoilMap.size() == 1);
        hold(1);
        sps = findSPS();
        check("  with Holding I " + sps.outputTank.getMaxGas(), sps.outputTank.getMaxGas() == (hasHolding ? 4 : 1) * SynchronizedSPSData.OUTPUT_CAPACITY);
    }

    /** With every limit on. */
    private static void limited() throws Exception {
        for (Field setting : MekanismTweaks.class.getFields()) if (setting.getName().startsWith("unlimit")) setting.setBoolean(null, false);
        TileEntityReactorController first = reactor(2);
        for (int x = 2; x <= 6; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) if (x == 6 || Math.abs(y) == 2 || Math.abs(z) == 2) put(x, y, z, "ReactorFrame");
        put(2, 0, 0, "ReactorPort");
        put(-2, 2, 1, "ReactorPort");
        put(4, 2, 0, "ReactorController");
        TileEntityReactorController second = (TileEntityReactorController) world.getTileEntity(new BlockPos(4, 2, 0));
        second.setReactor(new FusionReactor(second));
        first.formMultiblock(true);
        second.formMultiblock(true);
        check("Limited, two Fusion Reactors share a port", first.isFormed() && second.isFormed() && ((FusionReactorState.Wall) world.getTileEntity(new BlockPos(2, 0, 0))).nin$getReactors().size() == 2);
        check("  a port on the edge is of the one", first.getReactor() == ((TileEntityReactorPort) world.getTileEntity(new BlockPos(-2, 2, 1))).getReactor() && first.getReactor().heatHandlers.contains(world.getTileEntity(new BlockPos(-2, 2, 1))));
        world.setBlockToAir(new BlockPos(-2, 0, 0));
        first.formMultiblock(true);
        check("  which the other takes over", !first.isFormed() && second.isFormed() && ((TileEntityReactorPort) world.getTileEntity(new BlockPos(2, 0, 0))).getReactor() == second.getReactor());

        fusionAsMekanism();
        supercriticalAsMekanism();
    }

    /** Which of the blocks is put in, taken out or left. */
    private static void change(Random random, BlockPos pos, String... parts) throws Exception {
        String part = parts[random.nextInt(parts.length)];
        if (part == null) world.setBlockToAir(pos);
        else put(pos.getX(), pos.getY(), pos.getZ(), part);
    }

    /** Whether it is in the wall of a cube around the middle, as what is inside is no matter. */
    private static boolean isWall(BlockPos pos, int middle, int half) {
        return Math.max(Math.abs(pos.getX() - middle), Math.max(Math.abs(pos.getY() - middle), Math.abs(pos.getZ() - middle))) == half;
    }

    private static void fusionAsMekanism() throws Exception {
        Capabilities.LASER_RECEPTOR_CAPABILITY = capability(ILaserReceptor.class);
        Random random = new Random(2);
        int formed = 0, same = 0, all = 400;
        for (int i = 0; i < all; i++) {
            TileEntityReactorController controller = reactor(2);
            List<String> changes = new ArrayList<>();
            for (int change = random.nextInt(4); change > 0; change--) {
                BlockPos pos = new BlockPos(random.nextInt(5) - 2, random.nextInt(5) - 2, random.nextInt(5) - 2);
                if (!pos.equals(controller.getPos()) && isWall(pos, 0, 2)) change(random, pos, "ReactorPort", "ReactorPort", "ReactorGlass", "ReactorLaserFocusMatrix", "ReactorFrame", null);
                changes.add(pos + " " + world.getTileEntity(pos));
            }
            for (TileEntity tile : world.tiles.values()) ((TileEntityReactorBlock) tile).setReactor(null);
            FusionReactor mekanisms = new FusionReactor(controller);
            Coord4D middle = new Coord4D(0, 0, 0, 0);
            boolean forms = mekanisms.createFrame(middle) && mekanisms.addSides(middle) && mekanisms.centreIsClear(middle);
            for (TileEntity tile : world.tiles.values()) if (tile != controller) ((TileEntityReactorBlock) tile).setReactor(null);
            controller.setReactor(new FusionReactor(controller));
            controller.formMultiblock(true);
            if (forms) formed++;
            if (forms == controller.isFormed()) same++;
            else System.out.println("     differs: " + forms + " with " + changes);
        }
        check("Of " + all + " Fusion Reactors, " + formed + " of which form, " + same + " do as by Mekanism", same == all && formed > 50 && formed < all - 50);
    }

    private static void supercriticalAsMekanism() throws Exception {
        Method validate = SPSUpdateProtocol.class.getDeclaredMethod("validateCandidate", int.class, int.class, int.class, int.class, int.class, int.class);
        validate.setAccessible(true);
        Random random = new Random(3);
        int formed = 0, same = 0, all = 400;
        for (int i = 0; i < all; i++) {
            box("SPSCasing", 7, 7, 7);
            put(6, 3, 3, "SPSPort");
            put(5, 3, 3, "SuperchargedCoil");
            for (int change = random.nextInt(4); change > 0; change--) {
                BlockPos pos = new BlockPos(random.nextInt(7), random.nextInt(7), random.nextInt(7));
                if (isWall(pos, 3, 3)) change(random, pos, "SPSPort", "StructuralGlass", "SPSCasing", null);
            }
            TileEntity casing = null;
            for (TileEntity tile : world.tiles.values()) if (tile.getPos().getX() == 0 && tile.getPos().getY() == 3 && tile.getPos().getZ() == 3) casing = tile;
            if (!(casing instanceof TileEntitySPSCasing)) put(0, 3, 3, "SPSCasing");
            boolean forms = validate.invoke(new SPSUpdateProtocol((TileEntitySPSCasing) world.getTileEntity(new BlockPos(0, 3, 3))), 0, 6, 0, 6, 0, 6) != null;
            if (forms) formed++;
            if (forms == (find(new BlockPos(0, 3, 3)) != null)) same++;
        }
        check("Of " + all + " Supercritical Phase Shifters, " + formed + " of which form, " + same + " do as by Mekanism", same == all && formed > 50 && formed < all - 50);
    }

    private static SynchronizedSPSData findSPS() throws Exception {
        return (SynchronizedSPSData) find(BlockPos.ORIGIN);
    }

    private static MultiblockRooms.Protocol protocol(BlockPos pos) {
        return ((MultiblockRooms.Wall) world.getTileEntity(pos)).nin$getProtocol();
    }

    private static SynchronizedData<?> find(BlockPos pos) {
        MultiblockRooms.Protocol protocol = protocol(pos);
        for (MultiblockRooms.Room room : protocol.nin$findRooms(new Coord4D(pos, world))) if (protocol.nin$isWhole(room)) {
            SynchronizedData<?> structure = protocol.nin$build(room, room.walls);
            if (structure != null) return structure;
        }
        return null;
    }

    private static void box(String wall, int length, int height, int width) {
        world.states.clear();
        world.tiles.clear();
        for (int x = 0; x < length; x++) for (int y = 0; y < height; y++) for (int z = 0; z < width; z++)
            if (x == 0 || x == length - 1 || y == 0 || y == height - 1 || z == 0 || z == width - 1) put(x, y, z, wall);
    }

    private static void put(int x, int y, int z, String tile) {
        world.setBlockState(new BlockPos(x, y, z), states.get(tile), 3);
    }

    private static void hold(int level) {
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) hold(pos, level);
    }

    private static void hold(BlockPos pos, int level) {
        if (world.getTileEntity(pos) instanceof Holding.Tile) ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(level);
    }

}
