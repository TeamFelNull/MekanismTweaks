// devtest: with Mixins
// devtest: not 1.7.10-v7
// devtest: without enchant | misc | enchant misc

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import mekanism.api.Coord4D;
import mekanism.common.content.tank.DynamicFluidTank;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.TileEntityDynamicTank;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import mekanism.generators.common.tile.reactor.TileEntityReactorPort;
import net.minecraft.tileentity.TileEntity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The multiblocks with every setting on, but without the Mixins of Holding, of sizes and shapes, or of both. */
public class MultiblockCategoriesCheck extends Boxes {

    private static boolean hasHolding, hasSizes;

    public static void main(String[] args) throws Exception {
        setUpBoxes();
        for (Field setting : MekanismTweaks.class.getFields()) if (setting.getName().matches("(unlimit|allowHolding)[A-Z].*")) setting.setBoolean(null, true);
        box("DynamicTank", 3, 3, 3);
        hasHolding = world.getTileEntity(BlockPos.ORIGIN) instanceof Holding.Tile;
        hasSizes = protocol(BlockPos.ORIGIN).nin$isUnlimited();
        check("Holding " + hasHolding + ", sizes " + hasSizes, true);

        try {
            tank();
            search();
            fusion();
            limited();
        } catch (Throwable e) {
            e.printStackTrace();
            check("It runs to its end", false);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void tank() throws Exception {
        box("DynamicTank", 5, 5, 5);
        int plain = capacity();
        check("A tank of 5 holds Mekanism's " + plain, plain == 125 * TankUpdateProtocol.FLUID_PER_TANK);
        hold(1);
        int held = capacity();
        check("  with Holding I " + held, held == (hasHolding ? 4 : 1) * plain);
        box("DynamicTank", 18, 18, 18);
        check("18 forms", find(BlockPos.ORIGIN) != null);
        box("DynamicTank", 19, 19, 19); // Mekanism 8 limits only the volume.
        check("  19 by its setting", find(BlockPos.ORIGIN) != null == hasSizes);
    }

    private static int capacity() throws Exception {
        TileEntityDynamicTank tank = (TileEntityDynamicTank) world.getTileEntity(BlockPos.ORIGIN);
        tank.structure = (SynchronizedTankData) find(BlockPos.ORIGIN);
        return new DynamicFluidTank(tank).getCapacity();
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
                else if (world.getTileEntity(pos) != null || random.nextInt(4) == 0) world.setBlockState(pos, states.getOrDefault(part, states.get("DynamicValve")));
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

    private static SynchronizedData<?> findAsMekanism(BlockPos wall) throws Exception {
        TankUpdateProtocol protocol = new TankUpdateProtocol((TileEntityDynamicTank) world.getTileEntity(wall));
        for (Method method : UpdateProtocol.class.getMethods()) if (method.getName().matches("(loop|scan)Through")) method.invoke(protocol, world.getTileEntity(wall));
        return protocol.structureFound;
    }

    private static void fusion() throws Exception {
        TileEntityReactorController controller = reactor(2);
        check("Mekanism's Fusion Reactor forms", controller.isFormed());
        double energy = controller.getMaxEnergy();
        int fuel = controller.fuelTank.getMaxGas(), water = controller.waterTank.getCapacity();
        hold(1);
        form(controller);
        check("  with Holding I " + controller.getMaxEnergy() + ", " + controller.fuelTank.getMaxGas() + ", " + controller.waterTank.getCapacity(),
                controller.getMaxEnergy() == (hasHolding ? 4 : 1) * energy && controller.fuelTank.getMaxGas() == (hasHolding ? 4 : 1) * fuel && controller.waterTank.getCapacity() >= water);
        check("  one of 3 by its setting", reactor(1).isFormed() == hasSizes);
    }

    /** With the limit on. */
    private static void limited() throws Exception {
        MekanismTweaks.unlimitFusionReactor = false;
        TileEntityReactorController first = reactor(2);
        for (int x = 2; x <= 6; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) if (x == 6 || Math.abs(y) == 2 || Math.abs(z) == 2) put(x, y, z, "ReactorFrame");
        put(2, 0, 0, "ReactorPort");
        put(-2, 2, 1, "ReactorPort");
        put(4, 2, 0, "ReactorController");
        TileEntityReactorController second = (TileEntityReactorController) world.getTileEntity(new BlockPos(4, 2, 0));
        second.setReactor(new FusionReactor(second));
        form(first);
        form(second);
        check("Limited, two Fusion Reactors share a port", first.isFormed() && second.isFormed() && ((FusionReactorState.Wall) world.getTileEntity(new BlockPos(2, 0, 0))).nin$getReactors().size() == 2);
        check("  a port on the edge is of the one", first.getReactor() == ((TileEntityReactorPort) world.getTileEntity(new BlockPos(-2, 2, 1))).getReactor() && ((FusionReactor) first.getReactor()).heatTransfers.contains(world.getTileEntity(new BlockPos(-2, 2, 1))));
        world.setBlockToAir(new BlockPos(-2, 0, 0));
        form(first);
        check("  which the other takes over", !first.isFormed() && second.isFormed() && ((TileEntityReactorPort) world.getTileEntity(new BlockPos(2, 0, 0))).getReactor() == second.getReactor());

        Random random = new Random(2);
        int formed = 0, same = 0, all = 400;
        for (int i = 0; i < all; i++) {
            TileEntityReactorController controller = reactor(2);
            List<String> changes = new ArrayList<>();
            for (int change = random.nextInt(4); change > 0; change--) {
                BlockPos pos = new BlockPos(random.nextInt(5) - 2, random.nextInt(5) - 2, random.nextInt(5) - 2);
                if (pos.equals(new BlockPos(0, 2, 0)) || !isWall(pos, 0, 2)) continue;
                String part = new String[]{"ReactorPort", "ReactorPort", "ReactorGlass", "ReactorLaserFocusMatrix", "ReactorFrame", null}[random.nextInt(6)];
                if (part == null) world.setBlockToAir(pos);
                else put(pos.getX(), pos.getY(), pos.getZ(), part);
                changes.add(pos + " " + part);
            }
            for (TileEntity tile : world.tiles.values()) if (tile instanceof TileEntityReactorBlock) ((TileEntityReactorBlock) tile).setReactor(null);
            FusionReactor mekanisms = new FusionReactor(controller);
            Coord4D middle = new Coord4D(0, 0, 0);
            boolean forms = mekanisms.createFrame(middle) && mekanisms.addSides(middle) && mekanisms.centreIsClear(middle);
            for (TileEntity tile : world.tiles.values()) if (tile instanceof TileEntityReactorBlock) ((TileEntityReactorBlock) tile).setReactor(null);
            controller.setReactor(new FusionReactor(controller));
            form(controller);
            if (forms) formed++;
            if (forms == controller.isFormed()) same++;
            else System.out.println("     differs: " + forms + " with " + changes);
        }
        check("Of " + all + " Fusion Reactors, " + formed + " of which form, " + same + " do as by Mekanism", same == all && formed > 50 && formed < all - 50);
        MekanismTweaks.unlimitFusionReactor = true;
    }

    /** Whether it is in the wall of a cube around the middle, as what is inside is no matter. */
    private static boolean isWall(BlockPos pos, int middle, int half) {
        return Math.max(Math.abs(pos.getX() - middle), Math.max(Math.abs(pos.getY() - middle), Math.abs(pos.getZ() - middle))) == half;
    }

    private static TileEntityReactorController reactor(int half) throws Exception {
        world.states.clear();
        world.tiles.clear();
        for (int x = -half; x <= half; x++) for (int y = -half; y <= half; y++) for (int z = -half; z <= half; z++) if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) == half) put(x, y, z, "ReactorFrame");
        put(0, half, 0, "ReactorController");
        TileEntityReactorController controller = (TileEntityReactorController) world.getTileEntity(new BlockPos(0, half, 0));
        controller.setReactor(new FusionReactor(controller));
        form(controller);
        return controller;
    }

    /** With one more argument since Mekanism 9. */
    private static void form(TileEntityReactorController controller) throws Exception {
        for (Method method : FusionReactor.class.getMethods()) if (method.getName().equals("formMultiblock")) method.invoke(controller.getReactor(), method.getParameterCount() == 0 ? new Object[0] : new Object[]{true});
    }

    private static void hold(int level) {
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (world.getTileEntity(pos) instanceof Holding.Tile) hold(pos, level);
    }

    private static MultiblockRooms.Protocol protocol(BlockPos pos) {
        return ((MultiblockRooms.Wall) world.getTileEntity(pos)).nin$getProtocol();
    }

}
