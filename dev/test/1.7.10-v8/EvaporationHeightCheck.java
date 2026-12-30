// devtest: with Mixins


import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.OpenTower;
import mekanism.api.ISalinationSolar;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tile.TileEntitySolarEvaporationBlock;
import mekanism.common.tile.TileEntitySolarEvaporationController;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.lang.reflect.Method;

/** The Solar Evaporation Plant at any size: its tank, production, heat capacity, water and panels, and Holding's effect on them. */
public class EvaporationHeightCheck extends Placed {

    private static PlacingWorld world;
    private static TileEntitySolarEvaporationController plant;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        RecipeHandler.addSolarEvaporationRecipe(new FluidStack(FluidRegistry.WATER, 10), new FluidStack(FluidRegistry.LAVA, 1));

        MekanismTweaks.unlimitThermalEvaporationPlant = false;
        double[] base = built(4, 18, 4, 35, ForgeDirection.NORTH); // On top, where Mekanism's has it.
        check("With the limit, 18 layers are built, 19, 2 and 5 wide not", base != null && built(4, 19, 4, 37, ForgeDirection.NORTH) == null && built(4, 2, 4, 3, ForgeDirection.NORTH) == null && built(5, 9, 4, 25, ForgeDirection.NORTH) == null);
        compare("  half as high", built(4, 9, 4, 17, ForgeDirection.NORTH), base, 0.5, 7 / 16.0, 1);
        hold(2);
        check("  the walls at Holding II, but not the corners", plant.buildStructure());
        compare("   ", values(), base, 8, 7, 16);
        check("  but the output tank by the controller's own, x" + output(), output() == 16);
        MekanismTweaks.allowHoldingSalinationController = false;
        check("  not with its setting off, x" + output(), plant.buildStructure() && output() == 1);
        MekanismTweaks.allowHoldingSalinationController = true;
        ((Holding.Tile) plant).nin$setHoldingLevel(0);
        check("  not by theirs, x" + output(), plant.buildStructure() && output() == 1);

        MekanismTweaks.unlimitThermalEvaporationPlant = true;
        for (ForgeDirection facing : new ForgeDirection[]{ForgeDirection.SOUTH, ForgeDirection.WEST, ForgeDirection.NORTH, ForgeDirection.EAST}) for (int at = 0; at < 4; at++) compare("Facing " + facing + " at " + at, built(4, 18, 4, at, facing), base, 1, 1, 1);
        check("  drawn a block under the top with the limit, up to it now", ((OpenTower.Plant) plant).nin$getWaterHeight() == 17);
        compare("36 high", built(4, 36, 4, 1, ForgeDirection.EAST), base, 2, 34 / 16.0, 1);
        compare("10x36x6", built(10, 36, 6, 20, ForgeDirection.EAST), base, 16, 34 / 16.0 * 8, 8);
        hold(1);
        plant.buildStructure();
        compare("  at Holding I", values(), base, 64, 34 / 16.0 * 32, 32);
        MekanismTweaks.allowHoldingMultiblockHousing = false;
        plant.buildStructure();
        compare("  and not with the setting off", values(), base, 16, 34 / 16.0 * 8, 8);
        MekanismTweaks.allowHoldingMultiblockHousing = true;
        compare("3x3x3", built(3, 3, 3, 0, ForgeDirection.SOUTH), base, 3 / 72.0, 1 / 64.0, 0.25);
        check("  with two blocks of water", ((OpenTower.Plant) plant).nin$getWaterHeight() == 2);
        check("  not 2 high, which would evaporate nothing", built(3, 2, 3, 0, ForgeDirection.SOUTH) == null);
        built(3, 3, 3, 0, ForgeDirection.SOUTH);
        put(new BlockPos(1, 1, 1), new TileEntitySolarEvaporationBlock());
        check("  not when filled", !plant.buildStructure());

