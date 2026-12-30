// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.OpenTower;
import mekanism.api.IEvaporationSolar;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tile.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.TileEntityThermalEvaporationController;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.lang.reflect.Method;

/** The Thermal Evaporation Plant at any size: its tank, production, heat capacity, water and panels, and Holding's effect on them. */
public class EvaporationHeightCheck extends Placed {

    private static PlacingWorld world;
    private static TileEntityThermalEvaporationController plant;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        RecipeHandler.addThermalEvaporationRecipe(new FluidStack(FluidRegistry.WATER, 10), new FluidStack(FluidRegistry.LAVA, 1));
        Capabilities.EVAPORATION_SOLAR_CAPABILITY = capability(IEvaporationSolar.class);

        MekanismTweaks.unlimitThermalEvaporationPlant = false;
        double[] base = built(4, 18, 4, 1, EnumFacing.NORTH);
        check("With the limit, 18 layers are built, 19, 2 and 5 wide not", base != null && built(4, 19, 4, 1, EnumFacing.NORTH) == null && built(4, 2, 4, 1, EnumFacing.NORTH) == null && built(5, 9, 4, 1, EnumFacing.NORTH) == null);
        compare("  half as high", built(4, 9, 4, 1, EnumFacing.NORTH), base, 0.5, 0.5, 0.5);
        hold(2);
        check("  the walls at Holding II, but not the corners", plant.buildStructure());
        compare("   ", values(), base, 8, 8, 8);
        check("  but the output tank by the controller's own, x" + output(), output() == 16);
        MekanismTweaks.allowHoldingSalinationController = false;
        check("  not with its setting off, x" + output(), plant.buildStructure() && output() == 1);
        MekanismTweaks.allowHoldingSalinationController = true;
        ((Holding.Tile) plant).nin$setHoldingLevel(0);
        check("  not by theirs, x" + output(), plant.buildStructure() && output() == 1);

        MekanismTweaks.unlimitThermalEvaporationPlant = true;
        for (EnumFacing facing : EnumFacing.HORIZONTALS) for (int at = 0; at < 4; at++) compare("Facing " + facing + " at " + at, built(4, 18, 4, at, facing), base, 1, 1, 1);
        check("  drawn a block under the top with the limit, up to it now", ((OpenTower.Plant) plant).nin$getWaterHeight() == 17);
        compare("36 high", built(4, 36, 4, 1, EnumFacing.EAST), base, 2, 2, 2);
        compare("10x36x6", built(10, 36, 6, 20, EnumFacing.EAST), base, 16, 16, 16);
        hold(1);
        plant.buildStructure();
        compare("  at Holding I", values(), base, 64, 64, 64);
        MekanismTweaks.allowHoldingMultiblockHousing = false;
        plant.buildStructure();
        compare("  and not with the setting off", values(), base, 16, 16, 16);
        MekanismTweaks.allowHoldingMultiblockHousing = true;
        compare("3x2x3", built(3, 2, 3, 0, EnumFacing.SOUTH), base, 2 / 72.0, 2 / 72.0, 2 / 72.0);
        check("  with a block of water", ((OpenTower.Plant) plant).nin$getWaterHeight() == 1);
        put(new BlockPos(1, 1, 1), new TileEntityThermalEvaporationBlock());
        check("  not when filled", !plant.buildStructure());

        built(4, 10, 6, 1, EnumFacing.WEST);
        for (int x : new int[]{0, 3}) for (int z : new int[]{0, 5}) put(new BlockPos(x, 9, z), new Panel());
        check("Panels at the corners", plant.buildStructure() && plant.getActiveSolars() == 4);
        compare("  leave the water", values(), base, 10 / 18.0 * 2, 10 / 18.0 * 2, 10 / 18.0 * 2);
        for (int x = 0; x < 4; x++) for (int z = 0; z < 6; z++) if (x % 3 == 0 || z % 5 == 0) put(new BlockPos(x, 9, z), new Panel());
        check("Panels all around, " + plant.buildStructure(), plant.getActiveSolars() == 16 && ((OpenTower.Plant) plant).nin$getWaterHeight() == 8);
        compare("  lower it a block, and all it holds", values(), base, 9 / 18.0 * 2, 9 / 18.0 * 2, 9 / 18.0 * 2);
        put(new BlockPos(0, 8, 3), new Panel());
        world.setBlockToAir(new BlockPos(0, 9, 3));
        check("  one of them a block lower, the water too", plant.buildStructure() && plant.height == 8 && plant.getActiveSolars() == 16);
        compare("  ", values(), base, 8 / 18.0 * 2, 8 / 18.0 * 2, 8 / 18.0 * 2);
        world.setBlockToAir(new BlockPos(0, 8, 3));
        check("  not with a gap instead", !plant.buildStructure());
        put(new BlockPos(0, 8, 3), new Panel());
        world.setBlockToAir(new BlockPos(0, 5, 3));
        check("  not with a gap in the walls", !plant.buildStructure());

