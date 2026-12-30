// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.BoxSearch;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import dev.felnull.mekanismtweaks.misc.TurbineBlades;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.boiler.BoilerUpdateProtocol;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.content.matrix.MatrixUpdateProtocol;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.multiblock.TileEntityBoilerCasing;
import mekanism.common.tile.multiblock.TileEntityDynamicTank;
import mekanism.common.tile.multiblock.TileEntityInductionCasing;
import mekanism.generators.common.content.fission.FissionReactorUpdateProtocol;
import mekanism.generators.common.content.fission.SynchronizedFissionData;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.content.turbine.TurbineUpdateProtocol;
import mekanism.generators.common.tile.fission.TileEntityFissionReactorCasing;
import mekanism.generators.common.tile.turbine.TileEntityTurbineCasing;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;

/** The multiblocks of a box of walls, found at any size, and what Holding on their blocks makes them hold and do. */
public class MultiblockBoxCheck extends Gear {

    private static final Map<String, IBlockState> states = new HashMap<>();
    private static PlacingWorld world;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        world = placingWorld();
        registerBlocks();
        for (Block block : ForgeRegistries.BLOCKS)
            for (IBlockState state : block.getBlockState().getValidStates()) {
                if (!block.hasTileEntity(state)) continue;
                TileEntity tile = block.createTileEntity(world, state);
                if (tile != null) states.putIfAbsent(tile.getClass().getSimpleName().replaceFirst("^TileEntity", ""), state);
            }

        MekanismTweaks.unlimitDynamicTank = MekanismTweaks.unlimitInductionMatrix = MekanismTweaks.unlimitThermoelectricBoiler = MekanismTweaks.unlimitIndustrialTurbine = MekanismTweaks.unlimitFissionReactor = true;
        size();
        tank();
        boiler();
        turbine();
        blades();
        fission();
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void size() {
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

        MekanismTweaks.unlimitDynamicTank = false;
        check("  not with the limit", find(BlockPos.ORIGIN) == null);
        box("DynamicTank", 18, 18, 18);
        check("  and 18 is", find(BlockPos.ORIGIN) != null);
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
        for (TileEntity tile : new HashMap<>(world.tiles).values()) ((TileEntityDynamicTank) tile).doUpdate();
        for (TileEntity tile : world.tiles.values()) if (((MultiblockRooms.Wall) tile).nin$getRoom() != null) found++;
        BoxSearch.together = false;
        long ms = (System.nanoTime() - start) / 1000000;
        check("  with a wall gone, all its " + world.tiles.size() + " blocks look as they load in " + ms + " ms", found == 0 && ms < 2000);
    }

    private static void tank() {
        box("DynamicTank", 5, 5, 5);
        SynchronizedTankData tank = (SynchronizedTankData) find(BlockPos.ORIGIN);
        int plain = tank.getFluidCapacity();
        check("Dynamic Tank 5x5x5 holds " + plain, plain == 125 * TankUpdateProtocol.FLUID_PER_TANK);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (pos.getX() == 0) hold(pos, 2);
        tank = (SynchronizedTankData) find(BlockPos.ORIGIN);
        check("  one side at Holding II of six, " + tank.getFluidCapacity() + ", x3.5", tank.getFluidCapacity() == plain * 3.5 && tank.getGasCapacity() == plain * 3.5);
        world.setBlockState(new BlockPos(0, 2, 2), states.get("StructuralGlass"), 3);
        hold(new BlockPos(0, 2, 2), 2);
        tank = (SynchronizedTankData) find(BlockPos.ORIGIN);
        check("  the same with glass in it", tank.getFluidCapacity() == plain * 3.5);
        MekanismTweaks.allowHoldingMultiblockHousing = false;
        check("  not with the setting off", ((SynchronizedTankData) find(BlockPos.ORIGIN)).getFluidCapacity() == plain);
        MekanismTweaks.allowHoldingMultiblockHousing = true;
        box("DynamicTank", 40, 40, 40);
        check("  40x40x40 holds " + ((SynchronizedTankData) find(BlockPos.ORIGIN)).getFluidCapacity(), ((SynchronizedTankData) find(BlockPos.ORIGIN)).getFluidCapacity() == Integer.MAX_VALUE);
    }

