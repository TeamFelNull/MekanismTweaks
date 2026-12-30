// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.ReactorController;
import dev.felnull.mekanismtweaks.misc.ReactorShape;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.gas.GasStack;
import mekanism.api.lasers.ILaserReceptor;
import mekanism.common.MekanismFluids;
import mekanism.common.Mekanism;
import mekanism.common.PacketHandler;
import mekanism.common.base.ITileNetwork;
import mekanism.common.recipe.RecipeHandler;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.GeneratorsBlocks;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import mekanism.generators.common.tile.reactor.TileEntityReactorPort;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler;

import java.util.HashMap;

/** The Fusion Reactor in any sealed room: what its size and Holding make it hold, its controller on any side, and that its heat neither comes from nothing nor is lost. */
public class FusionReactorCheck extends Gear {

    private static final int CONTROLLER = 0, FRAME = 1, PORT = 2;
    private static PlacingWorld world;
    private static TileEntityReactorController controller;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        registerBlocks();
        CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY = capability(IFluidHandler.class);
        RecipeHandler.addFusionCoolingRecipe(new FluidStack(FluidRegistry.WATER, 1), new FluidStack(FluidRegistry.getFluid("steam"), 1));
        MekanismTweaks.unlimitFusionReactor = false;
        cube(2, new BlockPos(0, 2, 0));
        check("Mekanism's forms", controller.isFormed());
        check("  not another size", !cube(3, new BlockPos(0, 3, 0)));
        cube(2, new BlockPos(0, 2, 0));
        double energy = controller.getMaxEnergy();
        hold(1);
        controller.formMultiblock(true);
        check("  with Holding I, x4 energy, fuel " + controller.fuelTank.getCapacity() + ", injection " + state().nin$getMaxInjection(), controller.getMaxEnergy() == energy * 4 && controller.fuelTank.getCapacity() == 4000 && state().nin$getMaxInjection() == 392);

        double[] steam = {steady(98, false), steady(10, false), steady(4, false)};
        MekanismTweaks.unlimitFusionReactor = true;
        cube(2, new BlockPos(0, 2, 0));
        controller.getReactor().setInjectionRate(10);
        controller.getReactor().simulate();
        controller.getReactor().setInjectionRate(2);
        controller.getReactor().simulate();
        int changing = state().nin$getBurnRate();
        controller.getReactor().simulate();
        check("The gauge averages a changed injection rate for one tick", changing == 6 && state().nin$getBurnRate() == 2);
        for (int i = 0; i < 3; i++) {
            int rate = new int[]{98, 10, 4}[i];
            double now = steady(rate, false);
            check("Injecting " + rate + " it makes " + now + " mB of steam, as Mekanism's " + steam[i], Math.abs(now / steam[i] - 1) < 0.01);
        }

        cube(2, new BlockPos(0, 2, 0));
        controller.getReactor().setInjectionRate(98);
        check("Mekanism's size holds as much, " + controller.waterTank.getCapacity() + " of water", controller.fuelTank.getCapacity() == 1000 && controller.waterTank.getCapacity() == 98000000 && controller.getMaxEnergy() == energy && state().nin$getMaxInjection() == 98);
        controller.getReactor().setInjectionRate(2);
        check("  the water and steam tanks follow the injection rate, " + controller.waterTank.getCapacity() + ", " + controller.steamTank.getCapacity(), controller.waterTank.getCapacity() == 2000000 && controller.steamTank.getCapacity() == 200000000);
        controller.getReactor().addTemperatureFromEnergyInput(1e9);
        check("  1 GJ ignites it, " + controller.getPlasmaTemp(), Math.abs(controller.getPlasmaTemp() / 1e8 - 1) < 0.001);
        cube(2, new BlockPos(0, 2, 0));
        for (int i = 0; i < 1000; i++) controller.getReactor().addTemperatureFromEnergyInput(1e6);
        check("  in parts too, " + controller.getPlasmaTemp(), Math.abs(controller.getPlasmaTemp() / 1e8 - 1) < 0.001);

