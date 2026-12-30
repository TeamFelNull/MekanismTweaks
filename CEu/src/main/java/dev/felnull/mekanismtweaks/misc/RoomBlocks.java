package dev.felnull.mekanismtweaks.misc;

import mekanism.api.Coord4D;
import mekanism.common.tile.multiblock.TileEntityMultiblock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A kind of multiblock's blocks that touch each other, and the rooms they shut in. */
public abstract class RoomBlocks implements SealedRoom.Blocks {

    public final List<SealedRoom> rooms;
    protected final World world;
    protected final List<TileEntity> tiles = new ArrayList<>();
    private final Set<BlockPos> missing = new HashSet<>();

    protected RoomBlocks(World world, Coord4D pos) {
        this.world = world;
        rooms = SealedRoom.find(this, WorldBlocks.x(pos), WorldBlocks.y(pos), WorldBlocks.z(pos));
    }

    protected abstract SealedRoom.Kind kind(TileEntity tile);

    @Override
    public SealedRoom.Kind kind(int x, int y, int z) {
        Coord4D pos = WorldBlocks.at(world, x, y, z);
        if (!WorldBlocks.isLoaded(world, pos)) {
            missing.add(new BlockPos(x & ~15, 0, z & ~15));
            return SealedRoom.Kind.NONE;
        }
        TileEntity tile = pos.getTileEntity(world);
        SealedRoom.Kind kind = kind(tile);
        if (kind != SealedRoom.Kind.NONE) tiles.add(tile);
        return kind;
    }

    /** Whether some of them may be in chunks that are not loaded. */
    protected boolean isCut() {
        return !missing.isEmpty();
    }

    /** The block looks again once the chunks beside them are loaded, and the others that load with it need not. */
    public void refuse(TileEntityMultiblock<?> tile) {
        for (BlockPos chunk : missing) MissingChunks.await(tile, chunk);
        if (BoxSearch.together) for (TileEntity other : tiles) BoxSearch.setLooked(world, world.getTotalWorldTime(), other.getPos());
    }

    public static boolean isRefused(TileEntityMultiblock<?> tile) {
        return BoxSearch.together && BoxSearch.isLooked(tile.getWorld(), tile.getWorld().getTotalWorldTime(), tile.getPos());
    }

}