    private static void boiler() {
        box("BoilerCasing", 5, 9, 5);
        for (int x = 1; x < 4; x++) for (int z = 1; z < 4; z++) {
            put(x, 5, z, "PressureDisperser");
            put(x, 1, z, "SuperheatingElement");
        }
        SynchronizedBoilerData boiler = (SynchronizedBoilerData) find(BlockPos.ORIGIN);
        boiler.updateHeatCapacity();
        int water = boiler.getWaterCapacity(), steam = boiler.getSteamCapacity(), boil = boiler.getBoilCapacity();
        double heat = boiler.getHeatCapacitor().getHeatCapacity();
        check("Boiler holds " + water + " and " + steam + ", " + heat + " J/K, and boils " + boil, water > 0 && steam > 0 && boil > 0);
        for (int x = 1; x < 4; x++) for (int z = 1; z < 4; z++) hold(new BlockPos(x, 5, z), 1);
        boiler = (SynchronizedBoilerData) find(BlockPos.ORIGIN);
        boiler.updateHeatCapacity();
        // The rooms are 3x4x3 and 3x2x3: 9 of 66 walls, and of 42.
        check("  dispersers at Holding I, " + boiler.getWaterCapacity() + " and " + boiler.getSteamCapacity(), boiler.getWaterCapacity() == (int) (water * (66 + 27) / 66.0) && boiler.getSteamCapacity() == (int) (steam * (42 + 27) / 42.0));
        check("    not the walls' heat", boiler.getHeatCapacitor().getHeatCapacity() == heat);
        hold(new BlockPos(1, 1, 1), 2);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (world.getTileEntity(pos) instanceof TileEntityBoilerCasing) hold(pos, 1);
        boiler = (SynchronizedBoilerData) find(BlockPos.ORIGIN);
        boiler.updateHeatCapacity();
        check("  all at Holding I, x4, and an element at II among 9, " + boiler.superheatingElements, boiler.getWaterCapacity() == water * 4 && boiler.getSteamCapacity() == steam * 4 && boiler.getHeatCapacitor().getHeatCapacity() == heat * 4 && boiler.superheatingElements == 24);
        check("    boils " + boiler.getBoilCapacity(), Math.abs(boiler.getBoilCapacity() - boil * 24.0 / 9) < 2);
    }

    private static void turbine() {
        box("TurbineCasing", 7, 9, 7);
        for (int y = 1; y < 5; y++) put(3, y, 3, "TurbineRotor");
        put(3, 5, 3, "RotationalComplex");
        for (int x = 1; x < 6; x++) for (int z = 1; z < 6; z++) if (x != 3 || z != 3) put(x, 5, z, "PressureDisperser");
        put(3, 6, 3, "ElectromagneticCoil");
        put(1, 6, 1, "SaturatingCondenser");
        put(2, 8, 2, "TurbineVent");
        put(3, 8, 3, "TurbineVent");
        SynchronizedTurbineData turbine = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        int steam = turbine.getFluidCapacity(), dispersers = turbine.getDispersers(), water = turbine.getVentWaterCapacity();
        double energy = turbine.getEnergyCapacity();
        check("Turbine holds " + steam + " and " + energy + " J, with " + dispersers + " dispersers", steam == 196 * TurbineUpdateProtocol.FLUID_PER_TANK && dispersers == 24);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (world.getTileEntity(pos) instanceof Holding.Tile) hold(pos, 1);
        turbine = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        check("  all at Holding I, " + turbine.getDispersers() + " dispersers, " + turbine.vents + " vents, " + turbine.coils + " coils, " + turbine.condensers + " condensers",
                turbine.getDispersers() == 96 && turbine.vents == 8 && turbine.coils == 4 && turbine.condensers == 4 && turbine.getVentWaterCapacity() == water * 4);
        check("    and x4 the steam and the energy", turbine.getFluidCapacity() == steam * 4 && turbine.getEnergyCapacity() == energy * 4);
        hold(new BlockPos(3, 5, 3), 0);
        check("  the complex is a wall of the steam", ((SynchronizedTurbineData) find(BlockPos.ORIGIN)).getFluidCapacity() == (int) (steam * (4 - 3 / 130.0))); // 25 below and above, 20 on each of 4 sides.
    }

