// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasCoolantRegistry;
import mekanism.api.gas.GasRegistry;
import mekanism.api.gas.GasStack;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.content.tank.DynamicTankChemicalHooks;
import mekanism.common.tile.TileEntityBoilerCasing;
import mekanism.common.tile.TileEntityDynamicTank;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/** Holding on the walls of what Mekanism CE lets the Dynamic Tank and the Boiler hold besides. */
public class MultiblockChemicalsCheck extends Placed {

    private static Map<String, IBlockState> states;
    private static PlacingWorld world;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        world = placingWorld();
        registerBlocks();
        states = states(world);
        MekanismTweaks.unlimitDynamicTank = MekanismTweaks.unlimitThermoelectricBoiler = true;

        box("DynamicTank", 5, 5);
        TileEntityDynamicTank tank = (TileEntityDynamicTank) world.getTileEntity(BlockPos.ORIGIN);
        tank.doUpdate();
        long plain = DynamicTankChemicalHooks.getCapacity(125);
        check("Dynamic Tank tells " + tell(tank), tell(tank).equals(8000000L));
        hold("DynamicTank", 2);
        tank.doUpdate();
        check("  at Holding II, " + tell(tank), tell(tank).equals(8000000L * 16));
        tank.structure.chemicalStored = new mekanism.common.content.tank.DynamicTankChemicalStack("gas", "hydrogen", plain * 8);
        check("  and of chemicals " + tell(tank) + ", half full at " + tank.getActiveScale(), tell(tank).equals(plain * 16) && tank.getActiveScale() == 0.5F);

        box("BoilerCasing", 5, 9);
        for (int x = 1; x < 4; x++) for (int z = 1; z < 4; z++) {
            put(x, 5, z, "PressureDisperser");
            put(x, 1, z, "SuperheatingElement");
        }
        TileEntityBoilerCasing casing = (TileEntityBoilerCasing) world.getTileEntity(BlockPos.ORIGIN);
        casing.doUpdate();
        int heated = casing.structure.superheatedCoolantTank.getMaxGas(), cooled = casing.structure.cooledCoolantTank.getMaxGas();
        double warmed = warm(casing);
        hold("BoilerCasing", 1);
        hold("PressureDisperser", 1);
        casing = (TileEntityBoilerCasing) world.getTileEntity(BlockPos.ORIGIN);
        casing.doUpdate();
        SynchronizedBoilerData boiler = casing.structure;
        check("Boiler of " + heated + " and " + cooled + " holds " + boiler.superheatedCoolantTank.getMaxGas() + " and " + boiler.cooledCoolantTank.getMaxGas() + " at Holding I",
                heated > 0 && cooled > 0 && boiler.superheatedCoolantTank.getMaxGas() == heated * 4 && boiler.cooledCoolantTank.getMaxGas() == cooled * 4);
        double now = warm(casing);
        check("  and as much coolant warms it by " + now + " instead of " + warmed, warmed > 0 && Math.abs(now * 4 / warmed - 1) < 1e-3);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static Object tell(TileEntityDynamicTank tank) throws Exception {
        return tank.invoke(3, new Object[0])[0];
    }

    private static double warm(TileEntityBoilerCasing casing) throws Exception {
        Gas hot = GasRegistry.getGas("devhot"), cold = GasRegistry.getGas("devcold");
        if (hot == null) {
            hot = GasRegistry.register(new Gas("devhot", 0));
            cold = GasRegistry.register(new Gas("devcold", 0));
            GasCoolantRegistry.register(cold, hot, 5, 0.5, 100000);
        }
        casing.structure.temperature = 0;
        casing.structure.cooledCoolantTank.setGas(null);
        casing.structure.superheatedCoolantTank.setGas(new GasStack(hot, 100000));
        Method cool = TileEntityBoilerCasing.class.getDeclaredMethod("coolHeatedCoolant");
        cool.setAccessible(true);
        cool.invoke(casing);
        return casing.structure.temperature;
    }

    private static void box(String wall, int size, int height) {
        world.states.clear();
        world.tiles.clear();
        for (int x = 0; x < size; x++) for (int y = 0; y < height; y++) for (int z = 0; z < size; z++)
            if (x == 0 || x == size - 1 || y == 0 || y == height - 1 || z == 0 || z == size - 1) put(x, y, z, wall);
    }

    private static void put(int x, int y, int z, String tile) {
        world.setBlockState(new BlockPos(x, y, z), states.get(tile), 3);
    }

    private static void hold(String kind, int level) {
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) {
            TileEntity tile = world.getTileEntity(pos);
            if (!tile.getClass().getSimpleName().equals("TileEntity" + kind)) continue;
            ((Holding.Tile) tile).nin$setHoldingLevel(level);
            if (tile instanceof mekanism.common.tile.TileEntityMultiblock && ((mekanism.common.tile.TileEntityMultiblock<?>) tile).structure != null) ((mekanism.common.tile.TileEntityMultiblock<?>) tile).structure.didTick = false;
        }
    }

}
