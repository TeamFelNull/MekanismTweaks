import mekanism.api.Coord4D;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

/** 1.12.2's, for the tests of blocks in a world. */
public class BlockPos {

    static final BlockPos ORIGIN = new BlockPos(0, 0, 0);

    private final int x, y, z;

    BlockPos(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    static BlockPos of(TileEntity tile) {
        return new BlockPos(tile.xCoord, tile.yCoord, tile.zCoord);
    }

    int getX() {
        return x;
    }

    int getY() {
        return y;
    }

    int getZ() {
        return z;
    }

    BlockPos offset(ForgeDirection side) {
        return offset(side, 1);
    }

    BlockPos offset(ForgeDirection side, int by) {
        return new BlockPos(x + side.offsetX * by, y + side.offsetY * by, z + side.offsetZ * by);
    }

    Coord4D coord() {
        return new Coord4D(x, y, z);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BlockPos && ((BlockPos) other).x == x && ((BlockPos) other).y == y && ((BlockPos) other).z == z;
    }

    @Override
    public int hashCode() {
        return (y * 31 + z) * 31 + x;
    }

}