    /** Two blades on a rotor, 4 to a coil. */
    private static void blades() {
        for (int[] size : new int[][]{{17, 14, 910}, {11, 14, 999}, {5, 1, 172}}) {
            double part = built(size[0], size[1]).getEfficiency(1000);
            check(2 * size[1] + " blades in " + size[0] + " blocks catch " + part, Math.abs(part - size[2] / 1000.0) < 0.012);
        }

        TurbineBlades blades = built(17, 14);
        double steam = 1, half = 0;
        for (int number = 0; number < 28; number++) {
            double length = 0.5 + number / 8.0;
            steam -= steam * Math.PI * (length * length - 0.0625) / 225;
            if (number == 15) half = 1 - steam;
        }
        check("  as each its part of what is left", Math.abs(blades.getEfficiency(28) - (1 - steam)) < 1e-6);
        check("  4 coils do the lower 16, " + blades.getEfficiency(16), Math.abs(blades.getEfficiency(16) - half) < 1e-6);
        double loaded = blades.getSpeed(20, 28, 1e6), free = blades.getSpeed(20, 16, 1e6);
        check("  the 21st at 1 MJ turns " + loaded + " rad/s, and free " + free, loaded > 1 && free > loaded * 2 && blades.getSpeed(20, 28, 4e6) == loaded * 2);

        for (int y = 1; y < 3; y++) hold(new BlockPos(8, y, 8), 2);
        blades = blades(find(BlockPos.ORIGIN));
        check("  Holding II makes 4 of them 4 times as long, " + blades.getLengths()[3], blades.getLengths()[3] == 3.5F && blades.getLengths()[4] == 1);
        hold(new BlockPos(8, 14, 8), 2);
        check("  not with no room for it", find(BlockPos.ORIGIN) == null);

        MekanismTweaks.unlimitIndustrialTurbine = false;
        for (int y = 1; y < 15; y++) hold(new BlockPos(8, y, 8), y < 3 ? 1 : 0);
        SynchronizedTurbineData turbine = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        check("Mekanism's, 4 at Holding I are 16, " + turbine.blades, turbine.blades == 40 && blades(turbine) == null);
        double most = MekanismConfig.current().general.maxEnergyPerSteam.val();
        check("  of 28 at most", ((TurbineBlades.Structure) turbine).nin$getEnergyPerSteam(most * 40 / 28, most) == most && ((TurbineBlades.Structure) turbine).nin$getEnergyPerSteam(most / 2, most) == most / 2);
        MekanismTweaks.unlimitIndustrialTurbine = true;
    }

    private static TurbineBlades built(int width, int rotors) {
        box("TurbineCasing", width, rotors + 4, width);
        int middle = width / 2;
        for (int y = 1; y <= rotors; y++) {
            put(middle, y, middle, "TurbineRotor");
            ((TileEntityTurbineRotor) world.getTileEntity(new BlockPos(middle, y, middle))).blades = 2;
        }
        for (int x = 1; x < width - 1; x++) for (int z = 1; z < width - 1; z++) put(x, rotors + 1, z, x == middle && z == middle ? "RotationalComplex" : "PressureDisperser");
        return blades(find(BlockPos.ORIGIN));
    }

    private static TurbineBlades blades(SynchronizedData<?> turbine) {
        return ((TurbineBlades.Structure) turbine).nin$getBlades();
    }

