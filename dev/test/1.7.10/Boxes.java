// devtest: not 1.7.10-v7
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import net.minecraft.tileentity.TileEntity;
import java.util.HashMap;
import java.util.Map;
import java.lang.reflect.Method;

/** Multiblocks of a box of walls, and what the update of a block finds of them. */
public class Boxes extends Placed {

    static final Map<String, BlockState> states = new HashMap<>();
    static PlacingWorld world;

    static void setUpBoxes() throws Exception {
        setUp();
        enableHolding();
        world = placingWorld();
        registerBlocks();
        states.putAll(states(world));
    }

    static void box(String wall, int length, int height, int width) {
        world.states.clear();
        world.tiles.clear();
        for (int x = 0; x < length; x++) for (int y = 0; y < height; y++) for (int z = 0; z < width; z++)
            if (x == 0 || x == length - 1 || y == 0 || y == height - 1 || z == 0 || z == width - 1) put(x, y, z, wall);
    }

    static void put(int x, int y, int z, String tile) {
        world.setBlockState(new BlockPos(x, y, z), states.get(tile));
    }

    static void hold(BlockPos pos, int level) {
        ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(level);
    }

    /** The caches that then go in it need a saved world. */
    static SynchronizedData<?> find(BlockPos pos) throws Exception {
        TileEntity tile = world.getTileEntity(pos);
        MultiblockRooms.Protocol unlimited = ((MultiblockRooms.Wall) tile).nin$getProtocol();
        if (unlimited != null) {
            for (MultiblockRooms.Room room : unlimited.nin$findRooms(pos.coord())) if (unlimited.nin$isWhole(room)) return unlimited.nin$build(room, room.walls);
            return null;
        }
        Method getProtocol = tile.getClass().getDeclaredMethod("getProtocol");
        getProtocol.setAccessible(true);
        UpdateProtocol<?> protocol = (UpdateProtocol<?>) getProtocol.invoke(tile);
        protocol.doUpdate();
        return protocol.structureFound;
    }

}