        long start = System.nanoTime();
        built(40, 40, 40, 700, EnumFacing.NORTH);
        start = System.nanoTime();
        boolean large = plant.buildStructure();
        check("40x40x40 in " + (System.nanoTime() - start) / 1000000 + " ms", large);
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Times over Mekanism's. */
    private static double output() {
        return plant.outputTank.getCapacity() / 10000.0;
    }

    private static void compare(String name, double[] values, double[] base, double tank, double production, double heat) {
        check(name + (values == null ? " is not built" : ", of 18 layers of 4x4: tank " + values[0] / base[0] + ", production " + values[1] / base[1] + ", heat capacity " + values[2] / base[2]),
                values != null && near(values[0] / base[0], tank) && near(values[1] / base[1], production) && near(values[2] / base[2], heat));
    }

    private static boolean near(double value, double expected) {
        return Math.abs(value / expected - 1) < 5e-3;
    }

    private static void put(BlockPos pos, TileEntity tile) {
        world.setBlockState(pos, Blocks.STONE.getDefaultState(), 3);
        world.setTileEntity(pos, tile);
    }

    /** All its blocks but the corners. */
    private static void hold(int level) {
        int maxX = 0, maxZ = 0;
        for (BlockPos pos : world.tiles.keySet()) {
            maxX = Math.max(maxX, pos.getX());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        for (BlockPos pos : world.tiles.keySet()) if (pos.getX() % maxX != 0 || pos.getZ() % maxZ != 0) ((Holding.Tile) world.tiles.get(pos)).nin$setHoldingLevel(level);
    }

    /** What it makes of a plant with its controller at the number among the places of that face, or null if not built. */
    private static double[] built(int length, int height, int width, int at, EnumFacing facing) throws Exception {
        world = placingWorld();
        plant = new TileEntityThermalEvaporationController();
        plant.facing = facing;
        int sideX = facing == EnumFacing.WEST ? 0 : facing == EnumFacing.EAST ? length - 1 : -1, sideZ = facing == EnumFacing.NORTH ? 0 : facing == EnumFacing.SOUTH ? width - 1 : -1, place = 0;
        for (int y = 0; y < height; y++) for (int x = 0; x < length; x++) for (int z = 0; z < width; z++) {
            if (y > 0 && x > 0 && x < length - 1 && z > 0 && z < width - 1) continue;
            boolean isFace = sideX >= 0 ? x == sideX && z > 0 && z < width - 1 : z == sideZ && x > 0 && x < length - 1;
            put(new BlockPos(x, y, z), isFace && place++ == at ? plant : new TileEntityThermalEvaporationBlock());
        }
        return plant.buildStructure() ? values() : null;
    }

    /** The tank, what it makes in a tick, and by how little a tick of sun warms it. */
    private static double[] values() throws Exception {
        refresh();
        plant.temperature = 1000;
        double[] values = {plant.getMaxFluid(), 0, 0};
        plant.inputTank.setFluid(new FluidStack(FluidRegistry.WATER, Math.min(plant.getMaxFluid(), 100000)));
        plant.onUpdate();
        values[1] = plant.lastGain;
        plant.temperatureSet = true;
        plant.biomeTemp = 0;
        plant.temperature = 0;
        plant.heatToAbsorb = 1000;
        Method warm = TileEntityThermalEvaporationController.class.getDeclaredMethod("updateTemperature");
        warm.setAccessible(true);
        warm.invoke(plant);
        values[2] = 1 / plant.temperature;
        return values;
    }

    private static void refresh() throws Exception {
        plant.updatedThisTick = false;
        Method refresh = TileEntityThermalEvaporationController.class.getDeclaredMethod("refresh");
        refresh.setAccessible(true);
        refresh.invoke(plant);
    }

    private static class Panel extends TileEntity {

        @Override
        public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
            return capability == Capabilities.EVAPORATION_SOLAR_CAPABILITY;
        }

        @Override
        public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
            return Capabilities.EVAPORATION_SOLAR_CAPABILITY.cast(() -> true);
        }

    }

}