        for (EnumFacing side : EnumFacing.VALUES) check("  the controller " + side, cube(2, BlockPos.ORIGIN.offset(side, 2)));
        PacketHandler packets = Mekanism.packetHandler;
        CountingNetwork sent = (CountingNetwork) unsafe.allocateInstance(CountingNetwork.class);
        Mekanism.packetHandler = sent;
        ((ReactorController) controller).nin$setOutward(EnumFacing.EAST);
        Mekanism.packetHandler = packets;
        check("  sends the new direction at once", sent.outward == EnumFacing.EAST);
        set(net.minecraft.world.World.class, "isRemote", world, true);
        int renders = world.renderUpdates;
        ((ReactorController) controller).nin$setOutward(EnumFacing.WEST);
        check("  redraws the client as its direction is set", world.renderUpdates > renders && ((ReactorController) controller).nin$getOutward() == EnumFacing.WEST);
        set(net.minecraft.world.World.class, "isRemote", world, false);
        for (EnumFacing side : EnumFacing.VALUES) {
            ((ReactorController) controller).nin$setOutward(side);
            ReactorShape shape = ((ReactorController) controller).nin$getShape();
            check("  facing " + side + " in the same place, the plasma in the middle", controller.isFormed() && shape.getX() == 0 && shape.getY() == 0 && shape.getZ() == 0);
        }
        for (int y : new int[]{-2, 2}) {
            cube(2, new BlockPos(2, 0, 0));
            BlockPos focus = new BlockPos(0, y, 0);
            world.setBlockState(focus, GeneratorsBlocks.ReactorGlass.getStateFromMeta(1), 3);
            controller.formMultiblock(true);
            double temperature = controller.getPlasmaTemp();
            ((ILaserReceptor) world.getTileEntity(focus)).receiveLaserEnergy(1E7, y > 0 ? EnumFacing.UP : EnumFacing.DOWN);
            check("  a laser focus on the " + (y > 0 ? "top" : "bottom") + " receives a vertical laser", controller.isFormed() && controller.getPlasmaTemp() > temperature);
        }
        arm();
        seen();
        cube(2, new BlockPos(0, 2, 0));
        put(new BlockPos(1, 2, 0), CONTROLLER);
        controller.formMultiblock(true);
        check("  not with another", !controller.isFormed());
        for (boolean unlimit : new boolean[]{false, true}) {
            MekanismTweaks.unlimitFusionReactor = unlimit;
            cube(2, new BlockPos(0, 2, 0));
            world.setBlockState(BlockPos.ORIGIN, Blocks.STONE.getDefaultState(), 3);
            controller.formMultiblock(true);
            check("  with a block inside, unlimited " + unlimit, controller.isFormed());
        }
        cube(2, new BlockPos(0, 2, 0));
        world.setBlockToAir(new BlockPos(-2, 0, 1));
        controller.formMultiblock(true);
        check("  not with a hole", !controller.isFormed());
        put(new BlockPos(-2, 0, 1), PORT);
        tile(new BlockPos(-2, 0, 1)).updateController();
        check("  the last block forms it", controller.isFormed() && tile(new BlockPos(-2, 0, 1)).getReactor() == controller.getReactor());
        world.setBlockToAir(new BlockPos(2, 2, 2));
        controller.formMultiblock(true);
        put(new BlockPos(2, 2, 2), PORT);
        tile(new BlockPos(2, 2, 2)).updateController();
        check("  a port on the corner is of it", tile(new BlockPos(2, 2, 2)).getReactor() == controller.getReactor() && controller.getReactor().heatHandlers.contains(tile(new BlockPos(2, 2, 2))));
        TileEntityReactorPort port = (TileEntityReactorPort) tile(new BlockPos(2, 2, 2));
        IFluidHandler fluids = port.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, EnumFacing.UP);
        check("    which takes water in", fluids.fill(new FluidStack(FluidRegistry.WATER, 1000), true) == 1000 && controller.waterTank.getFluidAmount() == 1000);
        controller.setEnergy(1000);
        controller.steamTank.setFluid(new FluidStack(FluidRegistry.getFluid("steam"), 500));
        port.fluidEject = true;
        FluidStack drained = fluids.drain(200, true);
        check("    and lets steam and energy out", drained != null && drained.amount == 200 && controller.steamTank.getFluidAmount() == 300 && port.getEnergy() == 1000 && port.sideIsOutput(EnumFacing.UP));

        cube(2, new BlockPos(0, 2, 0));
        put(new BlockPos(0, 2, 0), FRAME);
        for (int z = -1; z <= 1; z++) put(new BlockPos(1, 1, z), FRAME);
        put(new BlockPos(1, 1, 0), CONTROLLER);
        world.setBlockState(new BlockPos(1, 1, 1), GeneratorsBlocks.ReactorGlass.getStateFromMeta(1), 3);
        controller = (TileEntityReactorController) world.getTileEntity(new BlockPos(1, 1, 0));
        controller.formMultiblock(true);
        check("A slope takes no controller", !controller.isFormed());
        put(new BlockPos(1, 1, 0), FRAME);
        put(new BlockPos(0, -2, 1), CONTROLLER);
        controller = (TileEntityReactorController) world.getTileEntity(new BlockPos(0, -2, 1));
        controller.formMultiblock(true);
        check("  nor a laser focus matrix", !controller.isFormed());
        put(new BlockPos(1, 1, 1), PORT);
        controller.formMultiblock(true);
        ReactorShape slope = ((ReactorController) controller).nin$getShape();
        check("  but a port, with the controller off the middle of the floor and the plasma away from the slope", controller.isFormed() && slope.getX() + slope.getY() == -0.5 && slope.getZ() == 0 && Math.abs(slope.getScale() * 1.5 - 1) < 1e-9);
        world.setBlockState(new BlockPos(2, 0, 1), GeneratorsBlocks.ReactorGlass.getStateFromMeta(1), 3);
        controller.formMultiblock(true);
        double before = controller.getPlasmaTemp();
        for (EnumFacing side : EnumFacing.VALUES) {
            ((ILaserReceptor) world.getTileEntity(new BlockPos(2, 0, 1))).receiveLaserEnergy(1e7, side);
            check("  a laser focus matrix off the middle of a side, lit from " + side, controller.isFormed() && controller.getPlasmaTemp() > before);
            before = controller.getPlasmaTemp();
        }

        check("3x3x3", cube(1, new BlockPos(1, 0, 0)));
        check("  injects " + state().nin$getMaxInjection() + ", holds " + controller.fuelTank.getCapacity() + ", " + controller.waterTank.getCapacity() + ", " + controller.getMaxEnergy(), state().nin$getMaxInjection() == 2 && controller.fuelTank.getCapacity() == 37 && controller.waterTank.getCapacity() == 2000000 / 9 && near(controller.getMaxEnergy(), energy / 9));
        check("9x9x9", cube(4, new BlockPos(0, 4, 0)));
        double volume = Math.pow(3.5 / 1.5, 3);
        check("  injects " + state().nin$getMaxInjection() + ", holds " + controller.fuelTank.getCapacity(), state().nin$getMaxInjection() == ((int) (98 * volume) & ~1) && near(controller.fuelTank.getCapacity(), 1000 * volume) && near(controller.getMaxEnergy(), energy * 294 / 54));
        double made = steady(98, true);
        check("  injecting 98 it makes " + made, Math.abs(made / steam[0] - 1) < 0.01);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (pos.getX() == 4) ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(1);
        controller.formMultiblock(true);
        check("  one side of six at Holding I, x1.5", near(controller.getMaxEnergy(), energy * 294 / 54 * 1.5));

        controller.fuelTank.setGas(new GasStack(MekanismFluids.FusionFuel, controller.fuelTank.getCapacity()));
        controller.waterTank.setFluid(new FluidStack(FluidRegistry.WATER, controller.waterTank.getCapacity()));
        controller.setEnergy(controller.getMaxEnergy());
        controller.getReactor().setInjectionRate(state().nin$getMaxInjection());
        NBTTagCompound tag = new NBTTagCompound();
        controller.writeCustomNBT(tag);
        TileEntityReactorController loaded = new TileEntityReactorController();
        loaded.setWorld(world);
        loaded.readCustomNBT(tag);
        check("  all it holds is there as it loads", loaded.fuelTank.getStored() == controller.fuelTank.getStored() && loaded.waterTank.getFluidAmount() == controller.waterTank.getFluidAmount() && loaded.getEnergy() == controller.getEnergy() && loaded.getReactor().getInjectionRate() == controller.getReactor().getInjectionRate());

        noFire();
        larger();
        share();
        System.exit(fails == 0 ? 0 : 1);
    }

    /** What a laser puts in without fuel comes out, and no more. */
    private static void noFire() throws Exception {
        cube(2, new BlockPos(0, 2, 0));
        double in = 0, out = 0;
        for (int tick = 0; tick < 20000; tick++) {
            controller.waterTank.setFluid(new FluidStack(FluidRegistry.WATER, 1000000));
            controller.steamTank.setFluid(null);
            if (tick < 2000) {
                double before = controller.getPlasmaTemp();
                controller.getReactor().addTemperatureFromEnergyInput(2.5e6);
                in += controller.getPlasmaTemp() - before;
            }
            controller.getReactor().simulate();
            out += controller.getReactor().lastTransferLoss + controller.getReactor().lastEnvironmentLoss;
        }
        check("Without fire, of 1 J put in come out " + out / in + ", at " + controller.getPlasmaTemp() + " K", Math.abs(out / in - 1) < 0.01);
    }

    /** The heat stays as it is built larger. */
    private static void larger() throws Exception {
        cube(2, new BlockPos(0, 2, 0));
        controller.getReactor().addTemperatureFromEnergyInput(1e9);
        TileEntityReactorController hot = controller;
        cube(4, new BlockPos(0, 4, 0));
        double cold = controller.getPlasmaTemp();
        NBTTagCompound tag = new NBTTagCompound();
        hot.writeCustomNBT(tag);
        controller.getReactor().unformMultiblock(true);
        controller.readCustomNBT(tag);
        controller.formMultiblock(true);
        double warm = controller.getPlasmaTemp();
        double volume = Math.pow(3.5 / 1.5, 3);
        double remaining = volume * (1e9 - warm - 9e8 * Math.pow(warm / 1e8, 2.5));
        controller.getReactor().addTemperatureFromEnergyInput(remaining);
        check("Built larger, 1e8 K go to " + warm + ", and take the rest to ignite, " + controller.getPlasmaTemp(), warm < 2e7 && Math.abs(controller.getPlasmaTemp() / 1e8 - 1) < 0.001 && cold < 1000);
    }

    /** Two reactors with a wall between that is of both. */
    private static void share() throws Exception {
        cube(2, new BlockPos(0, 2, 0));
        TileEntityReactorController first = controller;
        put(new BlockPos(2, 0, 0), PORT);
        tile(new BlockPos(2, 0, 0)).updateController();
        for (int x = 3; x <= 6; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) if (x == 6 || Math.abs(y) == 2 || Math.abs(z) == 2) put(new BlockPos(x, y, z), FRAME);
        put(new BlockPos(4, 2, 0), CONTROLLER);
        TileEntityReactorController second = (TileEntityReactorController) world.getTileEntity(new BlockPos(4, 2, 0));
        second.formMultiblock(true);
        check("Two share a wall", first.isFormed() && second.isFormed() && first.getReactor() != second.getReactor());
        TileEntityReactorBlock port = tile(new BlockPos(2, 0, 0));
        check("  whose port is the first's", port.getReactor() == first.getReactor() && first.getReactor().heatHandlers.contains(port) && !second.getReactor().heatHandlers.contains(port));
        first.formMultiblock(true);
        check("  and stays so as it forms again", port.getReactor() == first.getReactor() && first.getReactor().heatHandlers.contains(port));

        world.setBlockToAir(new BlockPos(2, 1, 1));
        check("  broken, both fall apart", !first.isFormed() && !second.isFormed());
        put(new BlockPos(2, 1, 1), FRAME);
        tile(new BlockPos(2, 1, 1)).updateController();
        check("  put back, both form", first.isFormed() && second.isFormed());

        TileEntityReactorController owner = port.getReactor() == first.getReactor() ? first : second, other = owner == first ? second : first;
        world.setBlockToAir(new BlockPos(owner == first ? -2 : 6, 1, 1));
        check("  one falls apart, the other takes the port", !owner.isFormed() && other.isFormed() && port.getReactor() == other.getReactor() && other.getReactor().heatHandlers.contains(port));
        world.setBlockToAir(new BlockPos(2, 1, 1));
        check("  and has the wall alone", !other.isFormed());
    }

    private static boolean near(double value, double expected) {
        return Math.abs(value / expected - 1) < 1e-3;
    }

    public static class CountingNetwork extends Machines.NoNetwork {

        EnumFacing outward;

        @Override
        public <TILE extends TileEntity & ITileNetwork> void sendUpdatePacket(TILE tile) {
            if (tile == controller) outward = ((ReactorController) tile).nin$getOutward();
        }

    }

    private static FusionReactorState state() {
        return (FusionReactorState) controller.getReactor();
    }

    /** The steam it makes in a tick, in the end. */
    private static double steady(int rate, boolean keep) throws Exception {
        if (!keep) cube(2, new BlockPos(0, 2, 0));
        FusionReactor reactor = controller.getReactor();
        reactor.setInjectionRate(rate);
        reactor.setPlasmaTemp(3e8);
        reactor.setBurning(true);
        long steam = 0;
        int ticks = keep ? 20000 : 4000; // The larger is slower to settle.
        for (int tick = 0; tick < ticks; tick++) {
            controller.deuteriumTank.setGas(new GasStack(MekanismFluids.Deuterium, 1000));
            controller.tritiumTank.setGas(new GasStack(MekanismFluids.Tritium, 1000));
            controller.waterTank.setFluid(new FluidStack(FluidRegistry.WATER, 30000000));
            controller.steamTank.setFluid(null);
            if (tick == 0) controller.fuelTank.insert(new GasStack(MekanismFluids.FusionFuel, rate), Action.EXECUTE, AutomationType.INTERNAL);
            reactor.simulate();
            if (tick >= ticks - 1000) steam += controller.steamTank.getFluidAmount();
        }
        return steam / 1000.0;
    }

    /** Of what burns in the tick it comes in, the screen is told all the same. */
    private static void seen() throws Exception {
        cube(2, new BlockPos(0, 2, 0));
        controller.getReactor().setInjectionRate(10);
        controller.getReactor().setBurning(true);
        controller.getReactor().setPlasmaTemp(5E8);
        controller.getReactor().updateTemperatures();
        controller.deuteriumTank.setGas(new mekanism.api.gas.GasStack(mekanism.common.MekanismFluids.Deuterium, 3));
        controller.tritiumTank.setGas(new mekanism.api.gas.GasStack(mekanism.common.MekanismFluids.Tritium, 3));
        String burning = sent(), out = sent();
        check("3 mB of deuterium and of tritium burn at once, but are seen (" + burning + ")", controller.fuelTank.getStored() == 0 && controller.deuteriumTank.getStored() == 0 && burning.contains(", 6, 3, 3, "));
        check("  and not in the next tick (" + out + ")", out.contains(", 0, 0, 0, "));

        MekanismTweaks.unlimitFusionReactor = true;
        cube(2, new BlockPos(0, 2, 0));
        controller.getReactor().setInjectionRate(0);
        controller.getReactor().setPlasmaTemp(5E8);
        controller.getReactor().updateTemperatures();
        double settled = 0, preceding = 0;
        for (int tick = 0; tick < 20000; tick++) {
            if (tick % 2 == 0) controller.fuelTank.setGas(new mekanism.api.gas.GasStack(mekanism.common.MekanismFluids.FusionFuel, 20));
            controller.getReactor().setBurning(tick % 2 == 0);
            controller.getReactor().simulate();
            if (tick >= 19996 && tick < 19998) preceding += controller.getReactor().getPlasmaTemp() / 2;
            if (tick >= 19998) settled += controller.getReactor().getPlasmaTemp() / 2;
        }
        int rate = state().nin$getBurnRate();
        state().nin$setBurnRate(rate);
        double told = controller.getReactor().getMaxPlasmaTemperature(false);
        MekanismTweaks.unlimitFusionReactor = false;
        cooledByAir(10);
        double steady = controller.getReactor().getPlasmaTemp(), toldSteady = controller.getReactor().getMaxPlasmaTemperature(false);
        check("Burning 20 mB in every other tick counts as " + rate + ", told " + told + ", settles at " + settled + "; Mekanism's injecting 10 is " + steady, rate == 10 && told == toldSteady && Math.abs(settled / preceding - 1) < 1e-6);

        for (int injected : new int[]{2, 98}) {
            MekanismTweaks.unlimitFusionReactor = false;
            double before = cooledByAir(injected);
            MekanismTweaks.unlimitFusionReactor = true;
            double now = cooledByAir(injected);
            check("Injecting " + injected + " without water it makes " + now + " J, as Mekanism's " + before, before > 0 && Math.abs(now / before - 1) < 0.001);
        }
        swing();
    }

    /** The energy it makes in a tick, in the end. */
    private static double cooledByAir(int rate) throws Exception {
        cube(2, new BlockPos(0, 2, 0));
        controller.getReactor().setInjectionRate(rate);
        controller.getReactor().setPlasmaTemp(3E8);
        controller.getReactor().updateTemperatures();
        controller.getReactor().setBurning(true);
        double energy = 0;
        for (int tick = 0; tick < 20000; tick++) {
            controller.deuteriumTank.setGas(new mekanism.api.gas.GasStack(mekanism.common.MekanismFluids.Deuterium, 1000));
            controller.tritiumTank.setGas(new mekanism.api.gas.GasStack(mekanism.common.MekanismFluids.Tritium, 1000));
            controller.setEnergy(0);
            controller.getReactor().simulate();
            if (tick >= 19000) energy += controller.getEnergy() / 1000;
        }
        return energy;
    }

    /** A plasma of a block in walls as wide as 9 by 9 comes to rest. */
    private static void swing() throws Exception {
        world = placingWorld();
        for (int x = -5; x <= 5; x++) for (int y = -1; y <= 1; y++) for (int z = -5; z <= 5; z++)
            if (Math.abs(x) == 5 || Math.abs(y) == 1 || Math.abs(z) == 5) put(new BlockPos(x, y, z), FRAME);
        put(new BlockPos(0, 1, 0), CONTROLLER);
        controller = (TileEntityReactorController) world.getTileEntity(new BlockPos(0, 1, 0));
        ((ReactorController) controller).nin$setOutward(EnumFacing.UP);
        controller.getReactor().setPlasmaTemp(1E6);
        controller.getReactor().updateTemperatures();
        double least = 1E6, energy = 0;
        for (int tick = 0; tick < 2000; tick++) {
            controller.getReactor().simulate();
            least = Math.min(least, controller.getReactor().getPlasmaTemp());
            if (tick == 1000) energy = controller.getEnergy();
        }
        double last = controller.getReactor().getPlasmaTemp();
        controller.getReactor().simulate();
        check("A small plasma in wide walls comes to rest, at " + last + " K, and makes no more than " + (controller.getEnergy() - energy) + " J", controller.isFormed() && Math.abs(controller.getReactor().getPlasmaTemp() - last) < 0.01 && last <= least + 0.01 && controller.getEnergy() - energy < 0.01);
    }

    private static String sent() {
        controller.getReactor().simulate();
        return controller.getNetworkedData(new mekanism.api.TileNetworkList()).toString();
    }

    /** Mekanism's room, with the controller at the end of an arm of it. */
    private static void arm() throws Exception {
        world = placingWorld();
        java.util.Set<BlockPos> room = new java.util.HashSet<>();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) room.add(new BlockPos(x, y, z));
        for (int x = 2; x <= 4; x++) room.add(new BlockPos(x, 0, 0));
        for (BlockPos cell : room) for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            BlockPos wall = new BlockPos(cell.getX() + x, cell.getY() + y, cell.getZ() + z);
            if (!room.contains(wall) && world.getTileEntity(wall) == null) put(wall, FRAME);
        }
        put(new BlockPos(5, 0, 0), CONTROLLER);
        controller = (TileEntityReactorController) world.getTileEntity(new BlockPos(5, 0, 0));
        ((ReactorController) controller).nin$setOutward(EnumFacing.EAST);
        ReactorShape shape = ((ReactorController) controller).nin$getShape();
        check("With the controller at the end of an arm, the plasma is where the largest ball goes", controller.isFormed() && shape.getX() == 0 && shape.getY() == 0 && shape.getZ() == 0 && shape.getScale() == 1);
    }

    /** Around the origin. */
    private static boolean cube(int r, BlockPos at) throws Exception {
        world = placingWorld();
        for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++)
            if (Math.abs(x) == r || Math.abs(y) == r || Math.abs(z) == r) put(new BlockPos(x, y, z), FRAME);
        put(at, CONTROLLER);
        controller = (TileEntityReactorController) world.getTileEntity(at);
        if (MekanismTweaks.unlimitFusionReactor) ((ReactorController) controller).nin$setOutward(EnumFacing.getFacingFromVector(at.getX(), at.getY(), at.getZ()));
        else controller.formMultiblock(true);
        return controller.isFormed();
    }

    private static void put(BlockPos pos, int meta) {
        world.setBlockState(pos, GeneratorsBlocks.Reactor.getStateFromMeta(meta), 3);
    }

    private static TileEntityReactorBlock tile(BlockPos pos) {
        return (TileEntityReactorBlock) world.getTileEntity(pos);
    }

    private static void hold(int level) {
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(level);
    }

}
