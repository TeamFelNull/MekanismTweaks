// devtest: with Mixins
// devtest: not 1.7.10-v7
// devtest: not 1.7.10-v8
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.TurbineBlades;
import mekanism.api.MekanismConfig;
import mekanism.common.content.boiler.BoilerUpdateProtocol;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.tile.TileEntityBoilerCasing;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.content.turbine.TurbineUpdateProtocol;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import java.util.HashMap;

/** The Thermoelectric Boiler and the Industrial Turbine, and what Holding on their blocks makes them hold and do. */
public class SteamMultiblockCheck extends Boxes {

    public static void main(String[] args) throws Exception {
        setUpBoxes();
        MekanismTweaks.unlimitThermoelectricBoiler = MekanismTweaks.unlimitIndustrialTurbine = true;
        boiler();
        turbine();
        blades();
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void boiler() throws Exception {
        box("BoilerCasing", 5, 9, 5);
        for (int x = 1; x < 4; x++) for (int z = 1; z < 4; z++) {
            put(x, 5, z, "PressureDisperser");
            put(x, 1, z, "SuperheatingElement");
        }
        SynchronizedBoilerData boiler = (SynchronizedBoilerData) find(BlockPos.ORIGIN);
        int water = MultiblockHolding.water(boiler), steam = MultiblockHolding.steam(boiler);
        double heat = warm(boiler), boil = boil(boiler);
        check("Boiler holds " + water + " and " + steam + ", " + heat + " heat for 1 K, and boils " + boil, water == boiler.waterVolume * BoilerUpdateProtocol.WATER_PER_TANK && steam == boiler.steamVolume * BoilerUpdateProtocol.STEAM_PER_TANK && heat == 225 - 63);
        for (int x = 1; x < 4; x++) for (int z = 1; z < 4; z++) hold(new BlockPos(x, 5, z), 1);
        boiler = (SynchronizedBoilerData) find(BlockPos.ORIGIN);
        // The rooms are 3x4x3 and 3x2x3: 9 of 66 walls, and of 42.
        check("  dispersers at Holding I, " + MultiblockHolding.water(boiler) + " and " + MultiblockHolding.steam(boiler), MultiblockHolding.water(boiler) == (int) (water * (66 + 27) / 66.0) && MultiblockHolding.steam(boiler) == (int) (steam * (42 + 27) / 42.0));
        check("    not the walls' heat", warm(boiler) == heat);
        hold(new BlockPos(1, 1, 1), 2);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (world.getTileEntity(pos) instanceof TileEntityBoilerCasing) hold(pos, 1);
        boiler = (SynchronizedBoilerData) find(BlockPos.ORIGIN);
        check("  all at Holding I, x4, and an element at II among 9, " + boiler.superheatingElements, MultiblockHolding.water(boiler) == water * 4 && MultiblockHolding.steam(boiler) == steam * 4 && warm(boiler) == heat * 4 && boiler.superheatingElements == 24);
        check("    boils " + boil(boiler), Math.abs(boil(boiler) - boil * 24.0 / 9) < 1e-6);
    }

    private static double warm(SynchronizedBoilerData boiler) {
        boiler.temperature = 0;
        boiler.heatToAbsorb = 1;
        return Math.rint(1e6 / boiler.applyTemperatureChange()) / 1e6;
    }

    private static double boil(SynchronizedBoilerData boiler) {
        boiler.temperature = 1e6;
        return boiler.getHeatAvailable();
    }

    private static void turbine() throws Exception {
        box("TurbineCasing", 7, 9, 7);
        for (int y = 1; y < 5; y++) put(3, y, 3, "TurbineRotor");
        put(3, 5, 3, "RotationalComplex");
        for (int x = 1; x < 6; x++) for (int z = 1; z < 6; z++) if (x != 3 || z != 3) put(x, 5, z, "PressureDisperser");
        put(3, 6, 3, "ElectromagneticCoil");
        put(1, 6, 1, "SaturatingCondenser");
        put(2, 8, 2, "TurbineVent");
        put(3, 8, 3, "TurbineVent");
        SynchronizedTurbineData turbine = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        int steam = turbine.getFluidCapacity(), dispersers = turbine.getDispersers();
        double energy = turbine.getEnergyCapacity();
        check("Turbine holds " + steam + " and " + energy + " J, with " + dispersers + " dispersers", steam == 196 * TurbineUpdateProtocol.FLUID_PER_TANK && dispersers == 24);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (world.getTileEntity(pos) instanceof Holding.Tile) hold(pos, 1);
        turbine = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        check("  all at Holding I, " + turbine.getDispersers() + " dispersers, " + turbine.vents + " vents, " + turbine.coils + " coils, " + turbine.condensers + " condensers",
                turbine.getDispersers() == 96 && turbine.vents == 8 && turbine.coils == 4 && turbine.condensers == 4);
        check("    and x4 the steam and the energy", turbine.getFluidCapacity() == steam * 4 && turbine.getEnergyCapacity() == energy * 4);
        hold(new BlockPos(3, 5, 3), 0);
        check("  the complex is a wall of the steam", ((SynchronizedTurbineData) find(BlockPos.ORIGIN)).getFluidCapacity() == (int) (steam * (4 - 3 / 130.0))); // 25 below and above, 20 on each of 4 sides.
    }

    /** Two blades on a rotor, 4 to a coil. */
    private static void blades() throws Exception {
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
        double most = MekanismConfig.general.maxEnergyPerSteam;
        check("  of 28 at most", ((TurbineBlades.Structure) turbine).nin$getEnergyPerSteam(most * 40 / 28, most) == most && ((TurbineBlades.Structure) turbine).nin$getEnergyPerSteam(most / 2, most) == most / 2);
        MekanismTweaks.unlimitIndustrialTurbine = true;
    }

    private static TurbineBlades built(int width, int rotors) throws Exception {
        box("TurbineCasing", width, rotors + 4, width);
        int middle = width / 2;
        for (int y = 1; y <= rotors; y++) {
            put(middle, y, middle, "TurbineRotor");
            ((TileEntityTurbineRotor) world.getTileEntity(new BlockPos(middle, y, middle))).blades = 2;
        }
        for (int x = 1; x < width - 1; x++) for (int z = 1; z < width - 1; z++) put(x, rotors + 1, z, x == middle && z == middle ? "RotationalComplex" : "PressureDisperser");
        return blades(find(BlockPos.ORIGIN));
    }

    private static TurbineBlades blades(SynchronizedData<?> turbine) throws Exception {
        return ((TurbineBlades.Structure) turbine).nin$getBlades();
    }

}