    private static void fission() {
        box("FissionReactorCasing", 7, 7, 7);
        for (int y = 1; y < 4; y++) put(2, y, 2, "FissionFuelAssembly");
        put(2, 4, 2, "ControlRodAssembly");
        put(4, 1, 4, "FissionFuelAssembly");
        put(4, 2, 4, "ControlRodAssembly");
        SynchronizedFissionData reactor = (SynchronizedFissionData) find(BlockPos.ORIGIN);
        reactor.updateCapacities();
        reactor.updateHeatCapacity();
        int fuel = reactor.fuelTank.getMaxGas(), coolant = reactor.gasCoolantTank.getMaxGas();
        double burn = reactor.getMaxBurnRate(), boil = reactor.getBoilEfficiency(), heat = reactor.getHeatCapacitor().getHeatCapacity();
        check("Fission Reactor holds " + fuel + " fuel, burns " + burn, fuel == 32000 && burn == 4);
        for (int y = 1; y < 4; y++) hold(new BlockPos(2, y, 2), y == 1 ? 2 : 1);
        reactor = (SynchronizedFissionData) find(BlockPos.ORIGIN);
        reactor.updateCapacities();
        check("  fuel at Holding II, I and I of four, " + reactor.fuelTank.getMaxGas() + ", burns as much under a plain control rod, " + reactor.getMaxBurnRate(), reactor.fuelTank.getMaxGas() == 25 * 8000 && reactor.wasteTank.getMaxGas() == 25 * 8000 && reactor.getMaxBurnRate() == 4);
        hold(new BlockPos(2, 4, 2), 1);
        reactor = (SynchronizedFissionData) find(BlockPos.ORIGIN);
        check("  one at Holding I lets the column burn " + (reactor.getMaxBurnRate() - 1), reactor.getMaxBurnRate() == 13);
        hold(new BlockPos(2, 4, 2), 3);
        reactor = (SynchronizedFissionData) find(BlockPos.ORIGIN);
        check("  one at Holding III all its rods give, " + (reactor.getMaxBurnRate() - 1), reactor.getMaxBurnRate() == 25 && reactor.getBoilEfficiency() == boil);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (world.getTileEntity(pos) instanceof TileEntityFissionReactorCasing) hold(pos, 1);
        reactor = (SynchronizedFissionData) find(BlockPos.ORIGIN);
        reactor.updateCapacities();
        reactor.updateHeatCapacity();
        check("  walls at Holding I, x4 the coolant and the heat", reactor.gasCoolantTank.getMaxGas() == coolant * 4 && reactor.getHeatCapacitor().getHeatCapacity() == heat * 4);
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

    private static void hold(BlockPos pos, int level) {
        ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(level);
    }

    /** What the block's update finds. The caches that then go in it need a saved world. */
    private static SynchronizedData<?> find(BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        MultiblockRooms.Protocol unlimited = ((MultiblockRooms.Wall) tile).nin$getProtocol();
        if (unlimited != null) {
            for (MultiblockRooms.Room room : unlimited.nin$findRooms(new mekanism.api.Coord4D(pos, world))) if (unlimited.nin$isWhole(room)) return unlimited.nin$build(room, room.walls);
            return null;
        }
        UpdateProtocol<?> protocol = tile instanceof TileEntityDynamicTank ? new TankUpdateProtocol((TileEntityDynamicTank) tile) : tile instanceof TileEntityInductionCasing ? new MatrixUpdateProtocol((TileEntityInductionCasing) tile)
                : tile instanceof TileEntityBoilerCasing ? new BoilerUpdateProtocol((TileEntityBoilerCasing) tile) : tile instanceof TileEntityTurbineCasing ? new TurbineUpdateProtocol((TileEntityTurbineCasing) tile)
                : new FissionReactorUpdateProtocol((TileEntityFissionReactorCasing) tile);
        protocol.doUpdate();
        return protocol.structureFound;
    }

}
