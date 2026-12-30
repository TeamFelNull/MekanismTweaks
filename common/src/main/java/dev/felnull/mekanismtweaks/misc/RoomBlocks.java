package dev.felnull.mekanismtweaks.misc;

import mekanism.api.Coord4D;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** A kind of multiblock's blocks that touch each other, and the rooms they shut in. */
public abstract class RoomBlocks implements SealedRoom.Blocks {

    public final List<SealedRoom> rooms;
    protected final World world;
    protected final List<TileEntity> tiles = new ArrayList<>();

    protected RoomBlocks(World world, Coord4D pos) {
        this.world = world;
        rooms = SealedRoom.find(this, WorldBlocks.x(pos), WorldBlocks.y(pos), WorldBlocks.z(pos));
    }

    protected abstract SealedRoom.Kind kind(TileEntity tile);

    @Override
    public SealedRoom.Kind kind(int x, int y, int z) {
        Coord4D pos = WorldBlocks.at(world, x, y, z);
        if (!WorldBlocks.isLoaded(world, pos)) return SealedRoom.Kind.NONE;
        TileEntity tile = pos.getTileEntity(world);
        SealedRoom.Kind kind = kind(tile);
        if (kind != SealedRoom.Kind.NONE) tiles.add(tile);
        return kind;
    }

}
