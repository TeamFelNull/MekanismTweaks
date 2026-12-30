// devtest: with Mixins
// devtest: without enchant | misc | enchant misc

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import mekanism.common.Mekanism;
import mekanism.common.block.BlockBasic;
import mekanism.common.tank.DynamicFluidTank;
import mekanism.common.tank.TankUpdateProtocol;
import mekanism.common.tile.TileEntityDynamicTank;
import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;

import java.lang.reflect.Field;
import java.util.ArrayList;

/** Dynamic Tanks with every setting on, but without the Mixins of Holding, of sizes, or of both. */
public class DynamicTankCategoriesCheck extends Placed {

    private static PlacingWorld world;
    private static BlockState wall;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        for (Field setting : MekanismTweaks.class.getFields()) if (setting.getName().startsWith("unlimit")) setting.setBoolean(null, true);
        Mekanism.BasicBlock = new BlockBasic().setBlockName("BasicBlock");
        Block.blockRegistry.addObject(3000, "devtest:basic", Mekanism.BasicBlock);
        world = placingWorld();
        wall = states(world).get("DynamicTank");

        TileEntityDynamicTank tank = box(5, 0);
        boolean hasHolding = tank instanceof Holding.Tile, hasSizes = ((MultiblockRooms.Wall) tank).nin$getProtocol().nin$isUnlimited();
        int plain = new DynamicFluidTank(tank).getCapacity();
        check("Holding " + hasHolding + ", sizes " + hasSizes + ": 5 holds " + plain, plain == 125 * TankUpdateProtocol.FLUID_PER_TANK);
        int held = new DynamicFluidTank(box(5, hasHolding ? 1 : 0)).getCapacity();
        check("  with Holding I " + held, held == (hasHolding ? 4 : 1) * plain);
        check("18 forms", box(18, 0).structure != null);
        check("  19 by its setting", box(19, 0).structure != null == hasSizes);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static TileEntityDynamicTank box(int size, int level) throws Exception {
        world.states.clear();
        world.tiles.clear();
        int end = size - 1;
        for (int x = 0; x < size; x++) for (int y = 0; y < size; y++) for (int z = 0; z < size; z++) if (x % end == 0 || y % end == 0 || z % end == 0) world.setBlockState(new BlockPos(x, y, z), wall);
        if (level > 0) for (TileEntity tile : new ArrayList<>(world.tiles.values())) ((Holding.Tile) tile).nin$setHoldingLevel(level);
        world.time++;
        TileEntityDynamicTank tank = (TileEntityDynamicTank) world.getTileEntity(BlockPos.ORIGIN);
        tank.update();
        return tank;
    }

}
