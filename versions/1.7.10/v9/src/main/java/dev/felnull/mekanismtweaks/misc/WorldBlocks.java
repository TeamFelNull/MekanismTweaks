package dev.felnull.mekanismtweaks.misc;

import mekanism.api.Coord4D;
import mekanism.common.multiblock.IMultiblock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** Where blocks and their tiles are, as this Minecraft and its Mekanism have it. */
public class WorldBlocks {

    public static World world(TileEntity tile) {
        return tile.getWorldObj();
    }

    public static TileEntity tile(World world, int x, int y, int z) {
        return world.getTileEntity(x, y, z);
    }

    public static boolean isLoaded(World world, Coord4D pos) {
        return pos.exists(world);
    }

    public static boolean isLoaded(World world, int[] min, int[] max) {
        return world.checkChunksExist(min[0], min[1], min[2], max[0], max[1], max[2]);
    }

    public static Coord4D at(World world, int x, int y, int z) {
        return new Coord4D(x, y, z, world.provider.dimensionId);
    }

    public static int x(Coord4D pos) {
        return pos.xCoord;
    }

    public static int y(Coord4D pos) {
        return pos.yCoord;
    }

    public static int z(Coord4D pos) {
        return pos.zCoord;
    }

    public static int[] of(Coord4D pos) {
        return new int[]{x(pos), y(pos), z(pos)};
    }

    public static void update(IMultiblock<?> multiblock) {
        multiblock.update();
    }

}