        built(4, 10, 6, 1, ForgeDirection.WEST);
        for (int x : new int[]{0, 3}) for (int z : new int[]{0, 5}) put(new BlockPos(x, 9, z), new Panel());
        check("Panels at the corners", plant.buildStructure() && plant.getActiveSolars() == 4);
        compare("  leave the water", values(), base, 10 / 18.0 * 2, 8 / 16.0 * 2, 2);
        for (int x = 0; x < 4; x++) for (int z = 0; z < 6; z++) if (x % 3 == 0 || z % 5 == 0) put(new BlockPos(x, 9, z), new Panel());
        check("Panels all around, " + plant.buildStructure(), plant.getActiveSolars() == 16 && ((OpenTower.Plant) plant).nin$getWaterHeight() == 8);
        compare("  lower it a block, and all it holds", values(), base, 9 / 18.0 * 2, 7 / 16.0 * 2, 0.5);
        put(new BlockPos(0, 8, 3), new Panel());
        world.setBlockToAir(new BlockPos(0, 9, 3));
        check("  one of them a block lower, the water too", plant.buildStructure() && plant.height == 8 && plant.getActiveSolars() == 16);
        compare("  ", values(), base, 8 / 18.0 * 2, 6 / 16.0 * 2, 0.5);
        world.setBlockToAir(new BlockPos(0, 8, 3));
        check("  not with a gap instead", !plant.buildStructure());
        put(new BlockPos(0, 8, 3), new Panel());
        world.setBlockToAir(new BlockPos(0, 5, 3));
        check("  not with a gap in the walls", !plant.buildStructure());

        long start = System.nanoTime();
        built(40, 40, 40, 700, ForgeDirection.NORTH);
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
        world.setBlockState(pos, new BlockState(Blocks.stone, 0));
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
    private static double[] built(int length, int height, int width, int at, ForgeDirection facing) throws Exception {
        world = placingWorld();
        plant = new TileEntitySolarEvaporationController();
        plant.facing = (short) facing.ordinal();
        int sideX = facing == ForgeDirection.WEST ? 0 : facing == ForgeDirection.EAST ? length - 1 : -1, sideZ = facing == ForgeDirection.NORTH ? 0 : facing == ForgeDirection.SOUTH ? width - 1 : -1, place = 0;
        for (int y = 0; y < height; y++) for (int x = 0; x < length; x++) for (int z = 0; z < width; z++) {
            if (y > 0 && x > 0 && x < length - 1 && z > 0 && z < width - 1) continue;
            boolean isFace = sideX >= 0 ? x == sideX && z > 0 && z < width - 1 : z == sideZ && x > 0 && x < length - 1;
            put(new BlockPos(x, y, z), isFace && place++ == at ? plant : new TileEntitySolarEvaporationBlock());
        }
        return plant.buildStructure() ? values() : null;
    }

    /** The tank, what it uses in a tick at its warmest, and how many ticks of its sun or of the four panels it has none of warm it there. */
    private static double[] values() throws Exception {
        refresh();
        plant.temperature = plant.getMaxTemperature();
        double[] values = {plant.getMaxFluid(), 0, 0};
        plant.partialInput = 0;
        plant.inputTank.setFluid(new FluidStack(FluidRegistry.WATER, plant.getMaxFluid()));
        plant.temperatureSet = true;
        plant.biomeTemp = 1;
        plant.onUpdate();
        values[1] = plant.getMaxFluid() - plant.inputTank.getFluidAmount() + plant.partialInput;

        ISalinationSolar[] panels = plant.solars;
        if (plant.getActiveSolars() == 0) plant.solars = new ISalinationSolar[]{new Panel(), new Panel(), new Panel(), new Panel()};
        plant.temperature = 0;
        Method warm = TileEntitySolarEvaporationController.class.getDeclaredMethod("updateTemperature");
        warm.setAccessible(true);
        warm.invoke(plant);
        values[2] = plant.getMaxTemperature() / plant.temperature;
        plant.solars = panels;
        return values;
    }

    private static void refresh() throws Exception {
        plant.updatedThisTick = false;
        Method refresh = TileEntitySolarEvaporationController.class.getDeclaredMethod("refresh");
        refresh.setAccessible(true);
        refresh.invoke(plant);
    }

    private static class Panel extends TileEntity implements ISalinationSolar {

        @Override
        public boolean seesSun() {
            return true;
        }

    }

}
